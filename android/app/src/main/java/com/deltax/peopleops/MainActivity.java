package com.deltax.peopleops;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.DateFormat;
import java.util.*;

/** Map-first local Android prototype; chat remains in the same activity. */
@SuppressLint("MissingPermission")
public final class MainActivity extends Activity {
    private BluetoothAdapter adapter;private ChatStore store;private BluetoothChat session;
    private final LinkedHashMap<String,BluetoothDevice> selected=new LinkedHashMap<>();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TextView status,contacts,history,notice;private EditText composer;private Spinner recipient;private ScrollView scroll;
    private Button start,stop,choose,send;private final ArrayList<String> addresses=new ArrayList<>();
    private static final int PAGE=200;private int shown=PAGE;private String historyKey="";private Button older;
    private String lastHistory="";private boolean foreground=false;
    private FieldTorch torch;private Button torchButton;private FieldMap fieldMap;private LinearLayout chatPanel;private Button pinButton,chatButton;private TextView mapStatus;private LocationManager locationManager;private LocationListener locationListener;
    private boolean es(){return !Locale.getDefault().getLanguage().equals("en");}
    private String t(String s,String e){return es()?s:e;}
    private TextView text(String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(Color.rgb(223,232,220));v.setPadding(8,6,8,6);return v;}
    private Button button(String s,Runnable run){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->run.run());return b;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        store=new ChatStore(getApplicationContext());BluetoothManager manager=getSystemService(BluetoothManager.class);adapter=manager==null?null:manager.getAdapter();
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(12,8,12,12);root.setBackgroundColor(Color.rgb(21,28,26));
        root.addView(text("DELTAX / PEOPLEOPS",19));
        fieldMap=new FieldMap(this,es(),store,this::mapControls);
        root.addView(fieldMap,new LinearLayout.LayoutParams(-1,0,1));
        mapStatus=text(t("Panamá · perímetros locales, sin mapa base · OSM/ODbL y archivos DeltaX","Panama · local boundaries, no basemap · OSM/ODbL and DeltaX files"),11);root.addView(mapStatus);
        LinearLayout mapTools=new LinearLayout(this);
        mapTools.addView(button("+",()->fieldMap.zoom(1.6)),new LinearLayout.LayoutParams(0,-2,1));
        mapTools.addView(button("−",()->fieldMap.zoom(1/1.6)),new LinearLayout.LayoutParams(0,-2,1));
        mapTools.addView(button(t("Centrar","Center"),fieldMap::reset),new LinearLayout.LayoutParams(0,-2,1));
        mapTools.addView(button("GPS",this::locate),new LinearLayout.LayoutParams(0,-2,1));
        root.addView(mapTools);
        LinearLayout tools2=new LinearLayout(this);pinButton=button(t("Marcar","Mark"),fieldMap::togglePin);tools2.addView(pinButton,new LinearLayout.LayoutParams(0,-2,1));
        tools2.addView(button(t("Borrar marcas","Clear marks"),()->{new AlertDialog.Builder(this).setMessage(t("¿Borrar marcas locales?","Clear local markers?")).setPositiveButton(t("Borrar","Clear"),(d,i)->{try{fieldMap.clearPins();}catch(Exception ex){toast(t("No se pudo borrar","Could not clear"));}}).setNegativeButton(t("Cancelar","Cancel"),null).show();}),new LinearLayout.LayoutParams(0,-2,1));
        chatButton=button(t("Chat","Chat"),this::toggleChat);tools2.addView(chatButton,new LinearLayout.LayoutParams(0,-2,1));root.addView(tools2);
        LinearLayout tools3=new LinearLayout(this);
        torchButton=button(t("Linterna","Torch"),this::toggleTorch);tools3.addView(torchButton,new LinearLayout.LayoutParams(0,-2,1));
        tools3.addView(button(t("Compartir marca","Share marker"),this::shareMarker),new LinearLayout.LayoutParams(0,-2,1));root.addView(tools3);
        torch=new FieldTorch(this,()->{if(torchButton!=null)torchButton.setText(torch!=null&&torch.on()?t("Apagar luz","Light off"):t("Linterna","Torch"));});
        chatPanel=new LinearLayout(this);chatPanel.setOrientation(LinearLayout.VERTICAL);root.addView(chatPanel,new LinearLayout.LayoutParams(-1,0,2));chatPanel.setVisibility(View.GONE);
        notice=text(t("Bluetooth directo · solo equipos emparejados y autorizados. Sin Internet. Prototipo de campo; mantenlo abierto en ambos celulares.","Direct Bluetooth · paired, authorized devices only. No Internet. Field prototype; keep open on both phones."),13);chatPanel.addView(notice);
        LinearLayout tools=new LinearLayout(this);
        tools.addView(button(t("Emparejar","Pair"),()->startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))),new LinearLayout.LayoutParams(0,-2,1));
        choose=button(t("Contactos","Contacts"),this::choosePeers);tools.addView(choose,new LinearLayout.LayoutParams(0,-2,1));
        start=button(t("Activar","Start"),this::activate);tools.addView(start,new LinearLayout.LayoutParams(0,-2,1));
        stop=button(t("Detener","Stop"),this::deactivate);tools.addView(stop,new LinearLayout.LayoutParams(0,-2,1));chatPanel.addView(tools);
        status=text("",14);contacts=text("",13);chatPanel.addView(status);chatPanel.addView(contacts);
        recipient=new Spinner(this);chatPanel.addView(recipient);recipient.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int i,long id){shown=PAGE;refreshHistory();}public void onNothingSelected(AdapterView<?> p){}});
        older=button(t("Mensajes anteriores","Earlier messages"),this::showOlder);older.setVisibility(View.GONE);chatPanel.addView(older);
        history=text("",15);history.setTextIsSelectable(true);scroll=new ScrollView(this);scroll.addView(history);chatPanel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        composer=new EditText(this);composer.setHint(t("Escribir mensaje…","Write message…"));composer.setTextColor(Color.WHITE);composer.setHintTextColor(Color.LTGRAY);composer.setMinLines(1);composer.setMaxLines(3);composer.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(Wire.MAX_TEXT)});chatPanel.addView(composer);
        send=button(t("Enviar por Bluetooth","Send via Bluetooth"),this::enqueue);chatPanel.addView(send);
        setContentView(root);rebuildRecipients();refresh();
    }
    private void toggleTorch(){if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CAMERA},43);return;}if(!torch.toggle())toast(t("Linterna no disponible","Torch unavailable"));}
    private void shareMarker(){
        List<MapMarker> pins=fieldMap.localPins();if(pins.isEmpty()||selected.isEmpty()){toast(t("Crea una marca y autoriza contactos primero","Create a marker and authorize contacts first"));return;}
        String[] items=pins.stream().map(p->p.label()+" · "+p.encode()).toArray(String[]::new);
        new AlertDialog.Builder(this).setTitle(t("Elegir marca para enviar","Choose marker to send")).setItems(items,(dialog,i)->{
            MapMarker pin=pins.get(i);ArrayList<String> ids=new ArrayList<>(selected.keySet());String[] names=ids.stream().map(id->name(selected.get(id))).toArray(String[]::new);
            new AlertDialog.Builder(this).setTitle(t("Enviar coordenadas a un contacto","Send coordinates to one contact")).setItems(names,(d,j)->{
                new AlertDialog.Builder(this).setMessage(t("¿Compartir las coordenadas de esta marca? Solo ubicaciones públicas autorizadas.","Share this marker's coordinates? Authorized public sites only.")).setPositiveButton(t("Enviar","Send"),(x,y)->{try{store.enqueueMarker(Collections.singletonList(ids.get(j)),pin);toast(t("Marca en cola Bluetooth","Marker in Bluetooth queue"));refresh();}catch(Exception e){toast(t("No se pudo guardar","Could not save"));}}).setNegativeButton(t("Cancelar","Cancel"),null).show();
            }).setNegativeButton(t("Cancelar","Cancel"),null).show();
        }).setNegativeButton(t("Cancelar","Cancel"),null).show();
    }
    private void toggleChat(){boolean open=chatPanel.getVisibility()!=View.VISIBLE;chatPanel.setVisibility(open?View.VISIBLE:View.GONE);chatButton.setText(open?t("Cerrar chat","Close chat"):"Chat");}
    private void mapControls(){if(pinButton!=null)pinButton.setText(fieldMap.placing()?t("Toca mapa","Tap map"):t("Marcar","Mark"));}
    private void locate(){
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},42);return;}
        stopLocation();locationManager=getSystemService(LocationManager.class);if(locationManager==null)return;
        try{String provider=locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED?LocationManager.GPS_PROVIDER:LocationManager.NETWORK_PROVIDER;
            if(!locationManager.isProviderEnabled(provider)){toast(t("Ubicación no disponible","Location unavailable"));return;}
            locationListener=new LocationListener(){public void onLocationChanged(Location l){fieldMap.position(l);stopLocation();toast(t("GPS local · no compartido","Local location · not shared"));}public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){stopLocation();}};
            locationManager.requestLocationUpdates(provider,1000,0,locationListener,Looper.getMainLooper());toast(t("Buscando posición local…","Finding local position…"));
            ui.postDelayed(()->{if(locationListener!=null){stopLocation();toast(t("Sin posición disponible","No location fix"));}},20000);
        }catch(Exception ex){stopLocation();toast(t("Ubicación no disponible","Location unavailable"));}
    }
    private void stopLocation(){if(locationManager!=null&&locationListener!=null){try{locationManager.removeUpdates(locationListener);}catch(Exception ignored){}locationListener=null;}}
    private boolean allowed(){return Build.VERSION.SDK_INT<31||checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
    private boolean ensureBluetooth(){
        if(adapter==null){toast(t("Bluetooth no disponible","Bluetooth unavailable"));return false;}
        if(!allowed()){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},41);return false;}
        if(!adapter.isEnabled()){toast(t("Activa Bluetooth en Ajustes","Enable Bluetooth in Settings"));startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return false;}
        return true;
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] g){super.onRequestPermissionsResult(req,p,g);if(req==41&&allowed())choosePeers();else if(req==43&&checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED){torch.stop();torch.start();toggleTorch();}else if(req==42&&g.length>0&&(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED||checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED))locate();else refresh();}
    private String name(BluetoothDevice d){try{String n=d.getName();return (n==null||n.trim().isEmpty()?"Bluetooth":n)+" · "+d.getAddress().substring(12);}catch(Exception e){return "Bluetooth";}}
    private void choosePeers(){
        if(session!=null||!ensureBluetooth())return;
        List<BluetoothDevice> devices=new ArrayList<>(adapter.getBondedDevices());devices.sort(Comparator.comparing(BluetoothDevice::getAddress));
        if(devices.isEmpty()){toast(t("Empareja el otro celular primero","Pair the other phone first"));return;}
        String[] labels=devices.stream().map(this::name).toArray(String[]::new);boolean[] flags=new boolean[devices.size()];for(int i=0;i<flags.length;i++)flags[i]=selected.containsKey(devices.get(i).getAddress());
        new AlertDialog.Builder(this).setTitle(t("Autorizar contactos Bluetooth","Authorize Bluetooth contacts")).setMultiChoiceItems(labels,flags,(d,i,on)->flags[i]=on)
            .setPositiveButton(t("Aceptar","OK"),(d,w)->{selected.clear();for(int i=0;i<flags.length;i++)if(flags[i])selected.put(devices.get(i).getAddress(),devices.get(i));rebuildRecipients();refresh();})
            .setNegativeButton(t("Cancelar","Cancel"),null).show();
    }
    private void rebuildRecipients(){
        addresses.clear();ArrayList<String> names=new ArrayList<>();addresses.add("");names.add(t("Todos los autorizados (envíos individuales)","All authorized (individual sends)"));
        for(var e:selected.entrySet()){addresses.add(e.getKey());names.add(name(e.getValue()));}
        ArrayAdapter<String> items=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names);recipient.setAdapter(items);if(addresses.size()>1)recipient.setSelection(1);
    }
    private void activate(){
        if(session!=null||!ensureBluetooth())return;if(selected.isEmpty()){choosePeers();return;}
        session=new BluetoothChat(adapter,store,selected,()->ui.post(()->{if(foreground)refresh();}));refresh();
    }
    private void deactivate(){BluetoothChat old=session;session=null;if(old!=null)old.close();refresh();}
    private String activePeer(){int i=recipient.getSelectedItemPosition();return i>0&&i<addresses.size()?addresses.get(i):null;}
    private void enqueue(){
        if(selected.isEmpty())return;String body=composer.getText().toString().trim();if(!Wire.validText(body)){toast(t("Escribe un mensaje válido","Enter a valid message"));return;}
        String peer=activePeer();try{store.enqueue(peer==null?selected.keySet():Collections.singletonList(peer),body);composer.setText("");refresh();}catch(Exception e){toast(t("No se pudo guardar el mensaje","Message could not be saved"));}
    }
    /** Adds one more page above and keeps the reading position. */
    private void showOlder(){
        int fromBottom=history.getHeight()-scroll.getScrollY();shown+=PAGE;
        history.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){public void onLayoutChange(View v,int l,int top,int r,int bottom,int ol,int ot,int or,int ob){v.removeOnLayoutChangeListener(this);scroll.scrollTo(0,Math.max(0,bottom-top-fromBottom));}});
        refreshHistory(false);
    }
    private void refreshHistory(){refreshHistory(true);}
    private void refreshHistory(boolean toEnd){
        if(history==null||store==null)return;StringBuilder b=new StringBuilder();String peer=activePeer(),key="";
        try{key=peer+"|"+shown+"|"+selected.keySet()+"|"+store.revision();if(key.equals(historyKey))return;
            older.setVisibility(store.historyCount(peer)>shown?View.VISIBLE:View.GONE);
            for(ChatStore.Row r:store.history(peer,shown)){
            String who=selected.containsKey(r.peer())?name(selected.get(r.peer())):r.peer().substring(Math.max(0,r.peer().length()-5));
            b.append(r.outbound()?t("Yo → ","Me → "):"← ").append(who).append("  ·  ").append(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(r.time()))).append('\n').append(r.type()==Wire.MARKER?t("Marca: ","Marker: ")+r.body():r.body());
            if(r.outbound())b.append(r.delivered()?t("  ✓ Recibido","  ✓ Received"):t("  · Pendiente","  · Pending"));b.append("\n\n");
        }}catch(Exception e){key="";b.append(t("Historial no disponible","History unavailable"));}
        historyKey=key;String next=b.toString();if(!next.equals(lastHistory)){lastHistory=next;history.setText(next);if(toEnd)scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}
    }
    private void refresh(){
        if(status==null)return;boolean listening=session!=null&&session.listening();String s=session==null?t("Detenido · cola local","Stopped · local queue"):listening?t("Escuchando por Bluetooth","Bluetooth listening"):session.error().isEmpty()?t("Iniciando…","Starting…"):t("No se pudo escuchar; detener y reintentar","Listener failed; stop and retry");
        try{s+=" · "+t("Pendientes: ","Pending: ")+store.pendingCount();}catch(Exception e){s+=" · DB";}
        status.setText(s);StringBuilder c=new StringBuilder();for(var e:selected.entrySet())c.append(session!=null&&session.recentlySeen(e.getKey())?"● ":"○ ").append(name(e.getValue())).append(session!=null&&session.recentlySeen(e.getKey())?t(" · contacto reciente"," · recently reachable"):t(" · sin contacto reciente"," · no recent contact")).append('\n');contacts.setText(c);
        choose.setEnabled(session==null);start.setEnabled(session==null);stop.setEnabled(session!=null);send.setEnabled(!selected.isEmpty());refreshHistory();if(fieldMap!=null)fieldMap.refreshPins();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private final Runnable pulse=new Runnable(){public void run(){if(foreground){refresh();ui.postDelayed(this,2000);}}};
    @Override protected void onStart(){super.onStart();foreground=true;if(torch!=null)torch.start();ui.post(pulse);}
    @Override protected void onStop(){foreground=false;if(torch!=null)torch.stop();ui.removeCallbacks(pulse);stopLocation();fieldMap.clearPosition();deactivate();super.onStop();}
    @Override protected void onDestroy(){ui.removeCallbacksAndMessages(null);super.onDestroy();}
}
