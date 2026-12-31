package in.quietdrive.home;

import android.content.ContentResolver;
import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

// The system picker grants access to one clip. Keep a bounded private copy so playback
// works after reboot, without persistent URI permissions, a network or a file manager.
final class RaceClip {
    static final int LIMIT=256*1024;
    static final int MAX_MS=1500;
    static File file(Context context){return new File(context.getFilesDir(),"race-clip");}

    static synchronized boolean save(Context c,Uri selected){
        if(selected==null||!ContentResolver.SCHEME_CONTENT.equals(selected.getScheme())
                ||selected.getAuthority()==null||selected.getAuthority().equals(c.getPackageName()+".update"))return false;
        File pending=new File(c.getFilesDir(),"race-clip.tmp");
        try{
            try(InputStream in=c.getContentResolver().openInputStream(selected);
                FileOutputStream out=new FileOutputStream(pending)){
                if(in==null)return false;
                byte[] buffer=new byte[8192];
                int length=0,count;
                while((count=in.read(buffer))!=-1){
                    if(Thread.currentThread().isInterrupted()||count==0||(length+=count)>LIMIT)return false;
                    out.write(buffer,0,count);
                }
                if(length==0)return false;
            }
            MediaMetadataRetriever meta=new MediaMetadataRetriever();
            try{
                meta.setDataSource(pending.getAbsolutePath());
                if(!"yes".equals(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                        ||"yes".equals(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))return false;
                long duration=Long.parseLong(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                if(duration<=0||duration>MAX_MS)return false;
            }finally{meta.release();}
            // Both files live on the same filesystem. A bad or cancelled import keeps the old clip.
            return !Thread.currentThread().isInterrupted()&&pending.renameTo(file(c));
        }catch(IOException|RuntimeException unavailable){return false;}
        finally{pending.delete();}
    }
}
