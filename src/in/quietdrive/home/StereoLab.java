package in.quietdrive.home;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import static in.quietdrive.home.Dashboard.*;

/** Four user-started parked trials. One page, no background auto-start or remote play. */
final class StereoLab {
    private final HomeActivity host;
    private final ExecutorService worker;
    private final LinearLayout body;
    private final int section;
    private Button source,launch,overlay,probe,stop;
    private TextView status,reading;
    private AppleMediaProbe apple;
    private AlertDialog picker;
    private int generation;

    StereoLab(HomeActivity app,LinearLayout frame,int section,ExecutorService worker){
        host=app;this.section=section;this.worker=worker;
        LinearLayout tabs=new LinearLayout(app);
        String[] names={"Return test","iPhone","Phonebook","Hardware"};
        for(int i=0;i<names.length;i++){
            int page=i;
            Button tab=app.button(names[i],()->{if(active())app.stereoLab(page);});
            tab.setSelected(i==section);
            if(tab.isSelected())tab.setTextColor(app.palette.accent);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(0,0,0,0);
            tab.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,app.px(16));
            LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(0,-1,1);
            cell.setMargins(app.px(4),0,app.px(4),0);
            tabs.addView(tab,cell);
        }
        frame.addView(tabs,-1,app.px(50));
        ScrollView scroll=new ScrollView(app);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=new LinearLayout(app);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0,app.px(6),0,app.px(12));
        scroll.addView(body,-1,-2);
        if(section==0)returnTest();
        if(section==1)iphone();
        if(section==2)phonebook();
        if(section==3)hardware();
    }
    private boolean active(){return host.labActive(this);}
    private TextView info(String label){
        TextView v=host.note(label);body.addView(v);return v;
    }
    private TextView heading(String text){
        TextView v=info(text);v.setTextColor(host.palette.ink);return v;
    }
    private Button action(String label,Runnable run){
        Button b=host.button(label,()->{if(active())run.run();});
        b.setGravity(Gravity.CENTER);
        b.setPadding(host.px(5),0,host.px(5),0);
        return b;
    }
    private void row(Button... buttons){host.addRow(body,buttons);}
    private void returnTest(){
        status=heading("Checking the stereo player…");
        source=action("Link Bluetooth",()->{
            if(host.labConfigured()||!host.supportsPlayer())host.bluetoothDetails();
            else host.chooseSource();
        });
        row(source,action("Choose Bluetooth app",()->host.list(BLUETOOTH)));
        launch=action("Open music",()->host.labLaunch(false));
        launch.setTextColor(host.palette.accent);
        overlay=action("Home button",this::offerReturn);
        row(launch,overlay);
        info("While parked, play music. Return via the 45-second Home button, notification or Recents. Factory Back can pause Spotify.");
        row(action("Bluetooth details",host::bluetoothDetails),action("Dashboard",host::showHome));
        update();
    }
    void update(){
        if(section!=0)return;
        boolean linked=host.labLinked(),pending=host.checkingPlayer();
        launch.setEnabled(linked);
        overlay.setEnabled(linked&&host.labBuild()&&ReturnButton.supported());
        source.setEnabled(!pending);
        source.setAlpha(source.isEnabled()?1f:.45f);
        launch.setAlpha(launch.isEnabled()?1f:.45f);
        overlay.setAlpha(overlay.isEnabled()?1f:.45f);
        overlay.setText(ReturnButton.allowed(host)?"Open with Home button":"Enable Home button");
        source.setText(host.labConfigured()||!host.supportsPlayer()?"Player details":"Link Bluetooth");
        status.setText(pending?"Checking the factory Bluetooth app…":
                linked?"Factory controls linked  ·  Choose a way back before starting music.":
                host.labConfigured()?"No factory match. Keep your original player and check Bluetooth details.":
                !host.supportsPlayer()?"Choose the stereo’s Bluetooth app. Turn off Stereo only in Player details.":
                "Link Bluetooth to test a return without closing the music player.");
    }
    private void offerReturn(){
        if(!host.labBuild()||!host.labLinked()||!ReturnButton.supported())return;
        if(ReturnButton.allowed(host)){host.labLaunch(true);return;}
        picker=new AlertDialog.Builder(host)
            .setTitle("Show a temporary Home button?")
            .setMessage("While parked, allow Quiet Drive Lab to display over other apps. Return here and tap Open with Home button. It can stay over other screens for up to 45 seconds. Tap × to dismiss. Android keeps this permission until you turn it off.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Open settings",(d,w)->{
                if(!active())return;
                try{host.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:"+host.getPackageName())));}
                catch(RuntimeException missing){status.setText("Overlay settings unavailable. Choose Open music and return via Recents.");}
            }).show();
    }
    private void iphone(){
        heading("Apple Media Service  ·  45-second test");
        apple=new AppleMediaProbe(host);
        probe=action("Choose iPhone",this::pickPhone);
        probe.setTextColor(host.palette.accent);
        stop=action("Stop test",()->{stopApple();reading.setText("Test stopped. No music command sent.");});
        row(probe,stop);
        testing(false);
        reading=heading("Select your paired iPhone for a snapshot of the track, artist, time and playback state.");
        info("Play a song on your iPhone and stay here. This reads Bluetooth LE metadata only. Normal music pairing may not provide this service.");
    }
    private void testing(boolean on){
        probe.setEnabled(!on);probe.setAlpha(on?.45f:1f);
        stop.setEnabled(on);stop.setAlpha(on?1f:.45f);
    }
    private void pickPhone(){
        if(Build.VERSION.SDK_INT>=31&&!host.devices().allowed()){host.labAllow();return;}
        final String[] names=apple.choices();
        if(names.length==0){reading.setText(apple.unavailable());return;}
        int session=generation;
        AlertDialog choice=new AlertDialog.Builder(host).setTitle("Which paired device is your iPhone?")
            .setItems(names,(dialog,which)->{
                if(!active()||generation!=session)return;
                testing(true);
                apple.start(which,(text,done)->{
                    if(!active()||session!=generation)return;
                    reading.setText(text);testing(!done);
                });
            }).setNegativeButton("Cancel",null).create();
        choice.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        choice.setOnDismissListener(d->{if(picker==choice)picker=null;});
        picker=choice;
        choice.show();
    }
    private void stopApple(){
        generation++;
        if(apple!=null){apple.stop();testing(false);}
    }
    private void phonebook(){
        heading("Open a screen in the original Bluetooth app");
        row(action("Stereo phonebook",()->host.labPhone(FactoryTabs.PHONEBOOK)),
                action("Paired devices",()->host.labPhone(FactoryTabs.PAIRING)));
        row(action("Stereo settings",()->host.labPhone(FactoryTabs.SETTINGS)),
                action("Bluetooth details",host::bluetoothDetails));
        info("Park and stop music first. Switching factory tabs may change the audio source. A shortcut opens the original app without importing contacts or starting a call.");
        info("If the player is unverified, the standard Bluetooth shortcut opens instead.");
    }
    private void hardware(){
        heading("Stereo hardware  ·  Android snapshot");
        row(action("Refresh",this::snapshot),action("Equalizer",()->hardwareShortcut(StereoHardware.EQ)),
            action("Wheel settings",()->hardwareShortcut(StereoHardware.WHEEL)));
        reading=heading("Checking hardware…");
        info("Android may miss audio routed through the stereo’s own controller. Confirm sound at the speakers. Open settings only while parked.");
    }
    private void snapshot(){
        final int token=++generation;
        worker.execute(()->{
            String result=StereoHardware.read(host.getApplicationContext());
            host.runOnUiThread(()->{if(active()&&generation==token)reading.setText(result);});
        });
    }
    private void hardwareShortcut(int slot){
        final int token=++generation;
        worker.execute(()->{
            Intent intent=StereoHardware.intent(host.getApplicationContext(),slot);
            host.runOnUiThread(()->{
                if(!active()||generation!=token)return;
                if(intent!=null)try{host.startActivity(intent);return;}catch(RuntimeException unavailable){}
                if(slot==StereoHardware.EQ)host.eq();else host.allApps();
            });
        });
    }
    void resume(){
        update();
        if(section==3)snapshot();
        if(section==1&&Build.VERSION.SDK_INT>=31)probe.setText(host.devices().allowed()?"Choose iPhone":"Allow nearby devices");
    }
    void pause(){
        if(picker!=null){picker.dismiss();picker=null;}
        stopApple();
        if(section==1)reading.setText("Select your paired iPhone to start a new test.");
    }
}
