package in.quietdrive.home;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Looper;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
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
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadows.ShadowArscAssetManager9;
import org.robolectric.shadows.ShadowBitmapFactory;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** The clock and poster ownership are tested independently of Android's WebP decoder. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE,shadows={DriveFramesTest.Assets.class,DriveFramesTest.Codec.class})
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class DriveFramesTest {
    @Implements(AssetManager.class)
    public static class Assets extends ShadowArscAssetManager9 {
        @Implementation protected InputStream open(String name,int mode) throws IOException {
            if(name.startsWith("scenery/")){
                if(name.equals("scenery/day.webp"))return new ByteArrayInputStream(new byte[]{99});
                for(int k=0;k<Dashboard.THEMES.length;k++)
                    if(name.equals("scenery/"+Dashboard.THEMES[k].key+".webp"))
                        return new ByteArrayInputStream(new byte[]{(byte)(20+k)});
                throw new IOException(name);
            }
            for(int i=0;i<Dashboard.THEMES.length;i++){
                String key=Dashboard.THEMES[i].key;
                String expected=key.equals("pearl")?"drive.webp":"garage/"+key+".webp";
                if(expected.equals(name))return new ByteArrayInputStream(new byte[]{(byte)(i+1)});
            }
            throw new IOException(name);
        }
    }
    @Implements(BitmapFactory.class)
    public static class Codec extends ShadowBitmapFactory {
        static boolean fail;
        static int reads;
        @Implementation protected static Bitmap decodeStream(InputStream in){
            return decodeStream(in,null,null);
        }
        @Implementation protected static Bitmap decodeStream(InputStream in,Rect pad,BitmapFactory.Options opt){
            reads++;
            if(fail)return null;
            Bitmap b=Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888);
            try{b.eraseColor(0xff000000|in.read());}catch(IOException e){return null;}
            return b;
        }
    }

    private DriveFrames frames;
    private Context app;
    private int invalidations;
    @Before public void setup(){
        Codec.fail=false;
        app=RuntimeEnvironment.getApplication();
        frames=load(Dashboard.PEARL);
    }
    private DriveFrames load(Dashboard.Palette palette){
        return new DriveFrames(app,palette,()->{
            assertSame(Looper.getMainLooper(),Looper.myLooper());
            invalidations++;
        });
    }
    @After public void cleanup(){frames.stop();}
    private static void advance(long ms){
        ShadowLooper.getShadowMainLooper().idleFor(ms,TimeUnit.MILLISECONDS);
    }
    private void idle(){assertEquals(-1f,frames.phase(),0);}
    private void phase(int elapsed){
        float position=frames.phase();
        assertTrue(position>=0&&position<1);
        assertEquals((float)elapsed/(DriveFrames.MOOD_MS),position,.00001f);
    }

    @Test public void onlyTheLatestPosterIsCachedAndExistingViewsKeepTheirBitmap(){
        Bitmap pearl=frames.still;
        assertNotNull(pearl);
        int reads=Codec.reads;
        assertSame(pearl,load(Dashboard.PEARL).still);
        assertSame(pearl,load(Dashboard.DAY).still);
        assertEquals(reads,Codec.reads);
        Bitmap wagon=load(Dashboard.NIGHT).still;
        assertNotNull(wagon);assertNotSame(pearl,wagon);
        assertSame(wagon,load(Dashboard.NIGHT).still);
        assertEquals(reads+1,Codec.reads);
        Bitmap again=load(Dashboard.PEARL).still;
        assertNotNull(again);assertNotSame(pearl,again);
        assertEquals(reads+2,Codec.reads);
        assertSame(pearl,frames.still);
        assertFalse(pearl.isRecycled());assertFalse(wagon.isRecycled());
    }
    @Test public void everyThemeUsesItsOwnPosterAndContinuousDuration(){
        for(int i=0;i<Dashboard.THEMES.length;i++){
            Dashboard.Palette theme=Dashboard.THEMES[i];
            frames=load(theme);
            assertSame(theme,frames.theme);
            assertEquals(i+1,frames.still.getPixel(0,0)&255);
            int reads=Codec.reads,duration=DriveFrames.MOOD_MS;
            frames.start();idle();
            if(!theme.hasGesture()){
                int before=invalidations;
                advance(Dashboard.INTERVAL+1000);idle();
                assertEquals(before,invalidations);
                assertEquals(reads,Codec.reads);
                continue;
            }
            advance(949);idle();
            advance(1);phase(0);
            advance(313);phase(313);
            advance(duration-314);phase(duration-1);
            advance(1);idle();
            advance(40);
            int after=invalidations;
            advance(Dashboard.INTERVAL);idle();
            assertEquals(after,invalidations);
            assertEquals(reads,Codec.reads);
            frames.stop();
        }
    }
    @Test public void canvasMotionReusesTheSamePosterAcrossEveryTheme(){
        for(Dashboard.Palette theme:Dashboard.THEMES){
            frames=load(theme);
            DashboardView.Drawing drawing=new DashboardView.Drawing(app,frames);
            int[] calls={0};
            drawing.c=new Canvas(){
                @Override public void drawBitmap(Bitmap bitmap,Rect source,RectF target,Paint paint){
                    assertSame(frames.still,bitmap);calls[0]++;
                }
                @Override public void drawPath(Path path,Paint paint){calls[0]++;}
                @Override public void drawCircle(float x,float y,float radius,Paint paint){calls[0]++;}
            };
            int saves=drawing.c.getSaveCount(),reads=Codec.reads;
            frames.start();
            drawing.car(420,240,720,1);
            assertEquals(1,calls[0]);
            advance(950+DriveFrames.MOOD_MS*7/20);
            calls[0]=0;
            drawing.car(420,240,720,1);
            if(theme.hasGesture())assertTrue(theme.name,calls[0]>1);
            else assertEquals(theme.name,1,calls[0]);
            assertEquals(saves,drawing.c.getSaveCount());
            frames.stop();calls[0]=0;
            drawing.car(420,240,720,1);
            assertEquals(1,calls[0]);
            assertEquals(reads,Codec.reads);
        }
    }
    @Test public void sceneryBelongsToSelectedAppearanceAndNeverDimsTheCar(){
        for(boolean light:new boolean[]{false,true})for(int i=0;i<Dashboard.THEMES.length;i++){
            Dashboard.Palette theme=Dashboard.THEMES[i].mode(light);
            frames=load(theme);
            DashboardView.Drawing d=new DashboardView.Drawing(app,frames);
            int before=Codec.reads;
            d.loadScenery(app,theme);
            int expected=theme==Dashboard.DAY?99:20+i;
            int[] layers={0};
            d.c=new Canvas(){
                @Override public void drawBitmap(Bitmap image,Rect source,RectF target,Paint paint){
                    if(layers[0]++%2==0){
                        assertEquals(expected,image.getPixel(0,0)&255);
                        assertEquals(light?23:30,paint.getAlpha());
                        assertTrue(target.left<=0 && target.right>=1024);
                        assertTrue(target.top<=0 && target.bottom>=600);
                        assertEquals(16f/9,target.width()/target.height(),.0001f);
                    }else{
                        assertSame(frames.still,image);assertEquals(255,paint.getAlpha());
                    }
                }
            };
            Dashboard ui=new Dashboard(1024,600,true,theme);
            for(int n=0;n<2;n++){d.glows=0;ui.wave(d,1);}
            assertEquals(4,layers[0]);
            assertEquals(before+1,Codec.reads);
        }
    }
    @Test public void missingSceneryKeepsCarAndSolidBase(){
        DashboardView.Drawing d=new DashboardView.Drawing(app,frames);
        Codec.fail=true;
        try{d.loadScenery(app,Dashboard.PEARL);}finally{Codec.fail=false;}
        int[] layers={0};
        d.c=new Canvas(){
            @Override public void drawBitmap(Bitmap image,Rect src,RectF dst,Paint paint){
                assertSame(frames.still,image);assertEquals(255,paint.getAlpha());layers[0]++;
            }
        };
        new Dashboard(1024,600,true,Dashboard.PEARL).wave(d,1);
        assertEquals(1,layers[0]);
    }
    @Test public void twentyFiveFpsAndNoInvalidationsWhileIdle(){
        frames.start();
        advance(949);idle();assertEquals(0,invalidations);
        int ticks=DriveFrames.MOOD_MS/40;
        for(int i=0;i<ticks;i++){
            advance(1);phase(40*i);assertEquals(i+1,invalidations);
            advance(39);phase(40*i+39);assertEquals(i+1,invalidations);
        }
        advance(1);idle();
        assertEquals(ticks+1,invalidations);
        advance(60000);idle();
        assertEquals(ticks+1,invalidations);
    }
    @Test public void cancellingBeforeFirstFrameLeavesNoPendingWork(){
        frames.start();advance(949);frames.stop();
        int before=invalidations;
        advance(Dashboard.INTERVAL+DriveFrames.DELAY_MS);idle();
        assertEquals(before,invalidations);
    }
    @Test public void stoppingMidCycleCancelsOldDeadlinesAndRestartUsesFreshClock(){
        frames.start();advance(990);phase(40);
        frames.stop();idle();
        frames.start();
        int before=invalidations;
        advance(949);idle();assertEquals(before,invalidations);
        advance(1);phase(0);assertEquals(before+1,invalidations);
        frames.stop();idle();
        before=invalidations;
        advance(2*Dashboard.INTERVAL);idle();assertEquals(before,invalidations);
    }
    @Test public void failedPosterCannotShowThePreviousThemeOrRunItsAnimation(){
        Codec.fail=true;
        frames=load(Dashboard.NIGHT);
        assertNull(frames.still);
        frames.start();advance(950);idle();advance(60000);idle();
        assertEquals(0,invalidations);
        Codec.fail=false;
        assertNotNull(load(Dashboard.NIGHT).still);
    }

    @Test public void eachSuppliedPosterCyclesFiveExpressionsWithoutDecodingNewImages(){
        for(Dashboard.Palette theme:Dashboard.THEMES){
            if(!theme.hasGesture())continue;
            frames=load(theme);
            DashboardView.Drawing drawing=new DashboardView.Drawing(app,frames);
            drawing.c=new Canvas();
            int depth=drawing.c.getSaveCount(),reads=Codec.reads;
            for(int n=0;n<=DriveFrames.MOODS;n++){
                frames.start();advance(DriveFrames.DELAY_MS);
                assertEquals(n%5,frames.mood());
                for(int step=0;step<20;step++){
                    drawing.car(412,230,720,1);
                    assertEquals(depth,drawing.c.getSaveCount());
                    advance(100);
                }
                idle();assertEquals(reads,Codec.reads);
            }
        }
    }
}
