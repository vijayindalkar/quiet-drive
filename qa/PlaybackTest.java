package in.quietdrive.home;

import android.app.Application;
import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.content.ComponentName;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowMediaController;
import org.robolectric.shadows.ShadowMediaSessionManager;
import org.robolectric.shadows.ShadowNotificationManager;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Simulated Android 9 media sessions. No player, head unit, or live notifications. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class PlaybackTest {
    @Implements(MediaController.class)
    public static class LimitedPlayer extends ShadowMediaController {
        @Implementation @Override protected void registerCallback(MediaController.Callback cb,android.os.Handler handler){
            throw new SecurityException("This player allows snapshots only");
        }
        @Implementation @Override protected PlaybackState getPlaybackState(){
            PlaybackState value=super.getPlaybackState();
            if(value==null)throw new SecurityException("This player hides playback state");
            return value;
        }
    }
    private Application app;
    private ShadowNotificationManager notifications;
    private ShadowMediaSessionManager sessions;
    private ShadowAudioManager audio;
    private Playback playback;
    private int changes;
    private final List<String> commands=new ArrayList<>();
    private final List<String> targets=new ArrayList<>();
    private final List<KeyEvent> buttons=new ArrayList<>();
    private boolean acceptDown,acceptUp,failUp,failTransport;

    @Before public void setup() {
        app=RuntimeEnvironment.getApplication();
        notifications=Shadow.extract(app.getSystemService(NotificationManager.class));
        sessions=Shadow.extract(app.getSystemService(MediaSessionManager.class));
        audio=Shadow.extract(app.getSystemService(AudioManager.class));
        playback=new Playback(app,()->changes++);
        grant(true);
    }
    @After public void teardown() {
        playback.stop();
        sessions.clearControllers();
        ShadowLooper.idleMainLooper();
    }
    private void grant(boolean yes) {
        notifications.setNotificationListenerAccessGranted(new ComponentName(app,MediaAccess.class),yes);
    }
    private static PlaybackState state(int mode,long position,long actions) {
        return new PlaybackState.Builder().setState(mode,position,1f).setActions(actions).build();
    }
    private static MediaMetadata track(String title,long duration) {
        return new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,title)
                .putLong(MediaMetadata.METADATA_KEY_DURATION,duration).build();
    }
    private ShadowMediaController add(String appId,PlaybackState state,MediaMetadata data) throws Exception {
        // Robolectric 4.14's empty MediaSession constructor supplies no controller.
        // Use an in-memory stand-in for Android 9's player endpoint in this test only.
        Class<?> endpoint=Class.forName("android.media.session.ISessionController");
        Object player=Proxy.newProxyInstance(endpoint.getClassLoader(),new Class<?>[]{endpoint},
                (target,method,args)->{
                    String name=method.getName();
                    if(name.equals("sendMediaButton")) {
                        KeyEvent event=(KeyEvent)args[args.length-1];
                        targets.add(appId);
                        buttons.add(event);
                        if(event.getAction()==KeyEvent.ACTION_DOWN)return acceptDown;
                        if(failUp)throw new IllegalStateException("Player disconnected");
                        return acceptUp;
                    }
                    if(name.equals("seekTo"))commands.add("seek "+args[args.length-1]);
                    if(Arrays.asList("next","previous","play","pause","stop","adjustVolume","setVolumeTo")
                            .contains(name)){
                        commands.add(name);
                        if(failTransport)throw new SecurityException("Player disconnected");
                    }
                    return null;
                });
        MediaSession.Token token=Shadow.newInstanceOf(MediaSession.Token.class);
        ReflectionHelpers.setField(token,"mBinder",player);
        MediaController controller=new MediaController(app,token);
        ShadowMediaController shadow=Shadow.extract(controller);
        shadow.setPackageName(appId);
        shadow.setPlaybackState(state);
        shadow.setMetadata(data);
        sessions.addController(controller);
        return shadow;
    }
    private static void assertPair(List<KeyEvent> events,int key) {
        assertEquals(2,events.size());
        assertEquals(KeyEvent.ACTION_DOWN,events.get(0).getAction());
        assertEquals(KeyEvent.ACTION_UP,events.get(1).getAction());
        assertEquals(events.get(0).getDownTime(),events.get(1).getDownTime());
        for(KeyEvent event:events)assertEquals(key,event.getKeyCode());
    }

    private int musicVolume() {
        return app.getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_MUSIC);
    }
    private void assertPassive(int originalVolume) {
        ShadowLooper.idleMainLooper();
        assertTrue(commands.isEmpty());
        assertTrue(buttons.isEmpty());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        assertNull(audio.getLastAudioFocusRequest());
        assertNull(audio.getLastAbandonedAudioFocusRequest());
        assertNull(audio.getLastAbandonedAudioFocusListener());
        assertEquals(originalVolume,musicVolume());
        assertFalse(app.getSystemService(AudioManager.class).isStreamMute(AudioManager.STREAM_MUSIC));
    }

    @Test public void returningToPlayingBluetoothSessionDoesNotInterruptAudio() throws Exception {
        int volume=musicVolume();
        ShadowMediaController player=add("bluetooth",state(PlaybackState.STATE_PLAYING,10,
                PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY),track("One",5000));
        playback.start();
        assertTrue(playback.snapshot().playing);
        assertPassive(volume);
        playback.stop();
        assertTrue(player.getCallbacks().isEmpty());
        assertPassive(volume);
        playback.start();
        assertPassive(volume);
        assertTrue(playback.snapshot().playing);
        assertEquals("One",playback.snapshot().title);
        assertEquals(1,player.getCallbacks().size());
    }
    @Test public void audioCheckReportsOnlyCountsWithoutMetadataOrControls() throws Exception {
        int volume=musicVolume();
        add("com.android.server.telecom",state(PlaybackState.STATE_PLAYING,0,0),null);
        ShadowMediaController player=add("private.player",state(PlaybackState.STATE_PLAYING,10,0),
                track("Private song",5000));
        String text=AudioCheck.read(app);
        assertTrue(text.contains("Players 1 · 1 playing"));
        assertFalse(text.contains("Private song"));
        assertFalse(text.contains("private.player"));
        assertTrue(player.getCallbacks().isEmpty());
        player.setPlaybackState(state(PlaybackState.STATE_PAUSED,10,0));
        assertTrue(AudioCheck.read(app).contains("Players 1 · 1 paused"));
        add("unknown.state",null,null);
        assertTrue(AudioCheck.read(app).contains("Players 2 · 1 paused · 1 unknown"));
        assertPassive(volume);
    }
    @Test @Config(shadows=LimitedPlayer.class)
    public void playerRefusingCallbacksOrStateCanStillExposeAManualSnapshot() throws Exception {
        int volume=musicVolume();
        ShadowMediaController locked=add("locked",null,track("Visible",5000));
        playback.start();
        assertEquals("Visible",playback.snapshot().title);
        assertTrue(locked.getCallbacks().isEmpty());
        add("normal",state(PlaybackState.STATE_PLAYING,10,0),track("Second",5000));
        assertEquals("Second",playback.snapshot().title);
        assertTrue(AudioCheck.read(app).contains("Players 2 · 1 playing · 1 unknown"));
        assertPassive(volume);
    }

    @Test public void losingBluetoothSessionAndReopeningDoesNotSendFallbackKeys() throws Exception {
        int volume=musicVolume();
        ShadowMediaController player=add("bluetooth",state(PlaybackState.STATE_PLAYING,10,0),track("One",5000));
        playback.start();
        assertTrue(playback.snapshot().playing);
        sessions.clearControllers();
        assertPassive(volume);
        assertTrue(player.getCallbacks().isEmpty());
        assertFalse(playback.snapshot().active);
        playback.stop();
        playback.start();
        assertPassive(volume);
        assertTrue(playback.snapshot().allowed);
        assertFalse(playback.snapshot().active);
        assertEquals("",playback.snapshot().title);
    }

    @Test public void restartingObservationRecoversChangesWithoutPlayerCallbacks() throws Exception {
        int volume=musicVolume();
        ShadowMediaController player=add("bluetooth",state(PlaybackState.STATE_PAUSED,0,0),track("One",5000));
        playback.start();
        // Update only the controller's getters, simulating a missed vendor callback.
        player.setPlaybackState(state(PlaybackState.STATE_PLAYING,10,PlaybackState.ACTION_PAUSE));
        player.setMetadata(track("Two",7000));
        assertFalse(playback.snapshot().playing);
        assertEquals("One",playback.snapshot().title);
        playback.start();
        assertPassive(volume);
        assertTrue(playback.snapshot().playing);
        assertEquals("Two",playback.snapshot().title);
        assertEquals(7000,playback.snapshot().duration);
        assertEquals(1,player.getCallbacks().size());
    }

    @Test public void deniedAccessUsesOneKeyPairAndNeverReadsTheSession() throws Exception {
        grant(false);
        ShadowMediaController player=add("player",state(PlaybackState.STATE_PLAYING,10,0),track("Song",1000));
        playback.start();
        Playback.Snapshot s=playback.snapshot();
        assertFalse(s.allowed);
        assertFalse(s.active);
        assertEquals("",s.title);
        assertEquals(-1,s.position);
        assertTrue(player.getCallbacks().isEmpty());
        playback.seek(500);
        playback.press(KeyEvent.KEYCODE_MEDIA_NEXT);
        assertPair(audio.getDispatchedMediaKeyEvents(),KeyEvent.KEYCODE_MEDIA_NEXT);
        assertTrue(buttons.isEmpty());
        assertTrue(commands.isEmpty());
    }

    @Test public void tracksLiveMetadataAndClearsOldFieldsOnTrackChange() throws Exception {
        playback.start();
        assertTrue(playback.snapshot().allowed);
        assertFalse(playback.snapshot().active);
        MediaMetadata data=new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE,"internal")
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE," Song ")
                .putString(MediaMetadata.METADATA_KEY_ARTIST,"Artist")
                .putString(MediaMetadata.METADATA_KEY_ALBUM,"Album")
                .putLong(MediaMetadata.METADATA_KEY_DURATION,15000).build();
        ShadowMediaController player=add("music",state(PlaybackState.STATE_PAUSED,1050,0),data);
        Playback.Snapshot s=playback.snapshot();
        assertTrue(s.active);
        assertFalse(s.playing);
        assertEquals("music",s.player);
        assertEquals("Song",s.title);
        assertEquals("Artist",s.artist);
        assertEquals("Album",s.album);
        assertEquals(15000,s.duration);
        assertEquals(1050,s.position);
        int before=changes;
        player.executeOnMetadataChanged(track("Next",0));
        player.executeOnPlaybackStateChanged(state(PlaybackState.STATE_PLAYING,-1,0));
        ShadowLooper.idleMainLooper();
        s=playback.snapshot();
        assertTrue(changes>before);
        assertTrue(s.playing);
        assertEquals("Next",s.title);
        assertEquals("",s.artist);
        assertEquals("",s.album);
        assertEquals(-1,s.duration);
        assertEquals(-1,s.position);
        assertFalse(s.canSeek);
    }

    @Test public void prefersPlayingThenMostRecentlyStartedAndExcludesTelecom() throws Exception {
        add("com.android.server.telecom",state(PlaybackState.STATE_PLAYING,0,0),null);
        ShadowMediaController first=add("first",state(PlaybackState.STATE_PAUSED,100,0),track("One",5000));
        add("second",state(PlaybackState.STATE_PLAYING,0,0),track("Two",5000));
        playback.start();
        assertEquals("second",playback.snapshot().player);
        first.executeOnPlaybackStateChanged(state(PlaybackState.STATE_PLAYING,0,0));
        ShadowLooper.idleMainLooper();
        assertEquals("first",playback.snapshot().player);
        first.executeOnSessionDestroyed();
        ShadowLooper.idleMainLooper();
        assertEquals("second",playback.snapshot().player);
        assertTrue(first.getCallbacks().isEmpty());
    }

    @Test public void advancesOnlyWhileMovingAndClampsToDuration() throws Exception {
        long now=SystemClock.elapsedRealtime();
        PlaybackState running=new PlaybackState.Builder()
                .setState(PlaybackState.STATE_PLAYING,1500,1.5f,now).build();
        ShadowMediaController player=add("radio",running,track("One",4000));
        playback.start();
        SystemClock.sleep(1000);
        assertEquals(3000,playback.snapshot().position);
        SystemClock.sleep(2000);
        assertEquals(4000,playback.snapshot().position);
        player.executeOnPlaybackStateChanged(state(PlaybackState.STATE_BUFFERING,500,0));
        ShadowLooper.idleMainLooper();
        SystemClock.sleep(800);
        assertEquals(500,playback.snapshot().position);
    }

    @Test public void sendsOnlySupportedTransportsAndBoundsSeeks() throws Exception {
        long actions=PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_PAUSE;
        ShadowMediaController player=add("music",state(PlaybackState.STATE_PLAYING,0,actions),track("One",5000));
        playback.start();
        assertTrue(playback.snapshot().canSeek);
        assertEquals(actions,playback.snapshot().actions);
        assertTrue(playback.snapshot().supports(PlaybackState.ACTION_PAUSE));
        assertFalse(playback.snapshot().supports(PlaybackState.ACTION_PLAY));
        playback.seek(-1);
        playback.seek(2000);
        playback.seek(9000);
        playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        playback.press(KeyEvent.KEYCODE_MEDIA_NEXT);
        assertEquals(Arrays.asList("seek 0","seek 2000","seek 5000","pause","next"),commands);
        assertTrue(buttons.isEmpty());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        player.executeOnPlaybackStateChanged(state(PlaybackState.STATE_PAUSED,0,0));
        ShadowLooper.idleMainLooper();
        assertFalse(playback.snapshot().canSeek);
        playback.seek(50);
        playback.press(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        assertEquals(5,commands.size());
        assertEquals(0,playback.snapshot().actions);
        assertPair(buttons,KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        assertPair(audio.getDispatchedMediaKeyEvents(),KeyEvent.KEYCODE_MEDIA_PREVIOUS);
    }

    @Test public void sendsToggleOnlyToSelectedPlayerAndFollowsPlaybackSwitch() throws Exception {
        acceptDown=acceptUp=true;
        ShadowMediaController other=add("radio",state(PlaybackState.STATE_PAUSED,0,0),null);
        add("bluetooth",state(PlaybackState.STATE_PLAYING,-1,PlaybackState.ACTION_PLAY_PAUSE),null);
        playback.start();
        playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        assertPair(buttons,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        assertEquals(Arrays.asList("bluetooth","bluetooth"),targets);
        buttons.clear();
        targets.clear();
        other.executeOnPlaybackStateChanged(state(PlaybackState.STATE_PLAYING,0,0));
        ShadowLooper.idleMainLooper();
        playback.press(KeyEvent.KEYCODE_MEDIA_NEXT);
        assertPair(buttons,KeyEvent.KEYCODE_MEDIA_NEXT);
        assertEquals(Arrays.asList("radio","radio"),targets);
        assertTrue(commands.isEmpty());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }

    @Test public void neverRepeatsGloballyWhenEitherHalfWasAccepted() throws Exception {
        add("bluetooth",state(PlaybackState.STATE_PAUSED,-1,0),null);
        playback.start();
        for(int i=0;i<3;i++) {
            acceptDown=i!=1;
            acceptUp=i==1;
            failUp=i==2;
            buttons.clear();
            playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            assertPair(buttons,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        }
    }

    @Test public void rechecksAccessBeforeSendingTargetedKeys() throws Exception {
        acceptDown=acceptUp=true;
        add("bluetooth",state(PlaybackState.STATE_PLAYING,0,0),null);
        playback.start();
        grant(false);
        playback.press(KeyEvent.KEYCODE_MEDIA_NEXT);
        assertFalse(playback.snapshot().allowed);
        assertTrue(buttons.isEmpty());
        assertPair(audio.getDispatchedMediaKeyEvents(),KeyEvent.KEYCODE_MEDIA_NEXT);
    }

    @Test public void stopAndRevocationDetachAndIgnoreQueuedCallbacks() throws Exception {
        ShadowMediaController player=add("music",state(PlaybackState.STATE_PLAYING,0,0),track("One",5000));
        playback.start();
        playback.start();
        assertEquals(1,player.getCallbacks().size());
        MediaController.Callback stale=player.getCallbacks().get(0);
        playback.stop();
        int before=changes;
        stale.onMetadataChanged(track("Queued",5000));
        assertEquals(before,changes);
        assertFalse(playback.snapshot().active);
        assertTrue(player.getCallbacks().isEmpty());
        playback.start();
        grant(false);
        player.executeOnMetadataChanged(track("Hidden",5000));
        ShadowLooper.idleMainLooper();
        assertFalse(playback.snapshot().allowed);
        assertEquals("",playback.snapshot().title);
        assertTrue(player.getCallbacks().isEmpty());
    }

    @Test public void comparisonIdentifiesAdvertisedBluetoothKeysWithoutLeakingMetadata() throws Exception {
        add("other.player",state(PlaybackState.STATE_PLAYING,1,PlaybackState.ACTION_SKIP_TO_PREVIOUS),null);
        add("com.tw.bt",state(PlaybackState.STATE_PLAYING,1,PlaybackState.ACTION_SKIP_TO_NEXT),track("Never print",9000));
        String result=AudioCheck.read(app);
        assertTrue(result.contains("BT 1 next"));
        assertFalse(result.contains("prev"));
        assertFalse(result.contains("Never print"));
        assertTrue(commands.isEmpty());
    }

    @Test public void optionalTrackTextNeverGrantsControlsOrRetargetsAnotherPlayer() throws Exception {
        add("other.music",state(PlaybackState.STATE_PLAYING,0,PlaybackState.ACTION_SKIP_TO_NEXT),track("Other",5000));
        playback.start();
        playback.link(null,"Received","Artist");
        Playback.Snapshot s=playback.snapshot();
        assertFalse(s.active);
        assertEquals("Received",s.title);
        assertTrue(playback.press(KeyEvent.KEYCODE_MEDIA_NEXT).contains("No Bluetooth player"));
        assertTrue(commands.isEmpty());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        playback.unlink();
        assertEquals("Other",playback.snapshot().title);
    }
    @Test public void directBrowserTransportWorksWithoutAPreviouslyActiveSession() throws Exception {
        long actions=PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        ShadowMediaController player=add("com.android.bluetooth",state(PlaybackState.STATE_PLAYING,0,actions),track("First",5000));
        MediaController controller=app.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(app,MediaAccess.class)).get(0);
        sessions.clearControllers();
        playback.start();
        assertFalse(playback.snapshot().active);
        playback.link(controller,"Fallback","Singer");
        assertTrue(playback.snapshot().active);
        assertEquals("First",playback.snapshot().title);
        playback.press(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        player.executeOnPlaybackStateChanged(state(PlaybackState.STATE_PAUSED,10,actions));
        ShadowLooper.idleMainLooper();
        playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        playback.press(KeyEvent.KEYCODE_MEDIA_NEXT);
        assertEquals(Arrays.asList("previous","pause","play","next"),commands);
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        playback.stop();
        assertTrue(player.getCallbacks().isEmpty());
    }
    @Test public void bluetoothWithMissingFlagsUsesOneDirectCommandAndRefreshesMissedState() throws Exception {
        ShadowMediaController bt=add("com.tw.bt",state(PlaybackState.STATE_PLAYING,0,0),track("Music",3000));
        playback.start();
        assertPassive(musicVolume());
        playback.press(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        // The vendor did not send the state callback for this change.
        bt.setPlaybackState(state(PlaybackState.STATE_PAUSED,10,PlaybackState.ACTION_SEEK_TO));
        playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        playback.press(KeyEvent.KEYCODE_MEDIA_NEXT);
        assertEquals(Arrays.asList("previous","pause","play","next"),commands);
        assertFalse(playback.snapshot().playing);
        assertTrue(buttons.isEmpty());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void staleToggleDoesNotStartAnotherPlayerAfterRefreshingTheState() throws Exception {
        ShadowMediaController stale=add("com.tw.bt",state(PlaybackState.STATE_PLAYING,0,0),track("One",2000));
        add("com.android.bluetooth",state(PlaybackState.STATE_PAUSED,0,0),track("Two",3000));
        playback.start();
        playback.link(null,"","");
        assertEquals("One",playback.snapshot().title);
        stale.setPlaybackState(null);
        assertTrue(playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE).contains("Player changed"));
        assertEquals("Two",playback.snapshot().title);
        assertPassive(musicVolume());
    }
    @Test public void unknownStateOrToggleOnlyBluetoothUsesOneTargetedKeyWithoutGlobalRetry() throws Exception {
        ShadowMediaController bt=add("com.android.bluetooth",null,track("Music",3000));
        playback.start();
        for(PlaybackState next:new PlaybackState[]{null,
                state(PlaybackState.STATE_NONE,-1,PlaybackState.ACTION_PLAY),
                state(PlaybackState.STATE_PAUSED,0,PlaybackState.ACTION_PLAY_PAUSE)}){
            bt.setPlaybackState(next);
            buttons.clear();
            targets.clear();
            playback.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            assertPair(buttons,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            assertEquals(Arrays.asList("com.android.bluetooth","com.android.bluetooth"),targets);
            assertTrue(commands.isEmpty());
            assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        }
    }
    @Test public void revokedAccessDuringLinkedTapNeverFallsThroughToGlobalPlayer() throws Exception {
        add("com.tw.bt",state(PlaybackState.STATE_PLAYING,0,PlaybackState.ACTION_SKIP_TO_NEXT),null);
        add("other",state(PlaybackState.STATE_PLAYING,0,0),null);
        playback.start();
        playback.link(null,"","");
        grant(false);
        playback.press(KeyEvent.KEYCODE_MEDIA_NEXT);
        assertTrue(playback.snapshot().linked);
        assertFalse(playback.snapshot().allowed);
        assertFalse(playback.snapshot().active);
        playback.press(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        assertPassive(musicVolume());
    }
    @Test public void bluetoothTransportFailureDoesNotDuplicateOrRedirectATap() throws Exception {
        add("com.tw.bt",state(PlaybackState.STATE_PLAYING,0,PlaybackState.ACTION_SKIP_TO_NEXT),null);
        playback.start();
        failTransport=true;
        assertTrue(playback.press(KeyEvent.KEYCODE_MEDIA_NEXT).contains("failed"));
        assertEquals(Arrays.asList("next"),commands);
        assertTrue(buttons.isEmpty());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void activeBluetoothTitleBeatsEmptyEqualStateBrowserAndNeverUsesOtherArtists() throws Exception {
        add("com.android.bluetooth",state(PlaybackState.STATE_PLAYING,0,0),null);
        MediaController browser=app.getSystemService(MediaSessionManager.class)
                .getActiveSessions(new ComponentName(app,MediaAccess.class)).get(0);
        sessions.clearControllers();
        ShadowMediaController bt=add("com.tw.bt",state(PlaybackState.STATE_PLAYING,0,0),track("One",1000));
        playback.start();
        playback.link(browser,"One","Artist");
        assertEquals("com.tw.bt",playback.snapshot().player);
        assertEquals("One",playback.snapshot().title);
        assertEquals("Artist",playback.snapshot().artist);
        bt.executeOnMetadataChanged(track("Two",2000));
        ShadowLooper.idleMainLooper();
        assertEquals("Two",playback.snapshot().title);
        assertEquals("",playback.snapshot().artist);
        bt.executeOnSessionDestroyed();
        ShadowLooper.idleMainLooper();
        assertEquals("com.android.bluetooth",playback.snapshot().player);
        assertPassive(musicVolume());
    }
    @Test public void noSongRequestsUnlessExplicitlyEnabled(){
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->{});
        link.arm(false);
        ShadowLooper.getShadowMainLooper().idleFor(10,java.util.concurrent.TimeUnit.SECONDS);
        for(android.content.Intent i:org.robolectric.Shadows.shadowOf(app).getBroadcastIntents())
            assertNotEquals(BluetoothLink.ASK,i.getAction());
        link.afterComparison();
        assertTrue(link.ready());
        assertTrue(link.status().contains("Not offered"));
        assertFalse(playback.snapshot().active);
        link.stop();
        assertFalse(playback.snapshot().linked);
    }
    @Test public void requestedMetadataIsScopedDisplayOnlyAndExpires(){
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->{});
        link.arm(true);
        ShadowLooper.getShadowMainLooper().idleFor(8,java.util.concurrent.TimeUnit.SECONDS);
        int calls=0;
        for(android.content.Intent i:org.robolectric.Shadows.shadowOf(app).getBroadcastIntents()){
            if(BluetoothLink.ASK.equals(i.getAction())){calls++;assertEquals("com.tw.bt",i.getPackage());}
        }
        assertEquals(1,calls);
        android.content.Intent msg=new android.content.Intent(BluetoothLink.REPLY)
                .putExtra("musicTitle","Test\nTitle").putExtra("musicArtist","Artist");
        app.sendBroadcast(msg);
        ShadowLooper.idleMainLooper();
        assertEquals("",playback.snapshot().title);
        link.afterComparison();
        assertEquals("Test Title",playback.snapshot().title);
        assertEquals("Artist",playback.snapshot().artist);
        assertFalse(playback.snapshot().active);
        assertFalse(link.status().contains("Test Title"));
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        ShadowLooper.getShadowMainLooper().idleFor(9,java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("",playback.snapshot().title);
        link.stop();
        app.sendBroadcast(msg);
        ShadowLooper.idleMainLooper();
        assertEquals("",playback.snapshot().title);
    }
    private int trackRequests(){
        int count=0;
        for(Intent i:org.robolectric.Shadows.shadowOf(app).getBroadcastIntents()){
            if(!BluetoothLink.ASK.equals(i.getAction()))continue;
            assertEquals(BluetoothLink.FACTORY,i.getPackage());
            count++;
        }
        return count;
    }
    private void signal(Intent message){
        app.sendBroadcast(message);
        ShadowLooper.idleMainLooper();
    }
    private void song(String name,String artist){
        signal(new Intent(BluetoothLink.REPLY).putExtra("musicTitle",name).putExtra("musicArtist",artist));
    }
    private static void seconds(int count){
        ShadowLooper.getShadowMainLooper().idleFor(count,java.util.concurrent.TimeUnit.SECONDS);
    }
    @Test public void liveLinkNeverRequestsATrackWithoutAnExplicitTap(){
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->changes++);
        try{
            link.startLive();
            link.startLive();
            seconds(15);
            assertTrue(link.live());
            assertTrue(link.ready());
            assertFalse(link.testing());
            assertEquals(0,trackRequests());
            link.requestSong();
            seconds(10);
            assertEquals(1,trackRequests());
            song(" First\nTrack ","By");
            assertEquals("First Track",playback.snapshot().title);
            assertEquals("By",playback.snapshot().artist);
            assertFalse(playback.snapshot().active);
            song("Second",null);
            assertEquals("Second",playback.snapshot().title);
            assertEquals("",playback.snapshot().artist);
            assertFalse(link.status().contains("Second"));
            assertTrue(playback.press(KeyEvent.KEYCODE_MEDIA_NEXT).contains("No Bluetooth player"));
            assertPassive(musicVolume());
            assertEquals(1,trackRequests());
        }finally{link.stop();}
    }
    @Test public void firstPhoneLabelCanArriveAfterSongAndDoesNotExposeNumericIdentifiers(){
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->changes++);
        try{
            link.startLive();
            song("Current track","Artist");
            for(String label:new String[]{"aa-bb-cc-dd-ee-ff","AABbCCDDEeFf","+1 (000) 555-0100",""}){
                signal(new Intent(BluetoothLink.CONNECTED).putExtra("name",label));
                assertEquals("",link.phone());
            }
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","Phone"));
            assertEquals("Phone",link.phone());
            assertTrue(playback.snapshot().reportedTitle);
            assertEquals("Current track",playback.snapshot().title);
            assertEquals("Artist",playback.snapshot().artist);
        }finally{link.stop();}
    }
    @Test public void livePhoneAcceptsOneLabelOnlyAndClearsOldTextWhenItChanges(){
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->changes++);
        try{
            link.startLive();
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name",new String[]{"  One phone  "}));
            assertEquals("One phone",link.phone());
            assertFalse(link.status().contains("One phone"));
            song("Previous track","First artist");
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name",new String[]{"One phone","Other phone"}));
            assertEquals("",link.phone());
            assertEquals("",playback.snapshot().title);
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","aa:bb:cc:dd:ee:ff"));
            assertEquals("",link.phone());
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","Phone B"));
            assertEquals("Phone B",link.phone());
            song("Track B","Other");
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","Phone C"));
            assertEquals("Phone C",link.phone());
            assertEquals("",playback.snapshot().title);
            assertEquals("",playback.snapshot().artist);
            assertFalse(playback.snapshot().active);
            assertEquals(0,trackRequests());
        }finally{link.stop();}
    }
    @Test public void livePhoneAndTrackExpireIndependentlyAfterThirtySeconds(){
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->changes++);
        try{
            link.startLive();
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","Phone"));
            seconds(10);
            song("Music","Artist");
            seconds(19);
            assertEquals("Phone",link.phone());
            seconds(1);
            assertEquals("",link.phone());
            assertEquals("Music",playback.snapshot().title);
            seconds(9);
            assertEquals("Artist",playback.snapshot().artist);
            seconds(1);
            assertEquals("",playback.snapshot().title);
            assertEquals("",playback.snapshot().artist);
            assertTrue(link.live());
            assertEquals(0,trackRequests());
            assertPassive(musicVolume());
        }finally{link.stop();}
    }
    @Test public void untrustedDisconnectClearsDisplaySignalsButCannotChangeAndroidPlayback() throws Exception {
        add("com.tw.bt",state(PlaybackState.STATE_PLAYING,0,0),track("Android song",5000));
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->changes++);
        try{
            link.startLive();
            for(Intent end:new Intent[]{new Intent(BluetoothLink.DISCONNECTED),new Intent(BluetoothLink.CLOSED),
                    new Intent(BluetoothAdapter.ACTION_STATE_CHANGED).putExtra(BluetoothAdapter.EXTRA_STATE,BluetoothAdapter.STATE_OFF)}){
                signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","Phone"));
                song("Android song","Signal artist");
                assertEquals("Signal artist",playback.snapshot().artist);
                signal(end);
                assertEquals("",link.phone());
                assertEquals("",playback.snapshot().artist);
                assertEquals("Android song",playback.snapshot().title);
                assertEquals("com.tw.bt",playback.snapshot().player);
                assertTrue(playback.snapshot().playing);
                assertTrue(playback.snapshot().linked);
            }
            assertPassive(musicVolume());
        }finally{link.stop();}
    }
    @Test public void stoppedLiveLinkDropsDelayedSignalsAndRestartsEmpty(){
        playback.start();
        BluetoothLink link=new BluetoothLink(app,playback,()->changes++);
        try{
            link.startLive();
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","Phone"));
            song("Music","Artist");
            link.stop();
            playback.stop();
            int before=changes;
            song("Delayed","Delayed artist");
            signal(new Intent(BluetoothLink.CONNECTED).putExtra("name","Delayed phone"));
            link.requestSong();
            seconds(31);
            assertEquals(before,changes);
            assertFalse(playback.snapshot().linked);
            assertEquals("",link.phone());
            assertEquals("",playback.snapshot().title);
            playback.start();
            link.startLive();
            seconds(8);
            assertEquals("",link.phone());
            assertEquals("",playback.snapshot().title);
            assertEquals(0,trackRequests());
            assertPassive(musicVolume());
        }finally{link.stop();}
    }
}
