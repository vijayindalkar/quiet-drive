package in.quietdrive.home;

import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.util.concurrent.Executor;

/** Foreground player and parked diagnostic for a selected, preinstalled Topway Bluetooth app.
 * Keep the baseline free of new media sessions until both samples are complete.
 * Optional ID3 broadcasts are untrusted display text, never a control channel.
 */
final class BluetoothLink {
    static final String FACTORY="com.tw.bt", ANDROID="com.android.bluetooth";
    static final ComponentName MUSIC=new ComponentName(FACTORY,FACTORY+".ATA2dpActivity");
    static final String ASK="com.unisound.intent.action.GET_ID3_INFO";
    static final String REPLY="com.unisound.intent.action.SEND_ID3_INFO";
    // Unauthenticated stereo display signals. Never used for routing or pairing.
    static final String CONNECTED="net.easyconn.bt.connected", CLOSED="net.easyconn.bt.closed";
    static final String DISCONNECTED="com.android.bt.disconnected";
    private final Context context;
    private final Playback playback;
    private final Runnable change;
    private final StereoBrowser browser;
    private final Handler main=new Handler(Looper.getMainLooper());
    private BroadcastReceiver receiver;
    private boolean running,ready,live;
    private FactoryMusic factory;
    private boolean checking,requesting,unmatched;
    private boolean autoTitles,automaticRequest,automaticResult,disconnected;
    private boolean afterSkip,skipPending;
    private static final long SETTLE_MS=1500;
    private static final long TITLE_INTERVAL_MS=10000;
    private static final String MANUAL_HINT="Tap Refresh title for song info";
    private long nextTitleAt,replyUntil;
    private final Runnable refreshTitle=()->{
        if(canReadTitle())requestSong(true);
    };
    private int cycle;
    private String reportedPhone="";
    private final Runnable forgetPhone=this::forgetPhone;
    private void forgetPhone(){reportedPhone="";change.run();}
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
    static boolean musicAvailable(Context context){
        try{
            ActivityInfo activity=context.getPackageManager().getActivityInfo(MUSIC,0);
            return activity.enabled&&activity.exported&&activity.applicationInfo!=null
                    &&activity.applicationInfo.enabled&&FACTORY.equals(activity.packageName)
                    &&(activity.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0
                    &&(activity.permission==null||activity.permission.isEmpty()
                    ||context.checkSelfPermission(activity.permission)==PackageManager.PERMISSION_GRANTED);
        }catch(PackageManager.NameNotFoundException|RuntimeException absent){return false;}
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
        // A public shortcut, button receiver and a browser are separate capabilities.
        // Ask PackageManager only. Do not start anything or send a probe.
        result.append("Separate music activity    ").append(musicAvailable(c)?"Available":"Not found")
                .append("\nAndroid media buttons    ").append(declaration(pm,false))
                .append("    Browser    ").append(declaration(pm,true)).append("\n");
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
    private static String declaration(PackageManager pm,boolean browser){
        try{
            String action=browser?android.service.media.MediaBrowserService.SERVICE_INTERFACE:Intent.ACTION_MEDIA_BUTTON;
            Intent filter=new Intent(action).setPackage(FACTORY);
            for(ResolveInfo item:browser?pm.queryIntentServices(filter,0):pm.queryBroadcastReceivers(filter,0)){
                android.content.pm.ComponentInfo info=browser?item.serviceInfo:item.activityInfo;
                if(info!=null&&FACTORY.equals(info.packageName)&&info.enabled&&info.exported
                        &&info.applicationInfo!=null&&info.applicationInfo.enabled)return "Listed";
            }
            return "Unlisted";
        }catch(RuntimeException unavailable){return "Unknown";}
    }
    private static String listed(ServiceInfo[] services,String end){
        if(services!=null)for(ServiceInfo s:services){
            if(s!=null&&s.enabled&&s.name!=null&&s.name.endsWith("."+end))return "yes";
        }
        return "–";
    }

    boolean running(){return running;}
    boolean ready(){return ready;}
    boolean live(){return live;}
    boolean testing(){return running&&!live;}
    String phone(){return reportedPhone;}
    String status(){
        if(checking)return "Checking factory Bluetooth…";
        if(factory!=null)return "Factory controls    Bluetooth 1.0    ·    "+song;
        if(live)return (unmatched?"No factory match. Using Android player support.\n":"")
                +"Browser    "+browser.status()+"    Song signal    "+song;
        return "Browser    "+(ready?browser.status():"Waiting for comparison")
            +"    Song signal    "+song+"\nNotification    "+ReturnShortcut.testStatus();
    }
    void arm(boolean requestSong){
        stop();
        running=true;
        main.postDelayed(()->{stop();change.run();},120000);
        if(!requestSong)return;
        listen();
        // One request only, and only if the parked test explicitly opted in.
        main.postDelayed(()->{
            if(testing()&&"Listening".equals(song))requestSong();
        },6000);
    }

    // Only the foreground host can enable polling, after a verified factory match.
    void startLive(){startLive(null,null);}
    void startVerified(FactoryMusic verified){
        if(running||verified==null||!verified.current())return;
        stop();
        live=ready=running=true;
        listen();
        attachFactory(verified);
    }
    void startLive(Executor worker,String component){
        if(live)return;
        stop();
        live=ready=running=true;
        checking=worker!=null&&FactoryMusic.candidate(context,component);
        listen();
        if(checking){
            int attempt=cycle;
            worker.execute(()->{
                FactoryMusic verified=FactoryMusic.verify(context,component);
                main.post(()->{
                    if(live&&checking&&attempt==cycle)attachFactory(verified);
                });
            });
        }else browser.start();
        update();
    }
    void attachFactory(FactoryMusic verified){
        if(!live)return;
        checking=false;
        if(factory!=null)factory.cancel();
        factory=verified!=null&&verified.current()?verified:null;
        unmatched=factory==null;
        if(factory!=null){
            browser.stop();
            clearText();
        }else{
            browser.start();
            update();
        }
    }
    boolean factoryPlayer(){return live&&factory!=null;}
    boolean checking(){return checking;}
    boolean requesting(){return requesting;}
    int cycle(){return cycle;}
    String titleStatus(){
        if(disconnected)return "Waiting for Bluetooth";
        return autoTitles&&MANUAL_HINT.equals(song)?"Checking for a song…":song;
    }
    Intent musicIntent(){return factoryPlayer()?factory.musicIntent():null;}
    boolean canRequestInput(){return factoryPlayer()&&!disconnected&&!checking;}
    boolean requestInput(){return canRequestInput()&&factory.requestInput();}

    // One user gesture selects exactly one transport. Never resend a failed
    // factory toggle through a session, a generic Android key or a delayed task.
    String press(int key){
        if(checking)return "Checking factory Bluetooth…";
        if(factory==null)return playback.press(key);
        if(!factory.press(key))return "Control unavailable. Turn BT player off and on in Bluetooth details.";
        // A phone can reconnect without sending the optional connected signal.
        // One deliberate tap may restart title polling, never repeat the command.
        if(autoTitles)disconnected=false;
        if(key==KeyEvent.KEYCODE_MEDIA_NEXT||key==KeyEvent.KEYCODE_MEDIA_PREVIOUS){
            clearText(true);
        }else if(autoTitles&&title.isEmpty()&&!requesting){
            nextTitleAt=SystemClock.uptimeMillis()+SETTLE_MS;
            scheduleTitle();
        }
        return "";
    }
    // Never poll a general Android player or the legacy broadcast interface.
    // Navigation between eligible tabs keeps the same schedule.
    void titleModes(boolean periodic,boolean onSkip){
        if(autoTitles==periodic&&afterSkip==onSkip)return;
        if(periodic&&!autoTitles){
            long first=SystemClock.uptimeMillis()+SETTLE_MS;
            nextTitleAt=title.isEmpty()?first:Math.max(nextTitleAt,first);
        }
        autoTitles=periodic;
        afterSkip=onSkip;
        if(!periodic&&!onSkip&&(automaticRequest||skipPending)){
            cancelTitle();
            song=title.isEmpty()?MANUAL_HINT:"Title received";
        }
        if(!afterSkip)skipPending=false;
        scheduleTitle();
    }
    void optOutTitles(){
        titleModes(false,false);
        if(automaticResult&&!requesting)clearText();
    }
    private boolean canReadTitle(){
        return (autoTitles||skipPending)&&factoryPlayer()&&!disconnected&&!requesting;
    }
    private void scheduleTitle(){
        main.removeCallbacks(refreshTitle);
        if(canReadTitle())
            main.postAtTime(refreshTitle,Math.max(replyUntil,nextTitleAt));
    }
    private void cancelTitle(){
        // Replies have no request id. After cancelling, wait out the old
        // response window before registering a receiver for another track.
        if(factory!=null)factory.cancel();
        requesting=automaticRequest=false;
    }
    void requestSong(){requestSong(false);}
    private void requestSong(boolean automatic){
        if(!running||checking||requesting)return;
        if(factory!=null){
            long now=SystemClock.uptimeMillis();
            if(now<replyUntil){song="Wait a moment before requesting again";update();return;}
            // A manual request also satisfies a queued skip. A timeout or a
            // failed send must not turn a single read into recurring polling.
            skipPending=false;
            main.removeCallbacks(refreshTitle);
            requesting=true;
            automaticRequest=automatic;
            replyUntil=now+FactoryMusic.RESPONSE_MS;
            song="Requesting title…";
            FactoryMusic target=factory;
            if(!target.requestTitle((name,by)->{
                if(!live||target!=factory||!requesting)return;
                requesting=automaticRequest=false;
                replyUntil=0;
                nextTitleAt=SystemClock.uptimeMillis()+TITLE_INTERVAL_MS;
                song=name.isEmpty()?"No title received":"Title received";
                // A missed refresh must neither flash a blank title nor extend
                // the old title's lifetime. Only a new result resets expiry.
                if(!name.isEmpty()){
                    disconnected=false;
                    automaticResult=automatic;
                    title=name;
                    artist=by;
                    main.removeCallbacks(stale);
                    main.postDelayed(stale,30000);
                }
                scheduleTitle();
                update();
            })){
                requesting=automaticRequest=false;
                replyUntil=0;
                nextTitleAt=now+TITLE_INTERVAL_MS;
                song="Title request blocked";
                scheduleTitle();
            }
            update();
            return;
        }
        if(automatic)return;
        if(receiver==null)return;
        try{
            context.sendBroadcast(new Intent(ASK).setPackage(FACTORY));
            song="Requested";
        }catch(RuntimeException blocked){song="Blocked";}
        update();
    }
    // Adapter power or a profile connection can precede the factory phone signal.
    // Only re-arm the existing title timer. Neither signal identifies a phone.
    private void resumeTitles(){
        long first=SystemClock.uptimeMillis()+SETTLE_MS;
        nextTitleAt=disconnected?first:Math.min(nextTitleAt,first);
        disconnected=false;
        scheduleTitle();
    }
    private void listen(){
        song="Listening";
        receiver=new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent i){
                if(this!=receiver||!running||i==null)return;
                try{
                    String action=i.getAction();
                    if(REPLY.equals(action)){
                        if(checking||factory!=null||!i.hasExtra("musicTitle"))return;
                        String name=clean(i.getStringExtra("musicTitle"));
                        String by=name.isEmpty()?"":clean(i.getStringExtra("musicArtist"));
                        main.removeCallbacks(stale);
                        if(!name.isEmpty())main.postDelayed(stale,live?30000:8000);
                        if(name.equals(title)&&by.equals(artist)&&"Title seen".equals(song))return;
                        title=name;
                        artist=by;
                        song=name.isEmpty()?"Empty":"Title seen";
                        update();
                    }else if(live&&CONNECTED.equals(action)){
                        String value="";
                        Object names=i.getExtras()==null?null:i.getExtras().get("name");
                        if(names instanceof String)value=(String)names;
                        else if(names instanceof String[]&&((String[])names).length==1)value=((String[])names)[0];
                        value=clean(value);
                        if(value.length()>64||value.matches("[+() .0-9-]{6,}")
                                ||value.matches("(?i)([0-9a-f]{2}[:-]){5}[0-9a-f]{2}|[0-9a-f]{12}"))value="";
                        main.removeCallbacks(forgetPhone);
                        if(!value.isEmpty())main.postDelayed(forgetPhone,30000);
                        if(disconnected||(autoTitles&&title.isEmpty()&&!requesting))resumeTitles();
                        if(!value.equals(reportedPhone)){
                            boolean changeOfPhone=!reportedPhone.isEmpty();
                            reportedPhone=value;
                            if(changeOfPhone)clearText();
                            else change.run(); // A first label can arrive after the song.
                        }
                    }else if(live&&disconnected&&(
                            (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)
                                &&i.getIntExtra(BluetoothAdapter.EXTRA_STATE,-1)==BluetoothAdapter.STATE_ON)
                            ||(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED.equals(action)
                                &&i.getIntExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE,-1)==BluetoothAdapter.STATE_CONNECTED))){
                        resumeTitles();
                        change.run();
                    }else if(live&&(CLOSED.equals(action)||DISCONNECTED.equals(action)
                            ||(BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)
                            &&i.getIntExtra(BluetoothAdapter.EXTRA_STATE,-1)==BluetoothAdapter.STATE_OFF))){
                        main.removeCallbacks(forgetPhone);
                        reportedPhone="";
                        disconnected=true;
                        clearText();
                    }
                }catch(RuntimeException malformed){ /* Ignore malformed vendor extras. */ }
            }
        };
        try{
            IntentFilter filter=new IntentFilter(REPLY);
            if(live){
                filter.addAction(CONNECTED);
                filter.addAction(CLOSED);
                filter.addAction(DISCONNECTED);
                filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
                filter.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
            }
            if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);
            else context.registerReceiver(receiver,filter);
        }catch(RuntimeException blocked){receiver=null;song="Blocked";}
    }
    private void clearText(){clearText(false);}
    private void clearText(boolean skipped){
        main.removeCallbacks(stale);
        cancelTitle();
        automaticResult=false;
        // Transport is sent for every tap. Coalesce only the metadata reads
        // so rapid skips display the final song, using the same timer as polling.
        skipPending=skipped&&afterSkip&&!disconnected;
        if(!skipped||skipPending)nextTitleAt=SystemClock.uptimeMillis()+SETTLE_MS;
        scheduleTitle();
        title=artist="";
        song=factory==null?"Listening":skipPending?"Refreshing title…":MANUAL_HINT;
        update();
    }
    private static String clean(String input){
        if(input==null)return "";
        int count=Math.min(140,input.length());
        if(count>0&&Character.isHighSurrogate(input.charAt(count-1)))count--;
        String s=input.substring(0,count);
        return s.replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
    }
    void afterComparison(){
        if(!testing())return;
        main.removeCallbacksAndMessages(null);
        if(!title.isEmpty())main.postDelayed(stale,8000);
        ready=true;
        browser.start();
        update();
    }
    private void update(){
        if(ready)playback.link(browser.controller(),title,artist,factory!=null);
        change.run();
    }
    void stop(){
        cycle++;
        checking=unmatched=autoTitles=automaticResult=disconnected=false;
        afterSkip=skipPending=false;
        cancelTitle();
        factory=null;
        main.removeCallbacksAndMessages(null);
        if(receiver!=null){
            try{context.unregisterReceiver(receiver);}catch(RuntimeException ignored){}
            receiver=null;
        }
        browser.stop();
        if(ready)playback.unlink();
        ready=running=live=false;
        reportedPhone="";
        title=artist="";
        song="Off";
    }
}
