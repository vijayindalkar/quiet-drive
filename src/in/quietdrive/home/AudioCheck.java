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
    private long started,sampledAt;
    private String away;
    private boolean pending,background;

    AudioCheck(TextView result){this.result=result;}

    boolean pending(){return pending;}
    void cancel(){
        timer.removeCallbacksAndMessages(null);
        pending=false;
        background=false;
        away=null;
    }
    private void finish(String text){
        cancel();
        result.setText(text);
    }
    void arm(){
        cancel();
        pending=true;
        result.setText("Opening the stereo player…");
        timer.postDelayed(()->finish("Player did not open. Check Settings → Bluetooth app."),5000);
    }
    void pause(){
        if(!pending)return;
        if(away!=null){finish("Test interrupted. Start again while parked.");return;}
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
        finish("Test expired. Stay in the stereo player for 15 seconds, then return.");
        return true;
    }
    void resume(){
        if(!pending || !background || expired())return;
        background=false;
        timer.removeCallbacksAndMessages(null);
        if(away==null||SystemClock.elapsedRealtime()-sampledAt<500){
            finish("No reading while away. Stay in the stereo player for 15 seconds, then return.");
            return;
        }
        result.setText("Reading Android audio after the switch…");
        timer.postDelayed(()->finish("Away    "+away+"\nBack    "+read(result.getContext())
                +"\nAndroid readings only. Check the speakers and phone separately."),2000);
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
        int count=0,playing=0,paused=0,unknown=0;
        for(MediaController c:controllers){
            try{
                if("com.android.server.telecom".equals(c.getPackageName()))continue;
            }catch(RuntimeException unavailable){ /* Include unidentifiable players in the count. */ }
            count++;
            try{
                PlaybackState state=c.getPlaybackState();
                if(state==null)unknown++;
                else if(state.getState()==PlaybackState.STATE_PLAYING)playing++;
                else if(state.getState()==PlaybackState.STATE_PAUSED)paused++;
            }catch(RuntimeException unavailable){unknown++;}
        }
        return count+(playing>0?" · "+playing+" playing":"")+(paused>0?" · "+paused+" paused":"")
                +(unknown>0?" · "+unknown+" unknown":"");
    }
}
