package in.quietdrive.home;

import android.app.Application;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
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
import org.robolectric.shadows.ShadowPackageManager;
import static org.junit.Assert.*;

/** Synthetic package inventories only. Never open the launcher under test. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ThemeCheckTest {
    private static final String HOST="com.dofun.variety",VERSION="V7.3.8.125.220924";
    private Application app;
    private ShadowPackageManager pm;
    private PackageInfo install(String pkg,String version,boolean control){
        PackageInfo record=new PackageInfo();
        record.packageName=pkg;
        record.versionName=version;
        record.applicationInfo=new ApplicationInfo();
        record.applicationInfo.packageName=pkg;
        record.applicationInfo.enabled=true;
        record.applicationInfo.processName="private.runtime.example";
        record.applicationInfo.nonLocalizedLabel="Private application label";
        if(control){
            record.requestedPermissions=new String[]{"android.permission.MEDIA_CONTENT_CONTROL"};
            record.requestedPermissionsFlags=new int[]{PackageInfo.REQUESTED_PERMISSION_GRANTED};
        }
        pm.installPackage(record);
        return record;
    }
    private void launcher(PackageInfo record,String name,String label,boolean exported){
        ResolveInfo item=new ResolveInfo();
        ActivityInfo a=item.activityInfo=new ActivityInfo();
        a.packageName=record.packageName;
        a.applicationInfo=record.applicationInfo;
        a.name=record.packageName+"."+name;
        a.enabled=true;
        a.exported=exported;
        item.nonLocalizedLabel=a.nonLocalizedLabel=label;
        pm.addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),item);
    }
    @Before public void setUp(){
        app=RuntimeEnvironment.getApplication();
        pm=Shadow.extract(app.getPackageManager());
        launcher(install("example.unrelated","private.choice.version",true),"PrivateActivity","Theme preview",true);
    }
    private String report(){
        int broadcasts=org.robolectric.Shadows.shadowOf(app).getBroadcastIntents().size();
        String out=ThemeCheck.read(app);
        assertNotNull(out);
        for(String privateValue:new String[]{"private.runtime.example","example.unrelated","Theme preview",
                "PrivateActivity","Private application label","private.choice.version"})
            assertFalse(out.contains(privateValue));
        assertNull(org.robolectric.Shadows.shadowOf(app).getNextStartedActivity());
        assertNull(org.robolectric.Shadows.shadowOf(app).getNextStartedService());
        assertEquals(broadcasts,org.robolectric.Shadows.shadowOf(app).getBroadcastIntents().size());
        return out;
    }
    @Test public void factoryReportSeparatesDeclaredReceiversFromBrowserAndDoesNotProbe(){
        String pkg=BluetoothLink.FACTORY;
        PackageInfo record=install(pkg,"1",false);
        record.applicationInfo.flags=ApplicationInfo.FLAG_SYSTEM;
        Intent keys=new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg);
        Intent browser=new Intent(android.service.media.MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg);
        int broadcasts=org.robolectric.Shadows.shadowOf(app).getBroadcastIntents().size();
        String prefix="Android media buttons    ";
        assertTrue(BluetoothLink.report(app).contains(prefix+"Unlisted    Browser    Unlisted"));
        ResolveInfo item=new ResolveInfo();
        ActivityInfo receiver=item.activityInfo=new ActivityInfo();
        receiver.applicationInfo=record.applicationInfo;
        receiver.enabled=receiver.exported=true;
        receiver.packageName=pkg;receiver.name=pkg+".Keys";
        pm.addResolveInfoForIntent(keys,item);
        assertTrue(BluetoothLink.report(app).contains(prefix+"Listed    Browser    Unlisted"));
        for(boolean exported:new boolean[]{false,true}){
            ResolveInfo result=new ResolveInfo();
            android.content.pm.ServiceInfo service=result.serviceInfo=new android.content.pm.ServiceInfo();
            service.packageName=pkg;service.name=pkg+(exported?".Public":".Private");
            service.applicationInfo=record.applicationInfo;
            service.enabled=true;service.exported=exported;
            pm.addResolveInfoForIntent(browser,result);
            assertTrue(BluetoothLink.report(app).contains(prefix+"Listed    Browser    "+(exported?"Listed":"Unlisted")));
        }
        assertNull(org.robolectric.Shadows.shadowOf(app).getNextStartedActivity());
        assertNull(org.robolectric.Shadows.shadowOf(app).getNextStartedService());
        assertEquals(broadcasts,org.robolectric.Shadows.shadowOf(app).getBroadcastIntents().size());
    }
    @Test public void missingOrPrivateShortcutIsUnavailable(){
        launcher(install("test.hidden",VERSION,true),"Hidden","Theme",false);
        assertTrue(report().contains("Theme unavailable"));
    }
    @Test public void knownPackageWinsOverOtherThemeLabelsAndReportsItsOwnGrant(){
        install(HOST,VERSION,true);
        launcher(install("test.other","2",false),"Main","Theme",true);
        String out=report();
        assertTrue(out.contains(HOST));
        assertTrue(out.contains(VERSION));
        assertTrue(out.contains("Base version matches"));
        assertTrue(out.contains("Media control granted"));
        assertFalse(out.contains("test.other"));
    }
    @Test public void exactTheme100VariantMatchesWithoutMediaPermission(){
        install(HOST,VERSION+"_theme_100",false);
        String out=report();
        assertTrue(out.contains(VERSION+"_theme_100"));
        assertTrue(out.contains("Version matches"));
        assertTrue(out.contains("Media control not granted"));
    }
    @Test public void nearMatchDoesNotPass(){
        install(HOST,VERSION+"_theme_1000",false);
        String out=report();
        assertTrue(out.contains("Different version"));
        assertFalse(out.contains("Version matches"));
    }
    @Test public void missingVersionIsNotAMatch(){
        install(HOST,null,false);
        assertTrue(report().contains("Version unknown"));
    }
    @Test public void duplicateLaunchersInOnePackageGiveOneCandidate(){
        PackageInfo other=install("test.vendor","1.23",false);
        launcher(other,"Screen","Theme",true);
        launcher(other,"Alias","Theme",true);
        String out=report();
        assertTrue(out.contains("test.vendor"));
        assertTrue(out.contains("1.23"));
        assertTrue(out.contains("Different version"));
        assertTrue(out.contains("Media control not granted"));
        assertFalse(out.contains("Multiple Theme apps"));
    }
    @Test public void ambiguousPackagesAreNotReportedOrChosen(){
        launcher(install("test.one",VERSION,false),"Main","Theme",true);
        launcher(install("test.two","2",true),"Main","Theme",true);
        String out=report();
        assertTrue(out.contains("Multiple Theme apps"));
        assertTrue(out.contains("Factory Bluetooth music shortcut"));
        assertFalse(out.contains("test.one"));
        assertFalse(out.contains("test.two"));
        assertFalse(out.contains("Media control"));
    }
    @Test public void publicConfigChecksWholePackageAcrossChunksAndRejectsLargeFiles() throws Exception {
        assertEquals("unknown",ThemeCheck.shortcut(null));
        java.io.File file=java.io.File.createTempFile("sample",".apk");
        try{
            assertEquals("unknown",ThemeCheck.shortcut(file.getPath()));
            for(int size:new int[]{2044,4096,524288}){
                try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(file))){
                    zip.putNextEntry(new java.util.zip.ZipEntry("assets/apps_config.json"));
                    zip.write(new byte[size]);
                    zip.write((size==4096?"\"com.tw.btx\"":"\"com.tw.bt\"").getBytes("UTF-8"));
                    zip.closeEntry();
                }
                assertEquals(size==2044?"listed":size==4096?"unlisted":"unknown",ThemeCheck.shortcut(file.getPath()));
            }
        }finally{file.delete();}
    }
    @Test public void unsupportedCertificateIsNeverReportedAsThePublishedSigner(){
        assertFalse(ThemeCheck.referenceSigner(new byte[]{1,2,3}));
        install(HOST,"V9.7.2.367.260312",false);
        assertFalse(report().contains("9.7.2    same"));
    }
    @Test public void launcherAvailableOnlyAsHomeCanStillBeCompared(){
        PackageInfo record=install("vendor.home","vendor_build",false);
        ResolveInfo item=new ResolveInfo();
        ActivityInfo a=item.activityInfo=new ActivityInfo();
        a.packageName=record.packageName;
        a.applicationInfo=record.applicationInfo;
        a.name="vendor.home.Launcher";
        a.enabled=a.exported=true;
        item.nonLocalizedLabel=a.nonLocalizedLabel="Theme";
        pm.addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),item);
        String out=report();
        assertTrue(out.contains("vendor.home"));
        assertTrue(out.contains("vendor_build"));
        assertFalse(out.contains("Bluetooth package in Theme config"));
    }
    @Test public void customServiceIsListedSeparatelyFromAndroidBrowser(){
        PackageInfo record=install(HOST,VERSION,false);
        ResolveInfo item=new ResolveInfo();
        android.content.pm.ServiceInfo info=item.serviceInfo=new android.content.pm.ServiceInfo();
        info.name="test.MediaSourceService";
        info.packageName=record.packageName;
        info.applicationInfo=record.applicationInfo;
        info.enabled=true;
        pm.addResolveInfoForIntent(new Intent("cn.cardoor.libs.media.RemoteMediaService").setPackage(HOST),item);
        String out=report();
        assertTrue(out,out.contains("Cardoor media listed"));
        assertTrue(out,out.contains("Media browser unlisted"));
    }
}
