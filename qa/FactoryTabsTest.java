package in.quietdrive.home;

import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import java.io.File;
import org.junit.After;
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
import org.robolectric.shadows.ShadowPackageManager;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Synthetic factory fixture. Only the positive APK digest check is simulated. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class FactoryTabsTest {
    private static final String PKG="com.tw.bt";
    private final ComponentName PLAYER=new ComponentName(PKG,PKG+".ATBluetoothActivity");
    private Application app;
    private ShadowPackageManager pm;
    private BluetoothLink link;
    private PackageInfo pkg;
    private FactoryMusic verified;

    @Before public void setup() throws Exception{
        app=RuntimeEnvironment.getApplication();
        pm=Shadow.extract(app.getPackageManager());
        pkg=new PackageInfo();
        pkg.packageName=PKG;
        pkg.versionName="1.0";
        pkg.versionCode=1;
        pkg.lastUpdateTime=1000;
        ApplicationInfo info=pkg.applicationInfo=new ApplicationInfo();
        info.packageName=PKG;
        info.flags=ApplicationInfo.FLAG_SYSTEM;
        info.uid=11000;
        info.enabled=true;
        info.sourceDir=info.publicSourceDir=File.createTempFile("phone-test",".apk",app.getCacheDir()).getAbsolutePath();
        ActivityInfo activity=new ActivityInfo();
        activity.packageName=PKG;
        activity.name=PLAYER.getClassName();
        activity.applicationInfo=info;
        activity.enabled=activity.exported=true;
        pkg.activities=new ActivityInfo[]{activity};
        pm.installPackage(pkg);
        verified=new FactoryMusic(app,app.getPackageManager().getPackageInfo(PKG,0));
        link=new BluetoothLink(app,new Playback(app,()->{}),()->{});
    }
    @After public void cleanup(){if(link!=null)link.stop();}

    @Test public void navigationOnlyWithTheThreeReviewedDestinations(){
        link.startLive();
        link.attachFactory(verified);
        int before=shadowOf(app).getBroadcastIntents().size();
        int[] choices={FactoryTabs.PHONEBOOK,FactoryTabs.PAIRING,FactoryTabs.SETTINGS};
        int[] views={0x7f08001b,0x7f08001d,0x7f08001e};
        for(int i=0;i<choices.length;i++){
            Intent target=FactoryTabs.intent(link,choices[i]);
            assertNotNull(target);
            assertEquals(PLAYER,target.getComponent());
            assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK,target.getFlags());
            assertEquals(views[i],target.getIntExtra("mUI",-1));
            assertEquals(1,target.getExtras().size());
            assertFalse(target.hasExtra("showui"));
            assertNull(target.getAction());
            assertNull(target.getData());
        }
        assertEquals("a2dp",link.musicIntent().getStringExtra("showui"));
        assertNull(shadowOf(app).getNextStartedActivity());
        assertEquals(before,shadowOf(app).getBroadcastIntents().size());
    }
    @Test public void rejectsDialCallLogAudioAndArbitraryResourceIds(){
        link.startLive();
        link.attachFactory(verified);
        for(int id:new int[]{0,1,-1,0x7f080019,0x7f08001a,0x7f08001c,0x7f08001f})
            assertNull(FactoryTabs.intent(link,id));
    }
    @Test public void noDirectRouteOnUnknownBuildUnlinkedOrStoppedPlayer(){
        assertNull(FactoryTabs.intent(null,FactoryTabs.PAIRING));
        assertNull(FactoryTabs.intent(link,FactoryTabs.PAIRING));
        link.startLive();
        assertTrue(FactoryMusic.candidate(app,PLAYER.flattenToString()));
        link.attachFactory(FactoryMusic.verify(app,PLAYER.flattenToString()));
        assertNull(FactoryTabs.intent(link,FactoryTabs.PAIRING));
        link.attachFactory(verified);
        assertNotNull(FactoryTabs.intent(link,FactoryTabs.PAIRING));
        link.stop();
        assertNull(FactoryTabs.intent(link,FactoryTabs.PAIRING));
    }
    @Test public void replacementAfterLinkCannotReceiveBuildSpecificViewId(){
        link.startLive();
        link.attachFactory(verified);
        assertNotNull(FactoryTabs.intent(link,FactoryTabs.SETTINGS));
        pkg.lastUpdateTime++;
        pm.installPackage(pkg);
        assertNull(FactoryTabs.intent(link,FactoryTabs.SETTINGS));
    }
}
