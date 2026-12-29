package com.deltax.peopleops;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.location.Location;
import org.json.*;
import java.io.*;
import java.util.*;

/** Global Mercator map with local overlays and optional OSM tiles. */
final class FieldMap extends View {
    private static final double RAD=Math.PI/180;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Area> areas=new ArrayList<>();
    private final ArrayList<MapMarker> pins=new ArrayList<>(),received=new ArrayList<>();
    private final ChatStore store;
    private final OsmTiles tiles;
    private final ScaleGestureDetector pinch;
    private final GestureDetector gesture;
    private double lon=-79.520,lat=8.982,metresPerPixel=0.3;
    private double pedestrianScale(){return clamp(180.0/Math.max(320,getWidth()),0.08,0.65); }
    private final BioMuseoMap localMap;private boolean offline=false;
    private Location fix;private MapMarker huntTarget;
    void huntTarget(MapMarker p){huntTarget=p;invalidate();}
    Location currentFix(){return fix==null?null:new Location(fix);}
    private boolean placing=false;
    private final boolean es;
    private final Runnable changed;
    private String error="";
    record Area(String id,String label,List<List<double[]>> rings){}
    FieldMap(Context context,boolean spanish,ChatStore database,Runnable cb){
        super(context);tiles=new OsmTiles(this);localMap=new BioMuseoMap(context);es=spanish;store=database;changed=cb;refreshPins();setContentDescription(es?"Mapa mundial interactivo":"Interactive world map");
        try(InputStream in=context.getAssets().open("panama-demo.geojson")){
            ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){b.write(buf,0,n);if(b.size()>200000)throw new IOException("asset size");}
            JSONArray fs=new JSONObject(b.toString("UTF-8")).getJSONArray("features");
            for(int i=0;i<fs.length();i++){
                JSONObject f=fs.getJSONObject(i),props=f.getJSONObject("properties"),g=f.getJSONObject("geometry");
                String id=props.getString("territory_id_proposed"),label=props.getString("name");JSONArray c=g.getJSONArray("coordinates");
                if(g.getString("type").equals("Polygon"))load(id,label,c);
                else if(g.getString("type").equals("MultiPolygon"))for(int j=0;j<c.length();j++)load(id,label,c.getJSONArray(j));
            }
            if(areas.isEmpty())throw new IOException("no polygons");
        }catch(Exception ex){areas.clear();error=es?"Perímetros no disponibles":"Boundaries unavailable";}
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){public boolean onScale(ScaleGestureDetector d){zoom(d.getScaleFactor());return true;}});
        gesture=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(android.view.MotionEvent e){return true;}
            public boolean onScroll(android.view.MotionEvent a,android.view.MotionEvent b,float dx,float dy){
                if(placing||pinch.isInProgress())return true;
                double size=OsmTiles.size(lat,metresPerPixel);lon=OsmTiles.longitude(OsmTiles.worldX(lon)+dx/size);lat=OsmTiles.latitude(OsmTiles.worldY(lat)+dy/size);if(offline)boundLocal();invalidate();return true;
            }
            public boolean onSingleTapConfirmed(android.view.MotionEvent e){
                if(placing&&pins.size()<100){double size=OsmTiles.size(lat,metresPerPixel),x=OsmTiles.longitude(OsmTiles.worldX(lon)+(e.getX()-getWidth()/2.0)/size),y=OsmTiles.latitude(OsmTiles.worldY(lat)+(e.getY()-getHeight()/2.0)/size);
                    placing=false;changed.run();invalidate();namePlace(y,x);}
                return true;
            }
        });
        setFocusable(true);
    }
    private void load(String id,String label,JSONArray rings)throws JSONException{
        ArrayList<List<double[]>> list=new ArrayList<>();
        for(int i=0;i<rings.length();i++){
            JSONArray r=rings.getJSONArray(i);ArrayList<double[]> points=new ArrayList<>();
            if(r.length()<4||r.length()>10000)throw new JSONException("ring");
            for(int j=0;j<r.length();j++){JSONArray q=r.getJSONArray(j);double x=q.getDouble(0),y=q.getDouble(1);if(!Double.isFinite(x)||!Double.isFinite(y)||Math.abs(x)>180||Math.abs(y)>90)throw new JSONException("coordinate");points.add(new double[]{x,y});}
            list.add(points);
        }
        areas.add(new Area(id,label,list));
    }
    private static double clamp(double n,double min,double max){return Math.max(min,Math.min(max,n));}
    float x(double v){return (float)(getWidth()/2.0+OsmTiles.wrap(OsmTiles.worldX(v)-OsmTiles.worldX(lon))*OsmTiles.size(lat,metresPerPixel));}
    float y(double v){return (float)(getHeight()/2.0+(OsmTiles.worldY(v)-OsmTiles.worldY(lat))*OsmTiles.size(lat,metresPerPixel));}
    void zoom(double factor){metresPerPixel=clamp(metresPerPixel/factor,0.08,100000);invalidate();}
    boolean showSite(String id){
        if(id.equals("PA-BIOMUSEO-01")){showPanama();return true;}
        double west=180,east=-180,south=90,north=-90;
        for(Area area:areas)if(area.id().equals(id))for(List<double[]> ring:area.rings())for(double[] q:ring){west=Math.min(west,q[0]);east=Math.max(east,q[0]);south=Math.min(south,q[1]);north=Math.max(north,q[1]);}
        if(west>east||south>north)return false;
        offline=false;lon=(west+east)/2;lat=(south+north)/2;
        double w=(east-west)*111320*Math.cos(Math.toRadians(lat)),h=(north-south)*111320;
        metresPerPixel=Math.max(0.4,1.2*Math.max(w/Math.max(1,getWidth()),h/Math.max(1,getHeight())));
        invalidate();changed.run();return true;
    }
    boolean offline(){return offline;}
    void worldMode(){offline=false;invalidate();changed.run();}
    void showPanama(){offline=true;lon=BioMuseoMap.LON;lat=BioMuseoMap.LAT;metresPerPixel=pedestrianScale();if(fix!=null&&BioMuseoMap.contains(fix.getLatitude(),fix.getLongitude())){lat=fix.getLatitude();lon=fix.getLongitude();}invalidate();changed.run();}
    private void boundLocal(){lon=clamp(lon,BioMuseoMap.WEST,BioMuseoMap.EAST);lat=clamp(lat,BioMuseoMap.SOUTH,BioMuseoMap.NORTH);}
    void goTo(double latitude,double longitude){if(!Double.isFinite(latitude)||!Double.isFinite(longitude)||Math.abs(latitude)>85.05112878||Math.abs(longitude)>180)throw new IllegalArgumentException();if(offline&&!BioMuseoMap.contains(latitude,longitude))offline=false;lat=latitude;lon=longitude;metresPerPixel=pedestrianScale();invalidate();changed.run();}
    boolean toggleTheme(){return tiles.toggleTheme();}
    boolean toggleBasemap(){return tiles.toggle();}
    void mapActive(boolean active){tiles.active(active);}
    void close(){tiles.close();}
    boolean placing(){return placing;}
    void togglePin(){placing=!placing;changed.run();invalidate();}
    void namePlace(double latitude,double longitude){android.widget.EditText name=new android.widget.EditText(getContext());name.setSingleLine(true);name.setHint(es?"Casa, bodega, campo…":"Home, warehouse, field…");name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});new android.app.AlertDialog.Builder(getContext()).setTitle(es?"Guardar lugar":"Save place").setView(name).setNegativeButton(es?"Cancelar":"Cancel",null).setPositiveButton(es?"Guardar":"Save",(d,i)->{try{String label=name.getText().toString().trim();store.savePin(new MapMarker(longitude,latitude,label));refreshPins();changed.run();}catch(Exception ex){android.widget.Toast.makeText(getContext(),es?"Nombre no válido o límite de lugares":"Invalid name or place limit",android.widget.Toast.LENGTH_LONG).show();}}).show();}
    boolean saveCurrent(){if(fix==null)return false;namePlace(fix.getLatitude(),fix.getLongitude());return true;}
    void clearPins(){store.clearPins();refreshPins();placing=false;changed.run();invalidate();}
    void refreshPins(){try{List<MapMarker> a=store.localPins(),b=store.receivedPins();pins.clear();pins.addAll(a);received.clear();received.addAll(b);invalidate();}catch(Exception ignored){}}
    List<MapMarker> localPins(){return new ArrayList<>(pins);}
    void centerMarker(MapMarker p){goTo(p.lat(),p.lon());}
    void position(Location l){if(l==null||!Double.isFinite(l.getLatitude())||!Double.isFinite(l.getLongitude()))return;fix=new Location(l);if(!offline||BioMuseoMap.contains(l.getLatitude(),l.getLongitude())){lon=l.getLongitude();lat=l.getLatitude();metresPerPixel=pedestrianScale();}invalidate();}
    void clearPosition(){fix=null;invalidate();}
    @Override public boolean onTouchEvent(MotionEvent e){pinch.onTouchEvent(e);if(!pinch.isInProgress())gesture.onTouchEvent(e);return true;}
    private void drawMarker(Canvas c,MapMarker p,boolean remote){float px=x(p.lon()),py=y(p.lat());color(p.label().equals("SOS")?0xFFFF5151:remote?0xFF65D9EB:0xFFFFC04D,Paint.Style.FILL);c.drawCircle(px,py,9,paint);paint.setTextSize(24);c.drawText((remote?"RX ":"")+p.label(),px+12,py,paint);}
    private void color(int c,Paint.Style style){paint.setColor(c);paint.setStyle(style);}
    private int insetTop=0,insetBottom=0;
    /** Space taken by floating controls; only moves the map captions. */
    void insets(int top,int bottom){if(top==insetTop&&bottom==insetBottom)return;insetTop=top;insetBottom=bottom;invalidate();}
    private void caption(Canvas c,String s,float x,float y){paint.setShadowLayer(6,0,0,0xFF08140E);c.drawText(s,x,y,paint);c.drawText(s,x,y,paint);paint.clearShadowLayer();}
    @Override protected void onDraw(Canvas c){
        final float sp=getResources().getDisplayMetrics().scaledDensity,d=getResources().getDisplayMetrics().density;
        super.onDraw(c);c.drawColor(0xFF10231C);
        color(Color.rgb(42,59,53),Paint.Style.STROKE);paint.setStrokeWidth(1);
        boolean hasMap=offline?localMap.draw(c,this,metresPerPixel):tiles.draw(c,lon,lat,metresPerPixel);
        if(!hasMap){for(int i=0;i<getWidth();i+=80)c.drawLine(i,0,i,getHeight(),paint);for(int i=0;i<getHeight();i+=80)c.drawLine(0,i,getWidth(),i,paint);}
        for(Area a:areas){
            if(Math.abs(OsmTiles.wrap(OsmTiles.worldX(-79.54)-OsmTiles.worldX(lon)))>.25)continue;
            Path path=new Path();path.setFillType(Path.FillType.EVEN_ODD);double sx=0,sy=0;int n=0;
            for(List<double[]> r:a.rings()){boolean first=true;for(double[] q:r){float xx=x(q[0]),yy=y(q[1]);if(first){path.moveTo(xx,yy);first=false;}else path.lineTo(xx,yy);sx+=xx;sy+=yy;n++;}path.close();}
            color(0x6658A56F,Paint.Style.FILL);c.drawPath(path,paint);
            color(0xFF93C69B,Paint.Style.STROKE);paint.setStrokeWidth(2);c.drawPath(path,paint);
            if(n>0&&sx/n>=0&&sx/n<getWidth()&&sy/n>=0&&sy/n<getHeight()){color(0xFFE4ECD9,Paint.Style.FILL);paint.setTextSize(14*sp);c.drawText(a.id(),(float)sx/n,(float)sy/n,paint);}
        }
        for(MapMarker p:pins)drawMarker(c,p,false);
        for(MapMarker p:received)drawMarker(c,p,true);
        if(huntTarget!=null&&offline){float px=x(huntTarget.lon()),py=y(huntTarget.lat());color(0x33FFC04D,Paint.Style.FILL);c.drawCircle(px,py,(float)(30/metresPerPixel),paint);color(0xFFFFC04D,Paint.Style.STROKE);paint.setStrokeWidth(3);c.drawCircle(px,py,(float)(30/metresPerPixel),paint);color(0xFFFFC04D,Paint.Style.FILL);c.drawCircle(px,py,13,paint);paint.setTextSize(14*sp);c.drawText(huntTarget.label(),px+16,py-8,paint);}
        if(fix!=null){float px=x(fix.getLongitude()),py=y(fix.getLatitude());color(0x444BBDFF,Paint.Style.FILL);if(fix.hasAccuracy())c.drawCircle(px,py,(float)(fix.getAccuracy()/metresPerPixel),paint);color(0xFF60CBFF,Paint.Style.FILL);c.drawCircle(px,py,11,paint);}
        color(0xFFF4F8F0,Paint.Style.FILL);paint.setTextSize(14*sp);float base=getHeight()-insetBottom;caption(c,"N ↑",16*d,insetTop+16*d);
        caption(c,String.format(Locale.US,"%.5f  %.5f  |  %.1f m/px",lat,lon,metresPerPixel),16*d,base-24*d);
        caption(c,offline?(hasMap?(es?"BioMuseo · mapa offline":"BioMuseo · offline map"):(es?"Mapa local no disponible":"Local map unavailable")):(hasMap?(es?"Cartografía OSM":"OSM basemap"):(es?"Sin mapa base · herramientas locales":"No basemap · local tools")),16*d,base-8*d);
        if(!error.isEmpty())caption(c,error,16*d,insetTop+40*d);
    }
}
