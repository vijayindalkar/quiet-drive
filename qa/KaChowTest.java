package in.quietdrive.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.AudioManager;
import android.view.View;
import java.util.concurrent.TimeUnit;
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
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class KaChowTest {
    private HomeActivity app;
    private ActivityController<HomeActivity> activity;
    @Before public void start(){
        activity=Robolectric.buildActivity(HomeActivity.class,
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)).setup();
        app=activity.get();
        app.showHome();waitMs(32);
    }
    @After public void close(){activity.close();}
    private DashboardView home(){return ReflectionHelpers.getField(app,"dashboard");}
    private Object race(){return ReflectionHelpers.getField(home(),"race");}
    private View button(){
        DashboardView view=home();
        for(int i=0;i<view.getChildCount();i++){
            View child=view.getChildAt(i);
            if("Ka-Chow!".contentEquals(String.valueOf(child.getContentDescription())))return child;
        }
        return null;
    }
    private void tap(){
        assertNotNull(button());
        assertTrue(home().isAttachedToWindow());
        // Legacy Robolectric attaches the hierarchy with a GONE window even
        // after resume. Model a foreground window before dispatching a tap.
        Object attach=ReflectionHelpers.getField(home(),"mAttachInfo");
        ReflectionHelpers.setField(attach,"mWindowVisibility",View.VISIBLE);
        assertEquals(View.VISIBLE,home().getWindowVisibility());
        assertTrue(button().performClick());
    }
    private void waitMs(long duration){
        ShadowLooper.getShadowMainLooper().idleFor(duration,TimeUnit.MILLISECONDS);
    }
    @Test public void onDemandAndCancellableWithoutLeavingHomeOrStartingAPlayer(){
        AudioManager audio=(AudioManager)app.getSystemService(Context.AUDIO_SERVICE);
        Object focus=shadowOf(audio).getLastAudioFocusRequest();
        DashboardView dashboard=home();
        assertNull(race());tap();assertNotNull(race());tap();assertNull(race());
        tap();assertNotNull(race());app.onBackPressed();assertNull(race());
        assertSame(dashboard,home());assertFalse(app.isFinishing());
        tap();waitMs(3200);assertNull(race());
        assertSame(focus,shadowOf(audio).getLastAudioFocusRequest());
        assertNull(shadowOf(app).getNextStartedActivity());
        assertSame(dashboard,home());
    }
    private void animationScale(float value){
        ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,
            "setDurationScale",ReflectionHelpers.ClassParameter.from(float.class,value));
    }
    @Test public void editionChangesTheTimingAndHiddenWindowsCancelTheEffect(){
        float scale=android.animation.ValueAnimator.areAnimatorsEnabled()?1f:0f;
        try{
            animationScale(1f);
            tap();assertNotNull(race());
            assertEquals(Boolean.valueOf(CarMotion.ENABLED),ReflectionHelpers.getField(home(),"raceMoves"));
            waitMs(1950);
            if(CarMotion.ENABLED)assertNotNull(race());else assertNull(race());
            waitMs(1000);assertNull(race());
            tap();assertNotNull(race());
            home().onWindowVisibilityChanged(View.GONE);assertNull(race());
            home().onWindowVisibilityChanged(View.VISIBLE);assertNull(race());
            animationScale(0f);
            tap();assertNotNull(race());
            assertEquals(Boolean.FALSE,ReflectionHelpers.getField(home(),"raceMoves"));
            waitMs(1850);assertNull(race());
        }finally{
            animationScale(scale);
        }
    }
    @Test public void speedGateStopsAndNeverAutomaticallyRestarts(){
        DashboardView dashboard=home();
        dashboard.speed(true,-1,"Waiting");tap();assertNull(race());
        dashboard.speed(true,0,"");tap();assertNotNull(race());
        dashboard.speed(true,2,"");assertNull(race());tap();assertNull(race());
        dashboard.speed(true,0,"");assertNull(race());tap();assertNotNull(race());
        dashboard.speed(true,-1,"No reading");assertNull(race());
        dashboard.speed(false,-1,"");assertNull(race());
    }
    @Test public void staticPoseExpiresAndTheCarAndWifiMayBeHidden(){
        app.getSharedPreferences("quiet",Context.MODE_PRIVATE).edit().putBoolean("motion",false)
            .putBoolean("wifiShortcut",false).putBoolean("car",false).putBoolean("transport",false).apply();
        app.showHome();waitMs(32);
        tap();assertNotNull(race());
        assertEquals(Boolean.FALSE,ReflectionHelpers.getField(home(),"raceMoves"));
        waitMs(1500);assertNotNull(race());waitMs(400);assertNull(race());
    }
    @Test public void cancelsOnLeaveAndStaysOffOtherTabs(){
        DashboardView first=home();
        tap();activity.pause();assertNull(race());activity.resume();assertNull(race());
        tap();app.tab(Dashboard.PLAYER,false);assertNull(button());
        assertNull(ReflectionHelpers.getField(first,"race"));
        app.tab(Dashboard.BLUETOOTH,false);assertNull(button());
        app.showHome();waitMs(32);assertNotNull(button());assertNull(race());
    }
    @Test public void bothEditionsRenderThePoseAndReleaseIt(){
        tap();assertNotNull(race());
        KaChow overlay=(KaChow)race();
        for(int[] size:new int[][]{{800,480},{1024,552},{1024,600},{600,1024}}){
            int w=size[0],h=size[1];
            DashboardView view=home();
            view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                         View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            view.layout(0,0,w,h);
            Bitmap pixels=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(pixels);
            view.draw(canvas);
            int saves=canvas.getSaveCount();
            for(float t:new float[]{0,.18f,.5f,.72f,1}){
                overlay.draw(canvas,w,h/2,t);
                assertEquals(saves,canvas.getSaveCount());
            }
            pixels.recycle();
        }
        tap();assertNull(race());
    }
}
