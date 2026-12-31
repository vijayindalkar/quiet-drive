package in.quietdrive.home;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Apple Media Service entity subscriptions only. All calls run on the foreground UI thread.
 * developer.apple.com/library/archive/documentation/CoreBluetooth/Reference/AppleMediaService_Reference/
 */
final class AppleMediaData {
    interface Port {
        boolean subscribe(byte[] attributes);
        boolean select(byte[] attribute);
        boolean read();
        void sample(String message);
        void finish(String message);
    }
    private static final int PLAYER=0,TRACK=2,INFO=1,TITLE=2,ARTIST=0,DURATION=3;
    private static final int[][] FIELDS={{PLAYER,INFO},{TRACK,TITLE},{TRACK,ARTIST},{TRACK,DURATION}};
    private static final String[] STATES={"Paused","Playing","Rewinding","Fast forward"};
    private static final int NEW=0,ADDING_TRACK=1,ADDING_PLAYER=2,READY=3,SELECTING=4,READING=5;
    private final Port port;
    private final String[] values={"","","",""};
    private boolean extended,received;
    private int phase,pending,current,reads;
    private boolean superseded;

    AppleMediaData(Port port){this.port=port;}

    // One GATT transaction at a time. Notifications can precede the matching write acknowledgment.
    void start(boolean canRead){
        if(phase!=NEW)return;
        extended=canRead;
        phase=ADDING_TRACK;
        if(!port.subscribe(new byte[]{TRACK,TITLE,ARTIST,DURATION}))
            port.finish("Could not request track data.");
    }
    void written(boolean attribute){
        if(phase==ADDING_TRACK&&!attribute){
            phase=ADDING_PLAYER;
            if(!port.subscribe(new byte[]{PLAYER,INFO}))
                port.finish("Could not request playback data.");
        }else if(phase==ADDING_PLAYER&&!attribute){
            phase=READY;
            if(!received)port.sample("Apple Media connected. Play a song on the iPhone.");
            next();
        }else if(phase==SELECTING&&attribute){
            phase=READING;
            if(!port.read())port.finish("Could not read the full value.");
        }
    }

    boolean ready(){return phase>=READY;}

    void notification(byte[] bytes){
        if(phase==NEW||bytes==null||bytes.length<3||bytes.length>512)return;
        for(int i=0;i<FIELDS.length;i++){
            if(bytes[0]!=FIELDS[i][0]||bytes[1]!=FIELDS[i][1])continue;
            if(i==current&&(phase==SELECTING||phase==READING))superseded=true;
            pending&=~(1<<i);
            boolean truncated=(bytes[2]&1)!=0;
            if(truncated&&extended&&reads<16)pending|=1<<i;
            update(i,bytes,3,truncated);
            next();
            return;
        }
    }
    private void next(){
        if(phase!=READY||pending==0||reads>=16)return;
        current=Integer.numberOfTrailingZeros(pending);
        pending&=~(1<<current);
        reads++;
        superseded=false;
        phase=SELECTING;
        if(!port.select(new byte[]{(byte)FIELDS[current][0],(byte)FIELDS[current][1]}))
            port.finish("Could not request the full value.");
    }
    void read(byte[] bytes){
        if(phase!=READING)return;
        phase=READY;
        if(!superseded&&bytes!=null&&bytes.length<=512)update(current,bytes,0,false);
        next();
    }

    private void update(int field,byte[] data,int offset,boolean partial){
        String v=new String(data,offset,data.length-offset,StandardCharsets.UTF_8);
        if(field==0)v=partial?"":playback(v);
        else if(field==3)v=partial?"":clock(v);
        else{
            if(partial&&v.endsWith("\ufffd"))v=v.substring(0,v.length()-1);
            v=label(v);
            if(partial&&!v.isEmpty())v+="…";
        }
        if(values[field].equals(v))return;
        values[field]=v;
        if(!v.isEmpty())received=true;
        String info=values[0];
        if(!values[3].isEmpty())info+=(info.isEmpty()?"Duration ":" / ")+values[3];
        if(!values[1].isEmpty())info+=(info.isEmpty()?"":"\n")+values[1];
        if(!values[2].isEmpty())info+=(info.isEmpty()?"":"\n")+values[2];
        port.sample(info.isEmpty()?"Waiting for iPhone media…":info);
    }
    String result(){
        if(!received)return "No media data received. Try with a song playing.";
        if(!values[1].isEmpty()&&!values[0].isEmpty())return "Apple Media works. Title and playback received.";
        return "Apple Media replied with partial data.";
    }
    static String label(String value){
        if(value==null)return "";
        String plain=value.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]"," ").trim();
        if(plain.length()<=72)return plain;
        int end=Character.isHighSurrogate(plain.charAt(71))?71:72;
        return plain.substring(0,end)+"…";
    }
    private static String playback(String value){
        String[] parts=value.split(",",-1);
        if(parts.length!=3||parts[0].length()!=1)return "";
        int state=parts[0].charAt(0)-'0';
        if(state<0||state>=STATES.length)return "";
        try{
            if(!(Math.abs(Double.parseDouble(parts[1]))<=1000))return "";
        }catch(NumberFormatException bad){return "";}
        String time=clock(parts[2]);
        return time.isEmpty()?"":STATES[state]+" · "+time;
    }
    private static String clock(String value){
        try{
            double number=Double.parseDouble(value);
            if(!(number>=0&&number<864000))return "";
            int n=(int)number;
            return n<3600?String.format(Locale.US,"%d:%02d",n/60,n%60)
                    :String.format(Locale.US,"%d:%02d:%02d",n/3600,(n/60)%60,n%60);
        }catch(NumberFormatException bad){return "";}
    }
}
