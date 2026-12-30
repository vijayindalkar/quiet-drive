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
    static final int DELAY_MS=950, MOOD_MS=2000, MOODS=5;
    private int mood=-1;
    int mood(){return mood;}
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

    // Retain the outgoing poster only during a handoff. Never decode it twice.
    static synchronized Bitmap cached(Dashboard.Palette palette){
        return key.equals(palette.key)?shared:null;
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

    void start(){start(DELAY_MS);}
    void startNow(){start(0);}
    private void start(int delay){
        long now=SystemClock.uptimeMillis();
        // A tap during the entrance brings forward the first queued expression.
        boolean waiting=begins>now;
        stop();
        if(still==null||!theme.hasGesture())return;
        if(!waiting)mood=(mood+1)%MOODS;
        begins=now+delay;
        main.postAtTime(tick,begins);
    }
    void stop(){
        main.removeCallbacks(tick);
        begins=-1;
    }
    float phase(){
        long elapsed=SystemClock.uptimeMillis()-begins;
        if(begins<0||elapsed<0||elapsed>=MOOD_MS)return -1;
        return elapsed/(float)MOOD_MS;
    }
    private void advance(){
        if(begins<0)return;
        long now=SystemClock.uptimeMillis(),end=begins+MOOD_MS;
        if(now>=end)begins=-1;
        else main.postAtTime(tick,Math.min(end,begins+40*((now-begins)/40+1)));
        invalidate.run();
    }
}
