package in.quietdrive.home;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;

/** A parked, one-launch alternative to closing the OEM music activity.
 * Never hooks Back, sends media keys, reads the screen or claims audio focus.
 * Only the side-by-side Lab declares the special permission, on API 26–28. */
final class ReturnButton {
    static final long LIFE=45000;
    private final Context app;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable expire=this::close;
    private final BroadcastReceiver screen=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){close();}
    };
    private LinearLayout view;
    private WindowManager window;
    private boolean listening;
    private long deadline;
    ReturnButton(Context c){app=c.getApplicationContext();}
    static boolean supported(){
        return Build.VERSION.SDK_INT>=26&&Build.VERSION.SDK_INT<=28;
    }
    static boolean allowed(Context c){
        try{return supported()&&Settings.canDrawOverlays(c);}
        catch(RuntimeException e){return false;}
    }
    private boolean unlocked(){
        try{
            KeyguardManager keyguard=app.getSystemService(KeyguardManager.class);
            return keyguard!=null&&!keyguard.isKeyguardLocked();
        }catch(RuntimeException e){return false;}
    }
    boolean showing(){return view!=null;}
    boolean show(){
        close();
        if(!allowed(app)||!unlocked())return false;
        try{
            window=app.getSystemService(WindowManager.class);
            if(window==null)return false;
            final LinearLayout row=new LinearLayout(app);
            row.setOrientation(LinearLayout.HORIZONTAL);
            float density=app.getResources().getDisplayMetrics().density;
            int height=Math.round(48*density);
            GradientDrawable capsule=new GradientDrawable();
            capsule.setColor(0xff172336);
            capsule.setCornerRadius(height/2f);
            capsule.setStroke(Math.max(1,Math.round(density)),0xff86ebd9);
            row.setBackground(capsule);
            Button back=new Button(app),dismiss=new Button(app);
            for(Button b:new Button[]{back,dismiss}){
                b.setAllCaps(false);b.setTextSize(15);b.setTextColor(Color.WHITE);
                b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(0,0,0,0);
                b.setSingleLine();b.setBackgroundColor(Color.TRANSPARENT);
                b.setFilterTouchesWhenObscured(true);
            }
            back.setText("Quiet Drive Home");back.setTextColor(0xff86ebd9);
            dismiss.setText("×");dismiss.setTextSize(24);
            dismiss.setContentDescription("Dismiss shortcut");
            row.addView(back,Math.round(156*density),height);
            row.addView(dismiss,height,height);
            back.setOnClickListener(v->{
                if(view!=row)return;
                boolean ok=SystemClock.elapsedRealtime()<deadline&&unlocked()&&allowed(app);
                close();
                if(ok)try{
                    app.startActivity(new Intent(app,HomeActivity.class)
                        .setAction(ReturnShortcut.RETURN_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }catch(RuntimeException ignored){ /* The silent notification remains available. */ }
            });
            dismiss.setOnClickListener(v->{if(view==row)close();});
            WindowManager.LayoutParams lp=new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
            lp.gravity=Gravity.TOP|Gravity.END;
            lp.x=lp.y=Math.round(12*density);
            app.registerReceiver(screen,new IntentFilter(Intent.ACTION_SCREEN_OFF));
            listening=true;
            deadline=SystemClock.elapsedRealtime()+LIFE;
            window.addView(row,lp);view=row;
            if(!main.postDelayed(expire,LIFE)){close();return false;}
            return true;
        }catch(RuntimeException e){close();return false;}
    }
    void close(){
        main.removeCallbacks(expire);
        if(listening){
            listening=false;
            try{app.unregisterReceiver(screen);}catch(RuntimeException ignored){}
        }
        LinearLayout old=view;view=null;
        if(old!=null)try{window.removeViewImmediate(old);}catch(RuntimeException ignored){}
        window=null;
    }
}
