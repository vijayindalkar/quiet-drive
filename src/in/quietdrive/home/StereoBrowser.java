package in.quietdrive.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.os.Handler;
import android.os.Looper;
import android.service.media.MediaBrowserService;

/** One opt-in connection per foreground observation. Main thread only.
 * Obtain a session token, never request a library, play music or change the source.
 */
final class StereoBrowser {
    private static final String FACTORY="com.tw.bt",ANDROID_BT="com.android.bluetooth";
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Context context;
    private final Runnable onChange;
    private String status="Off";
    private boolean started;
    private Attempt current;

    StereoBrowser(Context context,Runnable onChange){
        this.context=context.getApplicationContext();
        this.onChange=onChange;
    }
    String status(){return status;}
    MediaController controller(){return current==null?null:current.controller;}

    void start(){
        if(started)return;
        started=true;
        try {
            // Some stereos expose Android's A2DP sink browser instead. Only
            // try that when the factory app has no public service to inspect.
            if(!open(FACTORY)&&!open(ANDROID_BT)){finish("Not offered");return;}
        }catch(SecurityException denied){finish("Denied");return;}
        catch(RuntimeException unavailable){finish("Unavailable");return;}
        onChange.run();
    }

    private boolean open(String pkg){
        ComponentName service=null;
        boolean denied=false;
        Intent intent=new Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg);
        for(ResolveInfo match:context.getPackageManager().queryIntentServices(intent,0)){
            ServiceInfo info=match.serviceInfo;
            if(info==null||!pkg.equals(info.packageName)||!info.enabled||!info.exported
                    ||info.name==null||info.name.isEmpty()||info.applicationInfo==null
                    ||!info.applicationInfo.enabled||!pkg.equals(info.applicationInfo.packageName))continue;
            int system=ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP;
            if(ANDROID_BT.equals(pkg)&&(info.applicationInfo.flags&system)==0){
                status="Denied";return true;
            }
            if(info.permission!=null&&!info.permission.isEmpty()
                    &&context.checkSelfPermission(info.permission)!=PackageManager.PERMISSION_GRANTED){
                denied=true;
                continue;
            }
            ComponentName candidate=new ComponentName(pkg,info.name);
            if(service!=null&&!service.equals(candidate)){status="Multiple";return true;}
            service=candidate;
        }
        if(service==null){
            if(denied)status="Denied";
            return denied;
        }
        current=new Attempt(service);
        status="Connecting";
        main.postDelayed(current,5000);
        current.browser.connect();
        return true;
    }

    void stop(){
        started=false;
        release();
        status="Off";
    }
    private void finish(String result){
        release();
        status=result;
        onChange.run();
    }
    private void release(){
        Attempt previous=current;
        current=null; // Any later callbacks from a previous service must be ignored.
        if(previous==null)return;
        main.removeCallbacks(previous);
        if(previous.controller!=null){
            try{previous.controller.unregisterCallback(previous.end);}
            catch(RuntimeException ignored){ /* Session closed. */ }
        }
        try{previous.browser.disconnect();}
        catch(RuntimeException ignored){ /* Service already gone. */ }
    }

    private final class Attempt extends MediaBrowser.ConnectionCallback implements Runnable {
        final ComponentName service;
        final MediaBrowser browser;
        MediaController controller;
        final MediaController.Callback end=new MediaController.Callback(){
            @Override public void onSessionDestroyed(){
                if(current==Attempt.this)finish("Disconnected");
            }
        };

        Attempt(ComponentName service){
            this.service=service;
            browser=new MediaBrowser(context,service,this,null);
        }
        @Override public void run(){
            if(current==this&&controller==null)finish("Timed out");
        }
        @Override public void onConnectionSuspended(){
            if(current==this)finish("Disconnected");
        }
        @Override public void onConnectionFailed(){
            if(current==this)finish("Unavailable");
        }
        @Override public void onConnected(){
            if(current!=this||controller!=null)return;
            main.removeCallbacks(this);
            try{
                if(!browser.isConnected()||!service.equals(browser.getServiceComponent())){
                    finish("Unavailable");return;
                }
                MediaController player=new MediaController(context,browser.getSessionToken());
                if(!service.getPackageName().equals(player.getPackageName())){finish("Wrong player");return;}
                controller=player;
                player.registerCallback(end,main);
            }catch(SecurityException denied){finish("Denied");return;}
            catch(RuntimeException unavailable){finish("Unavailable");return;}
            if(current!=this)return;
            status=FACTORY.equals(service.getPackageName())?"Factory connected":"Android BT connected";
            onChange.run();
        }
    }
}
