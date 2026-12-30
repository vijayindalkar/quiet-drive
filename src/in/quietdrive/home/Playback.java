package in.quietdrive.home;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/*
 * Session selection and media key handling adapted from Tanmay Pandey's
 * Car Home 1.3.0 Media.java, copyright 2026 Tanmay Pandey, MIT.
 * Full notice in assets/Car-Home-LICENSE.txt.
 */
final class Playback {
    static final class Snapshot {
        final String title,artist,album,player;
        final long duration,position,actions;
        final boolean allowed,active,playing,canSeek,linked,known,reportedTitle,factory;

        private Snapshot(boolean allowed,Session session,boolean linked,String name,String by,boolean factory) {
            this.factory=factory;
            this.linked=linked;
            this.allowed=allowed;
            active=session!=null;
            boolean fallback=linked&&!name.isEmpty()&&(!active||session.title.isEmpty());
            reportedTitle=fallback;
            title=fallback?name:active?session.title:"";
            // Optional track text cannot select a player. Only fill a missing
            // artist when the session and display signal agree on the title.
            boolean same=linked&&!name.isEmpty()&&name.equalsIgnoreCase(title);
            artist=active&&!fallback&&!session.artist.isEmpty()?session.artist:same?by:"";
            album=fallback?"":active?session.album:"";
            player=active?session.player:"";
            duration=active?session.duration:-1;
            position=active?estimate(session.state,duration):-1;
            actions=active && session.state!=null?session.state.getActions():0;
            playing=active && session.playing();
            known=active&&session.known();
            canSeek=active && session.seekable();
        }
        boolean supports(long action){return (actions&action)!=0;}
    }

    private final Context context;
    private final ComponentName access;
    private final Runnable onChange;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final List<Session> watched=new ArrayList<>();
    private MediaSessionManager manager;
    private Listener listener;
    private Session selected,direct;
    private boolean linked,factory;
    private String linkTitle="",linkArtist="";

    // An opt-in comparison must never control a different music app. A title
    // from the optional vendor broadcast cannot create a controller.
    void link(MediaController controller,String title,String artist){
        link(controller,title,artist,false);
    }
    void link(MediaController controller,String title,String artist,boolean factory){
        linked=true;
        this.factory=factory;
        linkTitle=title;
        linkArtist=artist;
        if(direct!=null&&direct.controller==controller)return;
        if(direct!=null){direct.detach();direct=null;}
        if(controller==null)return;
        try{
            String pkg=controller.getPackageName();
            if(BluetoothLink.bluetooth(pkg))direct=observe(controller,pkg);
        }catch(RuntimeException unavailable){ /* The browser may already have closed. */ }
    }
    void unlink(){
        if(direct!=null)direct.detach();
        direct=null;
        linkTitle=linkArtist="";
        linked=factory=false;
    }
    private Session target(){
        if(!linked)return selected;
        // This transport supplies no clock, seek state or playback acknowledgement.
        if(factory)return null;
        Session best=direct;
        for(Session s:watched){
            if(BluetoothLink.bluetooth(s.player)&&s.preferredTo(best))best=s;
        }
        return best;
    }

    Playback(Context c,Runnable onChange) {
        context=c.getApplicationContext();
        access=new ComponentName(context,MediaAccess.class);
        this.onChange=onChange;
    }

    private boolean approved() {
        // On older Android releases the session manager itself enforces access.
        if(Build.VERSION.SDK_INT<27)return true;
        try {
            NotificationManager n=context.getSystemService(NotificationManager.class);
            return n!=null && n.isNotificationListenerAccessGranted(access);
        } catch(RuntimeException unavailable) {return false;}
    }

    // Call on the main thread. Each start invalidates callbacks queued before it.
    void start() {
        stop();
        if(approved()) {
            try {
                manager=context.getSystemService(MediaSessionManager.class);
                if(manager!=null) {
                    listener=new Listener();
                    manager.addOnActiveSessionsChangedListener(listener,access,main);
                    watch(manager.getActiveSessions(access));
                }
            } catch(RuntimeException unavailable) {
                // Access may have changed or the stereo may lack the Android service.
                stop();
            }
        }
        onChange.run();
    }

    void stop() {
        unlink();
        stopWatching();
    }

    // Losing notification access removes the session list. Only unlink() may
    // remove the Bluetooth-only routing guard or the separate browser token.
    private void stopWatching() {
        Listener old=listener;
        listener=null;
        if(old!=null) {
            try {manager.removeOnActiveSessionsChangedListener(old);}
            catch(RuntimeException ignored) { /* The manager can disappear during shutdown. */ }
        }
        manager=null;
        clearSessions();
    }

    private final class Listener implements MediaSessionManager.OnActiveSessionsChangedListener {
        @Override public void onActiveSessionsChanged(List<MediaController> controllers) {
            if(this!=listener)return;
            if(approved())watch(controllers);
            else stopWatching();
            onChange.run();
        }
    }

    private void clearSessions() {
        selected=null;
        for(Session s:watched)s.detach();
        watched.clear();
    }

    private Session observe(MediaController controller,String player){
        Session s=new Session(controller,player);
        try {controller.registerCallback(s,main);s.subscribed=true;}
        catch(RuntimeException unavailable) { /* Some players only allow reads. */ }
        try {s.state=controller.getPlaybackState();}
        catch(RuntimeException unavailable) { /* Metadata may still be available. */ }
        try {s.metadata(controller.getMetadata());}
        catch(RuntimeException unavailable) { /* The controls may still work. */ }
        return s;
    }

    private void watch(List<MediaController> controllers) {
        clearSessions();
        if(controllers==null)return;
        for(MediaController controller:controllers) {
            try {
                String player=controller.getPackageName();
                if("com.android.server.telecom".equals(player))continue;
                Session s=observe(controller,player==null?"":player);
                if(s.subscribed || s.state!=null || !s.title.isEmpty())watched.add(s);
            } catch(RuntimeException ignored) { /* An individual vendor player may have closed. */ }
        }
        select();
    }

    // Use Android's priority order for ties. A player that just started wins
    // over a stale playing session, and remains selected when paused.
    private void select() {
        Session best=null;
        for(Session s:watched)if(s.preferredTo(best))best=s;
        selected=best;
    }

    private final class Session extends MediaController.Callback {
        final MediaController controller;
        final String player;
        boolean subscribed;
        PlaybackState state;
        String title="",artist="",album="";
        long duration=-1;
        Session(MediaController controller,String player) {
            this.controller=controller;
            this.player=player;
        }
        void detach() {
            if(!subscribed)return;
            try {controller.unregisterCallback(this);}
            catch(RuntimeException ignored) { /* Player has already gone away. */ }
        }
        boolean current() {
            if(direct==this)return linked;
            if(!watched.contains(this))return false;
            if(approved())return true;
            stopWatching();
            onChange.run();
            return false;
        }
        int mode(){return state==null?PlaybackState.STATE_NONE:state.getState();}
        boolean playing(){return moving(mode()) || mode()==PlaybackState.STATE_BUFFERING;}
        boolean known(){return playing()||mode()==PlaybackState.STATE_PAUSED;}
        boolean supports(long action){return state!=null && (state.getActions()&action)!=0;}
        boolean seekable(){return duration>0 && supports(PlaybackState.ACTION_SEEK_TO);}
        int priority() {
            if(moving(mode()))return 4;
            if(playing())return 3;
            if(mode()==PlaybackState.STATE_PAUSED)return 2;
            return title.isEmpty()?0:1;
        }
        boolean preferredTo(Session other){
            if(other==null)return true;
            int rank=priority(),otherRank=other.priority();
            if(rank!=otherRank)return rank>otherRank;
            // An empty browser placeholder can coexist with the real session.
            // Only use Bluetooth data to break ties between Bluetooth players.
            if(BluetoothLink.bluetooth(player)&&BluetoothLink.bluetooth(other.player)){
                if(title.isEmpty()!=other.title.isEmpty())return !title.isEmpty();
                long transport=PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS
                        |PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE;
                if(supports(transport)!=other.supports(transport))return supports(transport);
            }
            return this==selected&&other!=direct;
        }

        // Discard the metadata object after extracting text, especially album art.
        void metadata(MediaMetadata data) {
            title=artist=album="";
            duration=-1;
            if(data==null)return;
            try {
                title=text(data,MediaMetadata.METADATA_KEY_DISPLAY_TITLE,MediaMetadata.METADATA_KEY_TITLE);
                artist=text(data,MediaMetadata.METADATA_KEY_ARTIST,MediaMetadata.METADATA_KEY_ALBUM_ARTIST,
                        MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
                album=text(data,MediaMetadata.METADATA_KEY_ALBUM);
                long ms=data.getLong(MediaMetadata.METADATA_KEY_DURATION);
                if(ms>0)duration=ms;
            } catch(RuntimeException ignored) { /* Malformed or incomplete metadata. */ }
        }
        @Override public void onPlaybackStateChanged(PlaybackState next) {
            if(!current())return;
            boolean was=playing();
            state=next;
            if(this!=direct&&!was&&playing())selected=this;
            select();
            onChange.run();
        }
        @Override public void onMetadataChanged(MediaMetadata data) {
            if(!current())return;
            metadata(data);
            select();
            onChange.run();
        }
        @Override public void onSessionDestroyed() {
            if(this==direct){direct=null;detach();onChange.run();return;}
            if(!watched.remove(this))return;
            detach();
            select();
            onChange.run();
        }
    }

    private static String text(MediaMetadata data,String... keys) {
        for(String key:keys) {
            CharSequence v=data.getText(key);
            if(v==null)continue;
            String value=v.toString().replace('\n',' ').replace('\r',' ').trim();
            if(!value.isEmpty())return value;
        }
        return "";
    }
    private static boolean moving(int mode) {
        return mode==PlaybackState.STATE_PLAYING || mode==PlaybackState.STATE_FAST_FORWARDING
                || mode==PlaybackState.STATE_REWINDING;
    }
    private static long estimate(PlaybackState state,long duration) {
        if(state==null || state.getPosition()<0)return -1;
        long pos=state.getPosition(), updated=state.getLastPositionUpdateTime();
        float speed=state.getPlaybackSpeed();
        if(moving(state.getState()) && updated>0 && !Float.isNaN(speed) && !Float.isInfinite(speed)) {
            long elapsed=Math.max(0,SystemClock.elapsedRealtime()-updated);
            pos=(long)(pos+elapsed*(double)speed);
        }
        return Math.max(0,duration>0?Math.min(pos,duration):pos);
    }

    // No IPC or periodic timers here. The UI can sample while it is visible.
    Snapshot snapshot(){return new Snapshot(listener!=null,target(),linked,linkTitle,linkArtist,factory);}

    void seek(long millis) {
        Session s=target();
        if(s==null || !s.seekable() || !s.current())return;
        try {s.controller.getTransportControls().seekTo(Math.max(0,Math.min(millis,s.duration)));}
        catch(RuntimeException ignored) { /* There is no generic key for an absolute seek. */ }
    }

    private static boolean sendKey(MediaController controller,KeyEvent event) {
        try {return controller.dispatchMediaButtonEvent(event);}
        catch(RuntimeException ignored) {return false;} // A vendor session may close mid-press.
    }

    String press(int key) {
        Session s=target();
        long action;
        switch(key) {
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:action=PlaybackState.ACTION_SKIP_TO_PREVIOUS;break;
            case KeyEvent.KEYCODE_MEDIA_NEXT:action=PlaybackState.ACTION_SKIP_TO_NEXT;break;
            case KeyEvent.KEYCODE_MEDIA_PLAY:action=PlaybackState.ACTION_PLAY;break;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:action=PlaybackState.ACTION_PAUSE;break;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:action=0;break;
            default:return "";
        }
        boolean bt=s!=null&&BluetoothLink.bluetooth(s.player);
        if(s!=null&&!s.current()){
            if(linked||bt)return "Bluetooth player unavailable. Use Stereo Bluetooth.";
            s=null;
        }
        if(s!=null&&key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){
            // Some stereo apps update the getter but omit the state callback.
            // Refresh only on a manual toggle. Never guess Play on an unknown state.
            if(bt){
                int before=s.mode();
                long actions=s.state==null?0:s.state.getActions();
                try{s.state=s.controller.getPlaybackState();}
                catch(RuntimeException unavailable){s.state=null;}
                if(before!=s.mode()||actions!=(s.state==null?0:s.state.getActions())){
                    select();
                    onChange.run();
                    if(s!=target())return "Player changed. Tap again.";
                }
            }
            if(s.known())action=s.playing()?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY;
        }
        // Android's default media-button callback ignores unadvertised actions.
        // For a known BT session use one targeted request even with missing flags.
        // Keep the dedicated toggle path for a player advertising only that key.
        boolean toggle=key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE&&s!=null&&s.supports(PlaybackState.ACTION_PLAY_PAUSE);
        if(s!=null&&action!=0&&(s.supports(action)||(bt&&!toggle))) {
            try {
                MediaController.TransportControls t=s.controller.getTransportControls();
                if(action==PlaybackState.ACTION_SKIP_TO_NEXT)t.skipToNext();
                else if(action==PlaybackState.ACTION_SKIP_TO_PREVIOUS)t.skipToPrevious();
                else if(action==PlaybackState.ACTION_PAUSE)t.pause();
                else t.play();
                return linked?"Bluetooth player command sent":"";
            } catch(RuntimeException unavailable) {
                if(linked||bt)return "Bluetooth request failed. Use Stereo Bluetooth.";
            }
        }
        long now=SystemClock.uptimeMillis();
        KeyEvent down=new KeyEvent(now,now,KeyEvent.ACTION_DOWN,key,0);
        KeyEvent up=KeyEvent.changeAction(down,KeyEvent.ACTION_UP);
        if(s!=null) {
            // Some players accept media buttons without advertising transport actions.
            // Always release the same key. Either accepted event rules out a global retry.
            boolean sentDown=sendKey(s.controller,down);
            boolean sentUp=sendKey(s.controller,up);
            if(sentDown || sentUp)return linked?"Bluetooth player key sent":"";
        }
        if(linked||bt)return s==null?"No Bluetooth player. Use Stereo Bluetooth.":"Key declined. Use Stereo Bluetooth.";
        try {
            AudioManager audio=context.getSystemService(AudioManager.class);
            if(audio==null)return "Android audio unavailable";
            audio.dispatchMediaKeyEvent(down);
            audio.dispatchMediaKeyEvent(up);
            return "Android key sent. If nothing changes, open Stereo Bluetooth.";
        } catch(RuntimeException ignored) {return "Key failed. Open Stereo Bluetooth.";}
    }
}
