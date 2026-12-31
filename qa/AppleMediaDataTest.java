package in.quietdrive.home;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Replay synthetic AMS notifications through the real metadata transaction queue. */
public class AppleMediaDataTest implements AppleMediaData.Port {
    private final List<String> ops=new ArrayList<>();
    private final AppleMediaData data=new AppleMediaData(this);
    private String sample="",failure="";
    private boolean allowed=true;
    public boolean subscribe(byte[] ids){ops.add("subscribe "+Arrays.toString(ids));return allowed;}
    public boolean select(byte[] ids){ops.add("select "+Arrays.toString(ids));return allowed;}
    public boolean read(){ops.add("read");return allowed;}
    public void sample(String s){sample=s;}
    public void finish(String s){failure=s;}
    private void note(int e,int a,int flags,String text){
        byte[] bytes=("   "+text).getBytes(StandardCharsets.UTF_8);
        bytes[0]=(byte)e;bytes[1]=(byte)a;bytes[2]=(byte)flags;
        data.notification(bytes);
    }
    private void ready(boolean extended){
        data.start(extended);data.written(false);data.written(false);assertTrue(data.ready());
    }
    @Test public void serialSubscriptionsAndTruncatedValuesFromBothEntities(){
        data.start(true);
        assertFalse(data.ready());
        note(2,2,1,"Partial");
        assertEquals("Partial…",sample);
        assertEquals(Collections.singletonList("subscribe [2, 2, 0, 3]"),ops);
        data.written(false);
        note(0,1,1,"1,1.00,3");
        assertEquals(2,ops.size());
        data.written(false);
        assertEquals("select [0, 1]",ops.get(2));
        data.written(true);
        assertEquals("read",ops.get(3));
        data.read("1,1.00,3603.64".getBytes(StandardCharsets.UTF_8));
        assertEquals("select [2, 2]",ops.get(4));
        data.written(true);data.read("Complete 🎶".getBytes(StandardCharsets.UTF_8));
        assertEquals(Arrays.asList("subscribe [2, 2, 0, 3]","subscribe [0, 1]",
                    "select [0, 1]","read","select [2, 2]","read"),ops);
        assertEquals("Playing · 1:00:03\nComplete 🎶",sample);
        assertEquals("",failure);
    }
    @Test public void lateFullReadCannotOverwriteTheNextSong(){
        ready(true);
        note(2,2,1,"Old");data.written(true);
        note(2,2,0,"New");
        data.read("Old song title".getBytes(StandardCharsets.UTF_8));
        assertEquals("New",sample);
        assertEquals(4,ops.size());
    }
    @Test public void repeatedLongUpdatesAreCoalescedAndBounded(){
        ready(true);
        for(int i=0;i<50;i++)note(2,2,1,"Long");
        assertEquals(3,ops.size());
        for(int i=0;i<50;i++){
            data.written(true);data.read(null);note(2,2,1,"New");
        }
        assertEquals(2+16*2,ops.size());
        assertEquals("New…",sample);
    }
    @Test public void noExtendedCharacteristicKeepsPartialTextButDropsPartialNumbers(){
        ready(false);note(2,2,1,"Long");note(0,1,1,"0,0.00,600");
        note(2,3,1,"17");assertEquals("Long…",sample);assertEquals(2,ops.size());
    }
    @Test public void malformedOrUnknownUpdatesCannotImplySuccess(){
        ready(true);
        data.notification(null);data.notification(new byte[]{0,1});data.notification(new byte[513]);
        note(1,1,0,"10");note(2,1,0,"Unknown");
        note(2,3,0,"NaN");note(0,1,0,"1,1,Infinity");note(0,1,0,"1,NaN,31");
        note(0,1,0,"9,1,31");note(0,1,0,"0,0,-1");
        assertTrue(data.result().startsWith("No media"));
        assertEquals(2,ops.size());
    }
    @Test public void valueTextCannotInjectStatusLinesAndIsBounded(){
        ready(false);
        note(2,2,0,"Blue\nSky\u202e");assertEquals("Blue Sky",sample);
        note(2,2,0,String.join("",Collections.nCopies(71,"x"))+"🎶123");
        assertEquals(72,sample.length());
        assertFalse(Character.isHighSurrogate(sample.charAt(70)));
        assertTrue(sample.endsWith("…"));
        note(2,2,0,"");assertTrue(sample.startsWith("Waiting"));
    }
    @Test public void failedSubscriptionsEndWithAnExplanation(){
        allowed=false;
        data.start(true);
        assertTrue(failure.contains("track"));
        assertEquals(1,ops.size());
        assertFalse(data.ready());
    }
}
