package in.quietdrive.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.SystemClock;
import android.view.View;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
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
import org.robolectric.shadows.ShadowSystemClock;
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
    private File clip;
    @Before public void start(){
        activity=Robolectric.buildActivity(HomeActivity.class,
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)).setup();
        app=activity.get();
        clip=RaceClip.file(app);
        app.showHome();waitMs(32);
    }
    private void useCustomClip() throws IOException {
        // SoundPool is simulated. Only the file selection matters here.
        Files.write(clip.toPath(),new byte[]{1,2,3,4});
    }
    @After public void close() throws IOException {
        try{activity.close();}
        finally{if(clip!=null)Files.deleteIfExists(clip.toPath());}
    }
    private String path(){return clip.getAbsolutePath();}
    private DashboardView home(){return ReflectionHelpers.getField(app,"dashboard");}
    private Object race(){return ReflectionHelpers.getField(home(),"race");}
    private SoundPool sound(){return ReflectionHelpers.getField(home(),"raceSound");}
    // Keep the expected onset independent of the production animation constants.
    private static final int BADGE_MS=827;
    private void raceTime(int millis){
        long start=ReflectionHelpers.getField(home(),"raceStarted");
        long remaining=start+millis-SystemClock.uptimeMillis();
        assertTrue("Frame deadline passed",remaining>=0);
        // Do not pump the looper. Only the explicit view.draw below should render a frame.
        ShadowSystemClock.advanceBy(remaining,TimeUnit.MILLISECONDS);
        assertEquals(millis,SystemClock.uptimeMillis()-start);
    }
    private boolean drawBadge(){
        DashboardView view=home();
        Bitmap pixels=Bitmap.createBitmap(1024,552,Bitmap.Config.ARGB_8888);
        boolean[] badge={false};
        try{
            view.draw(new Canvas(pixels){
                @Override public void drawText(String text,float x,float y,Paint paint){
                    super.drawText(text,x,y,paint);
                    if("KA-CHOW!".equals(text)&&paint.getAlpha()>0)badge[0]=true;
                }
            });
            return badge[0];
        }finally{pixels.recycle();}
    }
    private int plays(SoundPool pool){
        return shadowOf(pool).getResourcePlaybacks(R.raw.ka_chow).size()
                +shadowOf(pool).getPathPlaybacks(path()).size();
    }
    private void assertCueOnBadge(SoundPool pool){
        assertEquals("Preloading must be silent",0,plays(pool));
        assertEquals(Boolean.valueOf(CarMotion.ENABLED),ReflectionHelpers.getField(home(),"raceMoves"));
        if(CarMotion.ENABLED){
            raceTime(BADGE_MS-1);
            assertFalse(drawBadge());assertEquals(0,plays(pool));
            raceTime(BADGE_MS);assertEquals(0,plays(pool));
        }
        assertTrue(drawBadge());assertEquals(1,plays(pool));
        assertTrue(drawBadge());assertEquals(1,plays(pool));
        raceTime(CarMotion.ENABLED?2200:1100);
        assertTrue(drawBadge());assertEquals(1,plays(pool));
    }
    private void playBuiltInOnce(){
        assertFalse(clip.exists());
        tap();assertNotNull(race());
        SoundPool pool=sound();
        assertNotNull(pool);
        shadowOf(pool).notifyResourceLoaded(R.raw.ka_chow,true);
        assertCueOnBadge(pool);
        assertEquals(1,shadowOf(pool).getResourcePlaybacks(R.raw.ka_chow).size());
        assertEquals(0,shadowOf(pool).getResourcePlaybacks(R.raw.ka_chow).get(0).loop);
        assertFalse(shadowOf(pool).wasPathPlayed(path()));
        waitMs(3200);assertNull(race());assertNull(sound());
    }
    @Test public void builtInCuePlaysByDefaultAndMuteKeepsTheVisualRace() throws IOException {
        AudioManager audio=app.getSystemService(AudioManager.class);
        try(java.io.InputStream cue=app.getResources().openRawResource(R.raw.ka_chow)){
            assertTrue(cue.read()>=0);
        }
        playBuiltInOnce();
        app.getSharedPreferences("quiet",0).edit().putBoolean("raceSound",false).apply();
        tap();assertNotNull(race());assertNull(sound());
        assertNull(shadowOf(audio).getLastAudioFocusRequest());
        assertTrue(shadowOf(audio).getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void customClipOverridesBuiltInUntilRemovedWithoutFocusOrTransport() throws IOException {
        useCustomClip();
        AudioManager audio=app.getSystemService(AudioManager.class);
        assertNull(sound());waitMs(6500);assertNull(sound());
        assertFalse(button().isSoundEffectsEnabled());
        tap();
        SoundPool pool=sound();
        assertNotNull(pool);
        shadowOf(pool).notifyPathLoaded(path(),true);
        assertCueOnBadge(pool);
        assertEquals(1,shadowOf(pool).getPathPlaybacks(path()).size());
        assertEquals(0,shadowOf(pool).getPathPlaybacks(path()).get(0).loop);
        assertFalse(shadowOf(pool).wasResourcePlayed(R.raw.ka_chow));
        tap();assertNull(sound());assertNull(race());
        Files.delete(clip.toPath());
        playBuiltInOnce();
        assertNull(shadowOf(audio).getLastAudioFocusRequest());
        assertTrue(shadowOf(audio).getDispatchedMediaKeyEvents().isEmpty());
    }
    @Test public void aCancelledOrSlowLoadCannotPlayOverAnotherRace() throws IOException {
        useCustomClip();
        tap();SoundPool first=sound();assertNotNull(first);
        tap();assertNull(sound());tap();SoundPool second=sound();assertNotSame(first,second);
        shadowOf(first).notifyPathLoaded(path(),true);
        assertFalse(shadowOf(first).wasPathPlayed(path()));
        assertSame(second,sound());waitMs(1100);
        shadowOf(second).notifyPathLoaded(path(),true);
        assertFalse(shadowOf(second).wasPathPlayed(path()));
        assertNull(sound());assertNotNull(race());
    }
    @Test public void dismissalBeforeFirstBadgeDiscardsPreloadedCue(){
        tap();SoundPool pool=sound();assertNotNull(pool);
        shadowOf(pool).notifyResourceLoaded(R.raw.ka_chow,true);
        if(CarMotion.ENABLED){raceTime(BADGE_MS-1);assertFalse(drawBadge());}
        app.onBackPressed();
        assertNull(sound());assertNull(race());
        waitMs(1200);assertFalse(drawBadge());assertEquals(0,plays(pool));
    }
    @Test public void badgeShownBeforeDecoderFinishesCanPlayOnceWhileStillInTime(){
        tap();SoundPool pool=sound();assertNotNull(pool);
        if(CarMotion.ENABLED)raceTime(BADGE_MS);
        assertTrue(drawBadge());assertEquals(0,plays(pool));
        raceTime(CarMotion.ENABLED?900:150);
        shadowOf(pool).notifyResourceLoaded(R.raw.ka_chow,true);
        assertEquals(0,plays(pool));
        assertTrue(drawBadge());assertEquals(1,plays(pool));
        assertTrue(drawBadge());assertEquals(1,plays(pool));
    }
    @Test public void missedFrameDeadlineOrIncomingCallDropsThePreloadedCue(){
        tap();SoundPool pool=sound();assertNotNull(pool);
        shadowOf(pool).notifyResourceLoaded(R.raw.ka_chow,true);
        raceTime(CarMotion.ENABLED?971:301);
        assertTrue(drawBadge());assertEquals(0,plays(pool));assertNull(sound());
        tap();tap();pool=sound();assertNotNull(pool);
        shadowOf(pool).notifyResourceLoaded(R.raw.ka_chow,true);
        AudioManager audio=app.getSystemService(AudioManager.class);
        audio.setMode(AudioManager.MODE_IN_CALL);
        try{
            if(CarMotion.ENABLED)raceTime(BADGE_MS);
            assertTrue(drawBadge());assertEquals(0,plays(pool));assertNull(sound());
        }finally{audio.setMode(AudioManager.MODE_NORMAL);}
        assertTrue(drawBadge());assertEquals(0,plays(pool));
    }
    @Test public void muteCallsAndLoadFailuresKeepTheVisualRace() throws IOException {
        useCustomClip();
        AudioManager audio=app.getSystemService(AudioManager.class);
        app.getSharedPreferences("quiet",0).edit().putBoolean("raceSound",false).apply();
        tap();assertNotNull(race());assertNull(sound());tap();
        app.getSharedPreferences("quiet",0).edit().putBoolean("raceSound",true).apply();
        audio.setMode(AudioManager.MODE_IN_CALL);
        tap();assertNotNull(race());assertNull(sound());tap();
        audio.setMode(AudioManager.MODE_NORMAL);
        tap();SoundPool pool=sound();assertNotNull(pool);
        audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
        shadowOf(pool).notifyPathLoaded(path(),true);
        assertFalse(shadowOf(pool).wasPathPlayed(path()));
        assertNull(sound());assertNotNull(race());tap();
        audio.setMode(AudioManager.MODE_NORMAL);
        tap();pool=sound();assertNotNull(pool);
        shadowOf(pool).notifyPathLoaded(path(),false);
        assertFalse(shadowOf(pool).wasPathPlayed(path()));
        assertNull(sound());assertNotNull(race());
    }
    private View button(){
        DashboardView view=home();
        for(int i=0;i<view.getChildCount();i++){
            View child=view.getChildAt(i);
            if("Race Lightning McQueen and WagonR".contentEquals(String.valueOf(child.getContentDescription())))return child;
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
        // The first layout advances Robolectric's clock. Complete it before starting the race.
        home().measure(View.MeasureSpec.makeMeasureSpec(1024,View.MeasureSpec.EXACTLY),
                       View.MeasureSpec.makeMeasureSpec(552,View.MeasureSpec.EXACTLY));
        home().layout(0,0,1024,552);
        assertTrue(button().performClick());
    }
    private void waitMs(long duration){
        ShadowLooper.getShadowMainLooper().idleFor(duration,TimeUnit.MILLISECONDS);
    }
    @Test public void tongueWinsThePhotoFinishBeforeEitherBumper(){
        // Project the bumper and tongue onto the same road plane at their respective lane heights.
        for(float half:new float[]{429,539,620,900}){
            int tip=-1,white=-1,red=-1;
            float last=Float.MAX_VALUE;
            for(int ms=0;ms<=2850;ms++){
                float t=ms/2850f,run=KaChow.travel(half,t),k=KaChow.reach(t);
                assertTrue(run<=last);last=run;
                float nose=KaChow.redX(run,t);
                float y=310+(KaChow.tipY(k)-484)*KaChow.RED_SCALE;
                float tongue=nose+KaChow.tipX(k)*KaChow.RED_SCALE-KaChow.stripe(y);
                float wagon=KaChow.wagonX(run)+40*318f/836-KaChow.stripe(171);
                float bumper=nose+18*KaChow.RED_SCALE-KaChow.stripe(310);
                if(tongue<=0&&tip<0)tip=ms;
                if(wagon<=0&&white<0)white=ms;
                if(bumper<=0&&red<0)red=ms;
                if(ms==1425){
                    assertEquals(1,k,0);
                    assertTrue(tongue < -KaChow.CHECK_WIDTH);
                    assertTrue(wagon>0&&wagon<bumper);
                }
            }
            assertTrue(tip>0&&tip+100<white&&white<red&&red<2850);
        }
    }

    @Test public void raceUsesDedicatedPictureAlongsideWagonAndKeepsTheFlashTheme() throws Exception {
        for(String path:new String[]{"mcqueen.webp","garage/flash.webp","garage/wagon.webp"}){
            try(java.io.InputStream stream=app.getAssets().open(path)){
                assertTrue(stream.read()>=0);
            }
        }
        String previous=app.getSharedPreferences("quiet",0).getString("theme",null);
        tap();assertNotNull(race());tap();assertNull(race());
        assertEquals(previous,app.getSharedPreferences("quiet",0).getString("theme",null));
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
        dashboard.speed(true,-1,"Waiting");tap();assertNull(race());assertNull(sound());
        dashboard.speed(true,0,"");tap();assertNotNull(race());
        dashboard.speed(true,2,"");assertNull(race());assertNull(sound());tap();assertNull(race());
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

    private Object entry(){
        DashboardView.Drawing drawing=ReflectionHelpers.getField(home(),"drawing");
        return drawing.entry;
    }
    private void choose(String name){
        java.util.ArrayList<View> matches=new java.util.ArrayList<>();
        app.getWindow().getDecorView().findViewsWithText(matches,name,View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        for(View v:matches)if(name.equals(v.getContentDescription())){
            assertTrue(name,v.performClick());return;
        }
        fail("Cannot find "+name);
    }
    private void selectCar(String name){choose("Themes");choose(name);waitMs(32);}
    @Test public void tileChangesUseBothPostersAndRespectMotionGuards(){
        float system=android.animation.ValueAnimator.areAnimatorsEnabled()?1f:0f;
        try{
            animationScale(1);
            assertNull(entry());
            selectCar("Flash Red");
            assertEquals(CarMotion.ENABLED,entry()!=null);
            if(CarMotion.ENABLED){
                app.onBackPressed();assertNull(entry());assertFalse(app.isFinishing());
                selectCar("Flash Red");assertNotNull(entry());tap();assertNull(entry());
                assertNotNull(race());tap();
            }
            selectCar("WagonR");assertEquals(CarMotion.ENABLED,entry()!=null);
            home().speed(true,23,"Moving");assertNull(entry());
            home().speed(true,0,"Stopped");assertNull(entry());
            app.showHome();assertNull(entry());
            selectCar(Dashboard.THEMES[2].name);assertEquals(CarMotion.ENABLED,entry()!=null);
            selectCar("Doc Hudson");assertEquals(CarMotion.ENABLED,entry()!=null);
            selectCar("Doc Hudson");assertNull(entry());
            selectCar("Flash Red");home().onWindowVisibilityChanged(View.GONE);assertNull(entry());
            home().onWindowVisibilityChanged(View.VISIBLE);assertNull(entry());
            animationScale(0);
            selectCar("WagonR");assertNull(entry());
        }finally{animationScale(system);}
    }
    @Test public void motionIsOptInAndEntryReturnsToTheExactPoster(){
        float system=android.animation.ValueAnimator.areAnimatorsEnabled()?1f:0f;
        try{
            animationScale(1);
            selectCar("Flash Red");
            DashboardView d=home();
            Bitmap b=Bitmap.createBitmap(1024,552,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(b);
            int depth=canvas.getSaveCount();
            d.draw(canvas);
            waitMs(2050);d.draw(canvas);
            assertNull(entry());assertEquals(depth,canvas.getSaveCount());
            for(Dashboard.Palette choice:Dashboard.THEMES)
                assertEquals(choice.hasGesture(),
                    KaChow.Entry.forPoster(choice.key,b)!=null);
            b.recycle();
            app.getSharedPreferences("quiet",Context.MODE_PRIVATE).edit().putBoolean("motion",false).apply();
            selectCar("Flash Red");assertNull(entry());
            app.getSharedPreferences("quiet",Context.MODE_PRIVATE).edit()
                .putBoolean("motion",true).putBoolean("car",false).apply();
            selectCar("WagonR");assertNull(entry());
        }finally{animationScale(system);}
    }
    @Test public void wheelsNeverReverseAndStopBeforeSuspensionSettles(){
        float previous=1;
        for(int n=0;n<=1500;n++){
            float fraction=KaChow.Entry.fraction(n/1500f);
            assertTrue(fraction>=0&&fraction<=previous);
            if(n>=1260)assertEquals(0,fraction,0);
            previous=fraction;
        }
    }

    @Test public void animationEndsBeforeMoodLoopAndOnSpeedInterruption(){
        if(!CarMotion.ENABLED)return;
        float system=android.animation.ValueAnimator.areAnimatorsEnabled()?1f:0f;
        try{
            animationScale(1);
            selectCar("Flash Red");
            ThemePass pass=(ThemePass)entry();
            assertNotNull(pass);
            assertEquals(ThemePass.EXIT,pass.exitMs);
            assertEquals(2000,pass.duration);
            DriveFrames frames=ReflectionHelpers.getField(home(),"frames");
            Bitmap target=Bitmap.createBitmap(1024,552,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(target);
            home().draw(c);
            waitMs(950);home().draw(c);
            assertSame(pass,entry());
            assertEquals(-1,frames.phase(),0);
            waitMs(1100);home().draw(c);assertNull(entry());
            waitMs(1000);
            assertEquals(0,frames.mood());assertTrue(frames.phase()>=0);
            selectCar("Copper");assertNotNull(entry());
            home().speed(true,-1,"Waiting");assertNull(entry());
            home().speed(true,0,"Stopped");assertNull(entry());
            selectCar("WagonR");assertNotNull(entry());
            activity.pause().resume();assertNull(entry());
            target.recycle();
        }finally{animationScale(system);}
    }

    @Test public void everyOrderedPairDrawsInBothPalettesWithBalancedCanvas(){
        if(!CarMotion.ENABLED)return;
        Bitmap from=Bitmap.createBitmap(72,40,Bitmap.Config.ARGB_8888);
        Bitmap to=Bitmap.createBitmap(72,40,Bitmap.Config.ARGB_8888);
        // Keep the render target independent of both reusable source bitmaps.
        Bitmap target=Bitmap.createBitmap(72,40,Bitmap.Config.ARGB_8888);
        android.graphics.Paint paint=new android.graphics.Paint();
        int count=0;
        for(boolean light:new boolean[]{false,true}){
            for(Dashboard.Palette a:Dashboard.THEMES)for(Dashboard.Palette b:Dashboard.THEMES){
                if(a==b)continue;
                Canvas c=new Canvas(target);int depth=c.getSaveCount();
                Dashboard layout=new Dashboard(1024,552,true,b.mode(light));
                ThemePass pass=ThemePass.create(a.mode(light),from,b.mode(light),to);
                assertNotNull(pass);
                assertEquals(a.hasGesture()?ThemePass.EXIT:ThemePass.WIPE,pass.exitMs);
                assertEquals(b.hasGesture()?ThemePass.ARRIVE:ThemePass.WIPE,pass.duration-pass.exitMs);
                for(long t:new long[]{0,pass.exitMs/2,pass.exitMs,pass.exitMs+180,pass.duration}){
                    pass.draw(c,paint,layout,t);
                    assertEquals(depth,c.getSaveCount());
                }
                count++;
            }
        }
        assertEquals(264,count);
        assertNull(ThemePass.create(Dashboard.NIGHT,from,Dashboard.FLASH,null));
        assertNull(ThemePass.create(null,null,Dashboard.THEMES[8],to));
        assertEquals(1500,ThemePass.create(Dashboard.FLASH,to,Dashboard.FLASH,to).duration);
        from.recycle();to.recycle();target.recycle();
    }
}
