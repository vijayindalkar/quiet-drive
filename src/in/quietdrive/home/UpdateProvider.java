package in.quietdrive.home;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** A one-file read grant to the system installer. Never resolve a path supplied by a caller. */
public final class UpdateProvider extends ContentProvider {
    static final Uri URI=Uri.parse("content://in.quietdrive.home.update/QuietDrive.apk");
    static final String MIME="application/vnd.android.package-archive";
    static File apk(Context context){return new File(context.getCacheDir(),"QuietDrive.apk");}

    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri uri){return URI.equals(uri)?MIME:null;}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if(!URI.equals(uri)||!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(apk(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri,String[] columns,String selection,String[] args,String sort){
        if(!URI.equals(uri))return null;
        File file=apk(getContext());
        if(columns==null)columns=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor result=new MatrixCursor(columns);
        if(file.isFile()){
            MatrixCursor.RowBuilder row=result.newRow();
            for(String key:columns){
                if(OpenableColumns.DISPLAY_NAME.equals(key))row.add(file.getName());
                else if(OpenableColumns.SIZE.equals(key))row.add(file.length());
                else row.add(null);
            }
        }
        return result;
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] args){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] args){throw new UnsupportedOperationException();}
}
