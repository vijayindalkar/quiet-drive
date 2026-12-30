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
    @Test public void homeRepeatsEveryFiveSecondsWithAnIdleInterval(){
        assertEquals(5000,Dashboard.INTERVAL);
        firstWink();
        int duration=DriveFrames.MOOD_MS;
        for(int i=0;i<2;i++){
            advance(duration-1);assertTrue(phase()>0f);
            advance(1);assertIdle();
            advance(Dashboard.INTERVAL-duration-1);assertIdle();
            advance(1);assertEquals(0f,phase(),0);
        }
    }
    private DriveFrames frames(){return ReflectionHelpers.getField(screen,"frames");}
    private View tapTarget(){
        controller.windowFocusChanged(true);
        // As in KaChowTest, make the simulated window visible before a tap.
        Object attach=ReflectionHelpers.getField(screen,"mAttachInfo");
        ReflectionHelpers.setField(attach,"mWindowVisibility",View.VISIBLE);
        View target=ReflectionHelpers.getField(screen,"carTarget");
        assertNotNull(target);
        assertTrue(target.hasWindowFocus());
        assertTrue(target.isFocusable()&&target.isClickable());
        return target;
    }
    @Test public void tappingTheCarStartsImmediatelyAndReplacesTheRepeatingTimer(){
        View target=tapTarget();
        assertTrue(target.performClick());
        assertEquals(0f,phase(),0);
        advance(2500);assertIdle();
        int reads=DriveFramesTest.Codec.reads;
        for(int i=1;i<=5;i++){
            assertTrue(target.performClick());
            assertEquals(i%5,frames().mood());
            assertEquals(0f,phase(),0);
            advance(100);
        }
        advance(4899);assertIdle();assertEquals(0,frames().mood());
        advance(1);assertEquals(0f,phase(),0);assertEquals(1,frames().mood());
        assertEquals(reads,DriveFramesTest.Codec.reads);
    }
    @Test public void threeSecondOptionSurvivesRecreationAndTap(){
        HomeActivity app=controller.get();
        app.getSharedPreferences("quiet",Context.MODE_PRIVATE).edit().putBoolean("quickExpressions",true).apply();
        controller.recreate();home();
        View target=tapTarget();
        firstWink();
        advance(2999);assertIdle();advance(1);assertEquals(0f,phase(),0);
        advance(400);target.performClick();assertEquals(0f,phase(),0);
        advance(2999);assertIdle();advance(1);assertEquals(0f,phase(),0);
    }
    @Test public void tappingIsBlockedDuringRaceMotionAndUnknownSpeed(){
        View target=tapTarget();
        screen.speed(true,-1,"Unknown");target.performClick();assertIdle();
        screen.speed(true,30,"Moving");target.performClick();assertIdle();
        screen.speed(true,0,"Parked");
        assertTrue(screen.toggleRace());
        assertTrue(screen.presenting());
        target.performClick();assertIdle();assertTrue(screen.presenting());
        assertTrue(screen.stopRace());
        target.performClick();assertEquals(0f,phase(),0);
        controller.pause();target.performClick();advance(5000);assertIdle();
    }
    @Test public void hitTargetBelongsToTheCarOnlyAndExcludesTransparentPixels(){
        View target=tapTarget();
        Dashboard lane=ReflectionHelpers.getField(screen,"layout");
        assertTrue(target.getLeft()>=screen.getWidth()*.3515625f);
        assertTrue(target.getTop()>=lane.headerHeight);
        assertTrue(target.getBottom()<=lane.boxes[Dashboard.PLAY].y);
        assertTrue(target.getWidth()>0&&target.getHeight()>0);
        android.graphics.Bitmap poster=frames().still;
        int color=poster.getPixel(2,2);
        int x=Math.round(lane.stageX+.1f*lane.stageW);
        int y=Math.round(lane.stageY+.1f*lane.stageW*470/836);
        try{
            poster.setPixel(2,2,0);
            assertFalse(down(target,x-target.getLeft(),y-target.getTop()));
            poster.setPixel(2,2,0xff123456);
            assertTrue(down(target,x-target.getLeft(),y-target.getTop()));
        }finally{poster.setPixel(2,2,color);}
    }
    private boolean down(View target,int x,int y){
        android.view.MotionEvent e=android.view.MotionEvent.obtain(0,0,android.view.MotionEvent.ACTION_DOWN,x,y,0);
        try{return target.onTouchEvent(e);}finally{e.recycle();}
    }
    @Test public void tappingIsAbsentForStillPortraitsAndHiddenCars(){
        Context c=controller.get();
        for(Dashboard.Palette theme:Dashboard.THEMES){
            controller.get().palette=theme;
            home();
            View target=ReflectionHelpers.getField(screen,"carTarget");
            assertEquals(theme.key,theme.hasGesture(),target!=null);
        }
        c.getSharedPreferences("quiet",Context.MODE_PRIVATE).edit().putString("theme","wagon").putBoolean("car",false).apply();
        home();
        assertNull(ReflectionHelpers.getField(screen,"carTarget"));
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
