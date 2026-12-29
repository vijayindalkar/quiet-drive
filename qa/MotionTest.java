package in.quietdrive.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Exercise the actual Home lifecycle and scheduling with a deterministic Canvas animation clock. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w1024dp-h600dp-land-mdpi",
    shadows={DriveFramesTest.Assets.class,DriveFramesTest.Codec.class})
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class MotionTest {
    private ActivityController<HomeActivity> controller;
    private DashboardView screen;
    @Before public void start(){
        Context context=RuntimeEnvironment.getApplication();
        context.getSharedPreferences("quiet",Context.MODE_PRIVATE).edit()
            .putString("theme","pearl").putBoolean("motion",true).apply();
        DriveFramesTest.Codec.fail=false;
        controller=Robolectric.buildActivity(HomeActivity.class).setup();
        home();
    }
    private void home(){
        HomeActivity app=controller.get();
        app.showHome();
        ViewGroup root=app.findViewById(android.R.id.content);
        screen=(DashboardView)root.getChildAt(0);
        screen.measure(View.MeasureSpec.makeMeasureSpec(1024,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(552,View.MeasureSpec.EXACTLY));
        screen.layout(0,0,1024,552);
        assertTrue(screen.isAttachedToWindow());
    }
    @After public void stop(){if(controller!=null)controller.close();}
    private static void advance(long ms){
        ShadowLooper.getShadowMainLooper().idleFor(ms,TimeUnit.MILLISECONDS);
    }
    private float phase(){
        DriveFrames frames=ReflectionHelpers.getField(screen,"frames");
        return frames.phase();
    }
    private void assertIdle(){assertEquals(-1f,phase(),0);}
    private void firstWink(){
        advance(949);assertIdle();
        advance(1);assertEquals(0f,phase(),0);
    }
    @Test public void homeRepeatsEveryTenSecondsWithAnIdleInterval(){
        assertEquals(10000,Dashboard.INTERVAL);
        firstWink();
        int duration=20*Dashboard.PEARL.step;
        for(int i=0;i<2;i++){
            advance(duration-1);assertTrue(phase()>0f);
            advance(1);assertIdle();
            advance(Dashboard.INTERVAL-duration-1);assertIdle();
            advance(1);assertEquals(0f,phase(),0);
        }
    }
    @Test public void pauseCancelsCurrentAndPendingWinksAndResumeRestarts(){
        firstWink();
        controller.pause();
        assertIdle();
        advance(Dashboard.INTERVAL);assertIdle();
        controller.resume();
        firstWink();
    }
    @Test public void movingOrMissingSpeedStopsAnimationUntilAFreshZero(){
        firstWink();
        screen.speed(true,30,"OBD-II");assertIdle();
        advance(Dashboard.INTERVAL);assertIdle();
        screen.speed(true,-1,"No response");
        controller.pause().resume();
        advance(950);assertIdle();
        advance(Dashboard.INTERVAL);assertIdle();
        screen.speed(true,0,"OBD-II");
        firstWink();
        screen.speed(true,-1,"Disconnected");assertIdle();
        screen.speed(true,0,"OBD-II");
        firstWink();
    }
    @Test public void disablingCarAnimationSurvivesResumeAndSpeedChanges(){
        controller.get().getSharedPreferences("quiet",Context.MODE_PRIVATE).edit().putBoolean("motion",false).apply();
        home();advance(950);assertIdle();
        screen.speed(true,-1,"Connecting");
        screen.speed(true,0,"OBD-II");
        controller.pause().resume();
        advance(950);assertIdle();
        advance(Dashboard.INTERVAL);assertIdle();
    }
    @Test public void onlyOverflowingTitlesScheduleScrollingAndRespectReducedMotion(){
        DashboardView.Drawing drawing=new DashboardView.Drawing(controller.get(),null);
        float[] position={0};
        drawing.c=new Canvas(){
            @Override public void drawText(String text,float x,float y,Paint paint){position[0]=x;}
        };
        String title="A particularly long track name that needs a little extra space";
        drawing.next=Long.MAX_VALUE;drawing.scroll=0;
        drawing.title("Music",100,100,20,10000,-1);
        assertEquals(Long.MAX_VALUE,drawing.next);
        float width=drawing.words.measureText(title)/2;
        drawing.title(title,100,100,20,width,-1);
        assertEquals(100,position[0],0);assertEquals(1800,drawing.next);
        drawing.scroll=2200;
        drawing.title(title,100,100,20,width,-1);
        assertTrue(position[0]<100);assertEquals(50,drawing.next);
        drawing.next=Long.MAX_VALUE;drawing.scroll=-1;
        drawing.title(title,100,100,20,width,-1);
        assertEquals(100,position[0],0);assertEquals(Long.MAX_VALUE,drawing.next);
    }
}
