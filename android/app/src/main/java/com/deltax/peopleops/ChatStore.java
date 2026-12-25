package com.deltax.peopleops;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;

final class ChatStore extends SQLiteOpenHelper{
    record Row(String peer,String id,String body,boolean outbound,boolean delivered,long time,int type){}
    ChatStore(Context c){super(c,"peopleops-chat-v1.sqlite",null,2);}
    public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE messages(peer TEXT NOT NULL,id TEXT NOT NULL,body TEXT NOT NULL,outbound INTEGER NOT NULL,delivered INTEGER NOT NULL,ts INTEGER NOT NULL,type INTEGER NOT NULL DEFAULT 1,PRIMARY KEY(peer,id,outbound))");
        d.execSQL("CREATE INDEX pending ON messages(peer,outbound,delivered,ts)");createPins(d);
    }
    private void createPins(SQLiteDatabase d){d.execSQL("CREATE TABLE pins(id TEXT PRIMARY KEY,body TEXT NOT NULL)");}
    public void onUpgrade(SQLiteDatabase d,int a,int b){if(a==1&&b==2){d.execSQL("ALTER TABLE messages ADD COLUMN type INTEGER NOT NULL DEFAULT 1");createPins(d);}else throw new IllegalStateException("Unknown schema");}
    /** Changes with every stored change, so that views only read the database again when needed. */
    private long revision=0;
    synchronized long revision(){return revision;}
    private void insert(SQLiteDatabase d,String peer,String id,String body,boolean outgoing,int type){
        ContentValues v=new ContentValues();v.put("peer",peer);v.put("id",id);v.put("body",body);v.put("outbound",outgoing?1:0);v.put("delivered",outgoing?0:1);v.put("ts",System.currentTimeMillis());v.put("type",type);d.insertOrThrow("messages",null,v);
    }
    synchronized void enqueue(Collection<String> peers,String body){
        enqueueTyped(peers,body,Wire.MESSAGE);
    }
    synchronized void enqueueMarker(Collection<String> peers,MapMarker marker){enqueueTyped(peers,marker.encode(),Wire.MARKER);}
    private void enqueueTyped(Collection<String> peers,String body,int type){
        if(!Wire.validText(body)||peers.isEmpty())throw new IllegalArgumentException("message or recipients");
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
            String id=Wire.newId();for(String peer:new LinkedHashSet<>(peers))insert(d,peer,id,body,true,type);d.setTransactionSuccessful();
        }finally{d.endTransaction();}
        revision++;
    }
    synchronized void receive(String peer,Wire.Frame f){
        if((f.type()!=Wire.MESSAGE&&f.type()!=Wire.MARKER)||!Wire.validText(f.text()))throw new IllegalArgumentException("frame");if(f.type()==Wire.MARKER)MapMarker.decode(f.text());
        boolean exists=false;SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
            try(Cursor c=d.rawQuery("SELECT body,type FROM messages WHERE peer=? AND id=? AND outbound=0",new String[]{peer,f.id()})){
                if(c.moveToFirst()){exists=true;if(!f.text().equals(c.getString(0))||f.type()!=c.getInt(1))throw new IllegalStateException("id conflict");}
            }
            if(!exists)insert(d,peer,f.id(),f.text(),false,f.type());
            d.setTransactionSuccessful();
        }finally{d.endTransaction();}
        if(!exists)revision++;
    }
    synchronized void delivered(String peer,String id){ContentValues v=new ContentValues();v.put("delivered",1);getWritableDatabase().update("messages",v,"peer=? AND id=? AND outbound=1",new String[]{peer,id});revision++;}
    private static List<Row> rows(Cursor c){List<Row> r=new ArrayList<>();while(c.moveToNext())r.add(new Row(c.getString(0),c.getString(1),c.getString(2),c.getInt(3)==1,c.getInt(4)==1,c.getLong(5),c.getInt(6)));return r;}
    synchronized List<Row> pending(String peer){try(Cursor c=getReadableDatabase().rawQuery("SELECT peer,id,body,outbound,delivered,ts,type FROM messages WHERE peer=? AND outbound=1 AND delivered=0 ORDER BY ts,id LIMIT 8",new String[]{peer})){return rows(c);}}
    synchronized List<Row> history(String peer){return history(peer,-1);}
    /** Most recent rows in chronological order; a negative limit returns the whole history. */
    synchronized List<Row> history(String peer,int limit){try(Cursor c=getReadableDatabase().rawQuery("SELECT peer,id,body,outbound,delivered,ts,type FROM messages "+(peer==null?"":"WHERE peer=? ")+"ORDER BY ts DESC,id DESC LIMIT "+limit,peer==null?null:new String[]{peer})){List<Row> r=rows(c);Collections.reverse(r);return r;}}
    synchronized void savePin(MapMarker p){ContentValues v=new ContentValues();v.put("id",Wire.newId());v.put("body",p.encode());getWritableDatabase().insertOrThrow("pins",null,v);revision++;}
    synchronized List<MapMarker> localPins(){List<MapMarker> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT body FROM pins ORDER BY rowid",null)){while(c.moveToNext())out.add(MapMarker.decode(c.getString(0)));}return out;}
    synchronized void clearPins(){getWritableDatabase().delete("pins",null,null);revision++;}
    synchronized List<MapMarker> receivedPins(){List<MapMarker> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT body FROM messages WHERE outbound=0 AND type=4 ORDER BY ts DESC",null)){while(c.moveToNext())out.add(MapMarker.decode(c.getString(0)));}return out;}
    synchronized long historyCount(String peer){try(Cursor c=getReadableDatabase().rawQuery("SELECT count(*) FROM messages"+(peer==null?"":" WHERE peer=?"),peer==null?null:new String[]{peer})){c.moveToFirst();return c.getLong(0);}}
    synchronized int pendingCount(){try(Cursor c=getReadableDatabase().rawQuery("SELECT count(*) FROM messages WHERE outbound=1 AND delivered=0",null)){c.moveToFirst();return c.getInt(0);}}
}
