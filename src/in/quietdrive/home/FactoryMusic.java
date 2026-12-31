package in.quietdrive.home;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Optional launcher controls for two reviewed T3 p1 Bluetooth 1.0 packages.
 * verify runs on a worker. All commands, results and cancellation run on the UI thread.
 */
final class FactoryMusic {
    interface Result {void received(String title,String artist);}
    private static final String PACKAGE="com.tw.bt";
    private static final ComponentName PLAYER=new ComponentName(PACKAGE,PACKAGE+".ATBluetoothActivity");
    static final String PLAYER_ID=PLAYER.flattenToString();
    private static final String SEND="com.txznet.launcher.btmusic.action.send";
    private static final String REPLY="com.txznet.launcher.btmusic.action.recv";
    // The product name, version and even the platform signing certificate are shared across builds.
    private static final String BUILD_2022="a8f9533d49010f411a2a8eb1729215b74ac726225be234e8bec209446175d0ce";
    private static final String BUILD_2023="096d479bf2fa21cf337acd639108b7d5545cd9cbc3caf04eba7e7fba2bf9cd75";
    private final Context app;
    private final String path;
    private final int uid;
    private final long updated;
    private final Handler main=new Handler(Looper.getMainLooper());
    private BroadcastReceiver receiver;
    private Runnable timeout;

    FactoryMusic(Context context,PackageInfo verified){
        app=context.getApplicationContext();
        path=verified.applicationInfo.sourceDir;
        uid=verified.applicationInfo.uid;
        updated=verified.lastUpdateTime;
    }

    private static PackageInfo installed(Context context) throws PackageManager.NameNotFoundException {
        PackageManager pm=context.getPackageManager();
        PackageInfo info=pm.getPackageInfo(PACKAGE,0);
        if(info==null||!PACKAGE.equals(info.packageName)||!"1.0".equals(info.versionName)
                ||(Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode)!=1)return null;
        ApplicationInfo a=info.applicationInfo;
        if(a==null||!a.enabled||a.sourceDir==null||a.sourceDir.isEmpty()
                ||(a.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0
                ||(a.splitSourceDirs!=null&&a.splitSourceDirs.length>0))return null;
        ActivityInfo target=pm.getActivityInfo(PLAYER,0);
        if(target==null||!target.enabled||!target.exported||!PACKAGE.equals(target.packageName)
                ||!PLAYER.getClassName().equals(target.name)||target.applicationInfo==null
                ||!target.applicationInfo.enabled||target.applicationInfo.uid!=a.uid
                ||(target.permission!=null&&!target.permission.isEmpty()
                   &&context.checkSelfPermission(target.permission)!=PackageManager.PERMISSION_GRANTED))return null;
        return info;
    }

    private static PackageInfo selected(Context context,String selectedComponent){
        try{
            if(selectedComponent==null||!PLAYER.equals(ComponentName.unflattenFromString(selectedComponent)))return null;
            return installed(context);
        }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){return null;}
    }

    // Scheduling hint only. It never authorizes a command.
    static boolean candidate(Context context,String selectedComponent){
        return selected(context,selectedComponent)!=null;
    }

    static FactoryMusic verify(Context context,String selectedComponent){
        try{
            PackageInfo info=selected(context,selectedComponent);
            if(info==null)return null;
            FactoryMusic candidate=new FactoryMusic(context,info);
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try(FileInputStream input=new FileInputStream(candidate.path)){
                byte[] bytes=new byte[32768];
                int total=0;
                for(int count;(count=input.read(bytes))!=-1;){
                    if(Thread.currentThread().isInterrupted()||(total+=count)>8*1024*1024)return null;
                    hash.update(bytes,0,count);
                }
            }
            StringBuilder hex=new StringBuilder(64);
            for(byte b:hash.digest())hex.append(Character.forDigit((b&255)>>>4,16)).append(Character.forDigit(b&15,16));
            String digest=hex.toString();
            return (BUILD_2022.equals(digest)||BUILD_2023.equals(digest))&&candidate.current()?candidate:null;
        }catch(IOException|NoSuchAlgorithmException|RuntimeException unavailable){
            return null;
        }
    }

    boolean current(){
        try{
            PackageInfo info=installed(app);
            return info!=null&&info.lastUpdateTime==updated&&info.applicationInfo.uid==uid
                    &&path.equals(info.applicationInfo.sourceDir);
        }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){return false;}
    }

    Intent musicIntent(){
        return current()?new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(PLAYER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("showui","a2dp"):null;
    }

    // The two reviewed services use this separate request to select the music
    // input. The stereo itself may change playback. There is no acknowledgement.
    boolean requestInput(){
        if(!current())return false;
        try{
            app.sendBroadcast(new Intent("net.easyconn.a2dp.acquire").setPackage(PACKAGE));
            return true;
        }catch(RuntimeException unavailable){return false;}
    }

    private void send(int action){
        app.sendBroadcast(new Intent(SEND).setPackage(PACKAGE).putExtra("action",action));
    }

    // A successful send means dispatched only. A retry can cancel a toggle or skip twice.
    boolean press(int androidKeyCode){
        int action;
        switch(androidKeyCode){
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:action=4;break;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:action=6;break;
            case KeyEvent.KEYCODE_MEDIA_NEXT:action=7;break;
            default:return false;
        }
        if(!current())return false;
        try{send(action);return true;}
        catch(RuntimeException unavailable){return false;}
    }

    // The factory response is public, unverified and may be cached. It is display text only.
    static final int RESPONSE_MS=4000;
    boolean requestTitle(Result callback){
        if(receiver!=null||callback==null||!current())return false;
        long expires=SystemClock.elapsedRealtime()+RESPONSE_MS;
        receiver=new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent i){
                if(this!=receiver||isInitialStickyBroadcast()||i==null||!REPLY.equals(i.getAction()))return;
                if(SystemClock.elapsedRealtime()>=expires){cancel();callback.received("","");return;}
                String title,artist;
                try{
                    if(i.getIntExtra("action",-1)!=1||!PACKAGE.equals(i.getStringExtra("packageName")))return;
                    String value=i.getStringExtra("title");
                    if(value==null)return;
                    title=clean(value);
                    artist=title.isEmpty()?"":clean(i.getStringExtra("artist"));
                }catch(RuntimeException malformed){return;}
                cancel();
                if(current())callback.received(title,artist);
                else callback.received("","");
            }
        };
        timeout=()->{cancel();callback.received("","");};
        try{
            IntentFilter filter=new IntentFilter(REPLY);
            if(Build.VERSION.SDK_INT>=33)app.registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);
            else app.registerReceiver(receiver,filter);
            if(!main.postDelayed(timeout,RESPONSE_MS)){cancel();return false;}
            send(8);
            return true;
        }catch(RuntimeException unavailable){cancel();return false;}
    }

    private static String clean(String text){
        if(text==null)return "";
        int end=Math.min(140,text.length());
        if(end>0&&Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end).replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]"," ").trim();
    }

    void cancel(){
        if(timeout!=null)main.removeCallbacks(timeout);
        timeout=null;
        BroadcastReceiver previous=receiver;
        receiver=null;
        if(previous!=null)try{app.unregisterReceiver(previous);}catch(RuntimeException ignored){}
    }
}
