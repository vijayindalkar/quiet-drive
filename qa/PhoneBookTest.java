package in.quietdrive.home;

import android.Manifest;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowContentResolver;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.*;

/** Synthetic Android providers run inside Robolectric. No device data or calls. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, qualifiers="w800dp-h430dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class PhoneBookTest {
    private ActivityController<HomeActivity> activity;
    private HomeActivity host;
    private ShadowActivity shadow;
    private PhoneBook book;
    private boolean stockOpened;

    @Before public void start(){
        activity=Robolectric.buildActivity(HomeActivity.class).setup();
        host=activity.get();
        shadow=Shadow.extract(host);
        shadow.denyPermissions(Manifest.permission.READ_CONTACTS,Manifest.permission.READ_CALL_LOG);
    }
    @After public void finish(){if(book!=null)book.stop();activity.close();}

    private void open(int section) {
        if(book!=null)book.stop();
        book=new PhoneBook(host,section,()->stockOpened=true);
        host.setContentView(book.view());
        book.resume();
        layout();
    }
    private void layout() {
        book.view().measure(View.MeasureSpec.makeMeasureSpec(760,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(318,View.MeasureSpec.EXACTLY));
        book.view().layout(0,0,760,318);
    }
    private <T extends View> T find(View root,Class<T> type,String text) {
        if(type.isInstance(root)&&(text==null||
                (root instanceof TextView&&text.contentEquals(((TextView)root).getText()))))return type.cast(root);
        if(root instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)root;
            for(int i=0;i<g.getChildCount();i++) {
                T v=find(g.getChildAt(i),type,text);
                if(v!=null)return v;
            }
        }
        return null;
    }
    private TextView label(String text) {return find(book.view(),TextView.class,text);}
    private void tap(String text){assertNotNull(text,label(text));assertTrue(label(text).performClick());}
    private void await(BooleanSupplier condition) throws InterruptedException {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);
        while(!condition.getAsBoolean()&&System.nanoTime()<end) {
            Thread.sleep(10);
            ShadowLooper.getShadowMainLooper().idle();
        }
        assertTrue(condition.getAsBoolean());
        layout();
    }
    private ListView list() throws InterruptedException {
        await(()->find(book.view(),ListView.class,null)!=null);
        return find(book.view(),ListView.class,null);
    }
    private void dialed(String value) {
        Intent intent=shadow.getNextStartedActivity();
        assertNotNull(intent);
        assertEquals(Intent.ACTION_DIAL,intent.getAction());
        assertEquals("tel",intent.getData().getScheme());
        assertEquals(value,intent.getData().getSchemeSpecificPart());
        assertNull(shadow.getNextStartedActivity());
    }
    @Test public void phoneScreensArePrivateAndClearOnExit(){
        int secure=WindowManager.LayoutParams.FLAG_SECURE;
        host.phonePage(PhoneBook.DIAL);
        assertEquals(secure,host.getWindow().getAttributes().flags&secure);
        View content=host.findViewById(android.R.id.content);
        assertNotNull(find(content,TextView.class,"Continue to dialer"));
        host.showHome();
        assertEquals(0,host.getWindow().getAttributes().flags&secure);
        assertNull(find(content,TextView.class,"Continue to dialer"));
    }
    @Test public void permissionIsRequestedOnlyOnTapForEachSection(){
        open(PhoneBook.CONTACTS);
        assertNull(shadow.getLastRequestedPermission());
        tap("Allow contacts");
        assertArrayEquals(new String[]{Manifest.permission.READ_CONTACTS},
                shadow.getLastRequestedPermission().requestedPermissions);
        book.resume();
        tap("Open Bluetooth");
        assertTrue(stockOpened);
        open(PhoneBook.RECENTS);
        tap("Allow call log");
        assertArrayEquals(new String[]{Manifest.permission.READ_CALL_LOG},
                shadow.getLastRequestedPermission().requestedPermissions);
        for(Intent intent;(intent=shadow.getNextStartedActivity())!=null;)
            assertEquals("android.content.pm.action.REQUEST_PERMISSIONS",intent.getAction());
    }
    @Test public void keypadOpensConfirmationWithoutContactsOrCallsPermission() {
        open(PhoneBook.DIAL);
        assertTrue(label("9").getHeight()>=48);
        assertTrue(label("0  +").performLongClick());
        tap("1");tap("5");tap("9");tap("Delete");tap("0  +");tap("#");
        tap("Continue to dialer");
        dialed("+150#");
        tap("Clear");
        tap("Continue to dialer");
        assertNull(shadow.getNextStartedActivity());
        assertNull(shadow.getLastRequestedPermission());
    }
    @Test public void missingAndroidDialerRoutesToBluetooth() {
        open(PhoneBook.DIAL);
        ShadowApplication application=Shadow.extract(host.getApplication());
        application.checkActivities(true);
        try {
            tap("4");
            tap("Continue to dialer");
            assertTrue(stockOpened);
        } finally {
            application.checkActivities(false);
        }
    }
    @Test public void contactSearchMatchesNamesOrFormattedNumbers() throws Exception {
        Records records=new Records(Phone.CONTENT_URI,new Object[][]{
                {"Example A","+1 (202) 555-0100"},{"Example A","+12025550100"},{"Example B","202-555-0111"}});
        shadow.grantPermissions(Manifest.permission.READ_CONTACTS);
        open(PhoneBook.CONTACTS);
        book.resume();
        ListView list=list();
        assertEquals(1,records.queries);
        assertTrue(records.cursor.isClosed());
        assertEquals(2,list.getCount());
        EditText search=find(book.view(),EditText.class,null);
        search.setText("example b");
        assertEquals(1,list.getCount());
        search.setText("5550100");
        assertEquals(1,list.getCount());
        layout();
        assertTrue(list.performItemClick(list.getChildAt(0),0,0));
        dialed("+12025550100");
        tap("Clear");
        assertEquals(2,list.getCount());
        shadow.denyPermissions(Manifest.permission.READ_CONTACTS);
        book.resume();
        assertNull(find(book.view(),ListView.class,null));
        assertNotNull(label("Allow contacts"));
        book.stop();
        assertEquals(0,((ViewGroup)book.view()).getChildCount());
    }
    @Test public void recentsFilterAndRespectCallerPresentation() throws Exception {
        new Records(Calls.CONTENT_URI,new Object[][]{
                {"Example caller","2025550144",Calls.MISSED_TYPE,10000L,Calls.PRESENTATION_ALLOWED},
                {"Hidden caller","2025550145",Calls.INCOMING_TYPE,9000L,Calls.PRESENTATION_RESTRICTED},
                {null,"2025550146",Calls.OUTGOING_TYPE,8000L,Calls.PRESENTATION_ALLOWED}});
        shadow.grantPermissions(Manifest.permission.READ_CALL_LOG);
        open(PhoneBook.RECENTS);
        ListView list=list();
        assertEquals(3,list.getCount());
        assertFalse(list.getAdapter().isEnabled(1));
        assertNull(label("Hidden caller"));
        tap("Outgoing");assertEquals(1,list.getCount());
        tap("Incoming");assertEquals(1,list.getCount());
        tap("All");assertEquals(3,list.getCount());
        tap("Missed");assertEquals(1,list.getCount());
        layout();
        assertTrue(list.performItemClick(list.getChildAt(0),0,0));
        dialed("2025550144");
    }
    @Test public void emptyContactsCanBeRefreshedAfterSync() throws Exception {
        new Records(Phone.CONTENT_URI,new Object[][]{});
        shadow.grantPermissions(Manifest.permission.READ_CONTACTS);
        open(PhoneBook.CONTACTS);
        await(()->label("Refresh")!=null);
        assertNotNull(label("Open Bluetooth"));
        new Records(Phone.CONTENT_URI,new Object[][]{{"Sample","2025550140"}});
        tap("Refresh");
        assertEquals(1,list().getCount());
    }
    @Test public void restrictedProviderOffersStockBluetooth() throws Exception {
        new Records(Calls.CONTENT_URI,null);
        shadow.grantPermissions(Manifest.permission.READ_CALL_LOG);
        open(PhoneBook.RECENTS);
        await(()->label("Open Bluetooth")!=null);
        tap("Open Bluetooth");
        assertTrue(stockOpened);
        assertNull(shadow.getNextStartedActivity());
    }

    private static final class Records extends ContentProvider {
        final Object[][] data;
        int queries;
        MatrixCursor cursor;
        Records(Uri uri,Object[][] data) {
            this.data=data;
            ShadowContentResolver.registerProviderInternal(uri.getAuthority(),this);
        }
        @Override public Cursor query(Uri uri,String[] fields,String where,String[] args,String sort) {
            queries++;
            if(data==null)throw new SecurityException();
            cursor=new MatrixCursor(fields);
            for(Object[] values:data)cursor.addRow(values);
            return cursor;
        }
        @Override public boolean onCreate(){return true;}
        @Override public String getType(Uri uri){return null;}
        @Override public Uri insert(Uri uri,ContentValues values){throw new AssertionError();}
        @Override public int delete(Uri uri,String where,String[] args){throw new AssertionError();}
        @Override public int update(Uri uri,ContentValues values,String where,String[] args){throw new AssertionError();}
    }
}
