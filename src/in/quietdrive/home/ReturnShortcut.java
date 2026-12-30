package in.quietdrive.home;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.util.UUID;

/** User-tapped route back from a stereo player whose Home button may stop music.
 * Use a silent, expiring notification where available without asking for permission.
 */
final class ReturnShortcut {
    static final int ID=2041;
    static final String RETURN="in.quietdrive.home.RETURN_FROM_BLUETOOTH";
    static final String RETURN_HOME="in.quietdrive.home.RETURN_HOME";
    private static final String CHANNEL="stereo-return";
    private static final long LIFETIME=120000;
    // All lifecycle changes, taps and timeouts run on the main thread.
    private static NextTest active;
    private static String status="Unavailable";
    static String testStatus(){return status;}
    static boolean supported(){return Build.VERSION.SDK_INT>=26&&Build.VERSION.SDK_INT<33;}
    static boolean show(Context context){return show(context,false);}
    static boolean show(Context context,boolean testNext){return show(context,testNext,false);}
    static boolean show(Context context,boolean testNext,boolean musicHome){
        if(active!=null)active.close();
        if(testNext)status="Unavailable";
        if(!supported())return false;
        try{
            NotificationManager manager=context.getSystemService(NotificationManager.class);
            if(manager==null||!manager.areNotificationsEnabled())return false;
            NotificationChannel channel=new NotificationChannel(CHANNEL,"Return from Bluetooth",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setSound(null,null);
            channel.enableVibration(false);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
            NotificationChannel current=manager.getNotificationChannel(CHANNEL);
            if(current==null||current.getImportance()==NotificationManager.IMPORTANCE_NONE
                    ||current.getSound()!=null||current.shouldVibrate())return false;
            Intent launch=new Intent(context,HomeActivity.class).setAction(RETURN)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent tap=PendingIntent.getActivity(context,ID,launch,
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder builder=new Notification.Builder(context,CHANNEL)
                    .setSmallIcon(R.drawable.ic_audio_return)
                    .setContentTitle("Return to Quiet Drive")
                    .setContentText("Tap here instead of Back to leave the stereo player open.")
                    .setContentIntent(tap).setLocalOnly(true).setOnlyAlertOnce(true)
                    .setVisibility(Notification.VISIBILITY_SECRET)
                    .setAutoCancel(true).setTimeoutAfter(LIFETIME);
            if(musicHome&&!testNext){
                Intent home=new Intent(launch).setAction(RETURN_HOME);
                PendingIntent dashboard=PendingIntent.getActivity(context,ID+2,home,
                        PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                builder.addAction(new Notification.Action.Builder(null,"Quiet Drive Home",dashboard).build());
            }
            if(testNext){
                try{
                    active=new NextTest(context.getApplicationContext());
                    active.attach(builder);
                }catch(RuntimeException unavailable){
                    if(active!=null)active.close(); // Preserve the ordinary return shortcut.
                }
            }
            manager.notify(ID,builder.build());
            if(active!=null)status="Not tapped";
            return true;
        }catch(RuntimeException unsupported){
            if(active!=null)active.close();
            return false;
        }
    }
    static void clear(Context context){
        if(active!=null)active.close();
        try{context.getSystemService(NotificationManager.class).cancel(ID);}
        catch(RuntimeException ignored){ /* The system timeout also removes it. */ }
    }

    private static final class NextTest extends BroadcastReceiver implements Runnable {
        private final Context app;
        private final Handler main=new Handler(Looper.getMainLooper());
        private final long deadline=SystemClock.elapsedRealtime()+LIFETIME;
        private final String action,token=UUID.randomUUID().toString();
        private PendingIntent next,dismiss;
        NextTest(Context app){
            this.app=app;
            action=app.getPackageName()+".NEXT."+UUID.randomUUID();
        }
        private PendingIntent request(int code,boolean send){
            Intent intent=new Intent(action).setPackage(app.getPackageName())
                    .putExtra("token",token).putExtra("next",send);
            return PendingIntent.getBroadcast(app,code,intent,
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);
        }
        void attach(Notification.Builder builder){
            // The supported versions predate RECEIVER_NOT_EXPORTED. Scope to this app
            // and validate a second per-test secret even if the action name is visible.
            IntentFilter filter=new IntentFilter(action);
            if(Build.VERSION.SDK_INT>=33)app.registerReceiver(this,filter,Context.RECEIVER_NOT_EXPORTED);
            else app.registerReceiver(this,filter);
            next=request(ID,true);
            dismiss=request(ID+1,false);
            if(!main.postDelayed(this,LIFETIME))throw new IllegalStateException();
            builder.setDeleteIntent(dismiss)
                    .addAction(new Notification.Action.Builder(null,"Test Next once",next).build());
        }
        @Override public void run(){close();}
        void close(){
            if(active!=this)return;
            active=null;
            main.removeCallbacks(this);
            try{app.unregisterReceiver(this);}catch(RuntimeException ignored){}
            try{if(next!=null)next.cancel();}catch(RuntimeException ignored){}
            try{if(dismiss!=null)dismiss.cancel();}catch(RuntimeException ignored){}
        }
        @Override public void onReceive(Context context,Intent intent){
            if(active!=this||intent==null)return;
            if(SystemClock.elapsedRealtime()>=deadline){close();return;}
            boolean send;
            try{
                if(!action.equals(intent.getAction())||!app.getPackageName().equals(intent.getPackage())
                        ||!token.equals(intent.getStringExtra("token")))return;
                send=intent.getBooleanExtra("next",false);
            }catch(RuntimeException malformed){return;}
            close();
            if(!send)return;
            status="Failed";
            try{
                AudioManager audio=app.getSystemService(AudioManager.class);
                if(audio==null)return;
                long time=SystemClock.uptimeMillis();
                KeyEvent down=new KeyEvent(time,time,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_NEXT,0);
                try{audio.dispatchMediaKeyEvent(down);}
                finally{audio.dispatchMediaKeyEvent(KeyEvent.changeAction(down,KeyEvent.ACTION_UP));}
                status="Android Next sent"; // Android does not confirm whether a player acted.
            }catch(RuntimeException unavailable){ /* Keep the failed result. */ }
        }
    }
}
