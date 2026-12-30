package in.quietdrive.home;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.concurrent.ThreadLocalRandom;
import static in.quietdrive.home.Dashboard.*;

/** A single UI callback. Keep the deadline while suspended and skip missed intervals. */
final class ThemeRotation implements Runnable {
    enum Interval {
        OFF(0,"Off"), SECONDS_30(30,"30 sec"), MINUTES_5(300,"5 min"),
        MINUTES_10(600,"10 min"), MINUTES_15(900,"15 min");

        final int seconds;
        final String label;
        Interval(int seconds,String label){this.seconds=seconds;this.label=label;}

        static Interval read(SharedPreferences prefs){
            // Before 2.6.9 the only enabled interval was 15 minutes.
            if(!prefs.getBoolean("shuffle",false))return OFF;
            int saved=prefs.getInt("shuffleSeconds",MINUTES_15.seconds);
            for(Interval interval:values())if(interval.seconds==saved)return interval;
            return OFF;
        }
        void save(SharedPreferences prefs){
            prefs.edit().putBoolean("shuffle",this!=OFF).putInt("shuffleSeconds",seconds).apply();
        }
    }

    private final long period;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable change;
    private long due;
    private boolean queued;

    ThemeRotation(Interval interval,Runnable change){
        if(interval==Interval.OFF)throw new IllegalArgumentException("Shuffle is off");
        this.change=change;
        period=interval.seconds*1000L;
        due=SystemClock.uptimeMillis()+period;
    }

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
        due=SystemClock.uptimeMillis()+period;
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
