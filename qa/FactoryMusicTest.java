package in.quietdrive.home;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.view.KeyEvent;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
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
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Synthetic metadata and fake transport only. A real positive digest match requires the factory APK. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class FactoryMusicTest {
    private static final String PKG="com.tw.bt";
    private final ComponentName PLAYER=new ComponentName(PKG,PKG+".ATBluetoothActivity");
    private static final String SEND="com.txznet.launcher.btmusic.action.send";
    private static final String REPLY="com.txznet.launcher.btmusic.action.recv";
    private Application app;
    private ShadowPackageManager pm;
    private FactoryMusic music;
    private PackageInfo fixture;
    private final List<String> titles=new ArrayList<>(),artists=new ArrayList<>();
    private final FactoryMusic.Result result=(title,artist)->{titles.add(title);artists.add(artist);};

    @Before public void setup() throws Exception{
        app=RuntimeEnvironment.getApplication();
        pm=Shadow.extract(app.getPackageManager());
        fixture=new PackageInfo();
        fixture.packageName=PKG;
        fixture.versionName="1.0";
        fixture.versionCode=1;
        fixture.lastUpdateTime=1234;
        ApplicationInfo a=fixture.applicationInfo=new ApplicationInfo();
        a.packageName=PKG;
        a.flags=ApplicationInfo.FLAG_SYSTEM;
        a.enabled=true;
        a.uid=11000;
        File source=File.createTempFile("factory-sample",".tmp",app.getCacheDir());
        try(FileOutputStream out=new FileOutputStream(source)){out.write(new byte[]{1,2,3});}
        a.sourceDir=source.getAbsolutePath();
        ActivityInfo activity=new ActivityInfo();
        activity.name=PLAYER.getClassName();
        activity.packageName=PKG;
        activity.enabled=activity.exported=true;
        activity.applicationInfo=a;
        fixture.activities=new ActivityInfo[]{activity};
        pm.installPackage(fixture);
        music=new FactoryMusic(app,installed());
        assertTrue(music.current());
    }
    private PackageInfo installed() throws Exception{return app.getPackageManager().getPackageInfo(PKG,0);}
    @After public void teardown(){if(music!=null)music.cancel();}
    private static void advance(long millis){
        ShadowLooper.getShadowMainLooper().idleFor(millis,TimeUnit.MILLISECONDS);
    }
    private List<Intent> requests(){
        List<Intent> matched=new ArrayList<>();
        for(Intent i:shadowOf(app).getBroadcastIntents()){
            if(SEND.equals(i.getAction())){
                assertEquals(PKG,i.getPackage());
                assertEquals(1,i.getExtras().size());
                matched.add(i);
            }
        }
        return matched;
    }
    private static Intent reply(){
        return new Intent(REPLY).putExtra("packageName",PKG).putExtra("action",1)
                .putExtra("title","One").putExtra("artist","Two");
    }
    private void receive(Intent intent){app.sendBroadcast(intent);ShadowLooper.idleMainLooper();}

    @Test public void exactNameAndSystemFlagsAloneCannotAuthorizeAnUnreviewedApk(){
        assertTrue(FactoryMusic.candidate(app,PLAYER.flattenToString()));
        assertTrue(FactoryMusic.candidate(app,PLAYER.flattenToShortString()));
        assertFalse(FactoryMusic.candidate(app,null));
        assertFalse(FactoryMusic.candidate(app,PKG+"/.Other"));
        for(String selection:new String[]{null,"",PKG+"/.Other","unrelated/.ATBluetoothActivity",
                PLAYER.flattenToString(),PLAYER.flattenToShortString()})
            assertNull(FactoryMusic.verify(app,selection));
        assertTrue(requests().isEmpty());
        assertNull(shadowOf(app).getNextStartedActivity());
    }
    @Test public void musicIntentUsesExistingTaskWithoutRestartOrAutomaticPress(){
        Intent i=music.musicIntent();
        assertEquals(PLAYER,i.getComponent());
        assertEquals(Intent.ACTION_MAIN,i.getAction());
        assertTrue(i.hasCategory(Intent.CATEGORY_LAUNCHER));
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK,i.getFlags());
        assertEquals("a2dp",i.getStringExtra("showui"));
        assertEquals(1,i.getExtras().size());
        assertTrue(requests().isEmpty());
        assertNull(shadowOf(app).getNextStartedActivity());
    }
    @Test public void onlyOnePackageScopedRequestPerTapEvenAfterTimeout(){
        assertTrue(music.press(KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        assertTrue(music.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        assertTrue(music.press(KeyEvent.KEYCODE_MEDIA_NEXT));
        for(int key:new int[]{KeyEvent.KEYCODE_MEDIA_PLAY,KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_STOP,KeyEvent.KEYCODE_VOLUME_UP,-1})assertFalse(music.press(key));
        advance(15000);
        List<Intent> sent=requests();
        assertEquals(3,sent.size());
        assertEquals(6,sent.get(0).getIntExtra("action",-1));
        assertEquals(4,sent.get(1).getIntExtra("action",-1));
        assertEquals(7,sent.get(2).getIntExtra("action",-1));
    }
    @Test public void oneManualTitleRequestIgnoresWrongRepliesThenCloses(){
        assertFalse(music.requestTitle(null));
        assertTrue(music.requestTitle(result));
        assertFalse(music.requestTitle(result));
        assertEquals(1,requests().size());
        assertEquals(8,requests().get(0).getIntExtra("action",-1));
        receive(reply().setAction("unrelated"));
        receive(reply().putExtra("action",7));
        receive(reply().putExtra("packageName","unrelated"));
        receive(reply().putExtra("title",23));
        assertTrue(titles.isEmpty());
        receive(reply());
        receive(reply().putExtra("title","Late duplicate"));
        advance(5000);
        assertEquals(1,titles.size());
        assertEquals("One",titles.get(0));
        assertEquals("Two",artists.get(0));
        assertEquals(1,requests().size());
    }
    @Test public void stripsControlsAndLimitsFieldsWithoutSplittingSurrogates(){
        StringBuilder text=new StringBuilder();
        for(int i=0;i<139;i++)text.append('x');
        assertTrue(music.requestTitle(result));
        receive(reply().putExtra("title"," \nOne\u202ETwo\u2029!  ")
                .putExtra("artist",text.toString()+"\uD83D\uDE80"));
        assertEquals("One Two !",titles.get(0));
        assertEquals(text.toString(),artists.get(0));
        assertTrue(music.requestTitle(result));
        receive(reply().putExtra("title","\n\t"));
        assertEquals("",titles.get(1));
        assertEquals("",artists.get(1));
    }
    @Test public void timeoutReturnsEmptyOnceAndDoesNotReplay(){
        assertTrue(music.requestTitle(result));
        advance(3999);assertTrue(titles.isEmpty());
        advance(1);assertEquals(1,titles.size());
        assertEquals("",titles.get(0));assertEquals("",artists.get(0));
        receive(reply());advance(5000);
        assertEquals(1,titles.size());
        assertEquals(1,requests().size());
        assertTrue(music.requestTitle(result));
    }
    @Test public void cancellationIsSilentAndAnotherRequestCanStart(){
        assertTrue(music.requestTitle(result));
        music.cancel();music.cancel();
        receive(reply());advance(5000);
        assertTrue(titles.isEmpty());
        assertTrue(music.requestTitle(result));
        receive(reply());
        assertEquals(1,titles.size());
    }
    private void denyChanged(){
        pm.installPackage(fixture);
        assertFalse(music.current());
        assertNull(music.musicIntent());
        assertFalse(music.press(KeyEvent.KEYCODE_MEDIA_NEXT));
        assertFalse(music.requestTitle(result));
        assertTrue(requests().isEmpty());
    }
    @Test public void applicationReplacementInvalidatesTransport(){
        fixture.lastUpdateTime++;
        denyChanged();
    }
    @Test public void differentSourceInvalidatesTransport(){
        fixture.applicationInfo.sourceDir+="-new";
        denyChanged();
    }
    @Test public void activityLosesExportedStatus(){
        fixture.activities[0].exported=false;
        denyChanged();
    }
    @Test public void ordinaryInstalledAppCannotMasqueradeAsFactory(){
        fixture.applicationInfo.flags&=~ApplicationInfo.FLAG_SYSTEM;
        denyChanged();
    }
    @Test public void replyAfterAppReplacementCannotUpdateSong(){
        assertTrue(music.requestTitle(result));
        fixture.versionName="1.1";
        pm.installPackage(fixture);
        receive(reply());
        advance(4000);
        assertEquals(1,titles.size());assertEquals("",titles.get(0));
        assertEquals("",artists.get(0));
    }
    @Test public void deniedBroadcastDoesNotLeaveAReceiverOrTimer() throws Exception{
        class Denied extends ContextWrapper {
            int registrations;
            Denied(){super(app);}
            @Override public Context getApplicationContext(){return this;}
            @Override public Intent registerReceiver(BroadcastReceiver r,IntentFilter f){
                registrations++;
                return super.registerReceiver(r,f);
            }
            @Override public void unregisterReceiver(BroadcastReceiver r){
                super.unregisterReceiver(r);
                registrations--;
            }
            @Override public void sendBroadcast(Intent ignored){throw new SecurityException();}
        }
        Denied blocked=new Denied();
        FactoryMusic denied=new FactoryMusic(blocked,installed());
        assertFalse(denied.requestTitle(result));
        assertEquals(0,blocked.registrations);
        assertFalse(denied.press(KeyEvent.KEYCODE_MEDIA_NEXT));
        advance(5000);
        assertTrue(titles.isEmpty());
    }
}
