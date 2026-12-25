package com.deltax.peopleops;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import java.util.*;
/** The former ceilings were 8 contacts, 10000 rows, 200 history rows and 100 markers. Fixture data only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class ChatStoreLimitsTest {
    private ChatStore store;
    @Before public void open(){RuntimeEnvironment.getApplication().deleteDatabase("peopleops-chat-v1.sqlite");store=new ChatStore(RuntimeEnvironment.getApplication());}
    @After public void close(){store.close();}
    @Test public void moreThanEightContacts(){
        List<String> peers=new ArrayList<>();for(int i=0;i<20;i++)peers.add("P"+i);
        store.enqueue(peers,"Hola");assertEquals(20,store.pendingCount());assertEquals(1,store.pending("P19").size());
        assertThrows(IllegalArgumentException.class,()->store.enqueue(new ArrayList<>(),"Hola"));
    }
    @Test public void moreThanTenThousandRowsAndWholeHistory(){
        SQLiteDatabase d=store.getWritableDatabase();d.beginTransaction();
        try(SQLiteStatement q=d.compileStatement("INSERT INTO messages(peer,id,body,outbound,delivered,ts,type) VALUES('AA',?,'x',0,1,?,1)")){
            for(int i=0;i<10000;i++){q.bindString(1,"row"+i);q.bindLong(2,i);q.executeInsert();}d.setTransactionSuccessful();
        }finally{d.endTransaction();}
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
}
