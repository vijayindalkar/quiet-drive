package in.quietdrive.home;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;

/** One read on demand. Reading connected output types cannot identify the stereo's input. */
final class StereoHardware {
    static final int EQ=1,WHEEL=2;
    private StereoHardware(){}

    static String read(Context context){
        String low="unknown",ble="unknown",volume="unavailable",bt="unknown";
        try{
            ActivityManager am=context.getSystemService(ActivityManager.class);
            if(am!=null)low=am.isLowRamDevice()?"on":"off";
        }catch(RuntimeException ignored){}
        try{
            ble=context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)?
                    "listed":"unlisted";
        }catch(RuntimeException ignored){}
        AudioManager audio=null;
        try{
            audio=context.getSystemService(AudioManager.class);
            if(audio!=null){
                int stream=AudioManager.STREAM_MUSIC;
                volume=audio.getStreamVolume(stream)+"/"+audio.getStreamMaxVolume(stream)
                        +(audio.isStreamMute(stream)?" muted":"");
            }
        }catch(RuntimeException ignored){}
        if(audio!=null)try{
            AudioDeviceInfo[] outputs=audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            if(outputs!=null){
                bt="unlisted";
                for(AudioDeviceInfo device:outputs){
                    if(device==null)continue;
                    int type=device.getType();
                    if(type==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP||type==AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                            ||type==AudioDeviceInfo.TYPE_BLE_HEADSET||type==AudioDeviceInfo.TYPE_BLE_SPEAKER
                            ||type==AudioDeviceInfo.TYPE_BLE_BROADCAST){
                        bt="listed";break;
                    }
                }
            }
        }catch(RuntimeException ignored){}
        return "Android API "+Build.VERSION.SDK_INT+"   ·   Low RAM mode "+low+"   ·   BLE "+ble+
                "\nMedia volume "+volume+"   ·   Bluetooth output "+bt+
                "\n"+network(context)+
                "\nSpeaker route unknown. The player cannot verify the MCU or reverse camera.";
    }

    // Snapshot of Android's default route for this app. No scans, probes or listeners.
    private static String network(Context context){
        String unknown="Network   ·   Status unavailable";
        try{
            ConnectivityManager manager=context.getSystemService(ConnectivityManager.class);
            if(manager==null)return unknown;
            Network active=manager.getActiveNetwork();
            if(active==null)return "Network   ·   Offline for this app";
            NetworkCapabilities caps=manager.getNetworkCapabilities(active);
            if(caps==null)return unknown;
            String route=caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":"Other network";
            String state;
            if(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL))state="Sign-in required";
            else if(!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))state="Local only";
            else if(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))state="Internet verified";
            else state="Internet unverified";
            return route+"   ·   "+state;
        }catch(RuntimeException unavailable){return unknown;}
    }

    // Only a unique, enabled, public factory launcher label is a shortcut.
    // A null result leaves the existing equalizer shortcut or All apps available.
    static Intent intent(Context context,int slot){
        if(slot!=EQ&&slot!=WHEEL)return null;
        try{
            String match=null;
            for(Apps.Item item:Apps.available(context)){
                String label=item.label;
                if(slot==WHEEL?!"SettingWheel".equalsIgnoreCase(label):
                        !"EQ".equalsIgnoreCase(label)&&!"Equalizer".equalsIgnoreCase(label)
                        &&!"Equaliser".equalsIgnoreCase(label))continue;
                ActivityInfo activity=item.info.activityInfo;
                ApplicationInfo app=activity.applicationInfo;
                if(app==null||!app.enabled||(app.flags&(ApplicationInfo.FLAG_SYSTEM|
                        ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0)continue;
                if(activity.permission!=null&&!activity.permission.isEmpty()
                        &&context.checkSelfPermission(activity.permission)!=PackageManager.PERMISSION_GRANTED)continue;
                if(match!=null)return null;
                match=item.id;
            }
            return match==null?null:Apps.intent(match);
        }catch(RuntimeException unavailable){return null;}
    }
}
