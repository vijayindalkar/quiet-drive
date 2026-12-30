package in.quietdrive.home;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/** Parked diagnostic for a selected, preinstalled Topway Bluetooth app.
 * Keep the baseline free of new media sessions until both samples are complete.
 * Optional ID3 broadcasts are untrusted display text, never a control channel.
 */
final class BluetoothLink {
    static final String FACTORY="com.tw.bt", ANDROID="com.android.bluetooth";
    static final String ASK="com.unisound.intent.action.GET_ID3_INFO";
    static final String REPLY="com.unisound.intent.action.SEND_ID3_INFO";
    private final Context context;
    private final Playback playback;
    private final Runnable change;
    private final StereoBrowser browser;
    private final Handler main=new Handler(Looper.getMainLooper());
    private BroadcastReceiver receiver;
    private boolean running,ready;
    private String song="Off",title="",artist="";
    private final Runnable stale=()->{
        title=artist="";
        song="Seen earlier";
        update();
    };
    BluetoothLink(Context context,Playback playback,Runnable change){
        this.context=context.getApplicationContext();
        this.playback=playback;
        this.change=change;
        browser=new StereoBrowser(context,this::update);
    }
    static boolean selected(Context context,String id){
        try{
            ComponentName c=id==null?null:ComponentName.unflattenFromString(id);
            if(c==null||!FACTORY.equals(c.getPackageName()))return false;
            ApplicationInfo app=context.getPackageManager().getApplicationInfo(FACTORY,0);
            return app.enabled && (app.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
        }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){return false;}
    }
    static boolean bluetooth(String pkg){return FACTORY.equals(pkg)||ANDROID.equals(pkg);}

    // Service declarations describe firmware capabilities, never a paired or connected phone.
    static String report(Context c){
        PackageManager pm=c.getPackageManager();
        StringBuilder result=new StringBuilder();
        try{
            PackageInfo p=pm.getPackageInfo(FACTORY,0);
            result.append("Bluetooth app    ").append(p.versionName).append("  ·  build ").append(p.versionCode).append("\n");
        }catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
        try{
            ServiceInfo[] services=pm.getPackageInfo(ANDROID,PackageManager.GET_SERVICES).services;
            result.append("Android services listed    Audio ").append(listed(services,"A2dpSinkService"))
                .append("    Controls ").append(listed(services,"AvrcpControllerService"))
                .append("    Phonebook ").append(listed(services,"PbapClientService"));
        }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){
            result.append("Android Bluetooth services unavailable");
        }
        return result.toString();
    }
    private static String listed(ServiceInfo[] services,String end){
        if(services!=null)for(ServiceInfo s:services){
            if(s!=null&&s.enabled&&s.name!=null&&s.name.endsWith("."+end))return "yes";
        }
        return "–";
    }

    boolean running(){return running;}
    boolean ready(){return ready;}
    String status(){
        return "Browser    "+(ready?browser.status():"Waiting for comparison")
            +"    Song signal    "+song+"\nNotification    "+ReturnShortcut.testStatus();
    }
    void arm(boolean requestSong){
        stop();
        running=true;
        main.postDelayed(()->{stop();change.run();},120000);
        if(!requestSong)return;
        song="Listening";
        receiver=new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent i){
                if(this!=receiver||!running||i==null||!REPLY.equals(i.getAction()))return;
                try{
                    if(!i.hasExtra("musicTitle"))return;
                    String name=clean(i.getStringExtra("musicTitle"));
                    String by=clean(i.getStringExtra("musicArtist"));
                    main.removeCallbacks(stale);
                    if(!name.isEmpty())main.postDelayed(stale,8000);
                    if(name.equals(title)&&by.equals(artist)&&!title.isEmpty())return;
                    title=name;
                    artist=name.isEmpty()?"":by;
                    song=name.isEmpty()?"Empty":"Title seen";
                    update();
                }catch(RuntimeException malformed){ /* Ignore malformed vendor extras. */ }
            }
        };
        try{
            IntentFilter filter=new IntentFilter(REPLY);
            if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);
            else context.registerReceiver(receiver,filter);
        }catch(RuntimeException blocked){receiver=null;song="Blocked";return;}
        // A single request to the selected app after it opens. Never poll or send music commands.
        main.postDelayed(()->{
            if(!running||receiver==null||!"Listening".equals(song))return;
            try{context.sendBroadcast(new Intent(ASK).setPackage(FACTORY));song="No reply";}
            catch(RuntimeException blocked){song="Blocked";}
            update();
        },6000);
    }
    private static String clean(String input){
        if(input==null)return "";
        String s=input.substring(0,Math.min(input.length(),140));
        return s.replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
    }
    void afterComparison(){
        if(!running)return;
        main.removeCallbacksAndMessages(null);
        if(!title.isEmpty())main.postDelayed(stale,8000);
        ready=true;
        browser.start();
        update();
    }
    private void update(){
        if(ready)playback.link(browser.controller(),title,artist);
        change.run();
    }
    void stop(){
        main.removeCallbacksAndMessages(null);
        if(receiver!=null){
            try{context.unregisterReceiver(receiver);}catch(RuntimeException ignored){}
            receiver=null;
        }
        browser.stop();
        if(ready)playback.unlink();
        ready=running=false;
        title=artist="";
        song="Off";
    }
}
