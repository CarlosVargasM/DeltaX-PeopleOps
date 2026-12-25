package com.deltax.peopleops;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.content.Context;
import android.content.Intent;
import android.view.*;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;
/** The former ceilings were 8 contacts, 10000 rows, 200 history rows and 100 markers. Fixture data only. */
@RunWith(AndroidJUnit4.class)
public class ChatStoreLimitsTest {
    private static final String DB="peopleops-chat-v1.sqlite";
    private Context context;private ChatStore store;
    @Before public void open(){context=InstrumentationRegistry.getInstrumentation().getTargetContext();context.deleteDatabase(DB);store=new ChatStore(context);}
    @After public void close(){store.close();context.deleteDatabase(DB);}
    private void fill(int rows){
        SQLiteDatabase d=store.getWritableDatabase();d.beginTransaction();
        try(SQLiteStatement q=d.compileStatement("INSERT INTO messages(peer,id,body,outbound,delivered,ts,type) VALUES('AA',?,?,0,1,?,1)")){
            for(int i=0;i<rows;i++){q.bindString(1,"row"+i);q.bindString(2,"body"+i+";");q.bindLong(3,i);q.executeInsert();}d.setTransactionSuccessful();
        }finally{d.endTransaction();}
    }
    @Test public void moreThanEightContacts(){
        List<String> peers=new ArrayList<>();for(int i=0;i<20;i++)peers.add("P"+i);
        store.enqueue(peers,"Hola");assertEquals(20,store.pendingCount());assertEquals(1,store.pending("P19").size());
        assertThrows(IllegalArgumentException.class,()->store.enqueue(new ArrayList<>(),"Hola"));
    }
    @Test public void moreThanTenThousandRowsAndWholeHistory(){
        fill(10000);
        store.receive("AA",new Wire.Frame(Wire.MESSAGE,Wire.newId(),"Recibido"));
        assertEquals(10001,store.historyCount("AA"));assertEquals(10001,store.history("AA").size());
        store.enqueue(Collections.singletonList("BB"),"Enviado");
        assertEquals(10002,store.historyCount(null));assertEquals(10002,store.history(null).size());
        List<ChatStore.Row> page=store.history("AA",200),two=store.history("AA",400);
        assertEquals(200,page.size());assertEquals("Recibido",page.get(199).body());
        assertEquals(page,two.subList(200,400));assertEquals("row0",store.history("AA").get(0).id());
    }
    @Test public void moreThanOneHundredMarkers(){
        for(int i=1;i<=150;i++){MapMarker p=new MapMarker(-79.5,8.9,"M"+i);store.savePin(p);store.receive("AA",new Wire.Frame(Wire.MARKER,Wire.newId(),p.encode()));}
        assertEquals(150,store.localPins().size());assertEquals("M150",store.localPins().get(149).label());assertEquals(150,store.receivedPins().size());
    }
    @Test public void revisionChangesOnlyWithStoredChanges(){
        long a=store.revision();store.history("AA");store.localPins();assertEquals(a,store.revision());
        Wire.Frame f=new Wire.Frame(Wire.MESSAGE,Wire.newId(),"Hola");store.receive("AA",f);long b=store.revision();assertTrue(b>a);
        store.receive("AA",f);assertEquals(b,store.revision());
        store.enqueue(Collections.singletonList("AA"),"Hola");long c=store.revision();assertTrue(c>b);
        store.delivered("AA",store.pending("AA").get(0).id());long e=store.revision();assertTrue(e>c);
        store.savePin(new MapMarker(-79.5,8.9,"M1"));long g=store.revision();assertTrue(g>e);store.clearPins();assertTrue(store.revision()>g);
    }
    private static TextView find(View v,String... words){
        if(v instanceof TextView x)for(String w:words)if(x.getText().toString().contains(w))return x;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){TextView r=find(g.getChildAt(i),words);if(r!=null)return r;}
        return null;
    }
    @Test public void earlierMessagesCanBeReachedOnScreen(){
        fill(450);var in=InstrumentationRegistry.getInstrumentation();
        MainActivity a=(MainActivity)in.startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            View root=a.getWindow().getDecorView();
            in.runOnMainSync(()->{for(View v:root.getTouchables())if(v instanceof TextView x&&x.getText().toString().equals("Chat")){x.performClick();break;}});
            in.waitForIdleSync();
            in.runOnMainSync(()->{
                TextView h=find(root,"body449;"),older=find(root,"Mensajes anteriores","Earlier messages");
                assertNotNull(h);assertTrue(older.isShown());
                assertTrue(h.getText().toString().contains("body250;"));assertFalse(h.getText().toString().contains("body249;"));
                older.performClick();assertTrue(h.getText().toString().contains("body50;"));assertFalse(h.getText().toString().contains("body49;"));assertTrue(older.isShown());
                older.performClick();assertTrue(h.getText().toString().contains("body0;"));assertTrue(h.getText().toString().contains("body449;"));assertFalse(older.isShown());
            });
        }finally{in.runOnMainSync(a::finish);in.waitForIdleSync();}
    }
}
