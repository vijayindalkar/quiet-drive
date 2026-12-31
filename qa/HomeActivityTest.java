package in.quietdrive.home;

import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.GridView;
import android.widget.CheckBox;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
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
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowBluetoothAdapter;
import org.robolectric.shadows.ShadowBluetoothDevice;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowNotificationManager;
import org.robolectric.shadows.ShadowPackageManager;

import static org.junit.Assert.*;

/** Robolectric 4.14.1, JUnit 4, compiled Android resources. No connection to a vehicle. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class HomeActivityTest {
    private static final String[] CONTROLS = {"Bluetooth", "Settings", "Equalizer",
        "Previous track", "Play or pause", "Next track", "All apps", "Home", "Audio player", "Themes", "Wi-Fi", "Race Lightning McQueen and WagonR"};
    private HomeActivity app;
    private ActivityController<HomeActivity> controller;
    private SharedPreferences prefs;

    @Before public void open() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        controller = Robolectric.buildActivity(HomeActivity.class, home).setup();
        app = controller.get();
        prefs = app.getSharedPreferences("quiet", Context.MODE_PRIVATE);
        // Open Home with no timed transition for manual controls.
        app.showHome();
    }
    @After public void close() { if (controller != null) controller.close(); }
    private ViewGroup content() { return app.findViewById(android.R.id.content); }

    private View find(View view, String name) {
        if (name.equals(view.getContentDescription())) return view;
        if (view instanceof TextView && ((TextView) view).getText().toString().startsWith(name)) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private View get(String name) {
        View result = find(content(), name);
        assertNotNull(name, result);
        return result;
    }
    private void tap(String name) { assertTrue(name, get(name).performClick()); }

    private android.net.Uri mockClip(int length,int duration,boolean video){
        android.net.Uri uri=android.net.Uri.parse("content://test.audio/voice");
        org.robolectric.shadows.ShadowContentResolver resolver=Shadow.extract(app.getContentResolver());
        resolver.registerInputStreamSupplier(uri,()->new java.io.ByteArrayInputStream(new byte[length]));
        String path=new java.io.File(app.getFilesDir(),"race-clip.tmp").getAbsolutePath();
        org.robolectric.shadows.ShadowMediaMetadataRetriever.addMetadata(path,
                android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,"yes");
        org.robolectric.shadows.ShadowMediaMetadataRetriever.addMetadata(path,
                android.media.MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO,video?"yes":"no");
        org.robolectric.shadows.ShadowMediaMetadataRetriever.addMetadata(path,
                android.media.MediaMetadataRetriever.METADATA_KEY_DURATION,String.valueOf(duration));
        return uri;
    }
    @Test public void selectedRaceSoundCanBeMutedAcrossRestartAndRemoved() throws Exception {
        tap("Settings");
        assertFalse(RaceClip.file(app).exists());
        tap("Race sound    On");get("Race sound    Off");
        tap("Choose race sound");
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        ShadowActivity.IntentForResult picker=((ShadowActivity)Shadow.extract(app)).getNextStartedActivityForResult();
        assertNotNull(picker);
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,picker.intent.getAction());
        assertTrue(picker.intent.hasCategory(Intent.CATEGORY_OPENABLE));
        assertTrue(picker.intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
        assertEquals("audio/*",picker.intent.getType());
        app.onActivityResult(picker.requestCode,android.app.Activity.RESULT_CANCELED,null);
        assertFalse(RaceClip.file(app).exists());
        get("Race sound    Off");
        app.onActivityResult(picker.requestCode,android.app.Activity.RESULT_OK,
                new Intent().setData(mockClip(1024,850,false)));
        await(()->find(content(),"Race sound    On")!=null);
        assertEquals(1024,RaceClip.file(app).length());
        tap("Race sound    On");get("Race sound    Off");
        tap("Preview home");
        controller.recreate();app=controller.get();
        tap("Settings");tap("Race sound    Off");get("Race sound    On");
        assertTrue(prefs.getBoolean("raceSound",false));
        tap("Choose race sound");
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(RaceClip.file(app).exists());
        tap("Race sound    On");get("Race sound    Off");
        assertFalse(prefs.getBoolean("raceSound",true));
    }
    @Test public void invalidRaceClipCannotReplaceAnExistingSelection(){
        assertTrue(RaceClip.save(app,mockClip(500,1500,false)));
        assertFalse(RaceClip.save(app,mockClip(0,800,false)));
        assertFalse(RaceClip.save(app,mockClip(30,1501,false)));
        assertFalse(RaceClip.save(app,mockClip(2048,820,true)));
        assertFalse(RaceClip.save(app,mockClip(RaceClip.LIMIT+1,500,false)));
        assertFalse(RaceClip.save(app,android.net.Uri.parse("file:///other")));
        assertFalse(RaceClip.save(app,android.net.Uri.parse("https://example.com/other.mp3")));
        assertFalse(RaceClip.save(app,android.net.Uri.parse("content://in.quietdrive.home.update/update.apk")));
        assertEquals(500,RaceClip.file(app).length());
        assertFalse(new java.io.File(app.getFilesDir(),"race-clip.tmp").exists());
        assertTrue(RaceClip.save(app,mockClip(700,650,false)));
        assertEquals(700,RaceClip.file(app).length());
    }
    @Test public void expressionTimerTogglesBetweenFiveAndThreeSeconds(){
        tap("Settings");
        if(!CarMotion.ENABLED){assertNull(find(content(),"Expression timer"));return;}
        tap("Expression timer    5 sec");
        tap("Back");tap("Settings");get("Expression timer    3 sec");
        tap("Expression timer    3 sec");get("Expression timer    5 sec");
    }
    @Test public void launchAndDrawOnStereoScreens() throws Exception {
        assertEquals(28, Build.VERSION.SDK_INT);
        assertEquals("in.quietdrive.home", app.getPackageName());
        try (java.io.InputStream in = app.getAssets().open("Manrope.ttf")) {
            assertTrue(in.read() >= 0);
        }
        ViewGroup dashboard = (ViewGroup) content().getChildAt(0);
        assertEquals(CONTROLS.length+(CarMotion.ENABLED?1:0), dashboard.getChildCount());
        for (int[] size : new int[][]{{800, 480}, {1024, 600}, {1280, 720}, {600, 1024}}) {
            int w = size[0], h = size[1];
            dashboard.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            dashboard.layout(0, 0, w, h);
            Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            dashboard.draw(new Canvas(bitmap));
            bitmap.recycle();
            List<Rect> occupied = new ArrayList<>();
            for (String name : CONTROLS) {
                View button = get(name);
                assertTrue(name, button.isShown() && button.isClickable() && button.isFocusable());
                Rect hit = new Rect();
                button.getHitRect(hit);
                assertTrue(name, new Rect(0, 0, w, h).contains(hit));
                assertTrue(name, hit.width() >= 48 && hit.height() >= 48);
                for (Rect other : occupied) assertFalse(name, Rect.intersects(other, hit));
                occupied.add(hit);
            }
        }
    }

    @Test public void galleryFitsInTheStereoViewportWithTwelveSeparateHitTargets() throws Exception {
        tap("Themes");
        ViewGroup frame=(ViewGroup)content().getChildAt(0);
        int w=1024,h=552;
        frame.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        frame.layout(0,0,w,h);
        List<Rect> targets=new ArrayList<>();
        for(Dashboard.Palette theme:Dashboard.THEMES){
            String file=theme.key.equals("pearl")?"drive.webp":"garage/"+theme.key+".webp";
            try(java.io.InputStream in=app.getAssets().open(file)){assertTrue(in.read()>=0);}
            View tile=get(theme.name);
            assertTrue(tile.isShown()&&tile.isFocusable()&&tile.isClickable());
            Rect rect=new Rect(0,0,tile.getWidth(),tile.getHeight());
            frame.offsetDescendantRectToMyCoords(tile,rect);
            assertTrue(theme.name,new Rect(0,0,w,h).contains(rect));
            assertTrue(rect.width()>=100&&rect.height()>=100);
            for(Rect other:targets)assertFalse(Rect.intersects(other,rect));
            targets.add(rect);
        }
        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        frame.draw(new Canvas(image));image.recycle();
    }
    @Test public void setupIsOptionalAndRetainsNoPrivateData(){
        tap("Settings");tap("Setup & checks");
        get("Animated");get("Song title");get("Default home");
        tap("Refresh");get("Vehicle speed    Optional");
        tap("Bluetooth app");get("Choose Bluetooth app");
        tap("Back");get("Setup & checks");
        tap("Equalizer app");tap("Back");get("Song access");
        tap("Back");get("Preview home");
        assertFalse(prefs.contains("bt"));
        assertFalse(prefs.contains("eq"));
        assertFalse(prefs.contains("obdAddress"));
    }
    @Test public void twelveDarkThemesRememberTheSelectionAndStayOnHome() {
        assertSame(Dashboard.NIGHT,app.palette);
        assertEquals("wagon",app.palette.key);
        assertEquals(12,Dashboard.THEMES.length);
        prefs.edit().putBoolean("slide",true).apply();
        for(Dashboard.Palette choice:Dashboard.THEMES){
            tap("Themes");
            assertFalse(choice.light);
            assertTrue(get(app.palette.name).isSelected());
            tap(choice.name);
            assertSame(choice,app.palette);
            assertEquals(choice.key,prefs.getString("theme",null));
            assertFalse(prefs.getBoolean("light",true));
            ShadowLooper.getShadowMainLooper().idleFor(10,TimeUnit.SECONDS);
            get("All apps");
        }
        controller.recreate();
        app=controller.get();
        assertSame(Dashboard.THEMES[Dashboard.THEMES.length-1],app.palette);
    }
    private void assertSelectedTheme(Dashboard.Palette choice,boolean light) {
        assertEquals(choice.key,app.palette.key);
        assertEquals(choice.name,app.palette.name);
        assertEquals(choice.still(),app.palette.still());
        assertEquals(light,app.palette.light);
        assertEquals(choice.key,prefs.getString("theme",null));
        assertEquals(light,prefs.getBoolean("light",!light));
    }
    @Test public void allCarsCanBeChosenInLightAndSwitchedBothWays() {
        tap("Themes");
        tap("Light mode");
        assertSelectedTheme(Dashboard.NIGHT,true);
        for(Dashboard.Palette choice:Dashboard.THEMES){
            tap("Themes");
            tap(choice.name);
            assertSelectedTheme(choice,true);
            assertNotEquals(choice.base,app.palette.base);
            if(choice==Dashboard.PEARL)assertSame(Dashboard.DAY,app.palette);
            tap("Themes");
            for(Dashboard.Palette tile:Dashboard.THEMES)
                assertEquals(tile==choice,get(tile.name).isSelected());
            tap("Dark mode");
            assertSelectedTheme(choice,false);
            tap("Themes");
            assertTrue(get(choice.name).isSelected());
            tap("Light mode");
            assertSelectedTheme(choice,true);
        }
    }
    @Test public void lightModePreservesCarAcrossRestartAndBackRestoresTab() {
        tap("Themes");
        tap(Dashboard.THEMES[1].name);
        tap("Themes");
        tap("Light mode");
        assertSelectedTheme(Dashboard.FLASH,true);
        controller.recreate();
        app=controller.get();
        assertSelectedTheme(Dashboard.FLASH,true);
        tap("Bluetooth");
        tap("Themes");
        tap("Back");
        get("Devices");
        tap("Audio player");
        tap("Themes");
        tap("Back");
        get("Next");
        tap("Settings");
        get("Themes    Flash Red · Light");
        tap("Themes");
        tap("Back");
        get("Preview home");
        tap("Themes");
        tap("Dark mode");
        assertSelectedTheme(Dashboard.FLASH,false);
        get("All apps");
        tap("Settings");
        get("Themes    Flash Red · Dark");
    }
    @Test public void missingThemeFallsBackToWagonInTheSavedMode() {
        prefs.edit().putString("theme","removed").putBoolean("light",true).apply();
        controller.recreate();
        app=controller.get();
        assertEquals(Dashboard.NIGHT.key,app.palette.key);
        assertTrue(app.palette.light);
        tap("Themes");
        tap("Dark mode");
        assertSelectedTheme(Dashboard.NIGHT,false);
    }
    @Test public void speedStaysOffUntilExplicitAdapterConfirmationAndCanBeForgotten() throws Exception {
        ShadowApplication grants=Shadow.extract(app.getApplication());
        grants.grantPermissions(Devices.permission());
        BluetoothManager manager=(BluetoothManager)app.getSystemService(Context.BLUETOOTH_SERVICE);
        ShadowBluetoothAdapter radio=Shadow.extract(manager.getAdapter());
        radio.setState(BluetoothAdapter.STATE_ON);
        BluetoothDevice peer=ShadowBluetoothDevice.newInstance("02:00:00:00:00:41");
        ShadowBluetoothDevice adapter=Shadow.extract(peer);
        adapter.setBondState(BluetoothDevice.BOND_BONDED);
        adapter.setName("Test ELM327");
        radio.setBondedDevices(java.util.Collections.singleton(peer));
        tap("Settings");
        tap("Vehicle speed    Off");
        await(()->find(content(),"Test ELM327")!=null);
        assertNull(find(content(),"Turn off and forget"));
        assertNull(find(content(),peer.getAddress()));
        tap("Test ELM327");
        AlertDialog ask=ShadowAlertDialog.getLatestAlertDialog();
        ask.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(prefs.contains("obdAddress"));
        tap("Test ELM327");
        // Simulate losing the adapter before accepting. No hardware connection.
        radio.setState(BluetoothAdapter.STATE_OFF);
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        get("All apps");
        assertEquals(peer.getAddress(),prefs.getString("obdAddress",null));
        controller.pause().resume();
        tap("Settings");
        tap("Vehicle speed    On");
        tap("Turn off and forget");
        get("Vehicle speed    Off");
        assertFalse(prefs.contains("obdAddress"));
    }

    @Test public void settingsSurviveRestart() {
        tap("Settings");
        tap("Car animation");
        tap("Playback controls");
        tap("Show system bar");
        tap("Preview home");
        assertFalse(prefs.getBoolean("motion", true));
        controller.recreate();
        app = controller.get();
        assertEquals(0, app.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_FULLSCREEN);
        assertNull(find(content(), "Play or pause"));
        assertNull(find(content(), "Next track"));
        assertNull(find(content(), "Previous track"));
        tap("Settings");
        tap("Playback controls");
        tap("Back");
        get("Play or pause");
    }

    @Test public void backAndHomeReturnFromSubpages() {
        tap("All apps");
        get("Back");
        app.onBackPressed();
        assertTrue(get("Bluetooth").performLongClick());
        get("Choose Bluetooth app");
        tap("Back");
        tap("Settings");
        tap("Equalizer app");
        get("Choose Equalizer app");
        tap("Back");
        get("Recommended apps");
        controller.newIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        get("All apps");
        app.onBackPressed();
        assertFalse(app.isFinishing());
        controller.newIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER));
        app.onBackPressed();
        assertTrue(app.isFinishing());
    }

    @Test public void systemSettingsAndHomeSelectionAreExplicit() {
        ShadowActivity shadow = Shadow.extract(app);
        assertNull(shadow.getNextStartedActivity());
        tap("Settings");
        tap("System settings");
        assertEquals(Settings.ACTION_SETTINGS, shadow.getNextStartedActivity().getAction());
        tap("Default home app");
        assertEquals(Settings.ACTION_HOME_SETTINGS, shadow.getNextStartedActivity().getAction());
    }

    @Test public void wifiShortcutDefaultsToHomeOnlyAndOpensAndroidWifiSettings() {
        ShadowActivity shadow = Shadow.extract(app);
        assertEquals("Wi-Fi", get("Wi-Fi").getContentDescription());
        tap("Bluetooth");
        assertNull(find(content(), "Wi-Fi"));
        tap("Audio player");
        assertNull(find(content(), "Wi-Fi"));
        tap("Home");
        assertNull(shadow.getNextStartedActivity());
        tap("Wi-Fi");
        assertEquals(Settings.ACTION_WIFI_SETTINGS, shadow.getNextStartedActivity().getAction());
        assertNull(shadow.getLastRequestedPermission());
        assertNoLinkEffects();
    }

    @Test public void wifiShortcutCanBeHiddenAndRestoredAcrossRestarts() {
        tap("Settings");
        tap("Wi-Fi shortcut    On");
        get("Wi-Fi shortcut    Off");
        assertFalse(prefs.getBoolean("wifiShortcut", true));
        tap("Preview home");
        assertNull(find(content(), "Wi-Fi"));
        controller.recreate();
        app = controller.get();
        assertNull(find(content(), "Wi-Fi"));
        for (String name : CONTROLS) if (!name.equals("Wi-Fi")) get(name);
        tap("Settings");
        tap("Wi-Fi shortcut    Off");
        get("Wi-Fi shortcut    On");
        assertTrue(prefs.getBoolean("wifiShortcut", false));
        tap("Back");
        get("Wi-Fi");
        controller.recreate();
        app = controller.get();
        get("Wi-Fi");
    }

    @Test public void recommendedAppsOnlyOpenTheMakersReleasesOnRequest() throws Exception {
        ShadowActivity activity=Shadow.extract(app);
        install("test.lookalike","NewPipe");
        tap("Settings");tap("Recommended apps");
        await(()->find(content(),"Get LocalSend on GitHub")!=null);
        assertNoLinkEffects();
        String[][] makers={{"NewPipe","TeamNewPipe/NewPipe"},{"Metrolist","MetrolistGroup/Metrolist"},
            {"Auxio","OxygenCobalt/Auxio"},{"LocalSend","localsend/localsend"}};
        for(String[] maker:makers){
            tap("Get "+maker[0]+" on GitHub");
            Intent browser=activity.getNextStartedActivity();
            assertEquals(Intent.ACTION_VIEW,browser.getAction());
            assertEquals("https://github.com/"+maker[1]+"/releases/latest",browser.getDataString());
            assertNull(activity.getNextStartedActivity());
        }
        assertNull(activity.getLastRequestedPermission());
        tap("Back");get("Setup & checks");
        tap("Back");get("Audio player");
    }

    private static final String GET_TERMUX="Download Termux APK from F-Droid";
    @Test public void termuxOpensOnlyOnTapAndUsesInstalledPackageOnReturn() throws Exception {
        ShadowActivity activity=Shadow.extract(app);
        install("test.lookalike","Termux");
        tap("Settings");tap("Recommended apps");
        await(()->find(content(),GET_TERMUX)!=null);
        assertNoLinkEffects();
        tap(GET_TERMUX);
        Intent link=activity.getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW,link.getAction());
        assertEquals("https://f-droid.org/repo/com.termux_1002.apk",link.getDataString());
        assertNoLinkEffects();
        controller.pause();
        ComponentName installed=install("com.termux","Terminal");
        controller.resume();
        await(()->find(content(),"Open Termux")!=null);
        assertNull(find(content(),GET_TERMUX));
        tap("Open Termux");
        assertEquals(installed,activity.getNextStartedActivity().getComponent());
        assertNoLinkEffects();
    }

    private static final String GET_EINKBRO="Download EinkBro APK from F-Droid";
    @Test public void einkBroDownloadsOnTapAndOnlyOpensItsExactLauncher() throws Exception {
        ShadowActivity activity=Shadow.extract(app);
        install("test.other.browser","EinkBro");
        tap("Settings");tap("Recommended apps");
        await(()->find(content(),GET_EINKBRO)!=null);
        get("WebView browser · F-Droid · 4.6 MiB");
        assertNoLinkEffects();
        tap(GET_EINKBRO);
        Intent download=activity.getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW,download.getAction());
        assertEquals("https://f-droid.org/repo/info.plateaukao.einkbro_160800.apk",download.getDataString());
        assertNull(download.getPackage());
        assertNoLinkEffects();

        controller.pause();
        ComponentName installed=install("info.plateaukao.einkbro","Localized browser");
        controller.resume();
        await(()->find(content(),"Open EinkBro")!=null);
        assertNull(find(content(),GET_EINKBRO));
        assertNoLinkEffects();
        tap("Open EinkBro");
        Intent open=activity.getNextStartedActivity();
        assertEquals(Intent.ACTION_MAIN,open.getAction());
        assertEquals(installed,open.getComponent());
        assertNull(activity.getLastRequestedPermission());
        assertNoLinkEffects();

        controller.pause();
        ShadowPackageManager pm=Shadow.extract(app.getPackageManager());
        pm.removeResolveInfosForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                installed.getPackageName());
        controller.resume();
        await(()->find(content(),GET_EINKBRO)!=null);
        assertNull(find(content(),"Open EinkBro"));
        assertNoLinkEffects();
    }

    private static final String MAPS_GO_LISTING="https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite";
    private static final String GET_MAPS_GO="Get Google Maps Go on Play Store";

    @Test public void mapsGoUsesPlayStoreUntilExactPackageIsInstalled() throws Exception {
        ShadowActivity activity=Shadow.extract(app);
        install("com.google.android.apps.maps","Google Maps Go");
        tap("Settings");tap("Recommended apps");
        await(()->find(content(),GET_MAPS_GO)!=null);
        get("Lightweight maps · Requires Chrome");
        assertNoLinkEffects();
        tap(GET_MAPS_GO);
        Intent store=activity.getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW,store.getAction());
        assertEquals("com.android.vending",store.getPackage());
        assertEquals(MAPS_GO_LISTING,store.getDataString());
        assertNoLinkEffects();

        controller.pause();
        ComponentName maps=install("com.google.android.apps.mapslite","Cartes");
        controller.resume();
        await(()->find(content(),"Open Google Maps Go")!=null);
        assertNull(find(content(),GET_MAPS_GO));
        assertNoLinkEffects();
        tap("Open Google Maps Go");
        Intent open=activity.getNextStartedActivity();
        assertEquals(Intent.ACTION_MAIN,open.getAction());
        assertEquals(maps,open.getComponent());
        assertNull(activity.getLastRequestedPermission());
        assertNoLinkEffects();

        controller.pause();
        ShadowPackageManager pm=Shadow.extract(app.getPackageManager());
        pm.removeResolveInfosForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                maps.getPackageName());
        controller.resume();
        await(()->find(content(),GET_MAPS_GO)!=null);
        assertNull(find(content(),"Open Google Maps Go"));
        assertNoLinkEffects();
    }

    @Test public void mapsGoUsesSameHttpsListingWithoutPlayStore() throws Exception {
        ShadowApplication application=Shadow.extract(app.getApplication());
        ShadowActivity activity=Shadow.extract(app);
        ShadowPackageManager pm=Shadow.extract(app.getPackageManager());
        ResolveInfo browser=new ResolveInfo();
        ActivityInfo info=browser.activityInfo=new ActivityInfo();
        info.applicationInfo=new ApplicationInfo();
        info.applicationInfo.packageName=info.packageName="test.browser";
        info.name="test.browser.Main";
        info.enabled=info.exported=browser.isDefault=true;
        pm.addResolveInfoForIntent(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(MAPS_GO_LISTING)),browser);
        tap("Settings");tap("Recommended apps");
        await(()->find(content(),GET_MAPS_GO)!=null);
        application.checkActivities(true);
        try{
            tap(GET_MAPS_GO);
            Intent link=activity.getNextStartedActivity();
            assertNotNull(link);
            assertEquals(Intent.ACTION_VIEW,link.getAction());
            assertNull(link.getPackage());
            assertEquals(MAPS_GO_LISTING,link.getDataString());
            assertNoLinkEffects();
        }finally{application.checkActivities(false);}
    }

    @Test public void recommendedAppsRefreshOnReturnAndOpenExactPackages() throws Exception {
        ShadowActivity activity=Shadow.extract(app);
        tap("Settings");tap("Recommended apps");
        await(()->find(content(),"Get Auxio on GitHub")!=null);
        controller.pause();
        String[][] apps={{"NewPipe","org.schabi.newpipe"},{"Metrolist","com.metrolist.music"},
            {"Auxio","org.oxycblt.auxio"},{"LocalSend","org.localsend.localsend_app"}};
        for(String[] entry:apps)install(entry[1],"Localized name");
        controller.resume();
        await(()->find(content(),"Open Auxio")!=null);
        assertNoLinkEffects();
        for(String[] entry:apps){
            assertNull(find(content(),"Get "+entry[0]+" on GitHub"));
            tap("Open "+entry[0]);
            Intent open=activity.getNextStartedActivity();
            assertEquals(Intent.ACTION_MAIN,open.getAction());
            assertEquals(new ComponentName(entry[1],entry[1]+".Main"),open.getComponent());
        }
        app.onConfigurationChanged(app.getResources().getConfiguration());
        await(()->find(content(),"Open LocalSend")!=null);
        app.onBackPressed();get("Setup & checks");
    }

    @Test public void recommendedAppsHandleMissingBrowserAndEarlyBack() throws Exception {
        ShadowApplication application=Shadow.extract(app.getApplication());
        tap("Settings");tap("Recommended apps");tap("Back");tap("Recommended apps");
        await(()->find(content(),"Get NewPipe on GitHub")!=null);
        application.checkActivities(true);
        try{
            tap(GET_MAPS_GO);
            get("No Play Store or browser.");
            assertNoLinkEffects();
            tap(GET_TERMUX);
            get("No browser. Get Termux from f-droid.org");
            assertNoLinkEffects();
            tap(GET_EINKBRO);
            get("No browser. Get EinkBro from f-droid.org");
            assertNoLinkEffects();
            tap("Get NewPipe on GitHub");
            get("No browser. Visit github.com/TeamNewPipe/NewPipe");
            assertNoLinkEffects();
        }finally{application.checkActivities(false);}
    }

    private void registerSettings(String action) {
        ShadowPackageManager pm = Shadow.extract(app.getPackageManager());
        ResolveInfo result = new ResolveInfo();
        ActivityInfo info = result.activityInfo = new ActivityInfo();
        info.applicationInfo = new ApplicationInfo();
        info.packageName = info.applicationInfo.packageName = "test.settings";
        info.name = info.packageName + ".Settings";
        info.enabled = info.exported = true;
        info.applicationInfo.flags |= ApplicationInfo.FLAG_SYSTEM;
        result.isDefault = true;
        pm.addResolveInfoForIntent(new Intent(action), result);
    }

    @Test public void defaultBrowserLeavesTheChoiceToAndroidAndFallsBackToAvailableSettings(){
        ShadowApplication application=Shadow.extract(app.getApplication());
        ShadowActivity activity=Shadow.extract(app);
        tap("Settings");
        assertNoLinkEffects();
        application.checkActivities(true);
        try{
            tap("Default browser");
            assertNoLinkEffects();
            // Leave lower-priority screens available to check the preference order.
            for(String action:new String[]{Settings.ACTION_SETTINGS,Settings.ACTION_APPLICATION_SETTINGS,
                    Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS}){
                registerSettings(action);
                tap("Default browser");
                Intent page=activity.getNextStartedActivity();
                assertEquals(action,page.getAction());
                assertNull(page.getPackage());
                assertNull(page.getData());
                assertNull(activity.getLastRequestedPermission());
                assertNoLinkEffects();
            }
        }finally{application.checkActivities(false);}
    }

    @Test public void wifiShortcutFallsBackOnStereosWithoutDedicatedSettings() {
        ShadowApplication application = Shadow.extract(app.getApplication());
        ShadowActivity shadow = Shadow.extract(app);
        application.checkActivities(true);
        try {
            tap("Wi-Fi");
            assertNull(shadow.getNextStartedActivity());
            registerSettings(Settings.ACTION_SETTINGS);
            tap("Wi-Fi");
            assertEquals(Settings.ACTION_SETTINGS, shadow.getNextStartedActivity().getAction());
            registerSettings(Settings.ACTION_WIRELESS_SETTINGS);
            tap("Wi-Fi");
            assertEquals(Settings.ACTION_WIRELESS_SETTINGS, shadow.getNextStartedActivity().getAction());
            assertNull(shadow.getNextStartedActivity());
        } finally {
            application.checkActivities(false);
        }
    }

    @Test public void mediaButtonsSendDownAndUp() {
        AudioManager manager = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        ShadowAudioManager audio = Shadow.extract(manager);
        int[] codes = {KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_NEXT};
        for (int i = 0; i < codes.length; i++) {
            audio.clearDispatchedMediaKeyEvents();
            tap(CONTROLS[3 + i]);
            List<KeyEvent> events = audio.getDispatchedMediaKeyEvents();
            assertEquals(2, events.size());
            assertEquals(KeyEvent.ACTION_DOWN, events.get(0).getAction());
            assertEquals(KeyEvent.ACTION_UP, events.get(1).getAction());
            for (KeyEvent event : events) assertEquals(codes[i], event.getKeyCode());
        }
    }

    private ComponentName install(String pkg, String label) {
        ShadowPackageManager pm = Shadow.extract(app.getPackageManager());
        ComponentName component = new ComponentName(pkg, pkg + ".Main");
        ActivityInfo info = new ActivityInfo();
        info.enabled = info.exported = true;
        info.applicationInfo = new ApplicationInfo();
        info.packageName = info.applicationInfo.packageName = pkg;
        info.name = component.getClassName();
        info.nonLocalizedLabel = label;
        ResolveInfo item = new ResolveInfo();
        item.activityInfo = info;
        item.nonLocalizedLabel = label;
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        pm.addResolveInfoForIntent(query, item);
        return component;
    }
    // Give the app's executor time to enumerate packages and post back to the main looper.
    private void await(BooleanSupplier check) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!check.getAsBoolean() && System.nanoTime() < end) {
            Thread.sleep(10);
            ShadowLooper.getShadowMainLooper().idle();
        }
        assertTrue(check.getAsBoolean());
    }
    @Test public void devicesDefaultToLiveLinksAndKeepSavedPairingsSeparate(){
        ShadowApplication grants=Shadow.extract(app.getApplication());
        grants.grantPermissions(Devices.permission());
        BluetoothManager manager=(BluetoothManager)app.getSystemService(Context.BLUETOOTH_SERVICE);
        ShadowBluetoothAdapter radio=Shadow.extract(manager.getAdapter());
        radio.setState(BluetoothAdapter.STATE_ON);
        BluetoothDevice peer=ShadowBluetoothDevice.newInstance("02:00:00:00:00:37");
        ShadowBluetoothDevice phone=Shadow.extract(peer);
        phone.setBondState(BluetoothDevice.BOND_BONDED);
        phone.setName("Test phone");
        radio.setBondedDevices(java.util.Collections.singleton(peer));
        tap("Bluetooth");
        get("Connected now");
        get("No live connection");
        assertNull(find(content(),"Test phone"));
        tap("Saved (1)");
        get("Saved devices");
        get("Test phone");
        tap("Connected (0)");
        app.sendBroadcast(new Intent(BluetoothDevice.ACTION_ACL_CONNECTED).putExtra(BluetoothDevice.EXTRA_DEVICE,peer));
        ShadowLooper.idleMainLooper();
        get("Test phone");
        tap("Saved (1)");
        get("Connected (1)");
        tap("Devices");
        get("Test phone");
        app.sendBroadcast(new Intent(BluetoothDevice.ACTION_ACL_DISCONNECTED).putExtra(BluetoothDevice.EXTRA_DEVICE,peer));
        ShadowLooper.idleMainLooper();
        get("No live connection");
        assertNull(find(content(),"Test phone"));
        get("Saved (1)");
    }
    @Test public void fullBluetoothTakesPriorityAndIsRemembered() throws Exception {
        install("test.music", "BT Music");
        ComponentName suite = install("test.calls", "Bluetooth");
        if (find(content(), "Stereo Bluetooth") == null) tap("Bluetooth");
        tap("Stereo Bluetooth");
        await(() -> prefs.contains("bt"));
        assertEquals(suite.flattenToString(), prefs.getString("bt", null));
        ShadowActivity shadow = Shadow.extract(app);
        assertEquals(suite, shadow.getNextStartedActivity().getComponent());
        if (find(content(), "Stereo Bluetooth") == null) tap("Bluetooth");
        tap("Stereo Bluetooth");
        assertEquals(suite, shadow.getNextStartedActivity().getComponent());
    }
    @Test public void bluetoothDetailsOnlyListRelevantShortcutsAndRespectSelection() throws Exception {
        ComponentName full = install("test.calls", "Bluetooth");
        ComponentName audio = install("test.music", "BT Audio");
        install("test.radio", "Radio");
        tap("Settings");
        tap("Bluetooth details");
        await(() -> find(content(), "Suggested app") != null);
        String summary = ((TextView) get("Suggested app")).getText().toString();
        assertTrue(summary.startsWith("Suggested app\n" + full.flattenToString()));
        String choices=((TextView)get("Other Bluetooth shortcuts")).getText().toString();
        assertTrue(choices.contains(audio.flattenToString()));
        assertFalse(choices.contains("test.radio"));
        assertFalse(prefs.contains("bt"));
        app.onBackPressed();
        prefs.edit().putString("bt", audio.flattenToString()).apply();
        tap("Bluetooth details");
        await(() -> find(content(), "Selected app") != null);
        summary = ((TextView) get("Selected app")).getText().toString();
        assertTrue(summary.startsWith("Selected app\n" + audio.flattenToString()));
        tap("Back");
        get("Bluetooth app");
        tap("Back");
        if (find(content(), "Stereo Bluetooth") == null) tap("Bluetooth");
        tap("Stereo Bluetooth");
        ShadowActivity shadow = Shadow.extract(app);
        assertEquals(audio, shadow.getNextStartedActivity().getComponent());
    }
    private void grantSongs(boolean allow){
        Context ctx=app.getApplicationContext();
        ShadowNotificationManager nm=Shadow.extract(ctx.getSystemService(NotificationManager.class));
        nm.setNotificationListenerAccessGranted(new ComponentName(ctx,MediaAccess.class),allow);
    }
    private ComponentName installFactory(int flags){
        return installFactory(flags,null);
    }
    private ComponentName installFactory(int flags,ActivityInfo music){
        String pkg="com.tw.bt";
        ComponentName component=new ComponentName(pkg,pkg+".ATBluetoothActivity");
        PackageInfo info=new PackageInfo();
        info.packageName=pkg;
        info.applicationInfo=new ApplicationInfo();
        info.applicationInfo.packageName=pkg;
        info.applicationInfo.enabled=true;
        info.applicationInfo.flags=flags;
        ActivityInfo factory=new ActivityInfo();
        factory.name=component.getClassName();
        factory.packageName=pkg;
        factory.applicationInfo=info.applicationInfo;
        factory.enabled=factory.exported=true;
        info.activities=new ActivityInfo[]{factory};
        if(music!=null){
            music.name=BluetoothLink.MUSIC.getClassName();
            music.applicationInfo=info.applicationInfo;
            music.packageName=pkg;
            info.activities=new ActivityInfo[]{factory,music};
        }
        ShadowPackageManager pm=Shadow.extract(app.getPackageManager());
        pm.installPackage(info);
        return component;
    }
    private Notification returnNote(){
        ShadowNotificationManager nm=Shadow.extract(app.getSystemService(NotificationManager.class));
        return nm.getNotification(ReturnShortcut.ID);
    }
    private void assertNoLinkEffects(){
        ShadowActivity activity=Shadow.extract(app);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        assertNull(activity.getNextStartedActivity());
        assertNull(returnNote());
        assertNull(audio.getLastAudioFocusRequest());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        for(Intent intent:org.robolectric.Shadows.shadowOf(app.getApplication()).getBroadcastIntents())
            assertNotEquals(BluetoothLink.ASK,intent.getAction());
    }
    private void confirmBTLink(boolean accept,boolean requestSong) throws Exception {
        ComponentName factory=installFactory(ApplicationInfo.FLAG_SYSTEM);
        prefs.edit().putString("bt",factory.flattenToString()).apply();
        grantSongs(true);
        tap("Settings");tap("Bluetooth details");
        await(()->get("Test BT link").isEnabled());
        tap("Test BT link");
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        ShadowAlertDialog shadow=Shadow.extract(dialog);
        CheckBox extra=(CheckBox)shadow.getView();
        assertFalse(extra.isChecked());
        if(requestSong)extra.performClick();
        assertNoLinkEffects();
        dialog.getButton(accept?AlertDialog.BUTTON_POSITIVE:AlertDialog.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        if(!accept)return;
        ShadowActivity activity=Shadow.extract(app);
        assertEquals(factory,activity.getNextStartedActivity().getComponent());
        Notification n=returnNote();
        assertNotNull(n);
        assertEquals(1,n.actions.length);
        assertEquals("Test Next once",n.actions[0].title.toString());
    }
    @Test public void linkRequiresSelectionAndNormalMode(){
        ComponentName factory=installFactory(ApplicationInfo.FLAG_UPDATED_SYSTEM_APP);
        tap("Settings");tap("Bluetooth details");
        assertNull(find(content(),"Test BT link"));
        prefs.edit().putString("bt",factory.flattenToString()).apply();
        tap("Refresh");
        get("Test BT link");
        tap("Stereo only    Off");
        assertNull(find(content(),"Test BT link"));
        get("Test audio");
        assertNoLinkEffects();
    }
    @Test public void userInstalledCopyDoesNotOfferBTLink(){
        prefs.edit().putString("bt",installFactory(0).flattenToString()).apply();
        tap("Settings");tap("Bluetooth details");
        assertNull(find(content(),"Test BT link"));
        assertNoLinkEffects();
    }
    @Test public void cancelLinkWithCheckboxCheckedDoesNothing() throws Exception {
        confirmBTLink(false,true);
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        get("Test BT link");
        assertNull(find(content(),"Away"));
        assertNoLinkEffects();
    }
    @Test public void linkWithoutMetadataWaitsForBothSamplesAndReturnDoesNotSkip() throws Exception {
        confirmBTLink(true,false);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        controller.pause();
        audio.setIsMusicActive(true);
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        returnNote().contentIntent.send();
        ShadowActivity activity=Shadow.extract(app);
        Intent back=activity.getNextStartedActivity();
        assertEquals(new ComponentName(app,HomeActivity.class),back.getComponent());
        assertFalse(back.hasCategory(Intent.CATEGORY_HOME));
        audio.setIsMusicActive(false);
        controller.newIntent(back).resume();
        get("Reading Android audio");
        get("Browser    Waiting for comparison");
        assertNull(returnNote());
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        assertTrue(((TextView)get("Away    Music yes")).getText().toString().contains("Back    Music no"));
        String result=((TextView)get("Browser    Not offered")).getText().toString();
        assertTrue(result.contains("Song signal    Off"));
        assertTrue(result.contains("Notification    Not tapped"));
        tap("End BT test");
        get("Test BT link");
        assertNull(find(content(),"Away"));
        assertNoLinkEffects();
    }
    @Test public void optedInLinkReportsOnlyTheExplicitNotificationSkip() throws Exception {
        confirmBTLink(true,true);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        controller.pause();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        int requests=0;
        for(Intent intent:org.robolectric.Shadows.shadowOf(app.getApplication()).getBroadcastIntents()){
            if(!BluetoothLink.ASK.equals(intent.getAction()))continue;
            assertEquals("com.tw.bt",intent.getPackage());
            requests++;
        }
        assertEquals(1,requests);
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        returnNote().actions[0].actionIntent.send();
        ShadowLooper.idleMainLooper();
        controller.resume();
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        String result=((TextView)get("Browser    Not offered")).getText().toString();
        assertTrue(result.contains("Android Next sent"));
        assertNull(returnNote());
        assertNull(audio.getLastAudioFocusRequest());
        List<KeyEvent> keys=audio.getDispatchedMediaKeyEvents();
        assertEquals(2,keys.size());
        assertEquals(KeyEvent.ACTION_DOWN,keys.get(0).getAction());
        assertEquals(KeyEvent.ACTION_UP,keys.get(1).getAction());
        for(KeyEvent key:keys)assertEquals(KeyEvent.KEYCODE_MEDIA_NEXT,key.getKeyCode());
    }
    @Test public void earlyReturnCancelsPendingMetadataAndBrowser() throws Exception {
        confirmBTLink(true,true);
        controller.pause();
        ShadowLooper.getShadowMainLooper().idleFor(3,TimeUnit.SECONDS);
        controller.resume();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        get("No reading while away");
        get("Test BT link");
        assertNull(find(content(),"Away"));
        assertNoLinkEffects();
    }
    @Test public void linkAbortsWhenFactoryActivityNeverOpens() throws Exception {
        confirmBTLink(true,true);
        // No onPause callback, even though startActivity returned successfully.
        ShadowLooper.getShadowMainLooper().idleFor(8,TimeUnit.SECONDS);
        get("Player did not open");
        get("Test BT link");
        assertNoLinkEffects();
    }
    private void startAudioCheck() throws Exception {
        ComponentName player=install("test.suite","Bluetooth");
        tap("Settings");tap("Bluetooth details");
        await(()->find(content(),"Suggested app")!=null);
        tap("Test audio");
        ShadowActivity activity=Shadow.extract(app);
        assertNull(activity.getNextStartedActivity());
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(player,activity.getNextStartedActivity().getComponent());
        controller.pause();
    }
    @Test public void comparesMusicAcrossSwitchWithoutTakingFocusOrSendingCommands() throws Exception {
        grantSongs(true);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        startAudioCheck();
        audio.setIsMusicActive(true);
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        audio.setIsMusicActive(false);
        controller.newIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        controller.resume();
        get("Reading Android audio");
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        String result=((TextView)get("Away    Music yes")).getText().toString();
        assertTrue(result.contains("Back    Music no"));
        assertTrue(result.contains("Players 0"));
        assertNull(audio.getLastAudioFocusRequest());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        assertFalse(prefs.contains("bt"));
        assertFalse(prefs.getAll().toString().contains("Away"));
        tap("Back");tap("Bluetooth details");
        assertNull(find(content(),"Away"));
    }
    @Test public void returningTooEarlyDoesNotInventABeforeSample() throws Exception {
        startAudioCheck();
        ShadowLooper.getShadowMainLooper().idleFor(5,TimeUnit.SECONDS);
        controller.resume();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        get("No reading while away");
        assertNull(find(content(),"Away"));
    }
    @Test public void rejectsExpiredAudioCheckAndClearsPendingWork() throws Exception {
        startAudioCheck();
        ShadowLooper.getShadowMainLooper().idleFor(121,TimeUnit.SECONDS);
        controller.resume();
        get("Test expired");
        assertNull(find(content(),"Away"));
    }
    @Test public void noSessionOpensDiagnosticAndChecksRefreshAccess() throws Exception {
        grantSongs(true);
        controller.pause().resume();
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        tap("Bluetooth");tap("Audio player");
        get("Use stereo player");
        tap("Bluetooth details");
        get("Test audio");
        grantSongs(false);
        tap("Refresh");
        assertTrue(((TextView)get("Android API")).getText().toString().contains("Song access   Unavailable"));
        grantSongs(true);
        controller.pause().resume();
        assertTrue(((TextView)get("Android API")).getText().toString().contains("Song access   On"));
        tap("Back");tap("Setup & checks");
        get("Song access    ✓");
        grantSongs(false);tap("Refresh");
        assertNull(find(content(),"Song access    ✓"));
        assertNull(audio.getLastAudioFocusRequest());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void stereoOnlySurvivesHomeAndRevertsWithoutOverwritingPreferences() throws Exception {
        ComponentName stock=install("test.suite","Bluetooth");
        prefs.edit().putString("bt",stock.flattenToString()).putBoolean("slide",true)
                .putBoolean("transport",true).apply();
        grantSongs(true);
        tap("Settings");tap("Bluetooth details");tap("Stereo only    Off");
        get("Stereo only    On");
        assertTrue(((TextView)get("Android API")).getText().toString().contains("Player monitoring off"));
        tap("Back");tap("Preview home");
        ShadowActivity activity=Shadow.extract(app);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        ShadowLooper.getShadowMainLooper().idleFor(20,TimeUnit.SECONDS);
        assertNull(find(content(),"Play or pause"));
        assertNull(find(content(),"Devices"));
        assertNull(activity.getNextStartedActivity());
        for(String label:new String[]{"Bluetooth","Audio player"}){
            tap(label);
            assertNull(activity.getNextStartedActivity());
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
            ShadowLooper.idleMainLooper();
            assertTrue(prefs.getBoolean("stereoOnly",false));
            assertEquals(stock,activity.getNextStartedActivity().getComponent());
            controller.pause().newIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)).resume();
            assertNull(find(content(),"Play or pause"));
            assertNull(activity.getNextStartedActivity());
        }
        assertNull(audio.getLastAudioFocusRequest());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        tap("Settings");tap("Bluetooth details");tap("Stereo only    On");
        get("Stereo only    Off");
        assertTrue(((TextView)get("Android API")).getText().toString().contains("Song access   On"));
        tap("Back");tap("Back");
        get("Play or pause");
        tap("Bluetooth");get("Devices");
        assertTrue(prefs.getBoolean("slide",false));
        assertTrue(prefs.getBoolean("transport",false));
    }
    @Test public void cancelKeepsStereoOnlyAndUseQuietDriveRestoresEitherTab(){
        ShadowActivity activity=Shadow.extract(app);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        for(String label:new String[]{"Bluetooth","Audio player"}){
            prefs.edit().putBoolean("stereoOnly",true).apply();
            app.showHome();
            tap(label);
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            ShadowLooper.idleMainLooper();
            assertTrue(prefs.getBoolean("stereoOnly",false));
            assertNull(activity.getNextStartedActivity());
            tap(label);
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            ShadowLooper.idleMainLooper();
            assertFalse(prefs.getBoolean("stereoOnly",true));
            get("Bluetooth".equals(label)?"Devices":"Stereo Bluetooth");
            assertNull(activity.getNextStartedActivity());
        }
        assertNull(audio.getLastAudioFocusRequest());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void themeCheckCanRefreshAndReturnWithoutLaunchingAnApp() throws Exception {
        tap("Settings");tap("Theme check");
        await(()->find(content(),"Theme unavailable")!=null);
        tap("Refresh");
        await(()->find(content(),"Theme unavailable")!=null);
        tap("Refresh");
        app.onBackPressed();
        ShadowLooper.idleMainLooper();
        get("Setup & checks");
        assertNull(find(content(),"Theme unavailable"));
        ShadowActivity activity=Shadow.extract(app);
        assertNull(activity.getNextStartedActivity());
    }
    @Test public void audioCheckCanceledByOwnerDoesNotLaunchAnApp() throws Exception {
        install("test.suite","Bluetooth");
        tap("Settings");tap("Bluetooth details");
        await(()->find(content(),"Suggested app")!=null);
        tap("Test audio");
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        controller.pause();
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        controller.resume();
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        assertNull(find(content(),"Away"));
        ShadowActivity shadow=Shadow.extract(app);
        assertNull(shadow.getNextStartedActivity());
    }
    @Test public void silentReturnIsExplicitShortLivedAndClearsOnResume() throws Exception {
        NotificationManager manager=app.getSystemService(NotificationManager.class);
        ShadowNotificationManager notifications=Shadow.extract(manager);
        assertNull(notifications.getNotification(ReturnShortcut.ID));
        startAudioCheck();
        Notification n=notifications.getNotification(ReturnShortcut.ID);
        assertNotNull(n);
        assertEquals("Return to Quiet Drive",n.extras.getCharSequence(Notification.EXTRA_TITLE));
        assertEquals(120000,n.getTimeoutAfter());
        assertEquals(Notification.VISIBILITY_SECRET,n.visibility);
        assertTrue((n.flags&Notification.FLAG_LOCAL_ONLY)!=0);
        assertTrue((n.flags&Notification.FLAG_AUTO_CANCEL)!=0);
        NotificationChannel channel=manager.getNotificationChannel(n.getChannelId());
        assertNull(channel.getSound());
        assertFalse(channel.shouldVibrate());
        assertEquals(NotificationManager.IMPORTANCE_LOW,channel.getImportance());
        ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
        n.contentIntent.send();
        ShadowActivity shadow=Shadow.extract(app);
        Intent intent=shadow.getNextStartedActivity();
        assertEquals(new ComponentName(app,HomeActivity.class),intent.getComponent());
        assertFalse(intent.hasCategory(Intent.CATEGORY_HOME));
        controller.newIntent(intent).resume();
        assertNull(notifications.getNotification(ReturnShortcut.ID));
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        get("Away    Music");
    }
    @Test public void disabledNotificationsDoNotBlockBluetoothLaunch() throws Exception {
        ShadowNotificationManager notifications=Shadow.extract(app.getSystemService(NotificationManager.class));
        notifications.setNotificationsEnabled(false);
        try{
            startAudioCheck();
            assertNull(notifications.getNotification(ReturnShortcut.ID));
            controller.resume();
            get("No reading while away");
        }finally{notifications.setNotificationsEnabled(true);}
    }
    @Test public void musicShortcutStillWorksWithoutAPhoneSuite() throws Exception {
        ComponentName music = install("test.music", "BT Music");
        if (find(content(), "Stereo Bluetooth") == null) tap("Bluetooth");
        tap("Stereo Bluetooth");
        await(() -> prefs.contains("bt"));
        assertEquals(music.flattenToString(), prefs.getString("bt", null));
        ShadowNotificationManager notifications=Shadow.extract(app.getSystemService(NotificationManager.class));
        Notification shortcut=notifications.getNotification(ReturnShortcut.ID);
        assertNotNull(shortcut);
        assertTrue(shortcut.actions==null||shortcut.actions.length==0);
    }

    private void confirm(int which){
        ShadowAlertDialog.getLatestAlertDialog().getButton(which).performClick();
        ShadowLooper.idleMainLooper();
    }
    private ComponentName selectSystemPlayer(){
        ComponentName factory=installFactory(ApplicationInfo.FLAG_SYSTEM);
        prefs.edit().putString("bt",factory.flattenToString()).apply();
        return factory;
    }
    @Test public void notificationKeepsCurrentTabAndOriginalHomeRoleWithoutControllingAudio() throws Exception {
        ComponentName factory=selectSystemPlayer();
        ShadowActivity activity=Shadow.extract(app);
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        for(String label:new String[]{"Bluetooth","Audio player"}){
            tap(label);
            tap("Stereo Bluetooth");
            Intent launch=activity.getNextStartedActivity();
            assertEquals(factory,launch.getComponent());
            assertTrue((launch.getFlags()&Intent.FLAG_ACTIVITY_NEW_TASK)!=0);
            controller.pause();
            Notification n=returnNote();
            assertNotNull(n);
            assertTrue(n.actions==null||n.actions.length==0);
            n.contentIntent.send();
            Intent back=activity.getNextStartedActivity();
            assertEquals(ReturnShortcut.RETURN,back.getAction());
            controller.newIntent(back).resume();
            assertNull(returnNote());
            assertTrue(app.getIntent().hasCategory(Intent.CATEGORY_HOME));
            get(label.equals("Bluetooth")?"Devices":"Play / pause");
            assertNull(activity.getNextStartedActivity());
            assertNull(audio.getLastAudioFocusRequest());
            assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
            app.onBackPressed();
            app.onBackPressed();
            assertFalse(app.isFinishing());
        }
    }
    @Test public void drawerReturnIsScopedToSelectedBluetoothApp() throws Exception {
        ComponentName factory=install("test.suite","Bluetooth");
        prefs.edit().putString("bt",factory.flattenToString()).apply();
        tap("All apps");
        GridView grid=appGrid(1);
        assertTrue(grid.performItemClick(grid.getAdapter().getView(0,null,grid),0,0));
        assertNotNull(returnNote());
        assertTrue(returnNote().actions==null||returnNote().actions.length==0);
        controller.pause().resume();
        assertNull(returnNote());
    }
    @Test public void disabledShadeStillLetsOrdinaryMusicShortcutOpen(){
        ComponentName factory=selectSystemPlayer();
        ShadowNotificationManager nm=Shadow.extract(app.getSystemService(NotificationManager.class));
        nm.setNotificationsEnabled(false);
        try{
            tap("Audio player");
            tap("Stereo Bluetooth");
            ShadowActivity activity=Shadow.extract(app);
            assertEquals(factory,activity.getNextStartedActivity().getComponent());
            assertNull(returnNote());
        }finally{nm.setNotificationsEnabled(true);}
    }
    @Test public void liveModeIsExplicitDisplaysChangingTitlesAndKeepsReportsSeparate() throws Exception {
        selectSystemPlayer();
        tap("Audio player");
        tap("Link Bluetooth");confirm(AlertDialog.BUTTON_NEGATIVE);
        assertFalse(app.livePlayer());
        assertFalse(prefs.contains("btPlayer"));
        tap("Link Bluetooth");confirm(AlertDialog.BUTTON_POSITIVE);
        assertTrue(app.livePlayer());
        get("Request title");
        get("Bluetooth details");
        assertNoLinkEffects();
        app.sendBroadcast(new Intent(BluetoothLink.REPLY).putExtra("musicTitle","First song").putExtra("musicArtist","First artist"));
        ShadowLooper.idleMainLooper();
        get("First song");get("First artist");get("Stereo report  ·  No controls");
        app.sendBroadcast(new Intent(BluetoothLink.REPLY).putExtra("musicTitle","Second song"));
        ShadowLooper.idleMainLooper();
        get("Second song");
        assertNull(find(content(),"First artist"));
        tap("Next");
        assertNoLinkEffects();
        tap("Bluetooth");
        app.sendBroadcast(new Intent(BluetoothLink.CONNECTED).putExtra("name","Example phone"));
        ShadowLooper.idleMainLooper();
        get("Stereo report (unverified)  ·  Example phone");
        get("Connected now");
        assertFalse(prefs.getAll().toString().contains("Example phone"));
        assertFalse(prefs.getAll().toString().contains("Second song"));
        controller.pause();
        assertNull(find(content(),"Stereo report (unverified)  ·  Example phone"));
        controller.resume();
        tap("Audio player");
        controller.pause();
        assertFalse(app.livePlayer());
        controller.resume();
        assertTrue(app.livePlayer());
        assertEquals("",app.stereoReport());
        assertNull(find(content(),"Second song"));
        assertNoLinkEffects();
        tap("Bluetooth details");
        tap("BT player    On");
        get("BT player    Off");
        assertFalse(app.livePlayer());
        assertFalse(prefs.contains("btPlayer"));
        controller.pause().resume();
        assertFalse(app.livePlayer());
    }
    @Test public void unverifiedTitleRequestStillWarnsAndNeverRepeatsOnResume(){
        selectSystemPlayer();
        tap("Audio player");tap("Link Bluetooth");confirm(AlertDialog.BUTTON_POSITIVE);
        tap("Request title");
        AlertDialog warning=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(warning.isShowing());
        assertEquals("Request once",warning.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        assertEquals("Cancel",warning.getButton(AlertDialog.BUTTON_NEGATIVE).getText().toString());
        View extra=warning.getButton(AlertDialog.BUTTON_NEUTRAL);
        assertTrue(extra==null||extra.getVisibility()!=View.VISIBLE);
        confirm(AlertDialog.BUTTON_NEGATIVE);
        assertNoLinkEffects();
        tap("Request title");confirm(AlertDialog.BUTTON_POSITIVE);
        controller.pause().resume();
        ShadowLooper.getShadowMainLooper().idleFor(35,TimeUnit.SECONDS);
        int requests=0;
        for(Intent signal:org.robolectric.Shadows.shadowOf(app.getApplication()).getBroadcastIntents()){
            if(!BluetoothLink.ASK.equals(signal.getAction()))continue;
            assertEquals(BluetoothLink.FACTORY,signal.getPackage());
            requests++;
        }
        assertEquals(1,requests);
        assertTrue(app.livePlayer());
        tap("Bluetooth details");tap("Stereo only    Off");
        assertFalse(app.livePlayer());
        assertFalse(prefs.contains("btPlayer"));
        tap("Stereo only    On");
        assertFalse(app.livePlayer());
    }
    @Test public void temporaryTestsSuspendLiveModeAndRestoreItWithoutSongRequests() throws Exception {
        selectSystemPlayer();
        tap("Settings");tap("Bluetooth details");
        tap("BT player    Off");confirm(AlertDialog.BUTTON_POSITIVE);
        get("BT player    On");
        for(String test:new String[]{"Test audio","Test BT link"}){
            await(()->get(test).isEnabled());
            tap(test);confirm(AlertDialog.BUTTON_POSITIVE);
            assertFalse(app.livePlayer());
            ShadowActivity activity=Shadow.extract(app);
            assertNotNull(activity.getNextStartedActivity());
            controller.pause();
            ShadowLooper.getShadowMainLooper().idleFor(15,TimeUnit.SECONDS);
            controller.resume();
            assertFalse(app.livePlayer());
            ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
            assertTrue(((TextView)get("Away    Music")).getText().toString().contains("Android readings only."));
            if(test.equals("Test BT link")){
                assertTrue(app.testingPlayer());
                assertFalse(app.livePlayer());
                tap("End BT test");
            }
            assertTrue(app.livePlayer());
            get("BT player    On");
            assertNoLinkEffects();
        }
    }
    @Test public void savedPlayerReturnsWhenTestExpiresDuringBackSample() throws Exception {
        selectSystemPlayer();
        tap("Settings");tap("Bluetooth details");
        tap("BT player    Off");confirm(AlertDialog.BUTTON_POSITIVE);
        await(()->get("Test BT link").isEnabled());
        tap("Test BT link");confirm(AlertDialog.BUTTON_POSITIVE);
        ShadowActivity activity=Shadow.extract(app);
        assertNotNull(activity.getNextStartedActivity());
        controller.pause();
        ShadowLooper.getShadowMainLooper().idleFor(119,TimeUnit.SECONDS);
        controller.resume();
        assertTrue(app.testingPlayer());
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        get("Away    Music");
        get("BT player    On");
        assertTrue(app.livePlayer());
        assertNoLinkEffects();
    }
    @Test public void dedicatedMusicIsOnlyUsedOnExplicitTapFromLinkedAudio(){
        ActivityInfo music=new ActivityInfo();
        music.enabled=music.exported=true;
        ComponentName factory=installFactory(ApplicationInfo.FLAG_SYSTEM,music);
        prefs.edit().putString("bt",factory.flattenToString()).apply();
        assertTrue(BluetoothLink.musicAvailable(app));
        ShadowActivity activity=Shadow.extract(app);
        tap("Audio player");
        tap("Stereo Bluetooth");
        assertEquals(factory,activity.getNextStartedActivity().getComponent());
        controller.pause().resume();
        tap("Link Bluetooth");confirm(AlertDialog.BUTTON_POSITIVE);
        assertNoLinkEffects();
        tap("Stereo Bluetooth");
        assertEquals(BluetoothLink.MUSIC,activity.getNextStartedActivity().getComponent());
        assertNotNull(returnNote());
        assertEquals(factory.flattenToString(),prefs.getString("bt",null));
        controller.pause().resume();
        tap("Bluetooth");tap("Stereo Bluetooth");
        assertEquals(factory,activity.getNextStartedActivity().getComponent());
        controller.pause().resume();
        assertNoLinkEffects();
    }
    @Test public void inaccessibleMusicScreenAlwaysLeavesPairingAvailable(){
        ShadowActivity activity=Shadow.extract(app);
        for(int mode=0;mode<4;mode++){
            ActivityInfo music=new ActivityInfo();
            music.exported=mode!=1;
            music.enabled=mode!=2;
            if(mode==3)music.permission="test.permission.FACTORY";
            ComponentName factory=installFactory(ApplicationInfo.FLAG_SYSTEM,mode==0?null:music);
            prefs.edit().putString("bt",factory.flattenToString()).apply();
            tap("Audio player");
            if(!app.livePlayer()){tap("Link Bluetooth");confirm(AlertDialog.BUTTON_POSITIVE);}
            assertFalse(BluetoothLink.musicAvailable(app));
            tap("Stereo Bluetooth");
            assertEquals(factory,activity.getNextStartedActivity().getComponent());
            assertEquals(factory.flattenToString(),prefs.getString("bt",null));
            controller.pause().resume();
            assertNoLinkEffects();
        }
    }
    @Test public void linkedAudioButtonsFitStereoWindows(){
        selectSystemPlayer();
        tap("Audio player");tap("Link Bluetooth");confirm(AlertDialog.BUTTON_POSITIVE);
        ViewGroup panel=(ViewGroup)content().getChildAt(0);
        for(int[] size:new int[][]{{800,480},{1024,552},{1024,600}}){
            int w=size[0],h=size[1];
            panel.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            panel.layout(0,0,w,h);
            Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            panel.draw(new Canvas(image));image.recycle();
            List<Rect> targets=new ArrayList<>();
            for(String name:new String[]{"Previous","Play / pause","Next","Stereo Bluetooth","Request title","Equalizer","Bluetooth details"}){
                View button=get(name);
                assertTrue(name,button.isShown()&&button.isClickable()&&button.isEnabled());
                // Hit bounds live in the parent. The label can scroll inside the button.
                Rect rect=new Rect();
                button.getHitRect(rect);
                panel.offsetDescendantRectToMyCoords((View)button.getParent(),rect);
                assertTrue(name+" "+rect,new Rect(0,0,w,h).contains(rect));
                assertTrue(name+" "+rect,rect.width()>=48&&rect.height()>=48);
                for(Rect other:targets)assertFalse(name,Rect.intersects(other,rect));
                targets.add(rect);
            }
        }
    }
    @Test public void liveModeIgnoresThirdPartyReplacementAndChangedSelection(){
        selectSystemPlayer();
        tap("Audio player");tap("Link Bluetooth");confirm(AlertDialog.BUTTON_POSITIVE);
        assertTrue(app.livePlayer());
        controller.pause();
        installFactory(0);
        controller.resume();
        assertFalse(app.livePlayer());
        controller.pause();
        prefs.edit().putString("bt","example.other/.Home").apply();
        controller.resume();
        assertFalse(app.livePlayer());
        assertNoLinkEffects();
    }
    private GridView appGrid(int count) throws InterruptedException {
        ViewGroup screen = (ViewGroup) content().getChildAt(0);
        GridView grid = (GridView) screen.getChildAt(1);
        await(() -> grid.getAdapter() != null);
        assertEquals(count, grid.getCount());
        return grid;
    }

    private void longPressItem(GridView grid,int index){
        View row=grid.getAdapter().getView(index,null,grid);
        assertTrue(grid.getOnItemLongClickListener().onItemLongClick(grid,row,index,index));
    }
    @Test public void pinnedAppsKeepOrderAndLaunchOnlyOnTap() throws Exception {
        install("test.aux","AUX");
        install("test.maps","Maps");
        ComponentName radio=install("test.radio","Radio");
        tap("All apps");
        GridView grid=appGrid(3);
        longPressItem(grid,2);
        longPressItem(grid,2);
        assertEquals("Radio",((Apps.Item)grid.getItemAtPosition(0)).label);
        assertEquals("Maps",((Apps.Item)grid.getItemAtPosition(1)).label);
        get("Pinned apps    2/3");
        ShadowActivity shadow=Shadow.extract(app);
        assertNull(shadow.getNextStartedActivity());
        tap("Back");
        assertTrue(get("All apps").performLongClick());
        grid=appGrid(2);
        assertTrue(grid.performItemClick(grid.getAdapter().getView(0,null,grid),0,0));
        assertEquals(radio,shadow.getNextStartedActivity().getComponent());
        assertFalse(prefs.contains("bt")||prefs.contains("eq"));
        longPressItem(grid,0);
        assertEquals(1,grid.getCount());
        assertEquals("Maps",((Apps.Item)grid.getItemAtPosition(0)).label);
        tap("All apps");appGrid(3);
        get("Pinned apps    1/3");
    }
    @Test public void settingsOpensTheSamePinsAndReturnsToSettings() throws Exception {
        tap("Settings");tap("Pinned apps");appGrid(0);
        tap("All apps");appGrid(0);
        tap("Back");get("Stereo lab");get("Check for updates");
    }
    @Test public void pinnedDrawerLimitsAndIgnoresUnavailableApps() throws Exception {
        prefs.edit().putString("drawerPin0","missing/.Main").apply();
        install("test.aux","AUX");install("test.maps","Maps");
        install("test.radio","Radio");install("test.music","Music");
        tap("All apps");GridView grid=appGrid(4);
        get("Pinned apps    0/3");
        for(int i=0;i<4;i++)longPressItem(grid,i);
        assertFalse(prefs.contains("drawerPin3"));
        tap("Pinned apps    3/3");
        grid=appGrid(3);
        assertEquals("AUX",((Apps.Item)grid.getItemAtPosition(0)).label);
        for(int i=0;i<3;i++)longPressItem(grid,0);
        assertEquals(0,grid.getCount());
        get("No pinned apps");
        tap("All apps");appGrid(4);
        get("Pinned apps    0/3");
        ShadowActivity shadow=Shadow.extract(app);
        assertNull(shadow.getNextStartedActivity());
    }

    @Test public void allAppsOpensStockAppWithoutChangingShortcuts() throws Exception {
        ComponentName radio = install("test.radio", "Radio");
        tap("All apps");
        GridView grid = appGrid(1);
        View row = grid.getAdapter().getView(0, null, grid);
        assertEquals("Radio", ((TextView) row).getText().toString());
        assertTrue(grid.performItemClick(row, 0, 0));
        ShadowActivity shadow = Shadow.extract(app);
        assertEquals(radio, shadow.getNextStartedActivity().getComponent());
        assertNull(returnNote());
        assertFalse(prefs.contains("eq") || prefs.contains("bt"));
    }

    @Test public void ambiguousEqualizerRequiresSelection() throws Exception {
        install("test.audio", "EQ");
        ComponentName eq = install("test.dsp", "Equalizer");
        tap("Equalizer");
        await(() -> find(content(), "Choose Equalizer app") != null);
        assertFalse(prefs.contains("eq"));
        ShadowActivity shadow = Shadow.extract(app);
        assertNull(shadow.getNextStartedActivity());
        GridView grid = appGrid(2);
        for (int i = 0; i < grid.getCount(); i++) {
            View row = grid.getAdapter().getView(i, null, grid);
            if ("Equalizer".contentEquals(((TextView) row).getText())) {
                assertTrue(grid.performItemClick(row, i, i));
                break;
            }
        }
        assertEquals(eq.flattenToString(), prefs.getString("eq", null));
        tap("Equalizer");
        assertEquals(eq, shadow.getNextStartedActivity().getComponent());
    }

    @Test public void threeTabsAndPhoneMenu() {
        tap("Bluetooth");
        get("Devices");
        get("Stereo Bluetooth");
        tap("Contacts");
        get("Find someone to call");
        tap("Back");
        tap("Recents");
        get("See your recent calls");
        app.onBackPressed();
        tap("Dial pad");
        get("Dial pad");
        app.onBackPressed();
        tap("Audio player");
        get("Next");
        get("Previous");
        tap("Home");
        get("All apps");
    }

    @Test public void optionalPlayerAndSwitchSettings() {
        tap("Settings");
        tap("Automatic slide");
        tap("Show car");
        tap("Back");
        assertTrue(prefs.getBoolean("slide",false));
        assertFalse(prefs.getBoolean("car",true));
        tap("Audio player");
        app.onBackPressed();
        get("All apps");
    }

    @Test public void touchingThePictureCancelsThePendingBluetoothSlide() {
        tap("Settings");
        tap("Automatic slide");
        tap("Preview home");
        ShadowLooper.getShadowMainLooper().idleFor(2,TimeUnit.SECONDS);
        long now=android.os.SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}) {
            MotionEvent event=MotionEvent.obtain(now,now,action,700,300,0);
            try {app.dispatchTouchEvent(event);}
            finally {event.recycle();}
        }
        ShadowLooper.getShadowMainLooper().idleFor(8,TimeUnit.SECONDS);
        get("All apps");
        assertNull(find(content(),"Stereo Bluetooth"));
    }

    @Test public void automaticSlideOnceThenManualHomeStays() {
        tap("Settings");
        tap("Preview home");
        ShadowLooper.getShadowMainLooper().idleFor(20,TimeUnit.SECONDS);
        get("All apps");
        tap("Settings");
        tap("Automatic slide");
        tap("Preview home");
        ShadowLooper.getShadowMainLooper().idleFor(8,TimeUnit.SECONDS);
        get("All apps");
        ShadowLooper.getShadowMainLooper().idleFor(1,TimeUnit.SECONDS);
        get("Stereo Bluetooth");
        get("Devices");
        tap("Home");
        ShadowLooper.getShadowMainLooper().idleFor(12,TimeUnit.SECONDS);
        get("All apps");
        tap("Settings");
        tap("Automatic slide");
        tap("Preview home");
        ShadowLooper.getShadowMainLooper().idleFor(12,TimeUnit.SECONDS);
        get("All apps");
    }
}
