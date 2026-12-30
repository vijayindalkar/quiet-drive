package in.quietdrive.home;

import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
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
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ThemeRotationTest {
    private static final String SHUFFLE="Shuffle themes    ";
    private ActivityController<HomeActivity> controller;
    private HomeActivity app;
    private SharedPreferences prefs;

    @Before public void open(){
        prefs=RuntimeEnvironment.getApplication().getSharedPreferences("quiet",0);
        prefs.edit().putBoolean("motion",false).putBoolean("light",true).commit();
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        controller=Robolectric.buildActivity(HomeActivity.class,home).setup().windowFocusChanged(true);
        app=controller.get();
    }
    @After public void close(){controller.close();}
    private static void seconds(long n){
        ShadowLooper.getShadowMainLooper().idleFor(n,TimeUnit.SECONDS);
    }
    private static View find(View v,String label){
        if(label.equals(v.getContentDescription()))return v;
        if(v instanceof TextView&&((TextView)v).getText().toString().startsWith(label))return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),label);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private void tap(String label){
        View v=find(app.findViewById(android.R.id.content),label);
        assertNotNull(label,v);
        assertTrue(v.performClick());
    }
    private void choose(String previous,String choice){
        tap("Settings");
        tap(SHUFFLE+previous);
        View root=app.findViewById(android.R.id.content);
        for(String label:new String[]{"30 sec","5 min","10 min","15 min","Off"}){
            View option=find(root,label);
            assertNotNull(label,option);
            assertEquals(label,previous.equals(label),option.isSelected());
        }
        tap(choice);
        assertNotNull(find(root,SHUFFLE+choice));
        tap("Back");
    }
    private void enable(){choose("Off","15 min");}
    private void verifyPeriod(int seconds){
        String key=app.palette.key;
        seconds(seconds-1);
        assertEquals(key,app.palette.key);
        seconds(1);
        assertNotEquals(key,app.palette.key);
        assertTrue(app.palette.light);
    }

    @Test public void everyTimerRepeatsAtTheSelectedIntervalAndOffCancels(){
        String[] labels={"30 sec","5 min","10 min","15 min"};
        int[] durations={30,300,600,900};
        String prior="Off";
        for(int i=0;i<labels.length;i++){
            choose(prior,labels[i]);
            assertEquals(durations[i],prefs.getInt("shuffleSeconds",-1));
            verifyPeriod(durations[i]);
            verifyPeriod(durations[i]);
            prior=labels[i];
        }
        choose(prior,"Off");
        assertNull(ReflectionHelpers.getField(app,"rotation"));
        Dashboard.Palette last=app.palette;
        seconds(1900);
        assertSame(last,app.palette);
    }
    @Test public void changingTheTimerReplacesTheOldDeadlineAndPersists(){
        choose("Off","30 sec");
        seconds(29);
        choose("30 sec","10 min");
        verifyPeriod(600);
        seconds(598);
        choose("10 min","30 sec");
        verifyPeriod(30);
        controller.recreate().windowFocusChanged(true);app=controller.get();
        verifyPeriod(30);
        choose("30 sec","Off");
        controller.recreate().windowFocusChanged(true);app=controller.get();
        assertNull(ReflectionHelpers.getField(app,"rotation"));
    }
    @Test public void existingEnabledSettingKeepsFifteenMinutesAndInvalidInputCannotLoop(){
        prefs.edit().putBoolean("shuffle",true).remove("shuffleSeconds").commit();
        controller.recreate().windowFocusChanged(true);app=controller.get();
        verifyPeriod(900);
        tap("Settings");tap(SHUFFLE+"15 min");
        app.onConfigurationChanged(app.getResources().getConfiguration());
        assertTrue(find(app.findViewById(android.R.id.content),"15 min").isSelected());
        app.onBackPressed();
        assertNotNull(find(app.findViewById(android.R.id.content),SHUFFLE+"15 min"));
        tap("Back");
        prefs.edit().putInt("shuffleSeconds",-1).commit();
        controller.recreate().windowFocusChanged(true);app=controller.get();
        assertNull(ReflectionHelpers.getField(app,"rotation"));
    }
    @Test public void shortIntervalWaitsAtSpeedThenOnlyAdvancesOnce(){
        choose("Off","30 sec");
        Dashboard.Palette first=app.palette;
        app.speedReading(35,"OBD-II");
        seconds(95);
        app.speedReading(-1,"Disconnected");
        seconds(30);
        assertSame(first,app.palette);
        app.speedReading(0,"OBD-II");
        seconds(1);
        assertNotEquals(first.key,app.palette.key);
        verifyPeriod(30);
    }
    @Test public void dismissingThePickerKeepsRemainingTime(){
        choose("Off","30 sec");
        seconds(18);
        tap("Settings");tap(SHUFFLE+"30 sec");tap("Back");tap("Back");
        verifyPeriod(12);
    }

    @Test public void optInChangesAtFifteenMinutesAndNeverRepeatsTheCurrentCar(){
        Dashboard.Palette start=app.palette;
        seconds(920);
        assertSame(start,app.palette);
        enable();
        ShadowAudioManager audio=Shadow.extract(app.getSystemService(AudioManager.class));
        for(int i=0;i<3;i++){
            Dashboard.Palette current=app.palette;
            seconds(899);
            assertSame(current,app.palette);
            seconds(1);
            assertNotEquals(current.key,app.palette.key);
            assertTrue(app.palette.light);
            assertEquals(app.palette.key,prefs.getString("theme",null));
        }
        assertNull(audio.getLastAudioFocusRequest());
        assertTrue(audio.getDispatchedMediaKeyEvents().isEmpty());
        Dashboard.Palette last=app.palette;
        controller.recreate().windowFocusChanged(true);app=controller.get();
        assertSame(last,app.palette);
        choose("15 min","Off");
        seconds(1801);
        assertSame(last,app.palette);
    }
    @Test public void manualChoiceGetsItsOwnFullInterval(){
        enable();
        seconds(880);
        tap("Themes");tap("Dark mode");
        tap("Themes");tap(Dashboard.FLASH.name);
        seconds(899);
        assertSame(Dashboard.FLASH,app.palette);
        seconds(1);
        assertNotEquals(Dashboard.FLASH.key,app.palette.key);
        assertFalse(app.palette.light);
    }
    @Test public void waitsForHomeAndWindowFocusWithoutReplayingMissedIntervals(){
        enable();
        Dashboard.Palette start=app.palette;
        tap("Audio player");
        seconds(1900);
        assertSame(start,app.palette);
        tap("Home");
        controller.pause();
        seconds(1900);
        assertSame(start,app.palette);
        controller.resume().windowFocusChanged(false);
        seconds(2);
        assertSame(start,app.palette);
        controller.windowFocusChanged(true);
        seconds(1);
        Dashboard.Palette choice=app.palette;
        assertNotEquals(start.key,choice.key);
        seconds(898);
        assertSame(choice,app.palette);
    }
    @Test public void waitsForFingerUpAndKeepsExistingSpeedDisplay(){
        enable();
        app.speedReading(35,"OBD-II");
        Dashboard.Palette start=app.palette;
        seconds(920);
        assertSame(start,app.palette);
        app.speedReading(-1,"Disconnected");
        seconds(10);
        assertSame(start,app.palette);
        long down=SystemClock.uptimeMillis();
        touch(down,MotionEvent.ACTION_DOWN);
        app.speedReading(0,"OBD-II");
        seconds(4);
        assertSame(start,app.palette);
        touch(down,MotionEvent.ACTION_UP);
        seconds(1);
        assertNotEquals(start.key,app.palette.key);
        DashboardView home=ReflectionHelpers.getField(app,"dashboard");
        assertEquals(Boolean.TRUE,ReflectionHelpers.getField(home,"hasSpeed"));
        assertEquals(Integer.valueOf(0),ReflectionHelpers.getField(home,"kmh"));
    }
    private void touch(long down,int action){
        MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,700,300,0);
        try{app.dispatchTouchEvent(e);}finally{e.recycle();}
    }

    @Test public void timerUsesTheSameExitAndArrivalAsManualSelection(){
        prefs.edit().putBoolean("motion",true).apply();
        enable();
        if(!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        Dashboard.Palette first=app.palette;
        seconds(900);
        DashboardView home=ReflectionHelpers.getField(app,"dashboard");
        DashboardView.Drawing drawing=ReflectionHelpers.getField(home,"drawing");
        assertNotNull(drawing.entry);
        assertEquals(first.hasGesture()?ThemePass.EXIT:ThemePass.WIPE,drawing.entry.exitMs);
        assertNotEquals(first.key,app.palette.key);
        assertTrue(app.palette.light);
        app.onBackPressed();
        assertFalse(home.presenting());
        assertFalse(app.isFinishing());
    }

    @Test public void overdueShuffleYieldsToLightningAndResetsOnlyOnce(){
        prefs.edit().putBoolean("motion",true).apply();
        choose("Off","30 sec");
        Dashboard.Palette first=app.palette;
        seconds(29);
        DashboardView home=ReflectionHelpers.getField(app,"dashboard");
        Object attached=ReflectionHelpers.getField(home,"mAttachInfo");
        ReflectionHelpers.setField(attached,"mWindowVisibility",View.VISIBLE);
        tap("Race Lightning McQueen and WagonR");
        assertTrue(home.presenting());
        seconds(2);
        assertSame(first,app.palette);
        seconds(2);
        assertNotEquals(first.key,app.palette.key);
        Dashboard.Palette second=app.palette;
        controller.windowFocusChanged(false);
        DashboardView after=ReflectionHelpers.getField(app,"dashboard");
        assertFalse(after.presenting());
        controller.windowFocusChanged(true);
        seconds(25);
        assertSame(second,app.palette);
    }
}
