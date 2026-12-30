package in.quietdrive.home;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.media.AudioManager;
import android.view.KeyEvent;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowNotificationManager;
import org.robolectric.shadows.ShadowPendingIntent;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ReturnShortcutTest {
    private Application app;
    private ShadowApplication shadow;
    private ShadowAudioManager audio;
    private ShadowNotificationManager notifications;

    @Before public void setup(){
        app=RuntimeEnvironment.getApplication();
        shadow=Shadow.extract(app);
        audio=Shadow.extract(app.getSystemService(AudioManager.class));
        notifications=Shadow.extract(app.getSystemService(NotificationManager.class));
    }
    @After public void finish(){
        notifications.setNotificationsEnabled(true);
        ReturnShortcut.clear(app);
    }
    private Notification note(){return notifications.getNotification(ReturnShortcut.ID);}
    private PendingIntent start(){
        assertTrue(ReturnShortcut.show(app,true));
        assertEquals("Not tapped",ReturnShortcut.testStatus());
        assertEquals(1,note().actions.length);
        return note().actions[0].actionIntent;
    }
    private Intent saved(PendingIntent tap){
        ShadowPendingIntent pending=Shadow.extract(tap);
        return pending.getSavedIntent();
    }
    private void inactive(PendingIntent tap){
        assertFalse(shadow.hasReceiverForIntent(saved(tap)));
        ShadowPendingIntent pending=Shadow.extract(tap);
        assertTrue(pending.isCanceled());
    }
    @Test public void returnByItselfNeverSendsKeys() throws Exception {
        assertTrue(ReturnShortcut.show(app));
        assertTrue(note().actions==null||note().actions.length==0);
        note().contentIntent.send();
        ShadowLooper.idleMainLooper();
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void explicitTapSendsOnlyOneNextAndPreservesReturn() throws Exception {
        PendingIntent tap=start();
        ShadowPendingIntent pending=Shadow.extract(tap);
        assertTrue(pending.isBroadcast());
        assertTrue(pending.isImmutable());
        assertNotEquals(0,pending.getFlags()&PendingIntent.FLAG_ONE_SHOT);
        assertEquals(app.getPackageName(),saved(tap).getPackage());
        assertTrue(shadow.hasReceiverForIntent(saved(tap)));
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        tap.send();
        ShadowLooper.idleMainLooper();
        inactive(tap);
        assertEquals("Android Next sent",ReturnShortcut.testStatus());
        assertNotNull(note().contentIntent);
        app.sendBroadcast(saved(tap));
        ShadowLooper.idleMainLooper();
        ReturnShortcut.clear(app);
        assertEquals("Android Next sent",ReturnShortcut.testStatus());
        List<KeyEvent> events=audio.getDispatchedMediaKeyEvents();
        assertEquals(2,events.size());
        assertEquals(KeyEvent.ACTION_DOWN,events.get(0).getAction());
        assertEquals(KeyEvent.ACTION_UP,events.get(1).getAction());
        for(KeyEvent event:events)assertEquals(KeyEvent.KEYCODE_MEDIA_NEXT,event.getKeyCode());
    }
    @Test public void actionAloneCannotTriggerAndNewTestRevokesOld(){
        PendingIntent old=start();
        app.sendBroadcast(new Intent(saved(old).getAction()).setPackage(app.getPackageName())
                .putExtra("next",true));
        ShadowLooper.idleMainLooper();
        assertEquals("Not tapped",ReturnShortcut.testStatus());
        PendingIntent current=start();
        assertNotEquals(saved(old).getAction(),saved(current).getAction());
        inactive(old);
        app.sendBroadcast(saved(old));
        ShadowLooper.idleMainLooper();
        assertTrue(shadow.hasReceiverForIntent(saved(current)));
        ReturnShortcut.clear(app);
        inactive(current);
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void timeoutRevokesEvenWhileAway(){
        PendingIntent tap=start();
        ShadowLooper.getShadowMainLooper().idleFor(120,TimeUnit.SECONDS);
        inactive(tap);
        assertEquals("Not tapped",ReturnShortcut.testStatus());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void dismissalAndOrdinaryReturnRevokeWithoutSending() throws Exception {
        PendingIntent tap=start();
        note().deleteIntent.send();
        ShadowLooper.idleMainLooper();
        inactive(tap);
        tap=start();
        assertTrue(ReturnShortcut.show(app));
        inactive(tap);
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void unavailableNotificationsDisableTest(){
        notifications.setNotificationsEnabled(false);
        assertFalse(ReturnShortcut.show(app,true));
        assertEquals("Unavailable",ReturnShortcut.testStatus());
        assertNull(note());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
    }
}
