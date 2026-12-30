package in.quietdrive.home;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
public class ArchiveTest {
    // Use the Android 9 parser for metadata. apksigner verifies actual signatures separately
    // because Android’s native memory-mapped buffers are unavailable on the desktop JVM.
    @Test public void readsEditionFromTheBuiltManifest() throws Exception {
        PackageManager pm=RuntimeEnvironment.getApplication().getPackageManager();
        PackageInfo parsed=Shadow.directlyOn(pm,PackageManager.class).getPackageArchiveInfo(
            RuntimeEnvironment.getApplication().getApplicationInfo().sourceDir,
            PackageManager.GET_META_DATA);
        assertNotNull(parsed);
        assertEquals(UpdatePanel.EDITION,parsed.applicationInfo.metaData.getString("in.quietdrive.home.edition"));
        assertEquals(RuntimeEnvironment.getApplication().getPackageName(),parsed.packageName);
    }
}
