package com.deltax.peopleops;
import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.os.SystemClock;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Foreground-only paired RFCOMM. Each exchange opens a short-lived secure socket. */
@SuppressLint("MissingPermission")
final class BluetoothChat implements AutoCloseable {
    static final UUID SERVICE=UUID.fromString("7921b1ae-dc81-4c4f-8d08-5b70bf0d221c");
    private final BluetoothAdapter adapter;private final ChatStore store;private final Map<String,BluetoothDevice> peers;
    private final Runnable onChange;private final AtomicBoolean running=new AtomicBoolean(true);
    private final Set<BluetoothSocket> sockets=new HashSet<>();
    private final ConcurrentMap<String,Long> seen=new ConcurrentHashMap<>();
    private final ScheduledExecutorService sender=Executors.newSingleThreadScheduledExecutor(),timeouts=Executors.newSingleThreadScheduledExecutor();
    private volatile BluetoothServerSocket listener;private volatile String error="";
    private final Thread receiver;private volatile boolean listening;
    BluetoothChat(BluetoothAdapter a,ChatStore s,Map<String,BluetoothDevice> allowed,Runnable cb){
        if(allowed.isEmpty())throw new IllegalArgumentException("contacts");
        adapter=a;store=s;peers=Collections.unmodifiableMap(new LinkedHashMap<>(allowed));onChange=cb;
        receiver=new Thread(this::listen,"peopleops-rfcomm-listener");receiver.start();
        sender.scheduleWithFixedDelay(this::tick,1,3,TimeUnit.SECONDS);
    }
    boolean listening(){return listening&&running.get();}
    String error(){return error;}
    boolean recentlySeen(String peer){Long t=seen.get(peer);return running.get()&&t!=null&&SystemClock.elapsedRealtime()-t<=30000;}
    private void mark(String peer){seen.put(peer,SystemClock.elapsedRealtime());onChange.run();}
    private boolean attach(BluetoothSocket s){synchronized(sockets){if(!running.get()){quietClose(s);return false;}sockets.add(s);return true;}}
    private void detach(BluetoothSocket s){quietClose(s);synchronized(sockets){sockets.remove(s);}}
    private static void quietClose(Closeable c){if(c!=null)try{c.close();}catch(Exception ignored){}}
    private ScheduledFuture<?> deadline(BluetoothSocket s){return timeouts.schedule(()->quietClose(s),12,TimeUnit.SECONDS);}
    private boolean authorized(BluetoothDevice d){return d!=null&&peers.containsKey(d.getAddress())&&d.getBondState()==BluetoothDevice.BOND_BONDED;}
    private void listen(){
        try(BluetoothServerSocket l=adapter.listenUsingRfcommWithServiceRecord("DeltaX PeopleOps Chat",SERVICE)){
            listener=l;if(!running.get())return;listening=true;onChange.run();
            while(running.get()){
                BluetoothSocket s=l.accept();
                if(!attach(s))break;
                ScheduledFuture<?> timer=null;
                try{
                    if(!authorized(s.getRemoteDevice()))continue;
                    timer=deadline(s);String peer=s.getRemoteDevice().getAddress();Wire.Frame f=Wire.read(s.getInputStream());
                    if(!running.get())continue;
                    if(f.type()==Wire.MESSAGE||f.type()==Wire.MARKER)store.receive(peer,f);
                    else if(f.type()!=Wire.PING)continue;
                    // Durable insert (or identical duplicate) completed before receipt.
                    Wire.write(s.getOutputStream(),new Wire.Frame(Wire.ACK,f.id(),""));mark(peer);
                }catch(Exception ignored){}finally{if(timer!=null)timer.cancel(false);detach(s);}
            }
        }catch(Exception e){if(running.get()){error="LISTENER";onChange.run();}}
        finally{listening=false;listener=null;onChange.run();}
    }
    private void exchange(BluetoothDevice device,Wire.Frame f)throws IOException{
        if(!running.get()||!authorized(device))throw new IOException("not authorized");
        BluetoothSocket s=device.createRfcommSocketToServiceRecord(SERVICE);
        if(!attach(s))throw new IOException("stopped");
        ScheduledFuture<?> timer=null;
        try{
            timer=deadline(s);s.connect();Wire.write(s.getOutputStream(),f);
            Wire.verifyAck(f,Wire.read(s.getInputStream()));
            if(f.type()==Wire.MESSAGE||f.type()==Wire.MARKER)store.delivered(device.getAddress(),f.id());mark(device.getAddress());
        }finally{if(timer!=null)timer.cancel(false);detach(s);}
    }
    private void tick(){
        if(!running.get()||!listening)return;
        for(BluetoothDevice d:peers.values()){
            if(!running.get())return;
            try{
                List<ChatStore.Row> pending=store.pending(d.getAddress());
                if(pending.isEmpty()){
                    if(!recentlySeen(d.getAddress()))exchange(d,new Wire.Frame(Wire.PING,Wire.newId(),""));
                }else for(ChatStore.Row r:pending){
                    if(!running.get())return;
                    exchange(d,new Wire.Frame(r.type(),r.id(),r.body()));
                }
            }catch(Exception ignored){}
        }
        onChange.run();
    }
    @Override public void close(){
        if(!running.getAndSet(false))return;
        quietClose(listener);
        synchronized(sockets){for(BluetoothSocket s:sockets)quietClose(s);sockets.clear();}
        sender.shutdownNow();timeouts.shutdownNow();onChange.run();
    }
}
