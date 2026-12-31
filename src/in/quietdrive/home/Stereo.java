package in.quietdrive.home;

import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import static in.quietdrive.home.Dashboard.*;

/** On-demand panels sharing the dashboard navigation. Never creates a second audio route. */
final class Stereo {
    private final HomeActivity host;
    private final Playback playback;
    private final LinearLayout root;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::time;
    private Devices devices;
    private LinearLayout entries;
    private ScrollView deviceScroll;
    private TextView deviceTitle,reported;
    private Button switchList;
    private boolean saved;
    private boolean running,dragging;
    private Button manage,toggle,allow,sourceAction,soundHelp;
    private TextView song,artist,source,position,length,trackHint;
    private LinearLayout timeline;
    private SeekBar scrub;

    Stereo(HomeActivity host,Playback playback,int section) {
        this.host=host;this.playback=playback;
        root=box(false);
        root.setPadding(px(32),px(8),px(32),px(16));
        if(section==BLUETOOTH)devicesPage();else playerPage();
    }
    View view(){return root;}
    void resume(){
        if(running)return;
        running=true;
        if(devices!=null){devices.setOnChange(this::updateList);devices.start();updateList();report();}
        else media();
    }
    void stop(){
        running=false;
        main.removeCallbacks(tick);
        if(song!=null){song.setSelected(false);song.setText("");artist.setText("");source.setText("");}
        if(reported!=null){reported.setVisibility(View.GONE);reported.setText("");}
        if(devices!=null){devices.setOnChange(null);entries.removeAllViews();}
    }
    void permissionsChanged(){
        if(running&&devices!=null){devices.start();updateList();}
    }
    private int px(float f){return host.px(f);}
    private LinearLayout box(boolean vertical) {
        LinearLayout group=new LinearLayout(host);
        group.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        group.setGravity(Gravity.CENTER_VERTICAL);
        return group;
    }
    private void add(LinearLayout parent,View child,float weight){
        boolean vertical=parent.getOrientation()==LinearLayout.VERTICAL;
        LinearLayout.LayoutParams spec=new LinearLayout.LayoutParams(vertical?-1:0,vertical?0:-1,weight);
        int gap=px(4);spec.setMargins(gap,gap,gap,gap);parent.addView(child,spec);
    }
    private TextView label(String s,float size,int color,boolean serif) {
        TextView t=new TextView(host);t.setText(s);
        t.setTextColor(color);t.setTypeface(serif?host.headline:host.body);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);t.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        return t;
    }
    private void manageDevices(){
        if(!devices.supported()){host.stock();return;}
        if(Build.VERSION.SDK_INT>=31&&!devices.allowed()){
            host.requestPermissions(new String[]{Devices.permission()},5402);return;
        }
        try {host.startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));}
        catch(RuntimeException e){host.stock();}
    }
    private void devicesPage(){
        devices=host.devices();
        LinearLayout menu=box(true);add(root,menu,.355f);
        LinearLayout display=box(true);add(root,display,.645f);
        display.setPadding(px(16),0,0,0);
        Button refresh=host.button("Devices",()->{devices.start();showSaved(false);});
        refresh.setTextColor(host.palette.accent);
        refresh.setSelected(true);
        add(menu,refresh,1);
        add(menu,host.button("Contacts",()->host.phonePage(PhoneBook.CONTACTS)),1);
        add(menu,host.button("Recents",()->host.phonePage(PhoneBook.RECENTS)),1);
        add(menu,host.button("Dial pad",()->host.phonePage(PhoneBook.DIAL)),1);
        add(menu,host.button("Stereo Bluetooth",host::stock),1);
        LinearLayout heading=box(false);
        deviceTitle=label("Connected now",28,host.palette.ink,true);
        heading.addView(deviceTitle,new LinearLayout.LayoutParams(0,-1,1));
        switchList=host.button("",()->showSaved(!saved));
        switchList.setGravity(Gravity.CENTER);
        switchList.setTextColor(host.palette.accent);
        heading.addView(switchList,-2,px(52));
        display.addView(heading,-1,px(68));
        reported=label("",16,host.palette.detail,false);
        reported.setVisibility(View.GONE);
        display.addView(reported,-1,px(40));
        deviceScroll=new ScrollView(host);
        entries=box(true);deviceScroll.addView(entries,-1,-2);
        display.addView(deviceScroll,new LinearLayout.LayoutParams(-1,0,1));
        manage=host.button("Manage devices",this::manageDevices);
        display.addView(manage,-1,px(56));
    }
    void report(){
        if(!running||reported==null)return;
        String name=host.stereoReport();
        reported.setVisibility(saved||name.isEmpty()?View.GONE:View.VISIBLE);
        reported.setText(name.isEmpty()?"":"Stereo report (unverified)  ·  "+name);
    }
    private void showSaved(boolean value){
        saved=value;
        deviceScroll.scrollTo(0,0);
        updateList();
    }
    private void updateList(){
        if(!running)return;
        entries.removeAllViews();
        boolean supported=devices.supported(),allowed=devices.allowed();
        List<Devices.Entry> list=devices.list();
        manage.setText(!supported?"Open stereo Bluetooth":!allowed?"Allow nearby devices":"Manage devices");
        int connected=0,paired=0;
        for(Devices.Entry e:list){
            if(e.connected)connected++;
            if(e.paired)paired++;
        }
        boolean available=supported&&allowed&&devices.enabled();
        if(!available)saved=false;
        report();
        deviceTitle.setText(saved?"Saved devices":"Connected now");
        switchList.setVisibility(available&&(saved||paired>0)?View.VISIBLE:View.GONE);
        switchList.setText(saved?"Connected ("+connected+")":"Saved ("+paired+")");
        if((saved?paired:connected)==0){
            String tip=!supported?"Android Bluetooth is unavailable. Use Stereo Bluetooth for the original device list.":
                !allowed?"Allow nearby devices to show phones Android can see.":
                !devices.enabled()?"Android Bluetooth is off. The stereo may use its own Bluetooth module.":
                saved?"No saved devices reported by Android.":
                "No live connection reported by Android. Open Stereo Bluetooth to see the active phone.";
            TextView empty=label(tip,18,host.palette.detail,false);
            empty.setSingleLine(false);empty.setMaxLines(6);empty.setLineSpacing(px(3),1);
            entries.addView(empty,-1,-2);
        }
        for(Devices.Entry e:list){
            if(saved?!e.paired:!e.connected)continue;
            LinearLayout row=box(false);row.setPadding(px(16),0,px(16),0);
            row.setBackground(host.surface());
            row.setFocusable(true);
            row.setOnClickListener(v->manageDevices());
            row.addView(label(e.name,18,host.palette.ink,false),new LinearLayout.LayoutParams(0,-1,1));
            row.addView(label("  "+e.detail,16,e.connected?host.palette.accent:host.palette.muted,false),-2,-1);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,px(64));lp.bottomMargin=px(8);
            entries.addView(row,lp);
        }
    }
    private Button transport(String title,int key) {
        Button b=host.button(title,()->host.mediaKey(key));b.setGravity(Gravity.CENTER);
        b.setPadding(px(2),0,px(2),0);b.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(17));
        return b;
    }
    private void playerPage(){
        LinearLayout left=box(true),actions=box(true);
        add(root,left,.64f);add(root,actions,.36f);
        actions.setPadding(px(16),px(12),0,px(12));
        source=label("",16,host.palette.accent,false);
        song=label("",36,host.palette.ink,true);
        if(CarMotion.ENABLED)song.setMarqueeRepeatLimit(1);
        artist=label("",18,host.palette.detail,false);
        artist.setSingleLine(false);artist.setMaxLines(2);
        add(left,source,.62f);add(left,song,1.08f);add(left,artist,1);
        scrub=new SeekBar(host);scrub.setMax(1000);scrub.setContentDescription("Track position");
        android.content.res.ColorStateList tint=android.content.res.ColorStateList.valueOf(host.palette.accent);
        scrub.setThumbTintList(tint);scrub.setProgressTintList(tint);
        scrub.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(host.palette.line));
        scrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int i,boolean user){
                if(user&&playback.snapshot().duration>0)position.setText(stamp(playback.snapshot().duration*i/1000));
            }
            public void onStartTrackingTouch(SeekBar b){dragging=true;}
            public void onStopTrackingTouch(SeekBar b){
                dragging=false;Playback.Snapshot state=playback.snapshot();
                if(!host.checkingPlayer()&&state.canSeek)playback.seek(state.duration*b.getProgress()/1000);
            }
        });
        timeline=box(false);
        position=label("",14,host.palette.ink,false);length=label("",14,host.palette.ink,false);length.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        timeline.addView(position,px(62),-1);
        timeline.addView(scrub,new LinearLayout.LayoutParams(0,-1,1));
        timeline.addView(length,px(62),-1);add(left,timeline,.85f);
        trackHint=label("",15,host.palette.accent,false);
        trackHint.setVisibility(View.GONE);
        add(left,trackHint,.85f);
        LinearLayout keys=box(false);
        toggle=transport("Play / pause",KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        toggle.setTextColor(host.palette.accent);
        add(keys,transport("Previous",KeyEvent.KEYCODE_MEDIA_PREVIOUS),1);
        add(keys,toggle,1.24f);add(keys,transport("Next",KeyEvent.KEYCODE_MEDIA_NEXT),1);
        add(left,keys,1.4f);
        add(actions,host.button("Stereo Bluetooth",host::stockMusic),1);
        if(host.supportsPlayer()){
            sourceAction=host.button("Link Bluetooth",()->{
                if(host.livePlayer())host.requestTitle();else host.chooseSource();
            });
            add(actions,sourceAction,1);
        }
        add(actions,host.button("Equalizer",host::eq),1);
        allow=host.button("Song access",host::allowSongs);
        add(actions,allow,1);
        if(!host.labBuild()){
            soundHelp=host.button("No sound?",()->{
                if(running&&host.labLinked())host.stereoLab(0);
            });
            soundHelp.setVisibility(View.GONE);
            add(actions,soundHelp,1);
        }
    }
    void media(){
        if(!running||song==null)return;
        Playback.Snapshot s=playback.snapshot();
        boolean limited=!s.allowed&&host.lowRamLimit();
        boolean checking=host.checkingPlayer();
        if(soundHelp!=null)soundHelp.setVisibility(s.factory?View.VISIBLE:View.GONE);
        if(sourceAction!=null){
            boolean busy=checking||host.requestingTitle();
            sourceAction.setVisibility(host.testingPlayer()||!host.supportsPlayer()?View.GONE:View.VISIBLE);
            sourceAction.setEnabled(!busy);
            sourceAction.setText(checking?"Checking…":host.requestingTitle()?"Requesting…":host.factoryPlayer()?"Refresh title":
                    host.livePlayer()?"Request title":"Link Bluetooth");
            sourceAction.setTextColor(busy?host.palette.detail:host.palette.accent);
        }
        timeline.setVisibility(s.factory||checking?View.GONE:View.VISIBLE);
        trackHint.setVisibility(s.factory?View.VISIBLE:View.GONE);
        if(s.factory)trackHint.setText(host.titleStatus());
        if(checking)source.setText("Checking factory Bluetooth…");
        else if(s.factory)source.setText(s.reportedTitle?"Factory controls  ·  Reported title":"Factory controls");
        else if(s.reportedTitle)source.setText(s.active?"Stereo report  ·  Unverified":"Stereo report  ·  No controls");
        else if(s.linked&&!s.active)source.setText(host.livePlayer()?"BT player  ·  No controls":"Bluetooth test  ·  No player control");
        else source.setText(s.active?(s.playing?"Playing":s.known?"Paused":"Player")+"  ·  "+s.player:"Bluetooth audio");
        String title=!s.title.isEmpty()?s.title:s.factory?"Bluetooth music":s.active?"Title unavailable":host.livePlayer()?"Waiting for Bluetooth":limited?"Stereo player":
            s.allowed||host.labBuild()?"Use stereo player":"Song access is off";
        // This panel has no live speed reader. If the owner uses OBD,
        // keep titles stationary away from Home until speed is known again.
        android.content.SharedPreferences prefs=host.getSharedPreferences("quiet",0);
        boolean scroll=CarMotion.ENABLED&&prefs.getBoolean("motion",true)&&!prefs.contains("obdAddress")&&
            Settings.Global.getFloat(host.getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1)>0;
        song.setEllipsize(scroll?TextUtils.TruncateAt.MARQUEE:TextUtils.TruncateAt.END);
        if(!title.contentEquals(song.getText()))song.setText(title);
        song.setSelected(scroll);
        String info=s.artist.isEmpty()?s.album:s.album.isEmpty()?s.artist:s.artist+"  ·  "+s.album;
        artist.setText(!info.isEmpty()?info:s.factory?
            (soundHelp!=null?"If your phone is playing but the speakers are silent, tap “No sound?”":
             "Open Stereo Bluetooth once, then return via Recent apps."):s.linked&&!s.active?"Use the music tab in Stereo Bluetooth.":limited?"Low RAM mode limits song access. Use Stereo Bluetooth.":
            host.labBuild()?"Open Stereo lab to link the factory player.":
            !s.allowed?"Enable song access for Android players or open Stereo Bluetooth.":
            !s.active?"Android isn’t sharing a player. Use the music tab in Stereo Bluetooth for track controls.":
            "No artist information shared");
        toggle.setText(!s.known?"Play / pause":s.playing?"Pause":"Play");
        allow.setText(host.labBuild()?"Stereo lab":s.allowed||limited||host.livePlayer()?"Bluetooth details":"Song access");
        allow.setOnClickListener(v->{
            if(host.labBuild())host.stereoLab(0);
            else if(playback.snapshot().allowed||host.lowRamLimit()||host.livePlayer())host.bluetoothDetails();
            else host.allowSongs();
        });
        scrub.setEnabled(!checking&&s.canSeek);
        time();
    }
    private void time(){
        main.removeCallbacks(tick);
        if(!running||song==null)return;
        Playback.Snapshot s=playback.snapshot();
        if(!dragging){
            position.setText(stamp(s.position));length.setText(stamp(s.duration));
            scrub.setProgress(s.duration>0&&s.position>=0?(int)Math.min(1000,s.position*1000/s.duration):0);
        }
        if(s.playing&&s.position>=0)main.postDelayed(tick,1000);
    }
    private static String stamp(long ms){
        if(ms<0)return "–:––";
        return String.format(Locale.ROOT,"%d:%02d",ms/60000,ms/1000%60);
    }
}
