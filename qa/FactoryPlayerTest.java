package in.quietdrive.home;

import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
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
import org.robolectric.shadows.ShadowToast;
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
    private static final String ACQUIRE="net.easyconn.a2dp.acquire";
    private static final String INPUT="Use Bluetooth audio";
    private ActivityController<HomeActivity> controller;
    private HomeActivity app;
    private ShadowActivity activity;
    private SharedPreferences prefs;
    private BluetoothLink link;

    private static Intent home(){
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    }
    private void openHome(){
        controller=Robolectric.buildActivity(HomeActivity.class,home()).setup();
        app=controller.get();
        activity=Shadow.extract(app);
        app.showHome();
        link=ReflectionHelpers.getField(app,"link");
        prefs=app.getSharedPreferences("quiet",Context.MODE_PRIVATE);
    }
    @Before public void start() throws Exception {
        openHome();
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
        // These cases isolate manual requests and the independent refresh-after-skip option.
        prefs.edit().putBoolean("manualTitles",true).apply();
        linkDefaultPlayer();
    }
    private void linkDefaultPlayer() throws Exception {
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
    private void tapWithoutPrompt(String label){
        AlertDialog before=ShadowAlertDialog.getLatestAlertDialog();
        tap(label);
        ShadowLooper.idleMainLooper();
        assertSame(label,before,ShadowAlertDialog.getLatestAlertDialog());
        assertTrue(label,before==null||!before.isShowing());
    }
    private void manualRefresh(){
        tapWithoutPrompt("Refresh title");
        assertTrue(app.requestingTitle());
        assertFalse(shown("Requesting…").isEnabled());
        assertTrue(prefs.getBoolean("manualTitles",false));
        assertFalse(prefs.contains("autoTitlePlayer"));
    }
    private void commands(Integer... expected){
        // All ordinary transports, title checks and lifecycle events must leave the input alone.
        traffic(0,expected);
    }
    private void traffic(int expectedInputs,Integer... expected){
        int inputs=0;
        List<Integer> sent=new ArrayList<>();
        for(Intent message:org.robolectric.Shadows.shadowOf(app.getApplication()).getBroadcastIntents()){
            assertNotEquals(BluetoothLink.ASK,message.getAction());
            assertNotEquals("net.easyconn.a2dp.release",message.getAction());
            if(ACQUIRE.equals(message.getAction())){
                assertEquals(PKG,message.getPackage());
                assertNull(message.getComponent());
                assertNull(message.getData());
                assertTrue(message.getExtras()==null||message.getExtras().isEmpty());
                inputs++;
            }
            if(!SEND.equals(message.getAction()))continue;
            assertEquals(PKG,message.getPackage());
            sent.add(message.getIntExtra("action",-1));
        }
        assertEquals("Bluetooth input requests",expectedInputs,inputs);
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
    private void adapterState(int state){
        app.sendBroadcast(new Intent(BluetoothAdapter.ACTION_STATE_CHANGED)
            .putExtra(BluetoothAdapter.EXTRA_STATE,state));
        ShadowLooper.idleMainLooper();
    }
    private void adapterConnection(int state){
        app.sendBroadcast(new Intent(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            .putExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE,state));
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
        int previousToasts=ShadowToast.shownToastCount();
        tap("Previous");commands(6);
        tap("Play / pause");commands(6,4);
        tap("Next");commands(6,4,7);
        tap("Home");
        tap("Previous track");commands(6,4,7,6);
        tap("Play or pause");commands(6,4,7,6,4);
        tap("Next track");commands(6,4,7,6,4,7);
        assertEquals(previousToasts,ShadowToast.shownToastCount());
        controller.pause();
        app.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        controller.newIntent(home()).resume();
        match();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        commands(6,4,7,6,4,7);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void factorySuccessIsSilentButUnavailableControlsStillWarn() throws Exception {
        linkPlayer();
        assertEquals("",link.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        commands(4);
        install(2);
        int previousToasts=ShadowToast.shownToastCount();
        tap("Next");
        assertEquals(previousToasts+1,ShadowToast.shownToastCount());
        assertTrue(ShadowToast.getTextOfLatestToast().contains("unavailable"));
        commands(4);
    }
    @Test public void manualTitleRefreshNeedsNoPromptAndDoesNotPersistAcrossResume() throws Exception {
        linkPlayer();
        manualRefresh();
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
        manualRefresh();
        report("Previous item");
        shown("Previous item");
        tap("Next");
        View content=app.findViewById(android.R.id.content);
        assertNull(find(content,"Previous item"));
        assertNull(find(content,"Sample artist"));
        manualRefresh();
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
    // A redraw in Robolectric can advance uptime while a broadcast is handled.
    // Anchor boundary checks to the event, before the UI processes its result.
    private void advanceTo(long deadline){
        long remaining=deadline-android.os.SystemClock.uptimeMillis();
        assertTrue("Already past expected deadline",remaining>=0);
        advance(remaining);
    }
    private String homeTitle(){
        DashboardView dashboard=ReflectionHelpers.getField(app,"dashboard");
        Playback.Snapshot current=ReflectionHelpers.getField(dashboard,"music");
        assertFalse(current.known);
        return current.title;
    }
    @Test public void savedPlayerDefaultsToTitlesOnlyAfterVerificationAndRetriesDelayedPhone() throws Exception {
        prefs.edit().putString("btPlayer",FACTORY.flattenToString()).apply();
        assertFalse(prefs.contains("manualTitles"));
        assertFalse(prefs.contains("autoTitlePlayer"));
        controller.close();openHome();
        controller.windowFocusChanged(true);settle();
        advance(30000);commands(); // Empty fixture APK is still unverified.
        assertFalse(prefs.contains("autoTitlePlayer"));
        match();
        assertEquals(FACTORY.flattenToString(),prefs.getString("autoTitlePlayer",null));
        advance(1499);commands();
        advance(1);commands(8);
        advance(4000);assertFalse(link.requesting());
        report("Too late");assertEquals("",homeTitle());
        advance(9999);commands(8);
        advance(1);commands(8,8);
        report("Phone connected");assertEquals("Phone connected",homeTitle());
        tap("Audio player");shown("Phone connected");shown("Refresh title");
        tap("Bluetooth details");settle();shown("Auto titles    On");
        advance(30000);commands(8,8);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void disablingTitlesPersistsAcrossActivityRestartAndOneShotRead() throws Exception {
        linkDefaultPlayer();
        tap("Bluetooth details");settle();
        tapWithoutPrompt("Auto titles    On");shown("Auto titles    Off");
        assertTrue(prefs.getBoolean("manualTitles",false));
        controller.close();openHome();match();controller.windowFocusChanged(true);
        advance(30000);commands();
        tap("Audio player");manualRefresh();commands(8);
        report("One time only");shown("One time only");
        advance(30000);commands(8);
        tap("Bluetooth details");settle();shown("Auto titles    Off");
    }
    @Test public void unlinkAndRelinkPreserveExplicitManualTitles() throws Exception {
        linkDefaultPlayer();
        tap("Bluetooth details");settle();
        tapWithoutPrompt("Auto titles    On");tap("BT player    On");
        assertFalse(app.livePlayer());
        assertTrue(prefs.getBoolean("manualTitles",false));
        tap("BT player    Off");confirm(true);match();
        shown("Auto titles    Off");shown("Refresh title");
        app.showHome();controller.windowFocusChanged(true);
        advance(30000);commands();
        tap("Audio player");manualRefresh();commands(8);
    }
    @Test public void refreshReadsImmediatelyWithoutPromptWhileAutomaticTitlesAreEnabled() throws Exception {
        linkDefaultPlayer();controller.windowFocusChanged(true);
        tapWithoutPrompt("Refresh title");
        assertFalse(prefs.getBoolean("manualTitles",false));
        assertEquals(FACTORY.flattenToString(),prefs.getString("autoTitlePlayer",null));
        assertFalse(shown("Requesting…").isEnabled());
        commands(8);report("First");shown("First");
        assertTrue(shown("Refresh title").isEnabled());
        tapWithoutPrompt("Refresh title");
        assertFalse(shown("Requesting…").isEnabled());
        commands(8,8);
        long receivedAt=android.os.SystemClock.uptimeMillis();
        report("Second");shown("Second");
        advanceTo(receivedAt+9999);commands(8,8);
        advance(1);commands(8,8,8);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void playAfterMissOrUnannouncedReconnectOnlyRetriesMetadata() throws Exception {
        linkDefaultPlayer();controller.windowFocusChanged(true);
        advance(1500);commands(8);
        advance(4000);assertFalse(link.requesting());
        tap("Play / pause");
        advance(1499);commands(8,4);
        advance(1);commands(8,4,8);report("First");shown("First");
        app.sendBroadcast(new Intent(BluetoothLink.DISCONNECTED));
        advance(30000);commands(8,4,8);
        tap("Home");tap("Play or pause");
        advance(1500);commands(8,4,8,4,8);
        report("Back online");assertEquals("Back online",homeTitle());
        advance(10000);commands(8,4,8,4,8,8);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void connectionDuringMissRetryReplacesDeadlineWithoutSendingTransport() throws Exception {
        linkDefaultPlayer();controller.windowFocusChanged(true);
        advance(5500);commands(8);assertFalse(link.requesting());
        app.sendBroadcast(new Intent(BluetoothLink.CONNECTED));
        advance(1499);commands(8);
        advance(1);commands(8,8);
        long receivedAt=android.os.SystemClock.uptimeMillis();
        report("Arrived");shown("Arrived");
        advanceTo(receivedAt+9999);commands(8,8);
        advance(1);commands(8,8,8);
    }
    @Test public void adapterPowerCycleRecoversOnceWithoutVendorSignalOrPlaybackCommand() throws Exception {
        linkDefaultPlayer();controller.windowFocusChanged(true);
        advance(1500);commands(8);
        adapterState(BluetoothAdapter.STATE_OFF);
        advance(30000);commands(8);
        long on=android.os.SystemClock.uptimeMillis();
        adapterState(BluetoothAdapter.STATE_ON);
        advanceTo(on+1000);adapterState(BluetoothAdapter.STATE_ON);
        advanceTo(on+1499);commands(8);
        advance(1);commands(8,8);
        adapterState(BluetoothAdapter.STATE_ON);
        report("Power restored");shown("Power restored");
        adapterState(BluetoothAdapter.STATE_ON);
        advance(3000);commands(8,8);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void androidConnectionRecoversTitleAfterVendorDisconnectWithoutVendorReconnect() throws Exception {
        linkDefaultPlayer();controller.windowFocusChanged(true);
        advance(1500);commands(8);report("Before disconnect");
        app.sendBroadcast(new Intent(BluetoothLink.DISCONNECTED));
        advance(30000);commands(8);
        adapterConnection(BluetoothAdapter.STATE_CONNECTING);
        advance(2000);commands(8);
        long connected=android.os.SystemClock.uptimeMillis();
        adapterConnection(BluetoothAdapter.STATE_CONNECTED);
        advanceTo(connected+1499);commands(8);
        advance(1);commands(8,8);
        report("Reconnected");shown("Reconnected");
        adapterConnection(BluetoothAdapter.STATE_CONNECTED);
        advance(3000);commands(8,8);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void androidRecoverySignalsRespectManualTitles() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        adapterState(BluetoothAdapter.STATE_OFF);advance(5000);
        adapterState(BluetoothAdapter.STATE_ON);advance(30000);
        app.sendBroadcast(new Intent(BluetoothLink.DISCONNECTED));advance(5000);
        adapterConnection(BluetoothAdapter.STATE_CONNECTED);advance(30000);
        commands();shown("Refresh title");
        assertTrue(prefs.getBoolean("manualTitles",false));
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void rapidWakeQuarantinesOldReplyAndRepeatedFocusDoesNotDuplicateReads() throws Exception {
        linkDefaultPlayer();controller.windowFocusChanged(true);
        long firstRead=android.os.SystemClock.uptimeMillis()+1500;
        advanceTo(firstRead-1);commands();
        advance(1);commands(8);
        long nextSafeRead=firstRead+FactoryMusic.RESPONSE_MS;
        controller.pause().resume();match();
        controller.windowFocusChanged(true);controller.windowFocusChanged(true);
        advanceTo(nextSafeRead-1);commands(8);
        report("Obsolete");
        assertNull(find(app.findViewById(android.R.id.content),"Obsolete"));
        advance(1);commands(8,8);
        report("Fresh");shown("Fresh");
    }
    @Test public void enablingAutomaticTitlesOnceRestoresPollingAfterActiveRelaunch() throws Exception {
        linkPlayer();tap("Bluetooth details");settle();
        tapWithoutPrompt("Auto titles    Off");shown("Auto titles    On");
        assertFalse(prefs.getBoolean("manualTitles",false));
        assertEquals(FACTORY.flattenToString(),prefs.getString("autoTitlePlayer",null));
        controller.close();openHome();match();controller.windowFocusChanged(true);
        advance(1500);commands(8);
        report("Restored");assertEquals("Restored",homeTitle());
        tap("Audio player");shown("Restored");shown("Refresh title");
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void manualRefreshInDetailsReadsOnceWithoutChangingAutomaticTitles() throws Exception {
        linkPlayer();tap("Bluetooth details");settle();controller.windowFocusChanged(true);
        manualRefresh();commands(8);report("Requested from settings");
        shown("Auto titles    Off");assertTrue(shown("Refresh title").isEnabled());
        advance(30000);commands(8);
        tapWithoutPrompt("Auto titles    Off");shown("Auto titles    On");
        app.showHome();controller.windowFocusChanged(true);advance(1500);commands(8,8);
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
        tapWithoutPrompt("Auto titles    Off");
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
        tapWithoutPrompt("Auto titles    Off");
        shown("Auto titles    On");
        advance(12000);
        commands();
        app.showHome();
        controller.windowFocusChanged(true);
    }
    @Test public void automaticTitlesRequireVerifiedPlayerAfterResume() throws Exception {
        linkPlayer();
        tap("Bluetooth details");settle();
        shown("Auto titles    Off");
        app.showHome();controller.windowFocusChanged(true);
        advance(12000);commands();
        tap("Audio player");tap("Bluetooth details");settle();
        tapWithoutPrompt("Auto titles    Off");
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
        advance(1499);commands(8,8);
        advance(1);commands(8,8,8);
        report("Another title");
        tap("Audio player");shown("Another title");
        tap("Bluetooth details");settle();
        tapWithoutPrompt("Auto titles    On");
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
    private View openInputTest() throws Exception {
        linkPlayer();controller.windowFocusChanged(true);
        tapWithoutPrompt("No sound?");
        assertTrue(shown("Return test").isSelected());
        commands();
        assertNull(activity.getNextStartedActivity());
        View input=shown(INPUT);
        assertTrue(input.isEnabled());
        return input;
    }
    private void unavailable(String label){
        View button=find(app.findViewById(android.R.id.content),label);
        assertTrue(label,button==null||!button.isEnabled());
    }
    @Test public void noSoundIsNavigationOnlyAndBackReturnsToAudioPlayer() throws Exception {
        View old=openInputTest();
        advance(30000);commands();
        app.onBackPressed();shown("Factory controls");shown("No sound?");
        tap("No sound?");shown(INPUT);
        // A detached button from a previous visit cannot change the new visit.
        old.performClick();
        advance(5000);commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void deliberateInputRequestIsScopedAndNeverReplayedOrPairedWithTransport() throws Exception {
        View input=openInputTest();
        tapWithoutPrompt(INPUT);
        traffic(1);
        assertFalse(input.isEnabled());
        // performClick can bypass Android's normal disabled touch handling.
        input.performClick();traffic(1);
        controller.windowFocusChanged(false);controller.windowFocusChanged(true);
        advance(30000);
        assertFalse(input.isEnabled());
        input.performClick();traffic(1);
        assertNull(activity.getNextStartedActivity());
        controller.pause().resume();match();controller.windowFocusChanged(true);
        advance(30000);traffic(1);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void unverifiedPlayerCannotSelectTheFactoryInput() throws Exception {
        tap("Audio player");tap("Link Bluetooth");confirm(true);settle();
        assertTrue(app.livePlayer());assertFalse(app.factoryPlayer());
        unavailable("No sound?");
        app.stereoLab(0);controller.windowFocusChanged(true);
        unavailable(INPUT);
        advance(30000);commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void lostFocusAndPausedActivityCannotRequestOrDeferAnInputChange() throws Exception {
        View input=openInputTest();
        controller.windowFocusChanged(false);
        input.performClick();commands();
        controller.windowFocusChanged(true);
        advance(5000);commands();
        controller.pause();
        input.performClick();commands();
        controller.resume();match();controller.windowFocusChanged(true);
        advance(5000);commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void disconnectedPhoneBlocksInputUntilANewDeliberateTap() throws Exception {
        View input=openInputTest();
        app.sendBroadcast(new Intent(BluetoothLink.DISCONNECTED));
        ShadowLooper.idleMainLooper();
        input.performClick();commands();
        adapterConnection(BluetoothAdapter.STATE_CONNECTED);
        advance(5000);commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void replacedFactoryPackageCannotReceiveAnInputRequest() throws Exception {
        View input=openInputTest();
        install(2);
        input.performClick();
        advance(5000);commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void ringtoneCallAndCommunicationBlockInputAtTapTime() throws Exception {
        View input=openInputTest();
        AudioManager audio=(AudioManager)app.getSystemService(Context.AUDIO_SERVICE);
        try{
            for(int mode:new int[]{AudioManager.MODE_RINGTONE,AudioManager.MODE_IN_CALL,AudioManager.MODE_IN_COMMUNICATION}){
                audio.setMode(mode);assertEquals(mode,audio.getMode());
                input.performClick();commands();
            }
        }finally{audio.setMode(AudioManager.MODE_NORMAL);}
        advance(5000);commands();
        assertNull(activity.getNextStartedActivity());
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
    @Test public void replacedPackageCannotReadTitleOrIssueControls() throws Exception {
        linkPlayer();
        install(2);
        tapWithoutPrompt("Refresh title");
        assertFalse(link.requesting());
        app.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        commands();
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void optingOutRejectsLateMatchingResultsAndPendingTitles() throws Exception {
        linkPlayer();
        FactoryMusic previous=verified();
        manualRefresh();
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
            shown("Tap Refresh title for song info");
            List<Rect> targets=new ArrayList<>();
            for(String name:new String[]{"Previous","Play / pause","Next","Stereo Bluetooth","No sound?",
                                         "Refresh title","Equalizer","Bluetooth details"}){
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
