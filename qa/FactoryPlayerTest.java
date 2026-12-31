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
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.media.AudioManager;
import android.view.KeyEvent;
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
public class FactoryPlayerTest {
    private static final String PKG="com.tw.bt";
    private final ComponentName FACTORY=new ComponentName(PKG,PKG+".ATBluetoothActivity");
    private static final String SEND="com.txznet.launcher.btmusic.action.send";
    private static final String REPLY="com.txznet.launcher.btmusic.action.recv";
    private ActivityController<HomeActivity> controller;
    private HomeActivity app;
    private ShadowActivity activity;
    private SharedPreferences prefs;
    private BluetoothLink link;

    private static Intent home(){
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    }
    @Before public void start() throws Exception {
        controller=Robolectric.buildActivity(HomeActivity.class,home()).setup();
        app=controller.get();
        activity=Shadow.extract(app);
        app.showHome();
        link=ReflectionHelpers.getField(app,"link");
        prefs=app.getSharedPreferences("quiet",Context.MODE_PRIVATE);
        install(1);
        prefs.edit().putString("bt",FACTORY.flattenToString()).apply();
    }
    @After public void close(){
        if(controller!=null)controller.close();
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
        // An empty file must never pass the real verification, even with the expected metadata.
        File file=File.createTempFile("factory-test",".apk",app.getCacheDir());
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
        assertFalse(app.factoryPlayer());
        assertTrue(FactoryMusic.candidate(app,prefs.getString("bt",null)));
        link.attachFactory(verified());
        ShadowLooper.idleMainLooper();
        assertTrue(app.factoryPlayer());
    }
    private void linkPlayer() throws Exception {
        tap("Audio player");
        tap("Link Bluetooth");
        confirm(true);
        match();
        shown("Factory controls");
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
    private void report(String title){
        app.sendBroadcast(new Intent(REPLY).putExtra("action",1).putExtra("packageName",PKG)
                .putExtra("title",title).putExtra("artist","Sample artist"));
        ShadowLooper.idleMainLooper();
    }

    @Test public void decliningOrFailingVerificationNeverEnablesFactoryCommands() throws Exception {
        tap("Audio player");
        tap("Link Bluetooth");confirm(false);
        assertFalse(prefs.contains("btPlayer"));
        assertFalse(app.livePlayer());
        link.attachFactory(verified());
        assertFalse(app.factoryPlayer());
        tap("Link Bluetooth");confirm(true);
        settle();
        assertTrue(app.livePlayer());
        assertFalse(app.factoryPlayer());
        assertTrue(link.status().contains("No factory match"));
        report("Unsolicited song");
        assertNull(find(app.findViewById(android.R.id.content),"Unsolicited song"));
        tap("Next");
        commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void panelAndDashboardSendOneCommandPerTapAndNeverReplay() throws Exception {
        linkPlayer();
        tap("Previous");commands(6);
        tap("Play / pause");commands(6,4);
        tap("Next");commands(6,4,7);
        tap("Home");
        tap("Previous track");commands(6,4,7,6);
        tap("Play or pause");commands(6,4,7,6,4);
        tap("Next track");commands(6,4,7,6,4,7);
        controller.pause();
        app.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        controller.newIntent(home()).resume();
        match();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        commands(6,4,7,6,4,7);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void titleRequiresSeparateConsentAndCannotPersistAcrossResume() throws Exception {
        linkPlayer();
        tap("Request title");confirm(false);
        commands();
        tap("Request title");confirm(true);
        commands(8);
        report("Sample song");
        shown("Sample song");shown("Sample artist");
        assertFalse(prefs.getAll().toString().contains("Sample song"));
        tap("Home");
        DashboardView dashboard=ReflectionHelpers.getField(app,"dashboard");
        Playback.Snapshot snapshot=ReflectionHelpers.getField(dashboard,"music");
        assertEquals("Sample song",snapshot.title);
        assertFalse(snapshot.known);
        controller.pause().resume();
        match();
        tap("Audio player");
        report("Late song");
        View content=app.findViewById(android.R.id.content);
        assertNull(find(content,"Sample song"));
        assertNull(find(content,"Late song"));
        commands(8);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void manualReadReplacesQueuedRefreshAndLateResponseCannotRestoreOldTitle() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        tap("Request title");confirm(true);
        report("Previous item");
        shown("Previous item");
        tap("Next");
        View content=app.findViewById(android.R.id.content);
        assertNull(find(content,"Previous item"));
        assertNull(find(content,"Sample artist"));
        tap("Request title");confirm(true);
        tap("Previous");
        report("Late item");
        advance(3999);commands(8,7,8,6);
        assertNull(find(content,"Late item"));
        advance(1);commands(8,7,8,6,8);
        report("Correct title");shown("Correct title");
        advance(30000);commands(8,7,8,6,8);
        assertFalse(link.requesting());
        assertNull(activity.getNextStartedActivity());
    }
    private void advance(long millis){
        ShadowLooper.getShadowMainLooper().idleFor(millis,TimeUnit.MILLISECONDS);
    }
    private String homeTitle(){
        DashboardView dashboard=ReflectionHelpers.getField(app,"dashboard");
        Playback.Snapshot current=ReflectionHelpers.getField(dashboard,"music");
        assertFalse(current.known);
        return current.title;
    }
    @Test public void previousAndNextEachFetchOnceOnBothScreensWithoutPolling() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        long tapAt=android.os.SystemClock.uptimeMillis();
        tap("Next");
        advance(tapAt+1499-android.os.SystemClock.uptimeMillis());commands(7);
        advance(1);commands(7,8);report("First");shown("First");
        tap("Previous");advance(1500);commands(7,8,6,8);report("Second");
        tap("Home");assertEquals("Second",homeTitle());
        tap("Previous track");assertEquals("",homeTitle());
        advance(1500);commands(7,8,6,8,6,8);report("Third");
        assertEquals("Third",homeTitle());
        tap("Next track");advance(1500);commands(7,8,6,8,6,8,7,8);
        report("Fourth");assertEquals("Fourth",homeTitle());
        tap("Play or pause");advance(60000);
        commands(7,8,6,8,6,8,7,8,4);
        assertEquals("",homeTitle());
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void repeatedSkipsAcrossTabsReadOnlyTheFinalSong() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        tap("Next");advance(900);
        tap("Home");tap("Previous track");advance(1000);
        long tapAt=android.os.SystemClock.uptimeMillis();
        tap("Next track");advance(800);tap("Audio player");
        advance(tapAt+1499-android.os.SystemClock.uptimeMillis());commands(7,6,7);
        advance(1);commands(7,6,7,8);report("Final");shown("Final");
        advance(30000);commands(7,6,7,8);
    }
    @Test public void skipRefreshTimesOutOnceAndDoesNotReplayAfterFocusLoss() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        tap("Next");advance(60000);commands(7,8);
        assertFalse(link.requesting());
        tap("Previous");advance(500);controller.windowFocusChanged(false);
        advance(5000);controller.windowFocusChanged(true);advance(10000);
        commands(7,8,6);
        tap("Next");tap("Bluetooth details");settle();
        advance(3000);app.showHome();advance(10000);
        commands(7,8,6,7);
    }
    @Test public void skipRefreshStopsOnDisconnectOrReplacedPackage() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        tap("Next");
        app.sendBroadcast(new Intent(BluetoothLink.DISCONNECTED));
        advance(2000);app.sendBroadcast(new Intent(BluetoothLink.CONNECTED));
        advance(10000);commands(7);
        tap("Previous");install(2);advance(10000);commands(7,6);
        app.mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);advance(10000);commands(7,6);
    }
    @Test public void skipOptOutPersistsAndDoesNotMoveThePollingDeadline() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        tap("Bluetooth details");settle();tap("Refresh after skip    On");
        shown("Refresh after skip    Off");
        controller.pause().resume();match();controller.windowFocusChanged(true);
        shown("Refresh after skip    Off");app.showHome();
        tap("Next track");advance(30000);commands(7);
        tap("Audio player");tap("Bluetooth details");settle();
        tap("Auto titles    Off");confirm(true);
        app.showHome();controller.windowFocusChanged(true);
        advance(1500);commands(7,8);report("Before");
        advance(3000);tap("Previous track");advance(6999);commands(7,8,6);
        advance(1);commands(7,8,6,8);
    }
    @Test public void skipAndPeriodicRefreshShareASingleTimer() throws Exception {
        enableTitles();advance(1500);report("First");advance(9500);
        tap("Next track");advance(1499);commands(8,7);
        advance(1);commands(8,7,8);report("Next");
        advance(9999);commands(8,7,8);
        advance(1);commands(8,7,8,8);
    }
    private void enableTitles() throws Exception {
        linkPlayer();
        tap("Bluetooth details");settle();
        tap("Auto titles    Off");confirm(true);
        shown("Auto titles    On");
        advance(12000);
        commands();
        app.showHome();
        controller.windowFocusChanged(true);
    }
    @Test public void titlePollingHasSeparateConsentAndRequiresAVerifiedPlayer() throws Exception {
        linkPlayer();
        tap("Bluetooth details");settle();
        tap("Auto titles    Off");confirm(false);
        shown("Auto titles    Off");
        app.showHome();controller.windowFocusChanged(true);
        advance(12000);commands();
        tap("Audio player");tap("Bluetooth details");settle();
        tap("Auto titles    Off");confirm(true);
        controller.pause().resume();settle();
        assertFalse(app.factoryPlayer());
        app.showHome();controller.windowFocusChanged(true);
        advance(30000);commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void autoTitleRefreshIsContinuousAndExpiresOnMissedReplies() throws Exception {
        enableTitles();
        advance(1499);commands();
        advance(1);commands(8);
        report("First track");
        assertEquals("First track",homeTitle());
        advance(10000);commands(8,8);
        assertEquals("First track",homeTitle());
        report("Second track");
        assertEquals("Second track",homeTitle());
        assertFalse(prefs.getAll().toString().contains("Second track"));
        advance(29999);commands(8,8,8,8);
        assertEquals("Second track",homeTitle());
        advance(1);assertEquals("",homeTitle());
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void automaticRefreshAfterSkipWaitsForCancelledReply() throws Exception {
        enableTitles();
        advance(1500);
        tap("Next track");commands(8,7);
        advance(1600);report("Old title");
        assertEquals("",homeTitle());
        advance(2399);commands(8,7);
        advance(1);commands(8,7,8);
        report("New title");
        assertEquals("New title",homeTitle());
        tap("Audio player");shown("New title");
        tap("Previous");
        advance(1499);commands(8,7,8,6);
        advance(1);commands(8,7,8,6,8);
        report("Earlier title");shown("Earlier title");
        tap("Home");assertEquals("Earlier title",homeTitle());
    }
    @Test public void titlePollingStopsOnFocusLossAndDisconnectAndCanBeDisabled() throws Exception {
        enableTitles();
        advance(1500);
        controller.windowFocusChanged(false);
        report("Ignore this");advance(30000);commands(8);
        assertEquals("",homeTitle());
        controller.windowFocusChanged(true);advance(1500);commands(8,8);
        report("Visible");assertEquals("Visible",homeTitle());
        app.sendBroadcast(new Intent(BluetoothLink.DISCONNECTED));
        advance(30000);commands(8,8);assertEquals("",homeTitle());
        app.sendBroadcast(new Intent(BluetoothLink.CONNECTED));
        advance(1500);commands(8,8,8);
        report("Another title");
        tap("Audio player");shown("Another title");
        tap("Bluetooth details");settle();
        tap("Auto titles    On");
        app.showHome();advance(30000);commands(8,8,8);
        assertEquals("",homeTitle());
        assertFalse(prefs.contains("autoTitlePlayer"));
    }
    @Test public void autoTitlesResumeOnlyAfterReverificationAndUnlinkResetsConsent() throws Exception {
        enableTitles();advance(1500);commands(8);
        controller.pause();report("Background");advance(30000);commands(8);
        controller.resume();match();controller.windowFocusChanged(true);
        assertEquals("",homeTitle());
        advance(1500);commands(8,8);
        tap("Audio player");tap("Bluetooth details");settle();
        tap("BT player    On");
        assertFalse(prefs.contains("autoTitlePlayer"));
        app.showHome();advance(30000);commands(8,8);
    }
    @Test public void directHomeActionLeavesFactoryTaskAloneAndNeverSendsPlay() throws Exception {
        linkPlayer();tap("Stereo Bluetooth");
        Intent music=activity.getNextStartedActivity();
        assertTrue((music.getFlags()&Intent.FLAG_ACTIVITY_NEW_TASK)!=0);
        ShadowNotificationManager shade=Shadow.extract(app.getSystemService(NotificationManager.class));
        Notification note=shade.getNotification(ReturnShortcut.ID);
        assertEquals(1,note.actions.length);
        assertEquals("Quiet Drive Home",note.actions[0].title.toString());
        controller.pause();
        note.actions[0].actionIntent.send();
        Intent back=activity.getNextStartedActivity();
        assertEquals(ReturnShortcut.RETURN_HOME,back.getAction());
        controller.newIntent(back).resume();
        match();advance(15000);
        shown("Next track");
        assertNull(shade.getNotification(ReturnShortcut.ID));
        assertTrue(app.getIntent().hasCategory(Intent.CATEGORY_HOME));
        commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void musicOnlyOnManualAudioShortcutAndReturnLeavesPairingAlone() throws Exception {
        linkPlayer();
        tap("Stereo Bluetooth");
        Intent music=activity.getNextStartedActivity();
        assertEquals(FACTORY,music.getComponent());
        assertEquals("a2dp",music.getStringExtra("showui"));
        ShadowNotificationManager shade=Shadow.extract(app.getSystemService(NotificationManager.class));
        Notification note=shade.getNotification(ReturnShortcut.ID);
        assertNotNull(note);
        assertEquals(1,note.actions.length);
        controller.pause();
        note.contentIntent.send();
        Intent back=activity.getNextStartedActivity();
        assertEquals(ReturnShortcut.RETURN,back.getAction());
        controller.newIntent(back).resume();
        match();
        assertNull(shade.getNotification(ReturnShortcut.ID));
        assertTrue(app.getIntent().hasCategory(Intent.CATEGORY_HOME));
        shown("Factory controls");
        tap("Bluetooth");
        tap("Stereo Bluetooth");
        Intent pairing=activity.getNextStartedActivity();
        assertEquals(FACTORY,pairing.getComponent());
        assertFalse(pairing.hasExtra("showui"));
        assertEquals(FACTORY.flattenToString(),prefs.getString("bt",null));
        controller.pause().newIntent(home()).resume();
        match();
        shown("Next track");
        commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void replacedPackageInvalidatesAnOpenPromptAndControls() throws Exception {
        linkPlayer();
        tap("Request title");
        install(2);
        confirm(true);
        app.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void optingOutRejectsLateMatchingResultsAndPendingTitles() throws Exception {
        linkPlayer();
        FactoryMusic previous=verified();
        tap("Request title");confirm(true);
        tap("Bluetooth details");settle();
        tap("BT player    On");
        link.attachFactory(previous);
        report("Abandoned item");
        controller.pause().resume();
        settle();
        assertFalse(app.livePlayer());
        assertFalse(app.factoryPlayer());
        assertFalse(prefs.contains("btPlayer"));
        app.showHome();
        tap("Audio player");
        shown("Link Bluetooth");
        assertNull(find(app.findViewById(android.R.id.content),"Abandoned item"));
        commands(8);
        assertNull(activity.getNextStartedActivity());
    }
    private void finishLinkComparison() throws Exception {
        tap("Bluetooth details");
        settle();
        tap("Test BT link");confirm(true);
        assertEquals(FACTORY,activity.getNextStartedActivity().getComponent());
        controller.pause();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        controller.resume();
        ShadowLooper.getShadowMainLooper().idleFor(3,TimeUnit.SECONDS);
        settle();
        assertTrue(app.testingPlayer());
        assertFalse(app.livePlayer());
        assertTrue(link.ready());
        shown("End BT test");
        commands();
    }
    private void checkRestoredPlayer() throws Exception {
        assertFalse(app.testingPlayer());
        assertTrue(app.livePlayer());
        match();
        tap("Audio player");
        ShadowLooper.getShadowMainLooper().idleFor(125,TimeUnit.SECONDS);
        shown("Factory controls");
        commands();
        tap("Next");commands(7);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void backAfterLinkResultsRestoresSavedPlayerEvenAfterRefresh() throws Exception {
        linkPlayer();
        finishLinkComparison();
        tap("Refresh");settle();
        shown("End BT test");
        assertTrue(app.testingPlayer());
        assertFalse(app.livePlayer());
        tap("Back");tap("Back");
        checkRestoredPlayer();
    }
    @Test public void homeAfterLinkResultsRestoresSavedPlayerWithoutReplayingCommands() throws Exception {
        linkPlayer();
        finishLinkComparison();
        controller.newIntent(home());
        checkRestoredPlayer();
    }
    @Test public void temporaryLinkWithoutSavedPlayerStillAllowsAnAndroidControlTest() throws Exception {
        tap("Settings");
        finishLinkComparison();
        tap("Back");tap("Back");tap("Audio player");
        assertFalse(prefs.contains("btPlayer"));
        assertTrue(app.testingPlayer());
        assertFalse(app.livePlayer());
        assertFalse(app.factoryPlayer());
        commands();
    }
    @Test public void parkedAudioComparisonSuspendsFactoryUntilTheBackSample() throws Exception {
        linkPlayer();
        tap("Bluetooth details");
        settle();
        tap("Test audio");confirm(true);
        assertFalse(app.livePlayer());
        assertFalse(app.factoryPlayer());
        Intent original=activity.getNextStartedActivity();
        assertEquals(FACTORY,original.getComponent());
        assertFalse(original.hasExtra("showui"));
        controller.pause();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        controller.resume();
        assertFalse(app.factoryPlayer());
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        match();
        commands();
        assertNull(activity.getNextStartedActivity());
    }

    @Test public void factoryPanelFitsHeadUnitWithAndWithoutStatusBar() throws Exception {
        linkPlayer();
        ViewGroup content=app.findViewById(android.R.id.content);
        ViewGroup panel=(ViewGroup)content.getChildAt(0);
        for(int[] size:new int[][]{{800,480},{1024,552},{1024,600}}){
            int w=size[0],h=size[1];
            panel.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                          View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            panel.layout(0,0,w,h);
            Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            panel.draw(new Canvas(image));
            image.recycle();
            assertNull(find(content,"Track position"));
            shown("Factory controls");
            shown("Request title for track info");
            List<Rect> targets=new ArrayList<>();
            for(String name:new String[]{"Previous","Play / pause","Next","Stereo Bluetooth",
                                         "Request title","Equalizer","Bluetooth details"}){
                View button=shown(name);
                assertTrue(name,button.isShown()&&button.isClickable()&&button.isEnabled());
                Rect rect=new Rect();
                button.getHitRect(rect);
                panel.offsetDescendantRectToMyCoords((View)button.getParent(),rect);
                assertTrue(name+" "+rect,new Rect(0,0,w,h).contains(rect));
                assertTrue(name+" "+rect,rect.width()>=48&&rect.height()>=48);
                for(Rect other:targets)assertFalse(name,Rect.intersects(other,rect));
                targets.add(rect);
            }
        }
        commands();
    }
    @Test public void pendingCheckCannotSendOrAttachAfterUnlink() throws Exception {
        List<Runnable> work=new ArrayList<>();
        link.startLive(work::add,FACTORY.flattenToString());
        assertTrue(link.checking());
        assertEquals(1,work.size());
        link.requestSong();
        link.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        link.stop();
        work.get(0).run();
        ShadowLooper.idleMainLooper();
        assertFalse(link.live());
        assertFalse(link.checking());
        assertFalse(link.factoryPlayer());
        commands();
    }
}
