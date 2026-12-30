package in.quietdrive.home;

import android.Manifest;
import android.app.AppOpsManager;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Process;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowAppOpsManager;
import org.robolectric.shadows.ShadowContentResolver;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class PhoneCheckTest {
    private Application app;
    private ShadowApplication shadow;
    private Records contacts,calls;

    @Before public void setUp(){
        app=RuntimeEnvironment.getApplication();
        shadow=Shadow.extract(app);
        shadow.grantPermissions(Manifest.permission.READ_CONTACTS,Manifest.permission.READ_CALL_LOG);
        contacts=new Records(Phone.CONTENT_URI);
        calls=new Records(Calls.CONTENT_URI);
    }
    @Test public void skipsProvidersWithoutPermission(){
        shadow.denyPermissions(Manifest.permission.READ_CONTACTS,Manifest.permission.READ_CALL_LOG);
        assertEquals("Android contacts    Permission off\nAndroid recent calls    Permission off",PhoneCheck.read(app));
        assertEquals(0,contacts.queries+calls.queries);
    }
    @Test public void queriesIndependentlyAndClosesBothCursors(){
        calls.rows.addRow(new Object[]{17});
        assertEquals("Android contacts    None visible\nAndroid recent calls    Entries found",PhoneCheck.read(app));
        assertTrue(contacts.rows.isClosed());
        assertTrue(contacts.people.isClosed());
        assertTrue(calls.rows.isClosed());
    }
    @Test public void contactsWithoutPhoneRowsAreDistinct(){
        contacts.people.addRow(new Object[]{15});
        assertEquals("Android contacts    Contacts only, no numbers visible\nAndroid recent calls    None visible",PhoneCheck.read(app));
    }
    @Test public void appOpsMayBlockGrantedPermissions(){
        ShadowAppOpsManager ops=Shadow.extract(app.getSystemService(AppOpsManager.class));
        ops.setMode(AppOpsManager.OPSTR_READ_CONTACTS,Process.myUid(),app.getPackageName(),AppOpsManager.MODE_IGNORED);
        ops.setMode(AppOpsManager.OPSTR_READ_CALL_LOG,Process.myUid(),app.getPackageName(),AppOpsManager.MODE_ERRORED);
        assertEquals("Android contacts    Blocked by Android\nAndroid recent calls    Blocked by Android",PhoneCheck.read(app));
        assertEquals(0,contacts.queries+calls.queries);
    }
    @Test public void blockedAndMissingProvidersAreDistinctFromEmpty(){
        contacts.failure=new SecurityException("must stay private");
        calls.rows=null;
        assertEquals("Android contacts    Access blocked\nAndroid recent calls    No response",PhoneCheck.read(app));
    }
    @Test public void providerFailureDoesNotLeakDetailsOrHideOtherStatus(){
        contacts.rows.addRow(new Object[]{9});
        calls.failure=new IllegalStateException("must stay private");
        assertEquals("Android contacts    Phone entries found\nAndroid recent calls    Read error",PhoneCheck.read(app));
        assertEquals(1,contacts.queries);
    }

    private static final class Records extends ContentProvider {
        final Uri expected;
        int queries;
        MatrixCursor rows=new MatrixCursor(new String[]{"_id"});
        MatrixCursor people=new MatrixCursor(new String[]{"_id"});
        RuntimeException failure;
        Records(Uri uri){
            expected=uri;
            ShadowContentResolver.registerProviderInternal(uri.getAuthority(),this);
        }
        @Override public Cursor query(Uri uri,String[] fields,String where,String[] args,String sort){
            queries++;
            assertArrayEquals(new String[]{"_id"},fields);
            if(Phone.CONTENT_URI.equals(expected)&&Contacts.CONTENT_URI.equals(uri))return people;
            assertEquals(expected,uri);
            if(failure!=null)throw failure;
            return rows;
        }
        @Override public boolean onCreate(){return true;}
        @Override public String getType(Uri uri){return null;}
        @Override public Uri insert(Uri uri,ContentValues values){throw new AssertionError();}
        @Override public int delete(Uri uri,String where,String[] args){throw new AssertionError();}
        @Override public int update(Uri uri,ContentValues values,String where,String[] args){throw new AssertionError();}
    }
}
