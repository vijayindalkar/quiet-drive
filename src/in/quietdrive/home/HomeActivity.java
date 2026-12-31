package in.quietdrive.home;

import android.app.Activity;
import android.media.AudioManager;
import android.media.session.PlaybackState;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.FrameLayout;
import android.view.MotionEvent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import in.quietdrive.home.ThemeRotation.Interval;
import static in.quietdrive.home.Dashboard.*;

public final class HomeActivity extends Activity {
    private static final int LAB=-15, LAB_NEARBY=5404, CHOOSE_SOUND=5405;
    private boolean importingSound;
    private StereoLab lab;
    private ReturnButton returnButton;
    private int labTab;
    private boolean labFromPlayer;
    private static final int SHUFFLE=-14, THEME_CHECK=-13, RECOMMENDED=-12, UPDATES=-11, CHECKS=-10, GARAGE=-9, SPEED=-8, SPEED_PERMISSION=5403;
    private static final String OBD_ADDRESS="obdAddress";
    private static final int PHONE=-7, PLAYER_PAGE=-6, BT_PAGE=-5, DETAILS=-4, HOME=-3, PREFS=-2, DRAWER=-1;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private int page=HOME,previous=HOME,generation;
    private SharedPreferences prefs;
    Palette palette;
    private DashboardView dashboard;
    private float unit;
    Typeface body,headline;
    private int span;
    private boolean active;
    private boolean returnPosted;
    private Playback playback;
    private AudioCheck audioCheck;
    private BluetoothLink link;
    private Devices devices;
    private static final String BT_PLAYER="btPlayer";
    private static final String AUTO_TITLES="autoTitlePlayer";
    // Older builds only saved an explicit On. Keep Off distinct from a first run.
    private static final String MANUAL_TITLES="manualTitles";
    private static final String REFRESH_SKIP="refreshAfterSkip";
    private Button sourceButton,requestButton,autoButton,skipButton;
    private Button linkButton;
    private TextView linkStatus;
    private TextView playerDetails;
    private Stereo stereo;
    private PhoneBook phone;
    private ObdSpeed speed;
    private int speedValue;
    private String speedStatus;
    private ThemeRotation rotation;
    private boolean touching;
    private UpdatePanel updates;
    private interface Received { void ready(List<Apps.Item> apps); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs=getSharedPreferences("quiet",MODE_PRIVATE);
        applyTheme(savedTheme());
        body=DashboardView.Drawing.font(this,"Manrope",Typeface.DEFAULT_BOLD);
        headline=Typeface.SERIF;
        sizes();
        playback=new Playback(this,this::audioChanged);
        link=new BluetoothLink(this,playback,this::audioChanged);
        devices=new Devices(this,null);
        returnButton=new ReturnButton(this);
        if(labBuild()&&Intent.ACTION_MAIN.equals(getIntent().getAction())){
            String target=FactoryMusic.PLAYER_ID;
            if(!prefs.contains("bt")&&FactoryMusic.candidate(this,target))
                prefs.edit().putString("bt",target).apply();
            stereoLab(0);
        }else{
            home(saved==null&&!ReturnShortcut.RETURN_HOME.equals(getIntent().getAction()));
            if(!labBuild()&&prefs.getAll().isEmpty())checkFirstPlayer();
        }
    }
    // On a clean installation, match the factory player by its actual APK.
    // Preserve a previous selection, an explicit unlink and any setup in progress.
    private void checkFirstPlayer(){
        String target=FactoryMusic.PLAYER_ID;
        if(!FactoryMusic.candidate(this,target))return;
        worker.execute(()->{
            FactoryMusic verified=FactoryMusic.verify(getApplicationContext(),target);
            if(verified==null)return;
            runOnUiThread(()->{
                if(!active||isFinishing()||isDestroyed()||link.running()||!prefs.getAll().isEmpty()
                        ||(page!=HOME&&page!=PLAYER_PAGE)||!verified.current())return;
                prefs.edit().putString("bt",target).putString("btLabel","Bluetooth")
                        .putString(BT_PLAYER,target).apply();
                link.startVerified(verified);
                if(page==PLAYER_PAGE)tab(PLAYER,false);
            });
        });
    }
    private void sizes() {
        int w=getResources().getDisplayMetrics().widthPixels;
        int h=getResources().getDisplayMetrics().heightPixels;
        unit=Math.max(.55f,Math.min(w/700f,h/465f));
        span=w>1.28f*h?2:1;
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // Returning is navigation only. Keep the original Home role and current
        // dashboard tab. Never issue a command or claim audio focus on resume.
        if(ReturnShortcut.RETURN.equals(i.getAction()))return;
        if(!ReturnShortcut.RETURN_HOME.equals(i.getAction()))setIntent(i);
        if(audioCheck!=null&&audioCheck.pending())return;
        if(labBuild()&&Intent.ACTION_MAIN.equals(i.getAction())){stereoLab(0);return;}
        if(page!=HOME)showHome();
    }
    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        sizes();
        if(page==LAB)stereoLab(labTab);
        else if(page==CHECKS)checks();
        else if(page==PREFS)settings();
        else if(page==RECOMMENDED)recommended();
        else if(page==SHUFFLE)shuffleSettings();
        else if(page==THEME_CHECK)themeCheck();
        else if(page==DETAILS){if(audioCheck==null||!audioCheck.pending())bluetoothDetails();}
        else if(page==GARAGE)themes();
        else if(page==SPEED)speedSettings();
        else if(page!=HOME&&page!=UPDATES)showHome();
    }
    @Override protected void onResume(){
        super.onResume();active=true;
        returnButton.close();
        if(returnPosted){ReturnShortcut.clear(this);returnPosted=false;}
        syncPlayer();
        if(audioCheck!=null)audioCheck.resume();
        devices.start();
        if(stereo!=null)stereo.resume();
        if(phone!=null)phone.resume();
        if(updates!=null)updates.resume();
        if(page==LAB&&lab!=null)lab.resume();
        else if(page==SPEED)speedSettings();
        else if(page==CHECKS)checks();
        else if(page==RECOMMENDED)recommended();
        else startSpeed();
        if(dashboard!=null)dashboard.resume();
        audioChanged();
        scheduleRotation();
    }
    @Override protected void onPause(){
        active=false;
        touching=false;
        scheduleRotation();
        if(lab!=null)lab.pause();
        if(audioCheck!=null)audioCheck.pause();
        if(audioCheck==null||!audioCheck.pending())link.stop();
        if(updates!=null)updates.pause();
        if(dashboard!=null)dashboard.settle();
        stopPanels();
        devices.stop();
        playback.stop();
        super.onPause();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(dashboard!=null&&action==MotionEvent.ACTION_DOWN)dashboard.cancelAutomatic();
        if(rotation!=null&&(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)){
            touching=action==MotionEvent.ACTION_DOWN;
            scheduleRotation();
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        syncTitles();
        if(!focus){
            touching=false;
            if(dashboard!=null)dashboard.stopEntry();
        }
        scheduleRotation();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(dashboard!=null&&e.getAction()==KeyEvent.ACTION_DOWN)dashboard.cancelAutomatic();
        return super.dispatchKeyEvent(e);
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] grants) {
        super.onRequestPermissionsResult(code,names,grants);
        if(!active)return;
        if((code==5400||code==5401)&&phone!=null)phone.resume();
        if(code==5402&&stereo!=null)stereo.permissionsChanged();
        if(code==SPEED_PERMISSION&&page==SPEED)speedSettings();
        if(code==LAB_NEARBY&&page==LAB)stereoLab(1);
    }
    private void stopPanels(){
        if(speed!=null){
            speed.stop();
            if(page==HOME&&dashboard!=null)dashboard.speed(true,-1,"Disconnected");
        }
        if(phone!=null)phone.stop();
        if(stereo!=null)stereo.stop();
    }
    private void leave(){leave(false);}
    private void leave(boolean stayingInDetails){
        if(lab!=null){lab.pause();lab=null;}
        if(audioCheck!=null){audioCheck.cancel();audioCheck=null;}
        // A completed comparison stays ready for inspection on Refresh. On exit
        // it must release the saved player's slot before restorePlayer verifies it.
        boolean endTest=!stayingInDetails&&link.testing()&&prefs.contains(BT_PLAYER);
        if(endTest||(link.running()&&!link.ready()))link.stop();
        linkButton=sourceButton=requestButton=autoButton=skipButton=null;linkStatus=null;playerDetails=null;
        if(active)restorePlayer();
        if(updates!=null){updates.pause();updates=null;}
        if(dashboard!=null)dashboard.settle();
        stopPanels();
        if(rotation!=null)rotation.ready(false);
        speedStatus=null;
        phone=null;stereo=null;dashboard=null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        generation++;
    }
    @Override protected void onDestroy(){active=false;returnButton.close();devices.stop();link.stop();if(returnPosted)ReturnShortcut.clear(this);leave();worker.shutdownNow();super.onDestroy();}
    @Override public void onBackPressed(){
        if(page==HOME&&dashboard!=null&&(dashboard.stopRace()||dashboard.stopEntry()))return;
        if(page==LAB){
            if(labBuild())showHome();
            else if(labFromPlayer)tab(PLAYER,false);
            else settings();
            return;
        }
        if((page==BLUETOOTH||page==DRAWER||page==EQUALIZER)&&previous==LAB){stereoLab(labTab);return;}
        if(page==DETAILS||page==SPEED||page==CHECKS||page==UPDATES||page==RECOMMENDED||page==THEME_CHECK||page==SHUFFLE||(page==DRAWER&&previous==PREFS))settings();
        else if((page==BLUETOOTH||page==EQUALIZER)&&previous==CHECKS)checks();
        else if(page==GARAGE&&previous==PLAYER_PAGE)tab(PLAYER,false);
        else if(page==GARAGE&&previous==BT_PAGE)tab(BLUETOOTH,false);
        else if(page==PHONE)tab(BLUETOOTH,false);
        else if(page==PREFS||page==DRAWER||page==BT_PAGE||page==PLAYER_PAGE)showHome();
        else if(page!=HOME){if(previous==PREFS)settings();else showHome();}
        else if(!getIntent().hasCategory(Intent.CATEGORY_HOME))finish();
    }
    @SuppressWarnings("deprecation")
    private void applyTheme(Palette theme) {
        palette=theme;
        android.view.Window window=getWindow();
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(palette.base));
        window.setStatusBarColor(palette.base);
        int flags=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if(android.os.Build.VERSION.SDK_INT>=26) {
            flags|=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            window.setNavigationBarColor(palette.base);
        }
        View decor=window.getDecorView();
        int current=decor.getSystemUiVisibility();
        decor.setSystemUiVisibility(palette.light?current|flags:current&~flags);
    }
    private Palette savedTheme(){
        String selected=prefs.getString("theme",NIGHT.key);
        boolean light=prefs.getBoolean("light",false);
        for(Palette theme:THEMES)if(theme.key.equals(selected))return theme.mode(light);
        return NIGHT.mode(light);
    }
    private void themes(){
        if(page!=GARAGE)previous=page;
        page=GARAGE;
        Button mode=button(palette.light?"Dark mode":"Light mode",()->pickTheme(palette.mode(!palette.light)));
        mode.setGravity(Gravity.CENTER);
        LinearLayout frame=frame("Themes",mode);
        ThemePicker picker=new ThemePicker(this,span>1?4:2,worker,choice->{
            Palette before=palette;
            android.graphics.Bitmap outgoing=DriveFrames.cached(before);
            pickTheme(choice);
            if(dashboard!=null)dashboard.rollFrom(before,outgoing);
        });
        frame.addView(picker,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void pickTheme(Palette theme){
        // The picker is already off Home, so its timer has been suspended.
        rotation=null;
        prefs.edit().putBoolean("light",theme.light).putString("theme",theme.key).apply();
        applyTheme(theme);
        showHome();
    }
    private void systemBar(boolean hide) {
        int flag=WindowManager.LayoutParams.FLAG_FULLSCREEN;
        if(hide)getWindow().addFlags(flag);else getWindow().clearFlags(flag);
    }
    void showHome(){home(false);}
    private boolean stereoOnly(){return prefs.getBoolean("stereoOnly",false);}
    Devices devices(){return devices;}
    String stereoReport(){return link.phone();}
    boolean supportsPlayer(){
        return !stereoOnly()&&BluetoothLink.selected(this,prefs.getString("bt",null));
    }
    private boolean configured(){
        String selected=prefs.getString("bt",null);
        return selected!=null&&selected.equals(prefs.getString(BT_PLAYER,null))&&supportsPlayer();
    }
    private boolean comparing(){return audioCheck!=null&&audioCheck.pending();}
    boolean testingPlayer(){return link.testing();}
    boolean livePlayer(){return link.live();}
    boolean factoryPlayer(){return link.factoryPlayer();}
    boolean checkingPlayer(){return link.checking();}
    boolean requestingTitle(){return link.requesting();}
    String titleStatus(){return link.titleStatus();}
    private void restorePlayer(){
        if(active&&!link.running()&&!comparing()&&configured())
            link.startLive(worker,prefs.getString("bt",null));
    }
    private void syncPlayer(){
        if(stereoOnly()){link.stop();playback.stop();return;}
        if(link.live()&&!configured())link.stop();
        if(!link.ready())playback.start();
        restorePlayer();
    }
    void chooseSource(){
        if(!active||comparing()||link.testing()||!supportsPlayer())return;
        if(configured()){
            prefs.edit().remove(BT_PLAYER).remove(AUTO_TITLES).apply();
            link.stop();
            syncPlayer();
            audioChanged();
            return;
        }
        String component=prefs.getString("bt",null);
        new android.app.AlertDialog.Builder(this,palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:
                android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Use the Bluetooth player?")
            .setMessage("Buttons will control Bluetooth only. On a verified stereo, Quiet Drive checks for the title and artist at startup, during playback and after skips. Other apps may receive the reply. Change Auto titles and Refresh after skip in Bluetooth details.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Use Bluetooth",(dialog,which)->{
                if(!active||comparing()||link.testing()||!supportsPlayer()||!component.equals(prefs.getString("bt",null)))return;
                prefs.edit().putString(BT_PLAYER,component).apply();
                restorePlayer();
                audioChanged();
            }).show();
    }
    private boolean titlesEnabled(){
        String player=prefs.getString(AUTO_TITLES,null);
        return factoryPlayer()&&player!=null&&player.equals(prefs.getString("bt",null));
    }
    private void syncTitles(){
        if(link==null)return;
        boolean verified=active&&link.factoryPlayer()&&configured();
        // Save the default once, including an existing 3.0 link. Persist the
        // verified player choice only, never track data or an Android grant.
        if(verified&&!labBuild()&&!prefs.contains(AUTO_TITLES)&&!prefs.getBoolean(MANUAL_TITLES,false))
            prefs.edit().putString(AUTO_TITLES,prefs.getString("bt",null)).apply();
        boolean eligible=verified&&hasWindowFocus()&&(page==HOME||page==PLAYER_PAGE);
        link.titleModes(eligible&&titlesEnabled(),eligible&&prefs.getBoolean(REFRESH_SKIP,true));
    }
    private void chooseTitles(){
        if(!active||!factoryPlayer()||!configured())return;
        if(titlesEnabled()){
            prefs.edit().remove(AUTO_TITLES).putBoolean(MANUAL_TITLES,true).apply();
            link.optOutTitles();
        }else{
            prefs.edit().remove(MANUAL_TITLES).putString(AUTO_TITLES,prefs.getString("bt",null)).apply();
        }
        audioChanged();
    }
    void requestTitle(){
        if(!active||!link.live()||!configured()||link.checking()||link.requesting())return;
        // Refresh never changes the saved setting. Only unverified legacy
        // receivers need a warning about potentially continuous broadcasts.
        if(factoryPlayer()){link.requestSong();return;}
        int cycle=link.cycle();
        new android.app.AlertDialog.Builder(this,palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:
                android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Request the current song?")
            .setMessage("Ask the factory app once. Some stereos then broadcast song titles to other apps until the Bluetooth app restarts. This cannot enable playback controls.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Request once",(dialog,which)->{
                if(active&&link.live()&&configured()&&cycle==link.cycle()&&!factoryPlayer())link.requestSong();
            }).show();
    }
    private void home(boolean intro){
        leave();
        page=HOME;
        systemBar(!prefs.getBoolean("bar",false));
        if(CarMotion.ENABLED&&THEMES.length>1&&rotation==null){
            Interval interval=Interval.read(prefs);
            if(interval!=Interval.OFF)rotation=new ThemeRotation(interval,this::rotateTheme);
        }
        drawHome(intro);
        startSpeed();
        scheduleRotation();
    }
    private void drawHome(boolean intro){
        boolean motion=CarMotion.ENABLED&&prefs.getBoolean("motion",true);
        boolean auto=CarMotion.ENABLED&&intro&&!stereoOnly()&&prefs.getBoolean("slide",false);
        dashboard=new DashboardView(this,palette,motion,!stereoOnly()&&prefs.getBoolean("transport",true),
            this::act,HOME_TAB,null,prefs.getBoolean("car",true),auto?this::automaticSlide:null);
        if(speedStatus!=null)dashboard.speed(true,speedValue,speedStatus);
        setContentView(dashboard);
        audioChanged();
    }
    private boolean canRotate(){
        return active&&page==HOME&&dashboard!=null&&hasWindowFocus()&&!touching
                &&(speedStatus==null||speedValue==0);
    }
    private void scheduleRotation(){
        if(rotation!=null)rotation.ready(canRotate());
    }
    private void rotateTheme(){
        if(rotation==null||!canRotate())return;
        // Replace only the visual layer. Keep the current media listener and OBD socket.
        if(dashboard.presenting()){
            rotation.defer();
            return;
        }
        Palette before=palette;
        android.graphics.Bitmap outgoing=DriveFrames.cached(before);
        Palette next=ThemeRotation.next(before);
        prefs.edit().putString("theme",next.key).apply();
        dashboard.settle();
        applyTheme(next);
        drawHome(false);
        dashboard.rollFrom(before,outgoing);
        scheduleRotation();
    }
    private void automaticSlide(){
        if(active&&page==HOME&&prefs.getBoolean("slide",false))tab(BLUETOOTH,true);
    }
    void tab(int id,boolean slide){
        DashboardView last=dashboard;
        leave();
        page=id==BLUETOOTH?BT_PAGE:PLAYER_PAGE;
        if(page==BT_PAGE)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        systemBar(!prefs.getBoolean("bar",false));
        stereo=new Stereo(this,playback,id);
        dashboard=new DashboardView(this,palette,false,false,this::act,id,stereo.view(),false,null);
        if(CarMotion.ENABLED&&slide&&last!=null&&last.getWidth()>0) {
            FrameLayout deck=new FrameLayout(this);
            int width=last.getWidth();
            ((ViewGroup)last.getParent()).removeView(last);
            last.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            deck.addView(last,-1,-1);
            deck.addView(dashboard,-1,-1);
            dashboard.setTranslationX(width);
            setContentView(deck);
            last.animate().translationX(-width).setDuration(410).withEndAction(()->deck.removeView(last)).start();
            dashboard.animate().translationX(0).setDuration(410).start();
        }else setContentView(dashboard);
        if(active)stereo.resume();
        syncTitles();
    }
    void phonePage(int mode){
        if(labBuild()&&mode!=PhoneBook.DIAL){stereoLab(2);return;}
        page=PHONE;
        LinearLayout body=frame(mode==PhoneBook.CONTACTS?"Contacts":mode==PhoneBook.RECENTS?"Recent calls":"Dial pad");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        phone=new PhoneBook(this,mode,this::stock);
        body.addView(phone.view(),new LinearLayout.LayoutParams(-1,0,1));
        if(active)phone.resume();
    }
    void stock(){shortcut(BLUETOOTH);}
    void stockMusic(){
        // Only a manual tap from the linked player may use the dedicated music screen.
        // Keep the saved pairing shortcut intact, including if the music screen disappears.
        if(!active||page!=PLAYER_PAGE)return;
        if(link.checking()){toast("Checking factory Bluetooth…");return;}
        if(factoryPlayer()){
            Intent music=configured()?link.musicIntent():null;
            if(music==null||!launchShortcut(BLUETOOTH,music))
                toast("Music screen unavailable. Check the Bluetooth app in Settings.");
            return;
        }
        if(link.live()&&configured()&&BluetoothLink.musicAvailable(this)
                &&launchShortcut(BLUETOOTH,BluetoothLink.MUSIC.flattenToString()))return;
        stock();
    }
    void eq(){shortcut(EQUALIZER);}
    void audioChanged(){
        if(!active)return;
        syncTitles();
        if(page==HOME&&dashboard!=null)dashboard.track(playback.snapshot());
        if(page==PLAYER_PAGE&&stereo!=null)stereo.media();
        if(page==BT_PAGE&&stereo!=null)stereo.report();
        if(page==DETAILS&&playerDetails!=null)updatePlayerDetails();
        if(lab!=null)lab.update();
    }
    void mediaKey(int key){
        if(!active||stereoOnly())return;
        if(link.live()&&!configured()){toast("Check the Bluetooth app in Settings.");return;}
        String report=link.press(key);
        if(!report.isEmpty())toast(report);
    }
    private void act(int id,boolean held) {
        if(dashboard!=null)dashboard.cancelAutomatic();
        if(stereoOnly()){
            if(id==PLAYER||(id==BLUETOOTH&&!held)){choosePlayer(id);return;}
            if(id==PLAY||id==PREV||id==NEXT)return;
        }
        switch(id) {
            case BLUETOOTH: if(held)list(id);else tab(id,false);break;
            case HOME_TAB:showHome();break;
            case PLAYER:tab(id,false);break;
            case EQUALIZER:if(held)list(id);else shortcut(id);break;
            case KA_CHOW:
                if(active&&page==HOME&&dashboard!=null&&!dashboard.toggleRace())
                    toast("Park and wait for a zero speed reading to race.");
                break;
            case WIFI:openWifi();break;
            case SETTINGS:settings();break;
            case THEME:themes();break;
            case APPS:list(DRAWER,held);break;
            case PLAY:mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);break;
            case PREV:mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);break;
            case NEXT:mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);break;
        }
    }
    private void choosePlayer(int id){
        new android.app.AlertDialog.Builder(this,palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:
                android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Stereo only is on")
            .setMessage("Use Quiet Drive to restore both tabs and turn off Stereo only. Open stereo keeps the current setting.")
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Open stereo",(dialog,which)->{if(active&&page==HOME)stock();})
            .setPositiveButton("Use Quiet Drive",(dialog,which)->{
                if(!active||page!=HOME)return;
                prefs.edit().putBoolean("stereoOnly",false).apply();
                syncPlayer();
                tab(id,false);
            }).show();
    }
    private void enumerate(Received done) {
        final int request=++generation;
        worker.execute(()->{
            List<Apps.Item> rows;
            try{rows=Apps.available(getApplicationContext());}
            catch(RuntimeException e){rows=Collections.emptyList();}
            final List<Apps.Item> items=rows;
            runOnUiThread(()->{
                if(request==generation&&!isFinishing()&&!isDestroyed())done.ready(items);
            });
        });
    }
    private String keyFor(int slot){return slot==BLUETOOTH?"bt":"eq";}
    private void shortcut(int slot) {
        String id=prefs.getString(keyFor(slot),null);
        if(id!=null) {
            if(!launchShortcut(slot,id)) {
                if(slot==BLUETOOTH){link.stop();prefs.edit().remove(BT_PLAYER).remove(AUTO_TITLES).apply();audioChanged();}
                prefs.edit().remove(keyFor(slot)).remove(keyFor(slot)+"Label").apply();
                list(slot);
            }
            return;
        }
        enumerate(items->{
            if(!active)return;
            Apps.Item guess=Apps.likely(items,slot);
            if(guess==null||!launchShortcut(slot,guess.id))list(slot);
            else save(slot,guess);
        });
    }
    private boolean launchShortcut(int slot,String id){
        try{return launchShortcut(slot,Apps.intent(id));}
        catch(RuntimeException invalid){return false;}
    }
    private boolean launchShortcut(int slot,Intent intent){return launchShortcut(slot,intent,false);}
    private boolean launchShortcut(int slot,Intent intent,boolean floating){
        try{startActivity(intent);}
        catch(RuntimeException unavailable){return false;}
        if(slot==BLUETOOTH){
            boolean music=(page==PLAYER_PAGE||page==LAB)&&factoryPlayer()&&"a2dp".equals(intent.getStringExtra("showui"));
            returnPosted=ReturnShortcut.show(this,link.testing()&&!link.ready(),music);
            if(music&&floating&&page==LAB&&returnButton.show())return true;
            if(!returnPosted)toast("Use Recent apps to return. Back can pause music.");
            else if(music)toast("Swipe down and tap Quiet Drive Home. Both Back arrows can pause music.");
            else if(!comparing())toast("Swipe down for Return to Quiet Drive. Back can pause music.");
        }
        return true;
    }
    private boolean launch(String id) {
        try{startActivity(Apps.intent(id));return true;}
        catch(RuntimeException e){return false;}
    }
    private void save(int slot, Apps.Item item) {
        if(slot==BLUETOOTH&&!item.id.equals(prefs.getString("bt",null))){
            link.stop();
            prefs.edit().remove(BT_PLAYER).remove(AUTO_TITLES).apply();
        }
        String k=keyFor(slot);
        prefs.edit().putString(k,item.id).putString(k+"Label",item.label).apply();
    }
    // Use the Android chooser. The launcher never scans, stores credentials or
    // changes the active network. Some head units omit the dedicated screen.
    private void openWifi(){
        if(android.os.Build.VERSION.SDK_INT>=29&&openSettingsPage(Settings.Panel.ACTION_WIFI))return;
        if(openSettingsPage(Settings.ACTION_WIFI_SETTINGS)||openSettingsPage(Settings.ACTION_WIRELESS_SETTINGS))return;
        openSystem(false);
    }
    // Only Android can present the installed browsers and apply the user's choice.
    private void openDefaultBrowser(){
        if(android.os.Build.VERSION.SDK_INT>=24&&openSettingsPage(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)){
            toast("Choose Browser app, then your preferred browser.");
            return;
        }
        if(openSettingsPage(Settings.ACTION_APPLICATION_SETTINGS)||openSettingsPage(Settings.ACTION_SETTINGS))
            toast("Find Default apps → Browser app.");
        else toast("Use the stereo’s Settings button to choose a browser.");
    }
    private boolean openSettingsPage(String action){
        try{startActivity(new Intent(action));return true;}
        catch(RuntimeException unavailable){return false;}
    }
    private void openSystem(boolean chooseHome) {
        try {
            startActivity(new Intent(chooseHome?Settings.ACTION_HOME_SETTINGS:Settings.ACTION_SETTINGS));
        } catch(RuntimeException e) {
            if(chooseHome)openSystem(false);else toast("Use the stereo’s Settings button.");
        }
    }
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}

    // The app drawer and settings use ordinary Android views for focus, scrolling and text.
    int px(float s){return Math.round(unit*s);}
    private LinearLayout layout(boolean column){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(column?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private GradientDrawable shape(int color,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(px(16));
        d.setStroke(Math.max(px(1),1),border);return d;
    }
    StateListDrawable surface() {
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},shape(palette.active,palette.accent));
        s.addState(new int[]{android.R.attr.state_focused},shape(palette.active,palette.accent));
        s.addState(new int[]{android.R.attr.state_selected},shape(palette.tab,palette.tabLine));
        s.addState(new int[]{},shape(palette.panel,palette.line));return s;
    }
    Button button(String title, Runnable tap) {
        Button v=new Button(this);
        v.setAllCaps(false);v.setText(title);v.setTypeface(body);v.setTextColor(palette.ink);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(18));v.setElevation(0);
        v.setStateListAnimator(null);v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);
        v.setBackground(surface());v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        v.setPadding(px(16),0,px(16),0);
        v.setOnClickListener(b->tap.run());
        return v;
    }
    private LinearLayout frame(String title) {return frame(title,null);}
    private LinearLayout frame(String title,Button action) {
        leave(page==DETAILS);
        link.titleModes(false,false);
        systemBar(false);
        LinearLayout main=layout(true);main.setBackgroundColor(palette.base);
        main.setPadding(px(24),px(8),px(24),px(16));
        LinearLayout header=layout(false);
        TextView t=new TextView(this);t.setText(title);t.setTypeface(headline);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(32));t.setTextColor(palette.ink);
        t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        if(action!=null){
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,px(56));
            params.rightMargin=px(8);header.addView(action,params);
        }
        Button back=button("Back",this::onBackPressed);back.setGravity(Gravity.CENTER);
        header.addView(back,px(104),px(56));
        main.addView(header,-1,px(72));
        setContentView(main);return main;
    }
    void list(int slot){list(slot,false);}
    private void list(int slot,boolean onlyPins) {
        if(page!=DRAWER)previous=page;
        page=slot;
        Button filter=slot==DRAWER?button(onlyPins?"All apps":"Pinned apps",
                ()->list(DRAWER,!onlyPins)):null;
        LinearLayout frame=frame(slot==DRAWER?(onlyPins?"Pinned apps":"All apps"):"Choose "+NAMES[slot]+" app",filter);
        GridView grid=new GridView(this);
        grid.setNumColumns(slot==DRAWER&&span>1?3:span);
        grid.setVerticalSpacing(px(10));grid.setHorizontalSpacing(px(10));
        grid.setSelector(android.R.color.transparent);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        frame.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        TextView empty=new TextView(this);empty.setTextColor(palette.ink);empty.setText("Finding apps…");
        empty.setGravity(Gravity.CENTER);
        frame.addView(empty,new LinearLayout.LayoutParams(-1,0,1));grid.setEmptyView(empty);
        if(slot==DRAWER)frame.addView(note(onlyPins?"Hold a pinned app to remove it.":
                "Hold an app to pin or unpin it. Hold All apps on Home for quick access."));
        enumerate(items->{
            empty.setText(onlyPins?"No pinned apps. Open All apps and hold an app to pin it.":
                    "No app shortcuts available. Use Back to return.");
            AppPins pins=slot==DRAWER?new AppPins(prefs,items):null;
            Runnable refresh=()->{
                if(pins!=null&&!onlyPins)filter.setText("Pinned apps    "+pins.size()+"/"+AppPins.LIMIT);
                grid.setAdapter(new Drawer(pins==null?items:pins.order(items,onlyPins),slot,pins,onlyPins));
            };
            refresh.run();
            if(pins!=null)grid.setOnItemLongClickListener((p,view,pos,id)->{
                Apps.Item item=(Apps.Item)grid.getItemAtPosition(pos);
                if(!active||page!=DRAWER||item==null)return true;
                if(!pins.toggle(item)){toast("Three apps pinned. Hold one to unpin it first.");return true;}
                refresh.run();
                grid.announceForAccessibility(pins.contains(item)?"App pinned":"App unpinned");
                return true;
            });
            grid.setOnItemClickListener((p,view,pos,id)->{
                Apps.Item item=(Apps.Item)grid.getItemAtPosition(pos);
                if(item==null||page!=slot||!active)return;
                if(slot==DRAWER) {
                    boolean bt=item.id.equals(prefs.getString("bt",null))||BluetoothLink.selected(this,item.id);
                    if(!launchShortcut(bt?BLUETOOTH:DRAWER,item.id))toast("This app can’t open from a launcher.");
                } else {
                    save(slot,item);
                    if(previous==LAB)stereoLab(labTab);else if(previous==PREFS)settings();else if(previous==CHECKS)checks();else showHome();
                }
            });
        });
    }
    private final class Drawer extends BaseAdapter {
        final List<Apps.Item> items;final int slot;
        final AppPins pins;
        final boolean large;
        Drawer(List<Apps.Item> items,int slot,AppPins pins,boolean onlyPins){
            this.items=items;this.slot=slot;this.pins=pins;
            large=onlyPins&&span>1;
        }
        public int getCount(){return items.size();}
        public Apps.Item getItem(int i){return items.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View old,ViewGroup parent){
            TextView v=(TextView)old;
            if(v==null) {
                v=new TextView(HomeActivity.this);
                v.setBackground(surface());v.setTypeface(body);
                v.setGravity(large?(Gravity.TOP|Gravity.CENTER_HORIZONTAL):Gravity.CENTER_VERTICAL);
                v.setPadding(px(15),large?px(29):0,px(14),0);
                v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(large?20:18));
                v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);
                v.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1,px(large?158:68)));
                v.setCompoundDrawablePadding(px(12));
            }
            Apps.Item item=getItem(i);
            boolean pinned=pins!=null&&pins.contains(item);
            boolean selected=pinned||(slot!=DRAWER&&item.id.equals(prefs.getString(keyFor(slot),"")));
            v.setText(pinned?"★  "+item.label:item.label);
            v.setSelected(pinned);
            v.setTextColor(selected?palette.accent:palette.ink);
            android.graphics.drawable.Drawable icon=null;
            try {
                icon=item.info.loadIcon(getPackageManager());
                if(icon!=null){int size=px(large?60:32);icon.setBounds(0,0,size,size);}
            }catch(RuntimeException ignored){}
            v.setCompoundDrawables(large?null:icon,large?icon:null,null,null);
            return v;
        }
    }
    void addRow(LinearLayout parent,View... entries) {
        LinearLayout row=layout(false);
        for(View v:entries){
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(span>1?0:-1,px(65),span>1?1:0);
            lp.setMargins(px(4),px(4),px(4),px(4));
            if(span>1)row.addView(v,lp);
            else parent.addView(v,lp);
        }
        if(span>1)parent.addView(row,-1,-2);
    }
    private Button toggle(String name,String pref,boolean fallback) {
        Button v=button("",()->{});
        Runnable refresh=()->{
            boolean yes=prefs.getBoolean(pref,fallback);
            v.setText(name+"    "+(yes?"On":"Off"));
            v.setTextColor(yes?palette.accent:palette.ink);
        };
        refresh.run();
        v.setOnClickListener(view->{
            prefs.edit().putBoolean(pref,!prefs.getBoolean(pref,fallback)).apply();
            refresh.run();
        });
        return v;
    }
    // Only show public launcher components. No paired names, media, calls or contacts.
    void bluetoothDetails() {
        page=DETAILS;
        LinearLayout frame=frame("Bluetooth details",button("Refresh",this::bluetoothDetails));
        if(active)syncPlayer();
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=layout(true);
        scroll.addView(body,-1,-2);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(labBuild())addRow(body,button("Stereo lab",()->stereoLab(0)));
        Button test=button("Test audio",()->{});
        test.setTextColor(palette.accent);
        test.setEnabled(false);
        Button mode=button("Stereo only    "+(stereoOnly()?"On":"Off"),()->{
            if(audioCheck!=null&&audioCheck.pending())return;
            prefs.edit().remove(BT_PLAYER).remove(AUTO_TITLES).putBoolean("stereoOnly",!stereoOnly()).apply();
            bluetoothDetails();
        });
        if(stereoOnly())mode.setTextColor(palette.accent);
        boolean supported=BluetoothLink.selected(this,prefs.getString("bt",null));
        if(supported&&!stereoOnly()){
            linkButton=button("Test BT link",()->{});
            linkButton.setEnabled(false);
            linkButton.setTextColor(palette.accent);
            addRow(body,linkButton,test,mode);
            sourceButton=button("BT player",this::chooseSource);
            requestButton=button("Request title",this::requestTitle);
            autoButton=button("Auto titles",this::chooseTitles);
            addRow(body,sourceButton,requestButton,autoButton);
            skipButton=toggle("Refresh after skip",REFRESH_SKIP,true);
            addRow(body,skipButton);
        }else addRow(body,test,mode);
        TextView reading=note(stereoOnly()?"Choose Open stereo from either audio tab. Turn Stereo only off to restore both Quiet Drive tabs. "+returnHint():
                "If music pauses on Home, try Stereo only. It turns off player monitoring, controls and automatic slide. Both audio tabs will offer a choice of player.");
        reading.setTextColor(palette.ink);
        reading.setBackground(shape(palette.panel,palette.line));
        body.addView(reading);
        audioCheck=new AudioCheck(reading,()->{
            link.stop();
            if(returnPosted){ReturnShortcut.clear(this);returnPosted=false;}
            restorePlayer();
            audioChanged();
        });
        if(linkButton!=null){
            linkStatus=note("");
            linkStatus.setTextColor(palette.ink);
            body.addView(linkStatus);
            reading.setText("BT player uses Bluetooth controls and song info while Quiet Drive is open. Test BT link compares playback while parked.");
        }
        TextView phones=note("Checking phone data…");
        body.addView(phones);
        worker.execute(()->{
            String result=(labBuild()?"Lab opens the stereo phonebook. Contact and call data stay in the original app.":PhoneCheck.read(getApplicationContext()))+(supported?"\n"+BluetoothLink.report(getApplicationContext()):"");
            runOnUiThread(()->{if(phones.isAttachedToWindow())phones.setText(result);});
        });
        TextView details=note("Checking app shortcuts…");
        body.addView(details);
        playerDetails=note("");
        body.addView(playerDetails);
        updatePlayerDetails();
        TextView others=note("");
        body.addView(others);
        enumerate(items->{
            String chosen=prefs.getString("bt",null);
            Apps.Item likely=Apps.likely(items,BLUETOOTH);
            String id=chosen!=null?chosen:likely==null?null:likely.id;
            String heading=chosen!=null?"Selected app":"Suggested app";
            details.setText(heading+"\n"+(id!=null?id:"No unique match. Choose Bluetooth app in Settings."));
            test.setEnabled(true);
            if(linkButton!=null){
                linkButton.setEnabled(true);
                linkButton.setOnClickListener(v->{
                    if(link.testing()){
                        link.stop();
                        bluetoothDetails();
                    }else if(audioCheck!=null&&!audioCheck.pending())confirmLink(id,reading);
                });
            }
            test.setOnClickListener(v->{
                if(id==null){toast("Choose Settings → Bluetooth app first.");return;}
                confirmAudioCheck(id,reading);
            });
            StringBuilder out=new StringBuilder("Other Bluetooth shortcuts");
            int count=0;
            for(Apps.Item item:items) {
                if(item.id.equals(id))continue;
                boolean related=id!=null&&id.startsWith(item.info.activityInfo.packageName+"/");
                if(!related && Shortcuts.score(BLUETOOTH,item.label)==0)continue;
                out.append("\n").append(item.label).append("   ").append(item.id);
                count++;
            }
            if(count==0)out.append("\nNone identified");
            others.setText(out.toString());
        });
    }
    private void confirmLink(String id,TextView reading){
        android.widget.CheckBox extra=new android.widget.CheckBox(this);
        extra.setText("Also request track info. The stereo may share titles with other installed apps until its Bluetooth app restarts.");
        extra.setPadding(px(8),px(8),px(8),px(8));
        new android.app.AlertDialog.Builder(this,palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:
                android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Test the Bluetooth link while parked")
            .setMessage("Play a song in the factory music tab for 15 seconds. Swipe down and tap Return to Quiet Drive, or use Recent apps. Back may stop playback. Wait 7 seconds for results. On a second run, Test Next once may skip a track in any player.")
            .setView(extra)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Start",(dialog,which)->{
                if(!active||page!=DETAILS||audioCheck==null||audioCheck.pending()||stereoOnly()
                        ||!reading.isAttachedToWindow()||!BluetoothLink.selected(this,id))return;
                link.arm(extra.isChecked());
                audioCheck.arm(()->{
                    if(!active||page!=DETAILS)return;
                    if(link.testing())link.afterComparison();
                    else {restorePlayer();audioChanged();} // The link expired during the Back sample.
                });
                audioChanged();
                if(!launchShortcut(BLUETOOTH,id)){
                    link.stop();audioCheck.cancel();restorePlayer();
                    reading.setText("Cannot open the factory player. Check the Bluetooth app setting.");
                }
                audioChanged();
            }).show();
    }
    private String returnHint(){
        return ReturnShortcut.supported()?"Swipe down and tap Return to Quiet Drive. If unavailable, use Recent apps.":
                "Use Recent apps to return if available.";
    }
    private void confirmAudioCheck(String id,TextView reading){
        if(audioCheck==null||audioCheck.pending())return;
        new android.app.AlertDialog.Builder(this,palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:
                android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Test audio while parked")
            .setMessage("Start opens Stereo Bluetooth. Tap its music note and play. Wait 15 seconds. Back can pause your phone. "+returnHint()+"\n\nTwo Android checks read music activity, volume and player counts. Nothing is recorded or sent.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Start",(dialog,which)->{
                if(!active||page!=DETAILS||audioCheck==null||!reading.isAttachedToWindow())return;
                link.stop();
                audioCheck.arm(()->{restorePlayer();audioChanged();});
                syncPlayer();
                audioChanged();
                if(!launchShortcut(BLUETOOTH,id)){
                    audioCheck.cancel();restorePlayer();
                    reading.setText("Cannot open the player. Choose Settings → Bluetooth app, then retry.");
                }
            }).show();
    }
    private void updatePlayerDetails(){
        if(linkStatus!=null){
            linkButton.setText(link.testing()?"End BT test":"Test BT link");
            sourceButton.setText("BT player    "+(link.live()?"On":"Off"));
            sourceButton.setTextColor(link.live()?palette.accent:palette.ink);
            sourceButton.setEnabled(!link.testing()&&!comparing());
            boolean automatic=titlesEnabled();
            autoButton.setText("Auto titles    "+(automatic?"On":"Off"));
            autoButton.setTextColor(automatic?palette.accent:palette.ink);
            autoButton.setEnabled(factoryPlayer()&&configured());
            skipButton.setVisibility(factoryPlayer()&&configured()?View.VISIBLE:View.GONE);
            requestButton.setText(link.checking()?"Checking…":link.requesting()?"Requesting…":factoryPlayer()?"Refresh title":"Request title");
            requestButton.setEnabled(link.live()&&!link.checking()&&!link.requesting());
            linkStatus.setVisibility(link.running()?View.VISIBLE:View.GONE);
            if(link.running())linkStatus.setText(link.status()+(link.ready()&&!link.checking()?
                    (factoryPlayer()?"\nAuto titles checks for the song at startup and about every 10 seconds on Home and Audio player. This setting stays saved. Other apps may receive the title and artist.":
                    link.testing()&&configured()?"\nLeave Bluetooth details to restore your saved player.":
                    playback.snapshot().active?"\nTry controls in Audio player.":"\nNo player control. Use Stereo Bluetooth."):""));
        }
        PackageManager pm=getPackageManager();
        StringBuilder out=new StringBuilder("Android API ").append(android.os.Build.VERSION.SDK_INT);
        out.append("    Bluetooth ").append(pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)?"listed":"unlisted");
        out.append("    BLE ").append(pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)?"listed":"unlisted");
        out.append("\nLow RAM restriction   ").append(lowRamLimit()?"Yes":"No");
        Playback.Snapshot now=playback.snapshot();
        if(stereoOnly())out.append("    Player monitoring off");
        else{
            if(!labBuild())out.append("    Song access   ").append(now.allowed?"On":"Unavailable");
            out.append("\nPlayer   ").append(factoryPlayer()?"Factory Bluetooth 1.0":
                    now.active?now.player:"None reported");
            out.append("\nTitle   ").append(now.title.isEmpty()?"Unavailable":"Available");
        }
        if(factoryPlayer())out.append("\nFactory controls   Previous  Play/pause  Next");
        if(now.active){
            out.append("    Artist   ").append(now.artist.isEmpty()?"Unavailable":"Available");
            out.append("\nPlayer controls   ");
            int start=out.length();
            if(now.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS))out.append("Previous  ");
            if(now.supports(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE))out.append("Play/pause  ");
            if(now.supports(PlaybackState.ACTION_SKIP_TO_NEXT))out.append("Next  ");
            if(now.canSeek)out.append("Seek  ");
            if(out.length()==start)out.append("None listed");
        }
        if(!out.toString().contentEquals(playerDetails.getText()))playerDetails.setText(out.toString());
    }
    boolean lowRamLimit(){
        android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);
        return android.os.Build.VERSION.SDK_INT<=29&&am!=null&&am.isLowRamDevice();
    }
    void allowSongs(){
        if(labBuild()){stereoLab(0);return;}
        if(lowRamLimit()){toast("Low RAM mode limits song access. Try the original Bluetooth player.");return;}
        new android.app.AlertDialog.Builder(this,palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Song information")
            .setMessage("Android grants broad notification access. Quiet Drive uses it for media sessions only. It does not save notifications or send data. You can turn access off again in the same settings.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Open settings",(dialog,id)->{
                try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
                catch(RuntimeException e){toast("Media access settings unavailable on this stereo.");}
            }).show();
    }
    // No scan, location access or implicit device selection. Open the serial
    // link only while Home can actually display a reading.
    private void startSpeed(){
        if(!active||page!=HOME||dashboard==null)return;
        String address=prefs.getString(OBD_ADDRESS,null);
        if(address==null)return;
        if(speed==null)speed=new ObdSpeed(this,this::speedReading);
        speed.start(address);
    }
    void speedReading(int kmh,String status){
        if(!active||page!=HOME||dashboard==null)return;
        speedValue=kmh;speedStatus=status;
        dashboard.speed(true,kmh,status);
        scheduleRotation();
    }
    TextView note(String text){
        TextView t=new TextView(this);
        t.setTypeface(body);t.setTextColor(palette.detail);t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(17));
        t.setLineSpacing(px(3),1);t.setPadding(px(8),px(10),px(8),px(12));
        return t;
    }
    private void confirmAdapter(ObdSpeed.Adapter adapter){
        new android.app.AlertDialog.Builder(this,palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:
                android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Use this OBD adapter?")
            .setMessage(adapter.name+"\n\nChoose only your ELM327 adapter. Quiet Drive will read speed on Home and save the adapter’s Bluetooth address on this stereo until you turn the feature off.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Use adapter",(dialog,id)->{
                if(page!=SPEED||!active)return;
                prefs.edit().putString(OBD_ADDRESS,adapter.address).apply();
                showHome();
            }).show();
    }
    private void speedSettings(){
        page=SPEED;
        LinearLayout frame=frame("Vehicle speed");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);
        LinearLayout content=layout(true);
        scroll.addView(content,-1,-2);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        String saved=prefs.getString(OBD_ADDRESS,null);
        content.addView(note("For speed in km/h on Home, pair a Bluetooth Classic ELM327 adapter in Android settings while parked. Use the car’s speedometer when driving."));
        Button manage=button("Bluetooth settings",()->{
            try{startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));}
            catch(RuntimeException e){openSystem(false);}
        });
        if(saved!=null){
            Button off=button("Turn off and forget",()->{
                prefs.edit().remove(OBD_ADDRESS).apply();
                speed=null;
                settings();
            });
            off.setTextColor(palette.accent);addRow(content,off,manage);
        }else addRow(content,manage);
        Devices radio=new Devices(this,()->{});
        if(!radio.supported()){
            content.addView(note("Android Bluetooth is unavailable. A separate stereo Bluetooth app may still play music."));
        }else if(!radio.allowed()&&android.os.Build.VERSION.SDK_INT>=31){
            addRow(content,button("Allow nearby devices",()->requestPermissions(new String[]{Devices.permission()},SPEED_PERMISSION)));
        }else if(!radio.enabled()){
            content.addView(note("Android Bluetooth is off or unavailable."));
        }else{
            TextView label=note("Checking paired devices…");
            content.addView(label);
            int request=++generation;
            worker.execute(()->{
                List<ObdSpeed.Adapter> adapters=ObdSpeed.paired(getApplicationContext());
                runOnUiThread(()->{
                    if(!active||page!=SPEED||request!=generation)return;
                    boolean found=false;
                    for(ObdSpeed.Adapter adapter:adapters){
                        Button choose=button(adapter.name,()->confirmAdapter(adapter));
                        if(adapter.address.equals(saved)){
                            found=true;
                            choose.setSelected(true);choose.setTextColor(palette.accent);
                            choose.setText("Selected    "+adapter.name);
                        }
                        addRow(content,choose);
                    }
                    label.setText(saved!=null&&!found?"Saved adapter unavailable. Check pairing in Android settings.":
                        adapters.isEmpty()?"No compatible paired devices found.":"Select your OBD adapter from these paired devices.");
                });
            });
        }
    }
    // A manual check, not a boot wizard. No identifiers or song titles in the report.
    private Button check(String title,boolean ready,String pending,Runnable tap){
        Button item=button(title+"    "+(ready?"✓":pending),tap);
        if(ready)item.setTextColor(palette.accent);
        return item;
    }
    private boolean shortcutReady(int slot){
        String id=prefs.getString(keyFor(slot),null);
        if(id==null)return false;
        try{return Apps.intent(id).resolveActivityInfo(getPackageManager(),0)!=null;}
        catch(RuntimeException unavailable){return false;}
    }
    private boolean isHome(){
        try{
            Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo r=getPackageManager().resolveActivity(home,PackageManager.MATCH_DEFAULT_ONLY);
            return r!=null&&r.activityInfo!=null&&getPackageName().equals(r.activityInfo.packageName);
        }catch(RuntimeException unavailable){return false;}
    }
    private void checks(){
        page=CHECKS;
        LinearLayout frame=frame("Setup & checks",button("Refresh",()->{syncPlayer();checks();}));
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=layout(true);
        scroll.addView(body,-1,-2);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView reading=note(CarMotion.ENABLED?"Animated":"Static");
        reading.setTextColor(palette.accent);
        body.addView(reading);
        Playback.Snapshot now=playback.snapshot();
        addRow(body,check("Bluetooth app",shortcutReady(BLUETOOTH),"Choose",()->list(BLUETOOTH)),
            check("Equalizer app",shortcutReady(EQUALIZER),"Choose",()->list(EQUALIZER)));
        if(stereoOnly())addRow(body,button("Stereo only    On",this::bluetoothDetails));
        else addRow(body,check("Song access",now.allowed,lowRamLimit()?"Limited":"Optional",this::allowSongs),
            check("Song title",!now.title.isEmpty(),"Check player",this::bluetoothDetails));
        addRow(body,button("Vehicle speed    "+(prefs.contains(OBD_ADDRESS)?"Configured":"Optional"),this::speedSettings),
            check("Default home",isHome(),"Optional",()->openSystem(true)));
        body.addView(note(stereoOnly()?"Use the stereo music tab. Change Stereo only in Bluetooth details.":now.title.isEmpty()?
            "Play a song on your phone, then tap Refresh. If the title stays unavailable, use the stereo’s Bluetooth app.":
            "Android shared a title. Skip a track on your phone and check the new title on Home."));
        final int request=++generation;
        worker.execute(()->{
            String label=CarMotion.ENABLED?"Animated":"Static";
            try{
                long bytes=new java.io.File(getApplicationInfo().sourceDir).length();
                if(bytes>0)label+=String.format(java.util.Locale.ROOT,"    •    APK %.1f kB",bytes/1000.0);
                long pss=android.os.Debug.getPss();
                if(pss>0)label+=String.format(java.util.Locale.ROOT,"    •    RAM %.1f MiB (PSS)",pss/1024.0);
            }catch(RuntimeException ignored){}
            final String summary=label+"    •    API "+android.os.Build.VERSION.SDK_INT;
            runOnUiThread(()->{if(request==generation&&page==CHECKS&&active)reading.setText(summary);});
        });
    }
    void checkUpdates(UpdatePanel.Fetch fetch){
        page=UPDATES;
        LinearLayout frame=frame("App updates");
        ScrollView scroll=new ScrollView(this);
        LinearLayout content=layout(true);
        scroll.addView(content,-1,-2);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        updates=new UpdatePanel(this,content,fetch);
        updates.start();
    }
    // Check the same exported launcher shortcuts as All apps. No network requests here.
    private void recommended(){
        page=RECOMMENDED;
        LinearLayout frame=frame("Recommended apps");
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=layout(true);
        scroll.addView(body,-1,-2);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView guide=note("Checking installed apps…");
        body.addView(guide);
        enumerate(items->{
            guide.setText("Install while parked. On GitHub, choose the APK under Assets.");
            recommendation(body,items,"Google Maps Go","Lightweight maps · Requires Chrome",
                    "com.google.android.apps.mapslite",null,"");
            if(android.os.Build.VERSION.SDK_INT>=24){
                recommendation(body,items,"Termux","Terminal","com.termux",TERMUX_APK,"F-Droid · 108 MiB");
                recommendation(body,items,"EinkBro","WebView browser","info.plateaukao.einkbro",EINKBRO_APK,
                        "F-Droid · 4.6 MiB");
            }
            recommendation(body,items,"NewPipe","Online video while parked","org.schabi.newpipe",
                    "TeamNewPipe/NewPipe","Standard APK");
            recommendation(body,items,"Metrolist","Stream music","com.metrolist.music",
                    "MetrolistGroup/Metrolist","Metrolist-foss.apk");
            recommendation(body,items,"Auxio","Play music saved on the stereo","org.oxycblt.auxio",
                    "OxygenCobalt/Auxio","");
            recommendation(body,items,"LocalSend","Share files over Wi-Fi","org.localsend.localsend_app",
                    "localsend/localsend",localSendFile());
        });
    }
    private String localSendFile(){
        for(String abi:android.os.Build.SUPPORTED_ABIS){
            if("armeabi-v7a".equals(abi))return "android-arm32v7.apk";
            if("arm64-v8a".equals(abi))return "android-arm64v8.apk";
            if("x86_64".equals(abi))return "android-x64.apk";
        }
        return "Check CPU support";
    }
    // F-Droid's suggested builds for Android 7 and later. Android handles the URL on tap.
    private static final String TERMUX_APK="https://f-droid.org/repo/com.termux_1002.apk";
    private static final String EINKBRO_APK="https://f-droid.org/repo/info.plateaukao.einkbro_160800.apk";
    private void recommendation(LinearLayout body,List<Apps.Item> items,String name,String purpose,
                                String pkg,String source,String hint){
        String shortcut=null;
        for(Apps.Item item:items){
            if(pkg.equals(item.info.activityInfo.packageName)){shortcut=item.id;break;}
        }
        final String id=shortcut;
        LinearLayout row=layout(false),label=layout(true);
        row.setPadding(px(8),px(6),px(4),px(6));
        TextView title=note(name);
        title.setTextColor(palette.ink);title.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(20));
        title.setPadding(0,0,0,0);
        TextView detail=note(id==null&&!hint.isEmpty()?purpose+" · "+hint:purpose);
        detail.setPadding(0,0,px(8),0);
        label.addView(title);label.addView(detail);
        row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        boolean fdroid=source!=null&&source.startsWith("https://f-droid.org/repo/");
        String store=fdroid?"Download APK":source==null?"Play Store":"GitHub";
        Button action=button(id==null?store:"Open",()->{
            if(id!=null){
                if(!launch(id)){toast("App unavailable. Checking again…");recommended();}
                return;
            }
            if(fdroid){
                try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(source)));}
                catch(RuntimeException missing){detail.setText("No browser. Get "+name+" from f-droid.org on your phone.");}
            }else if(source==null){
                Intent listing=new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://play.google.com/store/apps/details?id="+pkg));
                try{startActivity(listing.setPackage("com.android.vending"));return;}
                catch(android.content.ActivityNotFoundException|SecurityException unavailable){
                    // Some head units have a browser but no usable Play Store.
                    listing.setPackage(null);
                }
                try{startActivity(listing);}
                catch(android.content.ActivityNotFoundException|SecurityException missing){
                    detail.setText("No Play Store or browser. Search Google Play on your phone.");
                }
            }else{
                try{startActivity(new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/"+source+"/releases/latest")));}
                catch(RuntimeException missing){detail.setText("No browser. Visit github.com/"+source+" on your phone.");}
            }
        });
        action.setContentDescription(id!=null?"Open "+name:fdroid?"Download "+name+" APK from F-Droid":"Get "+name+" on "+store);
        action.setGravity(Gravity.CENTER);
        action.setTextColor(palette.accent);
        row.addView(action,px(fdroid&&id==null?184:128),px(60));
        body.addView(row,-1,-2);
    }
    private void themeCheck(){
        page=THEME_CHECK;
        LinearLayout main=frame("Theme check",button("Refresh",this::themeCheck));
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=layout(true);
        scroll.addView(body,-1,-2);
        main.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView heading=note("Theme candidate  ·  Comparing with V7.3.8.125.220924_theme_100");
        heading.setTextColor(palette.accent);
        body.addView(heading);
        TextView report=note("Checking local app details…");
        report.setTextColor(palette.ink);
        report.setBackground(shape(palette.panel,palette.line));
        body.addView(report);
        body.addView(note("Listed means a component or configuration entry was found. Access and playback still need testing. Results stay on the stereo."));
        addRow(body,button("Bluetooth details",this::bluetoothDetails));
        int request=generation;
        worker.execute(()->{
            String text=ThemeCheck.read(getApplicationContext());
            runOnUiThread(()->{if(request==generation&&page==THEME_CHECK)report.setText(text);});
        });
    }
    private void shuffleSettings(){
        page=SHUFFLE;
        LinearLayout frame=frame("Shuffle themes");
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=layout(true);
        scroll.addView(body,-1,-2);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body.addView(note("Choose how often to switch cars on Home."));
        Interval current=Interval.read(prefs);
        addRow(body,intervalButton(Interval.SECONDS_30,current),intervalButton(Interval.MINUTES_5,current));
        addRow(body,intervalButton(Interval.MINUTES_10,current),intervalButton(Interval.MINUTES_15,current));
        addRow(body,intervalButton(Interval.OFF,current));
    }
    private Button intervalButton(Interval option,Interval current){
        boolean selected=option==current;
        Button choice=button(option.label+(selected?"   ✓":""),()->{
            if(!selected){
                option.save(prefs);
                // Settings has already suspended the callback. Start a full period back on Home.
                rotation=null;
            }
            settings();
        });
        choice.setContentDescription(option.label);
        choice.setSelected(selected);
        choice.setGravity(Gravity.CENTER);
        choice.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(22));
        if(selected)choice.setTextColor(palette.accent);
        return choice;
    }
    void allApps(){list(DRAWER);}
    boolean labBuild(){return "in.quietdrive.lab".equals(getPackageName());}
    void stereoLab(int section){
        if(page!=LAB)labFromPlayer=page==PLAYER_PAGE;
        labTab=section;
        page=LAB;
        String heading="Stereo lab";
        try{
            String version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
            if(version!=null)heading+="   ·   "+version;
        }catch(PackageManager.NameNotFoundException ignored){}
        LinearLayout frame=frame(heading,button("Audio player",()->tab(PLAYER,false)));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        lab=new StereoLab(this,frame,section,worker);
        if(active)lab.resume();
    }
    boolean labActive(StereoLab source){return active&&page==LAB&&lab==source;}
    boolean labLinked(){return configured()&&factoryPlayer();}
    boolean labInputReady(){
        return !labBuild()&&labLinked()&&link.canRequestInput();
    }
    // Explicit, visible return-test gesture only. Never infer a silent speaker
    // from metadata, app startup, or a user pressing Play, Next or Previous.
    boolean requestLabInput(StereoLab source){
        if(!labActive(source)||labTab!=0||!hasWindowFocus()||!labInputReady())return false;
        try{
            AudioManager audio=getSystemService(AudioManager.class);
            if(audio==null||audio.getMode()!=AudioManager.MODE_NORMAL)return false;
        }catch(RuntimeException unavailable){return false;}
        return link.requestInput();
    }
    boolean labConfigured(){return configured();}
    void labAllow(){requestPermissions(new String[]{Devices.permission()},LAB_NEARBY);}
    void labLaunch(boolean floating){
        if(!active||page!=LAB||!labLinked())return;
        Intent music=link.musicIntent();
        if(music==null||!launchShortcut(BLUETOOTH,music,floating))
            toast("Music unavailable. Check your selected Bluetooth app.");
    }
    void labPhone(int destination){
        if(!active||page!=LAB)return;
        Intent target=configured()?FactoryTabs.intent(link,destination):null;
        if(target==null||!launchShortcut(BLUETOOTH,target))stock();
    }
    private void chooseRaceSound(){
        if(importingSound||!active||page!=PREFS)return;
        android.app.AlertDialog.Builder dialog=new android.app.AlertDialog.Builder(this,
                palette.light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Race sound")
            .setMessage("Replace the built-in Ka-Chow with a local MP3 or WAV up to 1.5 seconds and 256 KB. Remove your clip to restore the original.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Choose file",(d,w)->{
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("audio/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
                try{startActivityForResult(i,CHOOSE_SOUND);}
                catch(android.content.ActivityNotFoundException missing){
                    try{startActivityForResult(i.setAction(Intent.ACTION_GET_CONTENT),CHOOSE_SOUND);}
                    catch(RuntimeException unavailable){toast("No audio file picker available.");}
                }catch(RuntimeException unavailable){toast("Could not open the audio picker.");}
            });
        if(RaceClip.file(this).isFile())dialog.setNeutralButton("Remove clip",(d,w)->{
            if(RaceClip.file(this).delete())settings();
            else toast("Could not remove the saved clip.");
        });
        dialog.show();
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=CHOOSE_SOUND||result!=RESULT_OK||data==null||importingSound)return;
        android.net.Uri selected=data.getData();
        importingSound=true;
        worker.execute(()->{
            boolean ok=RaceClip.save(getApplicationContext(),selected);
            runOnUiThread(()->{
                importingSound=false;
                if(isDestroyed()||isFinishing())return;
                if(ok){
                    prefs.edit().putBoolean("raceSound",true).apply();
                    if(page==PREFS)settings();
                    toast("Race sound saved. Tap the red bolt on Home.");
                }else toast("Choose a playable clip up to 1.5 seconds and 256 KB.");
            });
        });
    }
    void settings() {
        if(labBuild()){stereoLab(0);return;}
        page=PREFS;
        LinearLayout frame=frame("Settings",button("Setup & checks",this::checks));
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=layout(true);
        scroll.addView(body,-1,-2);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button theme=button("Themes    "+palette.name+(palette.light?" · Light":" · Dark"),this::themes);
        theme.setTextColor(palette.accent);
        addRow(body,theme,button("Preview home",()->home(true)));
        Button update=button("Check for updates    ·    GitHub",()->checkUpdates(UpdatePanel::fetch));
        Button labButton=button("Stereo lab",()->stereoLab(0));
        labButton.setTextColor(palette.accent);
        addRow(body,labButton,update);
        addRow(body,button("Vehicle speed    "+(prefs.contains(OBD_ADDRESS)?"On":"Off"),this::speedSettings),
            button("Bluetooth details",this::bluetoothDetails));
        Button pinned=button("Pinned apps",()->list(DRAWER,true));
        if(CarMotion.ENABLED){
            Interval interval=Interval.read(prefs);
            Button shuffle=button("Shuffle themes    "+interval.label,this::shuffleSettings);
            if(interval!=Interval.OFF)shuffle.setTextColor(palette.accent);
            addRow(body,shuffle,pinned);
        }else addRow(body,pinned);
        addRow(body,toggle("Wi-Fi shortcut","wifiShortcut",true),button("Recommended apps",this::recommended));
        addRow(body,button("Theme check",this::themeCheck),button("Bluetooth app",()->list(BLUETOOTH)),
            button("Equalizer app",()->list(EQUALIZER)));
        Button playbackControls=toggle("Playback controls","transport",true);
        Button songAccess=button("Song access",this::allowSongs);
        if(stereoOnly()){
            playbackControls.setEnabled(false);
            playbackControls.setText("Stereo controls only");
        }
        if(CarMotion.ENABLED){
            Button timing=button("",()->{});
            Runnable label=()->timing.setText("Expression timer    "+
                    (prefs.getBoolean("quickExpressions",false)?"3 sec":"5 sec"));
            label.run();
            timing.setOnClickListener(v->{
                prefs.edit().putBoolean("quickExpressions",!prefs.getBoolean("quickExpressions",false)).apply();
                label.run();
            });
            addRow(body,toggle("Car animation","motion",true),timing);
        }
        addRow(body,playbackControls,songAccess);
        addRow(body,toggle("Show system bar","bar",false),toggle("Show car","car",true));
        addRow(body,button("Default home app",()->openSystem(true)),button("Default browser",this::openDefaultBrowser),
            button("System settings",()->openSystem(false)));
        Button clip=button("Choose race sound",this::chooseRaceSound);
        addRow(body,clip,toggle("Race sound","raceSound",true));
        if(CarMotion.ENABLED)addRow(body,stereoOnly()?button("Stereo only    On",this::bluetoothDetails):toggle("Automatic slide","slide",false));
    }
}
