package in.quietdrive.home;

import android.app.Application;
import android.app.KeyguardManager;
import android.content.Intent;
import android.view.WindowManager;
import android.widget.LinearLayout;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadows.ShadowSettings;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ReturnButtonTest {
    Application app;
    KeyguardManager kg;
    ReturnButton chip;
    @Before public void setup(){
        app=RuntimeEnvironment.getApplication();
        kg=app.getSystemService(KeyguardManager.class);
        shadowOf(kg).setKeyguardLocked(false);
        ShadowSettings.setCanDrawOverlays(true);
        chip=new ReturnButton(app);
    }
    @After public void clean(){
        chip.close();
        ShadowSettings.setCanDrawOverlays(false);
        shadowOf(kg).setKeyguardLocked(false);
    }
    LinearLayout show(){
        assertTrue(chip.show());
        assertTrue(chip.showing());
        return ReflectionHelpers.getField(chip,"view");
    }
    @Test public void deniedAndLockedDoNotOpenAnything(){
        ShadowSettings.setCanDrawOverlays(false);assertFalse(chip.show());
        ShadowSettings.setCanDrawOverlays(true);shadowOf(kg).setKeyguardLocked(true);
        assertFalse(chip.show());assertFalse(chip.showing());
        assertNull(shadowOf(app).getNextStartedActivity());
    }
    @Test public void homeTapDoesNotIssueCommandsOrCloseTheFactoryTask(){
        LinearLayout v=show();
        WindowManager.LayoutParams params=(WindowManager.LayoutParams)v.getLayoutParams();
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,params.type);
        assertNotEquals(0,params.flags&WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        assertEquals(WindowManager.LayoutParams.WRAP_CONTENT,params.width);
        int n=shadowOf(app).getBroadcastIntents().size();
        v.getChildAt(0).performClick();
        Intent i=shadowOf(app).getNextStartedActivity();
        assertEquals(ReturnShortcut.RETURN_HOME,i.getAction());
        assertEquals(app.getPackageName(),i.getComponent().getPackageName());
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK,i.getFlags());
        assertFalse(chip.showing());v.getChildAt(0).performClick();
        assertEquals(n,shadowOf(app).getBroadcastIntents().size());
        assertNull(shadowOf(app).getNextStartedActivity());
    }
    @Test public void timeoutAndDismissDoNothing(){
        LinearLayout stale=show();
        ShadowLooper.idleMainLooper(45001,TimeUnit.MILLISECONDS);
        assertFalse(chip.showing());stale.getChildAt(0).performClick();
        show().getChildAt(1).performClick();assertFalse(chip.showing());
        assertNull(shadowOf(app).getNextStartedActivity());
    }
    @Test public void revokeAndSwitchOffClearTheButton(){
        LinearLayout v=show();
        ShadowSettings.setCanDrawOverlays(false);
        v.getChildAt(0).performClick();assertFalse(chip.showing());
        ShadowSettings.setCanDrawOverlays(true);
        show();
        app.sendBroadcast(new Intent(Intent.ACTION_SCREEN_OFF));
        ShadowLooper.idleMainLooper();assertFalse(chip.showing());
        assertNull(shadowOf(app).getNextStartedActivity());
    }
}
