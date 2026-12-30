package in.quietdrive.home;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.Signature;
import android.os.Build;
import android.service.media.MediaBrowserService;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.Set;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** A user-initiated, local comparison. No binding, broadcasts, app launches or saved results. */
final class ThemeCheck {
    static final String HOST="com.dofun.variety";
    private static final String VERSION="V7.3.8.125.220924";
    private static final String CONTROL="android.permission.MEDIA_CONTENT_CONTROL";
    private static final String MEDIA="cn.cardoor.libs.media.RemoteMediaService";
    private static final String NOTICE="android.service.notification.NotificationListenerService";
    private static final String BT="com.tw.bt";

    static String read(Context context){
        PackageManager pm=context.getPackageManager();
        return theme(pm)+"\nFactory Bluetooth music shortcut    "+music(pm);
    }
    private static String theme(PackageManager pm){
        try{
            PackageInfo pkg;
            try{pkg=pm.getPackageInfo(HOST,0);}
            catch(PackageManager.NameNotFoundException absent){
                Set<String> candidates=new HashSet<>();
                for(String category:new String[]{Intent.CATEGORY_LAUNCHER,Intent.CATEGORY_HOME}){
                    Intent filter=new Intent(Intent.ACTION_MAIN).addCategory(category);
                    for(ResolveInfo item:pm.queryIntentActivities(filter,0)){
                        ActivityInfo a=item.activityInfo;
                        if(a==null||!a.enabled||!a.exported||a.packageName==null)continue;
                        try{
                            CharSequence label=item.loadLabel(pm);
                            if(label!=null&&"Theme".equalsIgnoreCase(label.toString().trim()))candidates.add(a.packageName);
                        }catch(RuntimeException gone){ /* A shortcut can disappear during the scan. */ }
                    }
                }
                if(candidates.size()>1)return "Multiple Theme apps. No app selected.";
                if(candidates.isEmpty())return "Theme unavailable. Android did not list the original launcher.";
                pkg=pm.getPackageInfo(candidates.iterator().next(),0);
            }
            String name=pkg.packageName;
            String v=pkg.versionName;
            String match=(VERSION+"_theme_100").equals(v)?"Version matches":VERSION.equals(v)?"Base version matches":
                    v==null||v.isEmpty()?"Version unknown":"Different version";
            boolean grant=pm.checkPermission(CONTROL,name)==PackageManager.PERMISSION_GRANTED;
            StringBuilder out=new StringBuilder(name).append("  ·  ").append(system(pkg.applicationInfo)?"System":"Installed")
                    .append("\n").append(v==null||v.isEmpty()?"—":v.replaceAll("[\\p{Cc}\\p{Cf}]"," "))
                    .append("  ·  ").append(match)
                    .append("\nSigner vs Theme 9.7.2    ").append(signer(pm,name))
                    .append("\n").append(grant?"Media control granted":"Media control not granted")
                    .append("  ·  Listener ").append(service(pm,name,NOTICE))
                    .append("\nCardoor media ").append(service(pm,name,MEDIA))
                    .append("  ·  Media browser ").append(service(pm,name,MediaBrowserService.SERVICE_INTERFACE));
            // A matching display label alone is not proof of the publisher.
            if(HOST.equals(name)&&pkg.applicationInfo!=null)
                out.append("\nBluetooth package in Theme config    ").append(shortcut(pkg.applicationInfo.publicSourceDir));
            return out.toString();
        }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){
            return "Theme unavailable. Android could not read the app details.";
        }
    }

    // The certificate is a local comparison with the published launcher, never an authorization.
    @SuppressWarnings("deprecation")
    private static String signer(PackageManager pm,String name){
        try{
            Signature[] signers;
            if(Build.VERSION.SDK_INT>=28){
                PackageInfo current=pm.getPackageInfo(name,PackageManager.GET_SIGNING_CERTIFICATES);
                if(current.signingInfo==null)return "unknown";
                signers=current.signingInfo.getApkContentsSigners();
            }else signers=pm.getPackageInfo(name,PackageManager.GET_SIGNATURES).signatures;
            if(signers==null||signers.length!=1||signers[0]==null)return "unknown";
            return referenceSigner(signers[0].toByteArray())?"same":"different";
        }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){return "unknown";}
    }
    static boolean referenceSigner(byte[] certificate){
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(certificate);
            String hex="5b88187716d74bca641b35da261cfa52f86467ddda0ac6099083184df842999d";
            for(int i=0;i<digest.length;i++)
                if((digest[i]&255)!=Integer.parseInt(hex.substring(2*i,2*i+2),16))return false;
            return true;
        }catch(NoSuchAlgorithmException unavailable){throw new IllegalStateException(unavailable);}
    }
    private static boolean system(ApplicationInfo app){
        return app!=null&&(app.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
    }
    private static String service(PackageManager pm,String pkg,String action){
        try{
            for(ResolveInfo item:pm.queryIntentServices(new Intent(action).setPackage(pkg),0)){
                ServiceInfo info=item.serviceInfo;
                if(info!=null&&pkg.equals(info.packageName)&&info.enabled)return "listed";
            }
            return "unlisted";
        }catch(RuntimeException denied){return "unknown";}
    }
    private static String music(PackageManager pm){
        try{
            PackageInfo info=pm.getPackageInfo(BT,PackageManager.GET_ACTIVITIES);
            if(!system(info.applicationInfo))return "unknown";
            if(info.activities!=null)for(ActivityInfo activity:info.activities){
                if(activity.enabled&&activity.exported&&BluetoothLink.MUSIC.getClassName().equals(activity.name))
                    return "listed";
            }
            return "unlisted";
        }catch(PackageManager.NameNotFoundException|RuntimeException absent){return "unknown";}
    }

    // Read only a fixed display configuration in the public base APK. Bound decompression
    // and memory. A shortcut map does not establish support for playback commands.
    static String shortcut(String base){
        if(base==null)return "unknown";
        final int limit=512*1024;
        try(ZipFile apk=new ZipFile(base)){
            ZipEntry config=apk.getEntry("assets/apps_config.json");
            if(config==null||config.getSize()<0||config.getSize()>limit)return "unknown";
            try(InputStream stream=apk.getInputStream(config);
                InputStreamReader reader=new InputStreamReader(stream,"UTF-8")){
                String key="\"com.tw.bt\"";
                char[] chunk=new char[2048];
                String tail="";
                for(int remaining=limit;remaining>0;){
                    int n=reader.read(chunk,0,Math.min(chunk.length,remaining));
                    if(n<0)return "unlisted";
                    if(n==0)break;
                    remaining-=n;
                    String block=tail+new String(chunk,0,n);
                    if(block.contains(key))return "listed";
                    tail=block.substring(Math.max(0,block.length()-key.length()+1));
                }
            }
        }catch(IOException|RuntimeException unavailable){ /* No access or unfamiliar format. */ }
        return "unknown";
    }
}
