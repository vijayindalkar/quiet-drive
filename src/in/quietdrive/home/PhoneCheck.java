package in.quietdrive.home;

import android.Manifest;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Process;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.CommonDataKinds.Phone;

/** Off the UI thread. Checks local Android rows without requesting names or numbers. */
final class PhoneCheck {
    static String read(Context context) {
        return "Android contacts    "+status(context,true)
                +"\nAndroid recent calls    "+status(context,false);
    }

    private static String status(Context context,boolean contacts) {
        String permission=contacts?Manifest.permission.READ_CONTACTS:Manifest.permission.READ_CALL_LOG;
        try {
            if(context.checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED)return "Permission off";
            if(blocked(context,permission))return "Blocked by Android";
            if(contacts) {
                Boolean phones=visible(context,Phone.CONTENT_URI,Phone._ID);
                if(phones==null)return "No response";
                if(phones)return "Phone entries found";
                Boolean people=visible(context,Contacts.CONTENT_URI,Contacts._ID);
                if(people==null)return "No numbers visible";
                return people?"Contacts only, no numbers visible":"None visible";
            }
            Boolean calls=visible(context,Calls.CONTENT_URI,Calls._ID);
            return calls==null?"No response":calls?"Entries found":"None visible";
        } catch(SecurityException blocked) {return "Access blocked";}
          catch(RuntimeException unavailable) {return "Read error";}
    }

    private static Boolean visible(Context context,Uri uri,String id) {
        try(Cursor rows=context.getContentResolver().query(uri,new String[]{id},null,null,null)) {
            return rows==null?null:rows.moveToFirst();
        }
    }

    // Android may return an empty cursor when the app operation is silently denied.
    @SuppressWarnings("deprecation")
    private static boolean blocked(Context context,String permission) {
        try {
            AppOpsManager ops=context.getSystemService(AppOpsManager.class);
            String op=AppOpsManager.permissionToOp(permission);
            if(ops==null||op==null)return false;
            int mode=ops.checkOpNoThrow(op,Process.myUid(),context.getPackageName());
            return mode==AppOpsManager.MODE_IGNORED||mode==AppOpsManager.MODE_ERRORED;
        } catch(RuntimeException unavailable) {return false;} // Let the provider enforce access.
    }
}
