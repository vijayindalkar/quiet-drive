package in.quietdrive.home;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** User-tapped route back from a stereo player whose Home button may stop music.
 * Use a silent, expiring notification where available without asking for permission.
 */
final class ReturnShortcut {
    static final int ID=2041;
    private static final String CHANNEL="stereo-return";
    static boolean supported(){return Build.VERSION.SDK_INT>=26&&Build.VERSION.SDK_INT<33;}
    static boolean show(Context context){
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
            Intent launch=new Intent(context,HomeActivity.class).setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent tap=PendingIntent.getActivity(context,ID,launch,
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            manager.notify(ID,new Notification.Builder(context,CHANNEL)
                    .setSmallIcon(R.drawable.ic_audio_return)
                    .setContentTitle("Return to Quiet Drive")
                    .setContentText("Switch back without pressing the stereo’s Home button.")
                    .setContentIntent(tap).setLocalOnly(true).setOnlyAlertOnce(true)
                    .setVisibility(Notification.VISIBILITY_SECRET)
                    .setAutoCancel(true).setTimeoutAfter(120000).build());
            return true;
        }catch(RuntimeException unsupported){return false;}
    }
    static void clear(Context context){
        try{context.getSystemService(NotificationManager.class).cancel(ID);}
        catch(RuntimeException ignored){ /* The system timeout also removes it. */ }
    }
}
