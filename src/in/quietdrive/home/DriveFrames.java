package in.quietdrive.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;

/** Exactly one cached picture, no animation frame pool or background decoder. */
final class DriveFrames {
    static final int DELAY_MS=950;
    private static Bitmap shared;
    private static String key="";
    final Dashboard.Palette theme;
    final Bitmap still;
    private final Runnable invalidate;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::advance;
    private long begins=-1;

    DriveFrames(Context c,Dashboard.Palette theme,Runnable invalidate){
        this.theme=theme;
        this.invalidate=invalidate;
        still=poster(c,theme);
    }

    private static synchronized Bitmap poster(Context c,Dashboard.Palette theme){
        if(shared!=null&&key.equals(theme.key))return shared;
        key=theme.key;
        // Leave retired bitmaps to Android. The previous view may still be drawing.
        shared=null;
        try(InputStream in=c.getAssets().open(theme.still())){
            BitmapFactory.Options opt=new BitmapFactory.Options();
            opt.inScaled=false;
            shared=BitmapFactory.decodeStream(in,null,opt);
        }catch(IOException|RuntimeException|OutOfMemoryError ignored){}
        return shared;
    }

    void start(){
        stop();
        if(still==null||!theme.hasGesture())return;
        begins=SystemClock.uptimeMillis()+DELAY_MS;
        main.postAtTime(tick,begins);
    }
    void stop(){
        main.removeCallbacks(tick);
        begins=-1;
    }
    float phase(){
        long elapsed=SystemClock.uptimeMillis()-begins;
        if(begins<0||elapsed<0||elapsed>=20*theme.step)return -1;
        return elapsed/(20f*theme.step);
    }
    private void advance(){
        if(begins<0)return;
        long now=SystemClock.uptimeMillis(),end=begins+20*theme.step;
        if(now>=end)begins=-1;
        else main.postAtTime(tick,Math.min(end,begins+40*((now-begins)/40+1)));
        invalidate.run();
    }
}
