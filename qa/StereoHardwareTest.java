package in.quietdrive.home;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import java.util.Collections;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.AudioDeviceInfoBuilder;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowConnectivityManager;
import org.robolectric.shadows.ShadowNetworkCapabilities;
import org.robolectric.shadows.ShadowPackageManager;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class StereoHardwareTest {
    private Application app;
    private ShadowPackageManager pm;
    private AudioManager audio;
    private ShadowAudioManager shadow;

    @Before public void setup(){
        app=RuntimeEnvironment.getApplication();
        pm=Shadow.extract(app.getPackageManager());
        audio=app.getSystemService(AudioManager.class);
        shadow=Shadow.extract(audio);
    }

    private static AudioDeviceInfo a2dp(){
        return AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).build();
    }

    @Test public void readsOnlyAndroidOutputsAndLeavesMusicAlone(){
        pm.setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE,true);
        shadow.setInputDevices(Collections.singletonList(a2dp()));
        shadow.setOutputDevices(Collections.emptyList());
        int stream=AudioManager.STREAM_MUSIC, volume=audio.getStreamVolume(stream);
        int before=shadowOf(app).getBroadcastIntents().size();
        String s=StereoHardware.read(app);
        assertTrue(s,s.contains("Android API "+Build.VERSION.SDK_INT));
        assertTrue(s,s.contains("Low RAM mode "));
        assertTrue(s,s.contains("BLE listed"));
        assertTrue(s,s.contains("Bluetooth output unlisted"));
        assertTrue(s,s.contains("Media volume "+volume+"/"+audio.getStreamMaxVolume(stream)));
        shadow.setOutputDevices(Collections.singletonList(a2dp()));
        s=StereoHardware.read(app);
        assertTrue(s,s.contains("Bluetooth output listed"));
        assertTrue(s,s.contains("Speaker route unknown"));
        assertEquals(volume,audio.getStreamVolume(stream));
        assertNull(shadow.getLastAudioFocusRequest());
        assertTrue(shadow.getDispatchedMediaKeyEvents().isEmpty());
        assertEquals(before,shadowOf(app).getBroadcastIntents().size());
        assertNull(shadowOf(app).getNextStartedActivity());
    }

    @Test public void missingServicesStayUnknown(){
        Context missing=new ContextWrapper(app){
            @Override public Object getSystemService(String name){return null;}
            @Override public PackageManager getPackageManager(){throw new SecurityException();}
        };
        String s=StereoHardware.read(missing);
        assertTrue(s,s.contains("Low RAM mode unknown"));
        assertTrue(s,s.contains("BLE unknown"));
        assertTrue(s,s.contains("Media volume unavailable"));
        assertTrue(s,s.contains("Bluetooth output unknown"));
        assertTrue(s,s.contains("Network   ·   Status unavailable"));
        assertNull(StereoHardware.intent(missing,StereoHardware.EQ));
    }

    private String networkLine(Context context){
        String[] lines=StereoHardware.read(context).split("\n");
        assertEquals(4,lines.length);
        return lines[2];
    }

    @Test public void distinguishesLocalWifiSignInAndAndroidValidationWithoutMonitoring(){
        ConnectivityManager manager=app.getSystemService(ConnectivityManager.class);
        ShadowConnectivityManager state=Shadow.extract(manager);
        Network active=manager.getActiveNetwork();
        assertNotNull(active);
        NetworkCapabilities caps=ShadowNetworkCapabilities.newInstance();
        ShadowNetworkCapabilities flags=Shadow.extract(caps);
        flags.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        state.setNetworkCapabilities(active,caps);
        int callbacks=state.getNetworkCallbacks().size();
        assertEquals("Wi-Fi   ·   Local only",networkLine(app));
        flags.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        assertEquals("Wi-Fi   ·   Internet unverified",networkLine(app));
        flags.addCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        assertEquals("Wi-Fi   ·   Sign-in required",networkLine(app));
        flags.removeCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        flags.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        assertEquals("Wi-Fi   ·   Internet verified",networkLine(app));
        flags.removeTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        flags.addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR);
        assertEquals("Other network   ·   Internet verified",networkLine(app));
        assertEquals(callbacks,state.getNetworkCallbacks().size());
        assertNull(shadowOf(app).getNextStartedActivity());
    }

    @Test public void offlineIsDistinctFromMissingCapabilitiesOrAccess(){
        ConnectivityManager manager=app.getSystemService(ConnectivityManager.class);
        ShadowConnectivityManager state=Shadow.extract(manager);
        state.setNetworkCapabilities(manager.getActiveNetwork(),null);
        assertEquals("Network   ·   Status unavailable",networkLine(app));
        state.setActiveNetworkInfo(null);
        assertEquals("Network   ·   Offline for this app",networkLine(app));
        Context denied=new ContextWrapper(app){
            @Override public Object getSystemService(String name){
                if(Context.CONNECTIVITY_SERVICE.equals(name))throw new SecurityException();
                return super.getSystemService(name);
            }
        };
        assertEquals("Network   ·   Status unavailable",networkLine(denied));
    }

    private void add(String pkg,String label,int flags,boolean exported){
        ResolveInfo r=new ResolveInfo();
        ActivityInfo a=r.activityInfo=new ActivityInfo();
        a.applicationInfo=new ApplicationInfo();
        a.enabled=a.applicationInfo.enabled=true;
        a.exported=exported;
        a.applicationInfo.flags=flags;
        a.applicationInfo.packageName=a.packageName=pkg;
        a.name=pkg+".Activity";
        a.nonLocalizedLabel=r.nonLocalizedLabel=label;
        pm.addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),r);
    }

    @Test public void exactSystemShortcutsOnlyWithNoSideEffects(){
        add("example.thirdparty","EQ",0,true);
        add("example.generic","Sound settings",ApplicationInfo.FLAG_SYSTEM,true);
        add("example.hidden","SettingWheel",ApplicationInfo.FLAG_SYSTEM,false);
        add("example.similar","SettingWheel Pro",ApplicationInfo.FLAG_SYSTEM,true);
        assertNull(StereoHardware.intent(app,StereoHardware.EQ));
        assertNull(StereoHardware.intent(app,StereoHardware.WHEEL));
        add("example.eq","EQ",ApplicationInfo.FLAG_SYSTEM,true);
        add("example.wheel","SettingWheel",ApplicationInfo.FLAG_UPDATED_SYSTEM_APP,true);
        Intent eq=StereoHardware.intent(app,StereoHardware.EQ);
        Intent wheel=StereoHardware.intent(app,StereoHardware.WHEEL);
        assertNotNull(eq);
        assertNotNull(wheel);
        assertEquals("example.eq",eq.getComponent().getPackageName());
        assertEquals("example.wheel",wheel.getComponent().getPackageName());
        assertEquals(Intent.ACTION_MAIN,wheel.getAction());
        assertTrue(wheel.hasCategory(Intent.CATEGORY_LAUNCHER));
        assertNull(wheel.getExtras());
        assertNull(shadowOf(app).getNextStartedActivity());
    }

    @Test public void tiesAndUnknownSlotsLeaveTheChoiceToTheOwner(){
        add("example.one","Equalizer",ApplicationInfo.FLAG_SYSTEM,true);
        add("example.two","EQ",ApplicationInfo.FLAG_SYSTEM,true);
        assertNull(StereoHardware.intent(app,StereoHardware.EQ));
        assertNull(StereoHardware.intent(app,77));
    }
}
