package in.quietdrive.home;

import android.Manifest;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ListView;
import android.widget.TextView;
import java.io.File;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.*;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** The in-place trial must behave like the normal launcher until the user opens Stereo lab. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class StereoTrialTest {
    private ActivityController<HomeActivity> controller;
    private HomeActivity app;
    private SharedPreferences prefs;

    @Before public void start(){
        Intent launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        controller=Robolectric.buildActivity(HomeActivity.class,launch).setup();
        app=controller.get();
        prefs=app.getSharedPreferences("quiet",Context.MODE_PRIVATE);
        assertEquals("in.quietdrive.home",app.getPackageName());
        assertFalse(app.labBuild());
    }
    @After public void close(){
        if(controller!=null)controller.close();
        ShadowSettings.setCanDrawOverlays(false);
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
        View v=shown(label);
        assertTrue(label,v.isEnabled());
        assertTrue(label,v.performClick());
    }
    private void settle() throws Exception {
        ExecutorService worker=ReflectionHelpers.getField(app,"worker");
        worker.submit(()->{}).get(5,TimeUnit.SECONDS);
        ShadowLooper.idleMainLooper();
    }
    private void dashboard(){
        shown("Home");shown("Settings");shown("Bluetooth");shown("Audio player");
        assertNull(find(app.findViewById(android.R.id.content),"Return test"));
        assertEquals(0,app.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void settings(){
        for(String label:new String[]{"Setup & checks","Check for updates    ·    GitHub","Stereo lab",
                "Bluetooth details","Bluetooth app","Recommended apps","Vehicle speed    Off",
                "Playback controls    On","Song access","Preview home","Default browser","Default home app"})
            assertTrue(label,shown(label).isEnabled());
        assertEquals(0,app.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void noPlaybackOrLaunch(){
        for(Intent i:org.robolectric.Shadows.shadowOf(app.getApplication()).getBroadcastIntents()){
            assertNotEquals(BluetoothLink.ASK,i.getAction());
            assertNotEquals("com.txznet.launcher.btmusic.action.send",i.getAction());
        }
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        assertNull(audio.getLastAudioFocusRequest());
        ShadowActivity activity=Shadow.extract(app);
        assertNull(activity.getNextStartedActivity());
    }
    private void selected(String name){
        assertNotEquals(0,app.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);
        for(String tab:new String[]{"Return test","iPhone","Phonebook","Hardware"})
            assertEquals(tab,name.equals(tab),shown(tab).isSelected());
    }
    @Test public void launcherAndHomeIntentsShowTheDashboard(){
        dashboard();
        tap("Settings");tap("Stereo lab");selected("Return test");
        controller.newIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        dashboard();
        assertFalse(prefs.contains("btPlayer"));
        noPlaybackOrLaunch();
    }
    @Test public void allTabsAndBothBackButtonsPreserveSettings() throws Exception {
        tap("Settings");settings();
        tap("Wi-Fi shortcut    On");
        tap("Stereo lab");selected("Return test");
        assertFalse(shown("Open music").isEnabled());
        tap("iPhone");selected("iPhone");
        assertTrue(shown("Choose iPhone").isEnabled());
        assertFalse(shown("Stop test").isEnabled());
        tap("Phonebook");selected("Phonebook");
        shown("Paired devices");shown("Stereo phonebook");shown("Stereo settings");
        tap("Hardware");selected("Hardware");shown("Wheel settings");tap("Refresh");
        tap("Back");settle();
        settings();shown("Wi-Fi shortcut    Off");
        tap("Stereo lab");selected("Return test");
        app.onBackPressed();
        settings();shown("Wi-Fi shortcut    Off");
        assertFalse(prefs.getBoolean("wifiShortcut",true));
        tap("Back");dashboard();
        noPlaybackOrLaunch();
    }

    private ShadowBluetoothDevice pairedPhone(){
        ShadowApplication permissions=Shadow.extract(app.getApplication());
        permissions.grantPermissions(Manifest.permission.BLUETOOTH);
        ShadowPackageManager pm=Shadow.extract(app.getPackageManager());
        pm.setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE,true);
        BluetoothManager manager=(BluetoothManager)app.getSystemService(Context.BLUETOOTH_SERVICE);
        ShadowBluetoothAdapter radio=Shadow.extract(manager.getAdapter());
        radio.setState(BluetoothAdapter.STATE_ON);
        BluetoothDevice peer=ShadowBluetoothDevice.newInstance("02:00:00:00:00:01");
        ShadowBluetoothDevice phone=Shadow.extract(peer);
        phone.setName("Test phone");phone.setType(BluetoothDevice.DEVICE_TYPE_DUAL);
        phone.setBondState(BluetoothDevice.BOND_BONDED);
        radio.setBondedDevices(Collections.singleton(peer));
        return phone;
    }
    private AlertDialog chooser(){
        tap("Choose iPhone");
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(dialog.isShowing());
        assertNotEquals(0,dialog.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);
        assertEquals(1,dialog.getListView().getCount());
        assertEquals("Test phone",dialog.getListView().getItemAtPosition(0));
        return dialog;
    }
    private void choosePhone(){
        ListView list=chooser().getListView();
        assertTrue(list.performItemClick(list.getAdapter().getView(0,null,list),0,0));
        ShadowLooper.idleMainLooper();
        assertTrue(shown("Stop test").isEnabled());
        assertFalse(shown("Choose iPhone").isEnabled());
    }
    @Test public void pickerAndProbeCloseOnPauseWithoutAutomaticReconnect(){
        ShadowBluetoothDevice phone=pairedPhone();
        tap("Settings");tap("Stereo lab");tap("iPhone");
        AlertDialog picker=chooser();
        controller.pause();
        assertFalse(picker.isShowing());
        controller.resume();
        assertTrue(phone.getBluetoothGatts().isEmpty());
        choosePhone();
        assertEquals(1,phone.getBluetoothGatts().size());
        BluetoothGatt gatt=phone.getBluetoothGatts().get(0);
        ShadowBluetoothGatt link=Shadow.extract(gatt);
        BluetoothGattCallback late=link.getGattCallback();
        controller.pause();
        assertTrue(link.isClosed());
        controller.resume();
        late.onConnectionStateChange(gatt,0,BluetoothProfile.STATE_CONNECTED);
        ShadowLooper.idleMainLooper(46,TimeUnit.SECONDS);
        selected("iPhone");
        assertTrue(shown("Choose iPhone").isEnabled());
        assertFalse(shown("Stop test").isEnabled());
        assertEquals(1,phone.getBluetoothGatts().size());
        noPlaybackOrLaunch();
    }
    @Test public void changingTabsOrPressingBackClosesTheSelectedConnection(){
        ShadowBluetoothDevice phone=pairedPhone();
        tap("Settings");tap("Stereo lab");tap("iPhone");choosePhone();
        ShadowBluetoothGatt first=Shadow.extract(phone.getBluetoothGatts().get(0));
        tap("Phonebook");selected("Phonebook");
        assertTrue(first.isClosed());
        tap("iPhone");choosePhone();
        ShadowBluetoothGatt second=Shadow.extract(phone.getBluetoothGatts().get(1));
        app.onBackPressed();
        assertTrue(second.isClosed());
        settings();
        noPlaybackOrLaunch();
    }

    private final ComponentName factory=new ComponentName("com.tw.bt","com.tw.bt.ATBluetoothActivity");
    private void savedPlayer() throws Exception {
        PackageInfo pkg=new PackageInfo();
        pkg.packageName=factory.getPackageName();
        pkg.versionCode=1;pkg.versionName="1.0";pkg.lastUpdateTime=1000;
        ApplicationInfo info=pkg.applicationInfo=new ApplicationInfo();
        info.packageName=pkg.packageName;info.flags=ApplicationInfo.FLAG_SYSTEM;
        info.uid=11000;info.enabled=true;
        info.sourceDir=info.publicSourceDir=File.createTempFile("factory",".apk",app.getCacheDir()).getAbsolutePath();
        ActivityInfo target=new ActivityInfo();
        target.name=factory.getClassName();target.packageName=pkg.packageName;
        target.applicationInfo=info;target.exported=target.enabled=true;
        pkg.activities=new ActivityInfo[]{target};
        ShadowPackageManager pm=Shadow.extract(app.getPackageManager());
        pm.installPackage(pkg);
        String saved=factory.flattenToString();
        prefs.edit().putString("bt",saved).putString("btPlayer",saved).apply();
        tap("Settings");settle();tap("Stereo lab");settle();
        assertFalse(app.labLinked());
    }
    private void match() throws Exception {
        // The empty fixture must fail verification. Simulate only a successful match.
        assertFalse(app.factoryPlayer());
        BluetoothLink link=ReflectionHelpers.getField(app,"link");
        link.attachFactory(new FactoryMusic(app,app.getPackageManager().getPackageInfo(factory.getPackageName(),0)));
        assertTrue(app.labLinked());
    }
    @Test public void pairedDevicesUsesOrdinaryShortcutUntilTheSavedPlayerIsVerified() throws Exception {
        savedPlayer();
        tap("Phonebook");tap("Paired devices");
        ShadowActivity activity=Shadow.extract(app);
        Intent ordinary=activity.getNextStartedActivity();
        assertEquals(factory,ordinary.getComponent());
        assertFalse(ordinary.hasExtra("mUI"));assertFalse(ordinary.hasExtra("showui"));
        controller.pause().resume();settle();
        match();
        tap("Paired devices");
        Intent paired=activity.getNextStartedActivity();
        assertEquals(factory,paired.getComponent());
        assertEquals(FactoryTabs.PAIRING,paired.getIntExtra("mUI",-1));
        assertEquals(1,paired.getExtras().size());
        assertNull(paired.getData());
        assertEquals(factory.flattenToString(),prefs.getString("btPlayer",null));
        noPlaybackOrLaunch();
    }
    @Test public void temporaryHomeReturnsToNormalDashboardWithoutPlaybackCommands() throws Exception {
        ShadowSettings.setCanDrawOverlays(true);
        org.robolectric.Shadows.shadowOf(app.getSystemService(android.app.KeyguardManager.class)).setKeyguardLocked(false);
        savedPlayer();match();
        ReturnButton chip=ReflectionHelpers.getField(app,"returnButton");
        assertFalse(chip.showing());
        tap("Open with Home button");
        ShadowActivity activity=Shadow.extract(app);
        Intent music=activity.getNextStartedActivity();
        assertEquals(factory,music.getComponent());
        assertEquals("a2dp",music.getStringExtra("showui"));
        controller.pause();
        assertTrue(chip.showing());
        ViewGroup row=ReflectionHelpers.getField(chip,"view");
        assertTrue(find(row,"Quiet Drive Home").performClick());
        assertFalse(chip.showing());
        Intent back=org.robolectric.Shadows.shadowOf(app.getApplication()).getNextStartedActivity();
        assertEquals(ReturnShortcut.RETURN_HOME,back.getAction());
        controller.newIntent(back).resume();settle();
        dashboard();
        noPlaybackOrLaunch();
    }
}
