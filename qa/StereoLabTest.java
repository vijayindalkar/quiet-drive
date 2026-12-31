package in.quietdrive.home;

import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.media.AudioManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowNotificationManager;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Exercise the Activity and its real buttons. Only the successful file verification is simulated. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class StereoLabTest {
    private static final String PKG="com.tw.bt";
    private final String fixture=System.getenv("QD_BT_FIXTURE");
    private final ComponentName FACTORY=new ComponentName(PKG,PKG+".ATBluetoothActivity");
    private static final String SEND="com.txznet.launcher.btmusic.action.send";
    private ActivityController<HomeActivity> controller;
    private HomeActivity app;
    private ShadowActivity activity;
    private SharedPreferences prefs;
    private BluetoothLink link;

    private static Intent home(){
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    }
    @Before public void start() throws Exception {
        controller=Robolectric.buildActivity(HomeActivity.class,home()).setup();
        app=controller.get();
        activity=Shadow.extract(app);
        assertTrue(app.labBuild());
        shown("Return test");
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false);
        link=ReflectionHelpers.getField(app,"link");
        prefs=app.getSharedPreferences("quiet",Context.MODE_PRIVATE);
        install(1);
        prefs.edit().putString("bt",FACTORY.flattenToString()).apply();
        app.stereoLab(0);
        settle();
    }
    @After public void close(){
        if(controller!=null)controller.close();
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false);
    }
    private void install(int version) throws Exception {
        PackageInfo p=new PackageInfo();
        p.packageName=PKG;
        p.versionCode=version;
        p.versionName=version+".0";
        p.lastUpdateTime=1000L*version;
        p.applicationInfo=new ApplicationInfo();
        p.applicationInfo.enabled=true;
        p.applicationInfo.flags=ApplicationInfo.FLAG_SYSTEM;
        p.applicationInfo.uid=11000;
        p.applicationInfo.packageName=PKG;
        // Optional offline fixture is read only as bytes by the real verifier.
        File file=fixture==null?File.createTempFile("factory-test",".apk",app.getCacheDir()):new File(fixture);
        p.applicationInfo.sourceDir=p.applicationInfo.publicSourceDir=file.getAbsolutePath();
        ActivityInfo a=new ActivityInfo();
        a.name=FACTORY.getClassName();
        a.packageName=PKG;
        a.applicationInfo=p.applicationInfo;
        a.enabled=a.exported=true;
        p.activities=new ActivityInfo[]{a};
        ShadowPackageManager packages=Shadow.extract(app.getPackageManager());
        packages.installPackage(p);
    }
    private void settle() throws Exception {
        ExecutorService worker=ReflectionHelpers.getField(app,"worker");
        worker.submit(()->{}).get(5,TimeUnit.SECONDS);
        ShadowLooper.idleMainLooper();
    }
    private FactoryMusic verified() throws Exception {
        return new FactoryMusic(app,app.getPackageManager().getPackageInfo(PKG,0));
    }
    private void match() throws Exception {
        settle();
        assertTrue(app.livePlayer());
        if(fixture!=null){
            assertTrue("Unrecognized fixture",app.factoryPlayer());
            return;
        }
        assertFalse(app.factoryPlayer());
        assertTrue(FactoryMusic.candidate(app,prefs.getString("bt",null)));
        link.attachFactory(verified());
        ShadowLooper.idleMainLooper();
        assertTrue(app.factoryPlayer());
    }
    private void linkPlayer() throws Exception {
        tap("Link Bluetooth");
        confirm(true);
        match();
        assertTrue(shown("Open music").isEnabled());
        commands();
    }
    private View find(View v,String label){
        if(v.getVisibility()!=View.VISIBLE)return null;
        if(label.equals(v.getContentDescription()))return v;
        if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View child=find(group.getChildAt(i),label);
                if(child!=null)return child;
            }
        }
        return null;
    }
    private View shown(String label){
        View v=find(app.findViewById(android.R.id.content),label);
        assertNotNull(label,v);
        return v;
    }
    private void tap(String label){
        View button=shown(label);
        assertTrue(label,button.isEnabled());
        assertTrue(label,button.performClick());
    }
    private void confirm(boolean accept){
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(dialog.isShowing());
        dialog.getButton(accept?AlertDialog.BUTTON_POSITIVE:AlertDialog.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
    }
    private void commands(Integer... expected){
        List<Integer> sent=new ArrayList<>();
        for(Intent message:org.robolectric.Shadows.shadowOf(app.getApplication()).getBroadcastIntents()){
            assertNotEquals(BluetoothLink.ASK,message.getAction());
            if(!SEND.equals(message.getAction()))continue;
            assertEquals(PKG,message.getPackage());
            sent.add(message.getIntExtra("action",-1));
        }
        assertEquals(Arrays.asList(expected),sent);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        assertNull(audio.getLastAudioFocusRequest());
    }

    @Test public void launchDoesNotLinkOrPrompt() throws Exception {
        assertFalse(shown("Open music").isEnabled());
        assertFalse(shown("Enable Home button").isEnabled());
        tap("Link Bluetooth");confirm(false);
        assertFalse(app.labLinked());
        assertNull(activity.getNextStartedActivity());
        commands();
    }
    @Test public void ordinaryLaunchOffersReturnWithoutSpecialAccess() throws Exception {
        linkPlayer();
        tap("Enable Home button");confirm(false);
        assertNull(activity.getNextStartedActivity());
        tap("Open music");
        Intent i=activity.getNextStartedActivity();
        assertEquals(FACTORY,i.getComponent());
        assertEquals("a2dp",i.getStringExtra("showui"));
        ReturnButton chip=ReflectionHelpers.getField(app,"returnButton");
        assertFalse(chip.showing());
        ShadowNotificationManager manager=Shadow.extract(app.getSystemService(NotificationManager.class));
        Notification n=manager.getNotification(ReturnShortcut.ID);
        assertNotNull(n);
        assertEquals("Quiet Drive Home",n.actions[0].title.toString());
        commands();
    }
    @Test public void oneTapReturnsToDashboardWithoutPlaybackKeys() throws Exception {
        linkPlayer();
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true);
        org.robolectric.Shadows.shadowOf(app.getSystemService(android.app.KeyguardManager.class)).setKeyguardLocked(false);
        app.stereoLab(0);
        tap("Open with Home button");
        Intent i=activity.getNextStartedActivity();
        assertEquals(FACTORY,i.getComponent());
        assertEquals("a2dp",i.getStringExtra("showui"));
        controller.pause();
        ReturnButton chip=ReflectionHelpers.getField(app,"returnButton");
        assertTrue(chip.showing());
        ViewGroup row=ReflectionHelpers.getField(chip,"view");
        assertTrue(row.getChildAt(0).performClick());
        Intent back=org.robolectric.Shadows.shadowOf(app.getApplication()).getNextStartedActivity();
        assertEquals(ReturnShortcut.RETURN_HOME,back.getAction());
        assertFalse(chip.showing());
        controller.newIntent(back).resume();
        settle();
        shown("Audio player");
        assertNull(find(app.findViewById(android.R.id.content),"Return test"));
        commands();
        controller.newIntent(home());
        shown("Return test");
    }

    @Test public void manualControlsAndTitleRefreshWorkAfterReturn() throws Exception {
        linkPlayer();
        tap("Open music");
        assertEquals(FACTORY,activity.getNextStartedActivity().getComponent());
        controller.pause().newIntent(new Intent(ReturnShortcut.RETURN_HOME)).resume();
        match();controller.windowFocusChanged(true);
        commands();
        tap("Audio player");tap("Play / pause");commands(4);
        tap("Next");commands(4,7);
        ShadowLooper.idleMainLooper(1600,TimeUnit.MILLISECONDS);
        commands(4,7,8);
        app.sendBroadcast(new Intent("com.txznet.launcher.btmusic.action.recv")
            .putExtra("action",1).putExtra("packageName",PKG).putExtra("title","Track B"));
        ShadowLooper.idleMainLooper();
        shown("Track B");
        tap("Previous");
        ShadowLooper.idleMainLooper(1600,TimeUnit.MILLISECONDS);
        commands(4,7,8,6,8);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void factoryPhonebookHasNoMusicOrDialExtra() throws Exception {
        linkPlayer();
        tap("Phonebook");tap("Stereo phonebook");
        Intent i=activity.getNextStartedActivity();
        assertEquals(FACTORY,i.getComponent());
        assertEquals(FactoryTabs.PHONEBOOK,i.getIntExtra("mUI",-1));
        assertEquals(1,i.getExtras().size());
        assertNull(i.getData());
        commands();
    }
    @Test public void noEligiblePhoneDoesNotStartAnyPlayer() throws Exception {
        tap("iPhone");
        assertFalse(shown("Stop test").isEnabled());
        tap("Choose iPhone");settle();
        assertTrue(shown("Choose iPhone").isEnabled());
        assertFalse(shown("Stop test").isEnabled());
        tap("Hardware");settle();tap("Refresh");settle();
        shown("Wheel settings");
        assertNull(activity.getNextStartedActivity());
        commands();
    }
}
