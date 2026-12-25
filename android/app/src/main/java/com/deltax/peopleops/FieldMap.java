package com.deltax.peopleops;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.location.Location;
import org.json.*;
import java.io.*;
import java.util.*;

/** Local vector boundaries, not a road or satellite basemap. No networking. */
final class FieldMap extends View {
    private static final double RAD=Math.PI/180;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Area> areas=new ArrayList<>();
    private final ArrayList<MapMarker> pins=new ArrayList<>(),received=new ArrayList<>();
    private final ChatStore store;
    private final ScaleGestureDetector pinch;
    private final GestureDetector gesture;
    private double lon=-79.54,lat=8.96,metresPerPixel=22;
    private Location fix;
    private boolean placing=false;
    private final boolean es;
    private final Runnable changed;
    private String error="";
    private long pinRevision=-1;
    record Area(String id,String label,List<List<double[]>> rings){}
    FieldMap(Context context,boolean spanish,ChatStore database,Runnable cb){
        super(context);es=spanish;store=database;changed=cb;refreshPins();setContentDescription(es?"Mapa local interactivo de Panamá":"Interactive local Panama map");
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
                lon=clamp(lon+dx*metresPerPixel/lonScale(),-180,180);lat=clamp(lat-dy*metresPerPixel/111320,-85,85);invalidate();return true;
            }
            public boolean onSingleTapConfirmed(android.view.MotionEvent e){
                if(placing){double x=clamp(lon+(e.getX()-getWidth()/2.0)*metresPerPixel/lonScale(),-180,180),y=clamp(lat-(e.getY()-getHeight()/2.0)*metresPerPixel/111320,-85,85);
                    try{store.savePin(new MapMarker(x,y,"M"+(pins.size()+1)));refreshPins();}catch(Exception ex){android.widget.Toast.makeText(getContext(),es?"No se pudo guardar":"Could not save",android.widget.Toast.LENGTH_SHORT).show();}placing=false;changed.run();invalidate();}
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
    private double lonScale(){return Math.max(1000,111320*Math.cos(lat*RAD));}
    private float x(double v){return (float)(getWidth()/2.0+(v-lon)*lonScale()/metresPerPixel);}
    private float y(double v){return (float)(getHeight()/2.0-(v-lat)*111320/metresPerPixel);}
    void zoom(double factor){metresPerPixel=clamp(metresPerPixel/factor,0.4,100000);invalidate();}
    void reset(){lon=-79.54;lat=8.96;metresPerPixel=22;invalidate();}
    boolean placing(){return placing;}
    void togglePin(){placing=!placing;changed.run();invalidate();}
    void clearPins(){store.clearPins();refreshPins();placing=false;changed.run();invalidate();}
    void refreshPins(){try{long current=store.revision();if(current==pinRevision)return;List<MapMarker> a=store.localPins(),b=store.receivedPins();pins.clear();pins.addAll(a);received.clear();received.addAll(b);pinRevision=current;invalidate();}catch(Exception ignored){}}
    List<MapMarker> localPins(){return new ArrayList<>(pins);}
    void centerMarker(MapMarker p){lon=p.lon();lat=p.lat();metresPerPixel=3;invalidate();}
    void position(Location l){if(l==null||!Double.isFinite(l.getLatitude())||!Double.isFinite(l.getLongitude()))return;fix=new Location(l);lon=l.getLongitude();lat=l.getLatitude();metresPerPixel=3;invalidate();}
    void clearPosition(){fix=null;invalidate();}
    @Override public boolean onTouchEvent(MotionEvent e){pinch.onTouchEvent(e);if(!pinch.isInProgress())gesture.onTouchEvent(e);return true;}
    private void drawMarker(Canvas c,MapMarker p,boolean remote){float px=x(p.lon()),py=y(p.lat());color(remote?0xFF65D9EB:0xFFFFC04D,Paint.Style.FILL);c.drawCircle(px,py,9,paint);paint.setTextSize(24);c.drawText((remote?"RX ":"")+p.label(),px+12,py,paint);}
    private void color(int c,Paint.Style style){paint.setColor(c);paint.setStyle(style);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);c.drawColor(Color.rgb(22,36,33));
        color(Color.rgb(42,59,53),Paint.Style.STROKE);paint.setStrokeWidth(1);
        for(int i=0;i<getWidth();i+=80)c.drawLine(i,0,i,getHeight(),paint);
        for(int i=0;i<getHeight();i+=80)c.drawLine(0,i,getWidth(),i,paint);
        for(Area a:areas){
            Path path=new Path();path.setFillType(Path.FillType.EVEN_ODD);double sx=0,sy=0;int n=0;
            for(List<double[]> r:a.rings()){boolean first=true;for(double[] q:r){float xx=x(q[0]),yy=y(q[1]);if(first){path.moveTo(xx,yy);first=false;}else path.lineTo(xx,yy);sx+=xx;sy+=yy;n++;}path.close();}
            color(0x6658A56F,Paint.Style.FILL);c.drawPath(path,paint);
            color(0xFF93C69B,Paint.Style.STROKE);paint.setStrokeWidth(2);c.drawPath(path,paint);
            if(n>0&&sx/n>=0&&sx/n<getWidth()&&sy/n>=0&&sy/n<getHeight()){color(0xFFE4ECD9,Paint.Style.FILL);paint.setTextSize(23);c.drawText(a.id(),(float)sx/n,(float)sy/n,paint);}
        }
        for(MapMarker p:pins)drawMarker(c,p,false);
        for(MapMarker p:received)drawMarker(c,p,true);
        if(fix!=null){float px=x(fix.getLongitude()),py=y(fix.getLatitude());color(0x444BBDFF,Paint.Style.FILL);if(fix.hasAccuracy())c.drawCircle(px,py,(float)(fix.getAccuracy()/metresPerPixel),paint);color(0xFF60CBFF,Paint.Style.FILL);c.drawCircle(px,py,11,paint);}
        color(0xFFDFE8DC,Paint.Style.FILL);paint.setTextSize(25);c.drawText("N ↑",12,30,paint);
        paint.setTextSize(20);c.drawText(String.format(Locale.US,"%.5f  %.5f",lat,lon),12,getHeight()-34,paint);
        c.drawText(String.format(Locale.US,"%.1f m/px",metresPerPixel),12,getHeight()-10,paint);
        if(!error.isEmpty())c.drawText(error,12,64,paint);
    }
}
