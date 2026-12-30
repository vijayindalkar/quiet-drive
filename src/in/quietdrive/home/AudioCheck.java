package in.quietdrive.home;

import android.content.ComponentName;
import android.content.Context;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.TextView;
import java.util.List;

/** A parked, opt-in comparison. One sample while away and one after returning.
 * No service, recording, commands, persistent data or assumptions about the MCU.
 */
final class AudioCheck {
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final TextView result;
    private final Runnable abort;
    private long started,sampledAt;
    private String away;
    private boolean pending,background;
    private Runnable compared;

    AudioCheck(TextView result){this(result,()->{});}
    AudioCheck(TextView result,Runnable abort){this.result=result;this.abort=abort;}

    boolean pending(){return pending;}
    void cancel(){
        timer.removeCallbacksAndMessages(null);
        pending=false;
        compared=null;
        background=false;
        away=null;
    }
    private void finish(String text){
        cancel();
        result.setText(text);
    }
    private void failed(String text){
        finish(text);
        abort.run();
    }
    void arm(){arm(null);}
    void arm(Runnable compared){
        cancel();
        this.compared=compared;
        pending=true;
        result.setText("Opening the stereo player…");
        timer.postDelayed(()->failed("Player did not open. Check Settings → Bluetooth app."),5000);
    }
    void pause(){
        if(!pending)return;
        if(away!=null){failed("Test interrupted. Start again while parked.");return;}
        timer.removeCallbacksAndMessages(null);
        background=true;
        started=SystemClock.elapsedRealtime();
        timer.postDelayed(()->{
            if(expired())return;
            // Discard a deferred background callback that may be racing the return.
            if(SystemClock.elapsedRealtime()-started>14500)return;
            away=read(result.getContext());
            sampledAt=SystemClock.elapsedRealtime();
        },12000);
    }
    private boolean expired(){
        if(SystemClock.elapsedRealtime()-started<120000)return false;
        failed("Test expired. Stay in the stereo player for 15 seconds, then return.");
        return true;
    }
    void resume(){
        if(!pending || !background || expired())return;
        background=false;
        timer.removeCallbacksAndMessages(null);
        if(away==null||SystemClock.elapsedRealtime()-sampledAt<500){
            failed("No reading while away. Stay in the stereo player for 15 seconds, then return.");
            return;
        }
        result.setText("Reading Android audio after the switch…");
        timer.postDelayed(()->{
            Runnable done=compared;
            String back=read(result.getContext());
            finish("Away    "+away+"\nBack    "+back+(done==null?
                    "\nAndroid readings only. Check the speakers and phone separately.":""));
            if(done!=null)done.run();
        },2000);
    }

    static String read(Context context){
        String music="?",volume="?";
        try {
            AudioManager audio=context.getSystemService(AudioManager.class);
            music=audio.isMusicActive()?"yes":"no";
            int stream=AudioManager.STREAM_MUSIC;
            volume=audio.getStreamVolume(stream)+"/"+audio.getStreamMaxVolume(stream)
                    +(audio.isStreamMute(stream)?" muted":"");
        } catch(RuntimeException unavailable){ /* Some stereos use a separate audio path. */ }
        return "Music "+music+"    Vol "+volume+"    Players "+players(context);
    }
    private static String players(Context context){
        List<MediaController> controllers;
        try {
            MediaSessionManager manager=context.getSystemService(MediaSessionManager.class);
            ComponentName access=new ComponentName(context,MediaAccess.class);
            controllers=manager.getActiveSessions(access);
        } catch(SecurityException denied){return "access denied";}
          catch(RuntimeException unavailable){return "?";}
        if(controllers==null)return "?";
        int count=0,playing=0,paused=0,unknown=0,bluetooth=0;
        long actions=0;
        for(MediaController c:controllers){
            boolean bt=false;
            try{
                String pkg=c.getPackageName();
                if("com.android.server.telecom".equals(pkg))continue;
                if(BluetoothLink.bluetooth(pkg)){bluetooth++;bt=true;}
            }catch(RuntimeException unavailable){ /* Include unidentifiable players in the count. */ }
            count++;
            try{
                PlaybackState state=c.getPlaybackState();
                if(bt&&state!=null)actions|=state.getActions();
                if(state==null)unknown++;
                else if(state.getState()==PlaybackState.STATE_PLAYING)playing++;
                else if(state.getState()==PlaybackState.STATE_PAUSED)paused++;
            }catch(RuntimeException unavailable){unknown++;}
        }
        String keys="";
        if((actions&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0)keys+=" prev";
        if((actions&(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE))!=0)keys+=" play/pause";
        if((actions&PlaybackState.ACTION_SKIP_TO_NEXT)!=0)keys+=" next";
        return count+(bluetooth>0?" · BT "+bluetooth+(keys.isEmpty()?" (no keys listed)":keys):"")+(playing>0?" · "+playing+" playing":"")+(paused>0?" · "+paused+" paused":"")
                +(unknown>0?" · "+unknown+" unknown":"");
    }
}
