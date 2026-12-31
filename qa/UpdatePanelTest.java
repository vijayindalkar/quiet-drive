package in.quietdrive.home;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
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
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.shadows.ShadowSigningInfo;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class UpdatePanelTest {
    private static final String OTHER=CarMotion.ENABLED?"Static":"Animated";
    private ActivityController<HomeActivity> controller;
    private HomeActivity app;
    private ShadowActivity activity;
    private ShadowPackageManager packages;

    @Before public void init(){
        controller=Robolectric.buildActivity(HomeActivity.class).setup();
        app=controller.get();
        activity=Shadow.extract(app);
        packages=Shadow.extract(app.getPackageManager());
        app.settings();
        assertNotNull(find("Check for updates"));
    }
    @After public void close(){controller.close();}
    private String installed() throws Exception {
        return app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionName;
    }
    private View find(String text){return find(app.findViewById(android.R.id.content),text);}
    private View find(View view,String prefix){
        if(view instanceof TextView&&((TextView)view).getText().toString().startsWith(prefix))return view;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                View match=find(group.getChildAt(i),prefix);
                if(match!=null)return match;
            }
        }
        return null;
    }
    private View await(String text) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);
        while(System.nanoTime()<deadline){
            ShadowLooper.idleMainLooper();
            View view=find(text);
            if(view!=null&&view.getVisibility()==View.VISIBLE)return view;
            Thread.sleep(10);
        }
        fail("Missing "+text);
        return null;
    }
    private PackageInfo info(int code,String edition,byte key){
        PackageInfo result=new PackageInfo();
        result.packageName=app.getPackageName();
        result.setLongVersionCode(code);
        result.versionName="3.1";
        result.applicationInfo=new ApplicationInfo();
        result.applicationInfo.metaData=new Bundle();
        result.applicationInfo.metaData.putString("in.quietdrive.home.edition",edition);
        result.signingInfo=new SigningInfo();
        ShadowSigningInfo signer=Shadow.extract(result.signingInfo);
        signer.setSignatures(new Signature[]{new Signature(new byte[]{key})});
        return result;
    }
    @Test public void requiresPackageEditionTagNewerCodeAndSigningCertificate(){
        PackageInfo local=info(6,UpdatePanel.EDITION,(byte)1);
        PackageInfo next=info(7,UpdatePanel.EDITION,(byte)1);
        assertTrue(UpdatePanel.compatible(local,next,"3.1",false));
        assertFalse(UpdatePanel.compatible(local,null,"3.1",false));
        assertFalse(UpdatePanel.compatible(local,next,"3.0",false));
        assertFalse(UpdatePanel.compatible(local,info(7,OTHER,(byte)1),"3.1",false));
        assertFalse(UpdatePanel.compatible(local,info(7,UpdatePanel.EDITION,(byte)2),"3.1",false));
        for(int code:new int[]{5,6})assertFalse(UpdatePanel.compatible(local,info(code,UpdatePanel.EDITION,(byte)1),"3.1",false));
        next.packageName="unrelated.package";
        assertFalse(UpdatePanel.compatible(local,next,"3.1",false));
        next.packageName=local.packageName;
        next.signingInfo=null;
        assertFalse(UpdatePanel.compatible(local,next,"3.1",false));
    }

    @Test public void explicitReinstallRequiresIdenticalVersionNameCodeSignerAndEdition(){
        PackageInfo local=info(6,UpdatePanel.EDITION,(byte)1);
        assertTrue(UpdatePanel.compatible(local,info(6,UpdatePanel.EDITION,(byte)1),"3.1",true));
        for(int code:new int[]{5,7})assertFalse(UpdatePanel.compatible(local,info(code,UpdatePanel.EDITION,(byte)1),"3.1",true));
        assertFalse(UpdatePanel.compatible(local,info(6,OTHER,(byte)1),"3.1",true));
        assertFalse(UpdatePanel.compatible(local,info(6,UpdatePanel.EDITION,(byte)2),"3.1",true));
        local.versionName="3.0";
        assertFalse(UpdatePanel.compatible(local,info(6,UpdatePanel.EDITION,(byte)1),"3.1",true));
    }

    @Test public void reinstallOnlyDownloadsOnTapAndStillRequiresAnInstallerConfirmation() throws Exception {
        registerInstaller(true);
        packages.setCanRequestPackageInstalls(true);
        AtomicInteger repeats=new AtomicInteger();
        app.checkUpdates((context,version,file,progress,mode)->{
            if(mode!=UpdatePanel.Mode.REINSTALL)return null;
            repeats.incrementAndGet();
            Files.write(file.toPath(),new byte[]{1,2,3});
            return new UpdatePanel.Download(version,false);
        });
        await("No newer stable release");
        assertEquals(0,repeats.get());
        await("GitHub releases").performClick();
        assertEquals("https://github.com/vijayindalkar/quiet-drive/releases",activity.getNextStartedActivity().getDataString());
        await("Reinstall "+installed()).performClick();
        View confirm=await("Confirm reinstall");
        assertEquals(1,repeats.get());
        assertNull(activity.getNextStartedActivity());
        confirm.performClick();
        assertEquals(Intent.ACTION_INSTALL_PACKAGE,activity.getNextStartedActivity().getAction());
    }

    @Test public void latestIsExplicitAndLabelsTestBuildBeforeInstall() throws Exception {
        registerInstaller(true);
        packages.setCanRequestPackageInstalls(true);
        AtomicInteger requests=new AtomicInteger();
        app.checkUpdates((context,version,file,progress,mode)->{
            requests.incrementAndGet();
            if(mode==UpdatePanel.Mode.STABLE)return null;
            if(mode!=UpdatePanel.Mode.LATEST)throw new IOException();
            Files.write(file.toPath(),new byte[]{1,2,3});
            return new UpdatePanel.Download("2.6.4",true);
        });
        await("No newer stable release");
        assertEquals(1,requests.get());
        await("Latest including tests").performClick();
        await("Quiet Drive 2.6.4 (test build)");
        assertEquals(2,requests.get());
        assertNull(activity.getNextStartedActivity());
        await("Install test build").performClick();
        assertEquals(Intent.ACTION_INSTALL_PACKAGE,activity.getNextStartedActivity().getAction());
    }

    @Test public void testCheckNeverChangesTheDefaultChannel() throws Exception {
        AtomicReference<UpdatePanel.Mode> seen=new AtomicReference<>();
        app.checkUpdates((context,version,file,progress,mode)->{seen.set(mode);return null;});
        await("Latest including tests").performClick();
        await("No newer release found");
        assertEquals(UpdatePanel.Mode.LATEST,seen.get());
        await("Check again").performClick();
        await("No newer stable release");
        assertEquals(UpdatePanel.Mode.STABLE,seen.get());
        assertNull(activity.getNextStartedActivity());
    }

    @Test public void installedTestExplainsOlderStableAndRecognisesPromotion() throws Exception {
        String version=installed();
        AtomicInteger calls=new AtomicInteger();
        app.checkUpdates((context,current,file,progress,mode)->{
            progress.channels(calls.incrementAndGet()==1?
                new GitHubRelease.Channels("2.5",current,true,true):
                new GitHubRelease.Channels(current,"",false,false));
            return null;
        });
        await("No newer stable release");
        TextView label=(TextView)await("Installed   "+version+" · Test · "+UpdatePanel.EDITION);
        assertTrue(label.getText().toString().contains("Latest stable 2.5   ·   Latest test "+version));
        await("Stable 2.5 is older. It cannot replace test "+version);
        assertNull(activity.getNextStartedActivity());
        await("Check again").performClick();
        await("Your installed version is stable.");
        assertTrue(label.getText().toString().contains(version+" · Stable · "+UpdatePanel.EDITION));
        assertTrue(label.getText().toString().contains("No newer test listed"));
        assertNull(activity.getNextStartedActivity());
        assertEquals(2,calls.get());
    }

    @Test public void buildChannelRemainsVisibleOnNetworkFailure() throws Exception {
        ApplicationInfo local=app.getPackageManager().getApplicationInfo(app.getPackageName(),
            android.content.pm.PackageManager.GET_META_DATA);
        boolean preview=local.metaData!=null&&"test".equals(local.metaData.getString("in.quietdrive.home.channel"));
        app.checkUpdates((context,current,file,progress,mode)->{throw new IOException();});
        await("Update unavailable");
        await("Installed   "+installed()+(preview?" · Test":" · Stable")+" · "+UpdatePanel.EDITION);
        assertNull(activity.getNextStartedActivity());
    }

    @Test public void checkingLatestShowsBothChannelsAndDoesNotInstallWithoutTap() throws Exception {
        String version=installed();
        packages.setCanRequestPackageInstalls(true);
        app.checkUpdates((context,current,file,progress,mode)->{
            progress.channels(new GitHubRelease.Channels(current,"4.0",false,false));
            return mode==UpdatePanel.Mode.LATEST?new UpdatePanel.Download("4.0",true):null;
        });
        await("No newer stable release");
        TextView label=(TextView)await("Installed   "+version+" · Stable");
        assertTrue(label.getText().toString().contains("Latest stable "+version+"   ·   Latest test 4.0"));
        await("Latest including tests").performClick();
        await("Install test build");
        assertTrue(label.getText().toString().contains("Latest test 4.0"));
        assertNull(activity.getNextStartedActivity());
    }

    @Test public void errorsAreLocalAndRetryDoesNotInstallTheSameVersion() throws Exception {
        AtomicInteger requests=new AtomicInteger();
        AtomicReference<File> part=new AtomicReference<>();
        app.checkUpdates((context,version,file,progress,mode)->{
            part.set(file);
            if(requests.incrementAndGet()==1)throw new IOException("private details");
            return null;
        });
        await("Update unavailable");
        assertFalse(part.get().exists());
        assertNull(find("private details"));
        await("Try again").performClick();
        await("No newer stable release");
        assertEquals(2,requests.get());
        assertFalse(part.get().exists());
        assertNull(activity.getNextStartedActivity());
        app.onBackPressed();
        await("Check for updates");
    }

    @Test public void leavingCancelsAndLateResultsNeverOfferAnInstall() throws Exception {
        CountDownLatch started=new CountDownLatch(1),cancelled=new CountDownLatch(1);
        AtomicReference<File> part=new AtomicReference<>();
        app.checkUpdates((context,version,file,progress,mode)->{
            part.set(file);started.countDown();
            try{Thread.sleep(30000);}catch(InterruptedException interrupted){cancelled.countDown();}
            return new UpdatePanel.Download("4.1",false);
        });
        assertTrue(started.await(3,TimeUnit.SECONDS));
        app.onBackPressed();
        assertTrue(cancelled.await(3,TimeUnit.SECONDS));
        await("Check for updates");
        for(int i=0;i<100&&part.get().exists();i++){Thread.sleep(10);ShadowLooper.idleMainLooper();}
        assertFalse(part.get().exists());
        assertFalse(UpdateProvider.apk(app).exists());
        assertNull(activity.getNextStartedActivity());
    }

    private void registerInstaller(boolean system){
        ResolveInfo result=new ResolveInfo();
        ActivityInfo handler=result.activityInfo=new ActivityInfo();
        handler.packageName=system?"test.system":"test.other";
        handler.name=handler.packageName+".Installer";
        handler.exported=true;
        handler.applicationInfo=new ApplicationInfo();
        handler.applicationInfo.packageName=handler.packageName;
        if(system)handler.applicationInfo.flags|=ApplicationInfo.FLAG_SYSTEM;
        packages.addResolveInfoForIntent(new Intent(Intent.ACTION_INSTALL_PACKAGE)
                .setDataAndType(UpdateProvider.URI,UpdateProvider.MIME),result);
    }

    @Test public void refusesThirdPartyInstallHandlers() throws Exception {
        registerInstaller(false);
        packages.setCanRequestPackageInstalls(true);
        app.checkUpdates((context,version,file,progress,mode)->new UpdatePanel.Download("4.1",false));
        await("Install update").performClick();
        assertNull(activity.getNextStartedActivity());
        await("Open GitHub release").performClick();
        assertEquals("https://github.com/vijayindalkar/quiet-drive/releases/latest",
            activity.getNextStartedActivity().getDataString());
    }

    @Test public void onlyAnExplicitTapOpensPermissionSettingsOrTheInstaller() throws Exception {
        registerInstaller(false);
        registerInstaller(true);
        packages.setCanRequestPackageInstalls(false);
        app.checkUpdates((context,version,file,progress,mode)->{
            Files.write(file.toPath(),new byte[]{1,2,3});return new UpdatePanel.Download("4.1",false);
        });
        View permission=await("Review permission");
        assertNull(activity.getNextStartedActivity());
        permission.performClick();
        Intent settings=activity.getNextStartedActivity();
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,settings.getAction());
        assertEquals("package:"+app.getPackageName(),settings.getDataString());
        controller.pause();
        packages.setCanRequestPackageInstalls(true);
        controller.resume();
        View install=await("Install update");
        assertNull(activity.getNextStartedActivity());
        install.performClick();
        Intent launch=activity.getNextStartedActivity();
        assertEquals(Intent.ACTION_INSTALL_PACKAGE,launch.getAction());
        assertEquals("test.system",launch.getComponent().getPackageName());
        assertEquals(UpdateProvider.URI,launch.getData());
        assertEquals(UpdateProvider.MIME,launch.getType());
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION,launch.getFlags()
            &(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
        assertTrue(UpdateProvider.apk(app).delete());
        install.performClick();
        await("Try again");
        assertNull(activity.getNextStartedActivity());
    }

    @Test public void providerGrantsOnlyTheOneReadOnlyApk() throws Exception {
        UpdateProvider provider=Robolectric.setupContentProvider(UpdateProvider.class);
        Files.write(UpdateProvider.apk(app).toPath(),new byte[]{1,2,3});
        try(ParcelFileDescriptor fd=provider.openFile(UpdateProvider.URI,"r");
             Cursor c=provider.query(UpdateProvider.URI,null,null,null,null)){
            assertNotNull(fd);
            assertTrue(c.moveToFirst());
            assertEquals("QuietDrive.apk",c.getString(0));
            assertEquals(3,c.getLong(1));
        }
        assertThrows(FileNotFoundException.class,()->provider.openFile(UpdateProvider.URI,"rw"));
        Uri other=Uri.withAppendedPath(UpdateProvider.URI,"secret");
        assertThrows(FileNotFoundException.class,()->provider.openFile(other,"r"));
        assertNull(provider.query(other,null,null,null,null));
    }
}
