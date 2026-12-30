package in.quietdrive.home;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.concurrent.ThreadLocalRandom;
import static in.quietdrive.home.Dashboard.*;

/** A single UI callback. Keep the deadline while suspended and skip missed intervals. */
final class ThemeRotation implements Runnable {
    private static final long PERIOD=15*60_000L;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable change;
    private long due=SystemClock.uptimeMillis()+PERIOD;
    private boolean queued;

    ThemeRotation(Runnable change){this.change=change;}

    void ready(boolean eligible){
        if(eligible==queued)return;
        queued=eligible;
        // Let a just-finished tap, focus change or stop settle before an overdue swap.
        if(queued)main.postAtTime(this,Math.max(due,SystemClock.uptimeMillis()+1000));
        else main.removeCallbacks(this);
    }
    // A just-started manual race owns the car layer until it ends.
    void defer(){
        due=SystemClock.uptimeMillis()+1000;
        ready(true);
    }
    @Override public void run(){
        queued=false;
        due=SystemClock.uptimeMillis()+PERIOD;
        change.run();
    }

    static Palette next(Palette current){
        if(THEMES.length<2)return current;
        int index=ThreadLocalRandom.current().nextInt(THEMES.length-1);
        // Fill the current car's slot with the last car, including in light mode.
        Palette choice=THEMES[index].key.equals(current.key)?THEMES[THEMES.length-1]:THEMES[index];
        return choice.mode(current.light);
    }
}
