package in.quietdrive.home;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;

/** Foreground only. No scheduler, boot receiver, or work on the launcher's media executor. */
final class UpdatePanel {
    static final String EDITION=CarMotion.ENABLED?"Animated":"Static";
    private final HomeActivity app;
    private final TextView label,status,detail;
    private final Button action,latest,reinstall,releases;
    private final Fetch fetch;
    private Thread job;
    private boolean ready,reinstalling;
    private String installed,verifiedVersion;
    private boolean testBuild,installedTest;
    private GitHubRelease.Channels channels;
    enum Mode { STABLE, LATEST, REINSTALL }
    static final class Download {
        final String version;
        final boolean test;
        Download(String version,boolean test){this.version=version;this.test=test;}
    }

    interface Progress {
        void show(String message);
        default void channels(GitHubRelease.Channels summary){}
    }
    interface Fetch {
        Download get(Context context,String current,File target,Progress progress,Mode mode) throws IOException;
    }

    UpdatePanel(HomeActivity app,LinearLayout content,Fetch fetch){
        this.app=app;
        this.fetch=fetch;
        try{
            PackageInfo local=app.getPackageManager().getPackageInfo(app.getPackageName(),PackageManager.GET_META_DATA);
            installed=local.versionName;
            installedTest=local.applicationInfo!=null&&local.applicationInfo.metaData!=null&&
                "test".equals(local.applicationInfo.metaData.getString("in.quietdrive.home.channel"));
        }
        catch(PackageManager.NameNotFoundException ignored){}
        label=note("");
        showChannels();
        label.setTextColor(app.palette.accent);
        content.addView(label);
        status=note("");
        status.setTextColor(app.palette.ink);
        status.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,app.px(24));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(status);
        detail=note("");
        content.addView(detail);
        action=app.button("",this::primary);
        latest=app.button("Latest including tests",()->start(Mode.LATEST));
        latest.setGravity(Gravity.CENTER);
        action.setTextColor(app.palette.accent);
        action.setGravity(Gravity.CENTER);
        app.addRow(content,action,latest);
        reinstall=app.button("Reinstall "+(installed==null?"":installed),()->start(Mode.REINSTALL));
        releases=app.button("GitHub releases",()->openRelease(""));
        reinstall.setGravity(Gravity.CENTER);
        releases.setGravity(Gravity.CENTER);
        app.addRow(content,reinstall,releases);
        content.addView(note("Update only while parked. Keep Play Protect on."));
    }

    private TextView note(String text){
        TextView note=app.note(text);
        note.setPadding(app.px(8),app.px(4),app.px(8),app.px(4));
        return note;
    }

    private void showChannels(){
        // A numeric test can be promoted without issuing another APK. Prefer the exact
        // published tag over its original build label whenever GitHub identifies it.
        if(channels!=null&&channels.installedTest!=null)installedTest=channels.installedTest;
        String text="Installed   "+(installed==null?"Unknown":installed+(installedTest?" · Test":" · Stable"))+" · "+EDITION;
        if(channels!=null){
            String preview=channels.test==null?"Test list unavailable":
                channels.test.isEmpty()?"No newer test listed":"Latest test "+channels.test;
            text+="\nGitHub   ·   Latest stable "+channels.stable+"   ·   "+preview;
        }
        label.setText(text);
    }

    private void primary(){if(ready)install();else start();}
    void start(){start(Mode.STABLE);}

    private void start(Mode mode){
        if(job!=null)return;
        ready=false;
        reinstalling=mode==Mode.REINSTALL;
        testBuild=false;
        verifiedVersion=null;
        if(!reinstalling){channels=null;showChannels();}
        action.setOnClickListener(v->primary());
        if(installed==null){failure("Cannot read the installed version.");return;}
        status.setText(reinstalling?"Checking release "+installed+"…":
            mode==Mode.LATEST?"Checking stable and test releases…":"Checking stable releases…");
        detail.setText((reinstalling?"Downloading the installed version. ":
            mode==Mode.LATEST?"The newest "+EDITION+" update may be a test build. ":
            "A newer stable "+EDITION+" version will download automatically. ")+"Back cancels.");
        latest.setVisibility(View.GONE);
        action.setVisibility(View.GONE);
        reinstall.setVisibility(View.GONE);
        releases.setVisibility(View.GONE);
        job=new Thread(()->check(mode),"QuietDrive update");
        job.start();
    }

    void pause(){
        if(job==null)return;
        job.interrupt();
        job=null;
        failure("Check cancelled. Return here and try again while parked.");
    }

    void resume(){
        if(ready)showInstallAction();
    }

    private void check(Mode mode){
        Thread request=Thread.currentThread();
        File temp=null;
        try{
            temp=File.createTempFile("qd-update-", ".apk",app.getCacheDir());
            Download next=fetch.get(app.getApplicationContext(),installed,temp,new Progress(){
                public void show(String message){
                    app.runOnUiThread(()->{if(request==job)status.setText(message);});
                }
                public void channels(GitHubRelease.Channels summary){
                    app.runOnUiThread(()->{
                        if(request==job){channels=summary;showChannels();}
                    });
                }
            },mode);
            File checked=temp;
            app.runOnUiThread(()->{
                if(request!=job){checked.delete();return;}
                job=null;
                if(next==null){
                    checked.delete();
                    status.setText(mode==Mode.LATEST?"No newer release found":"No newer stable release");
                    detail.setText(channels!=null&&channels.olderStable&&installedTest?
                        "Stable "+channels.stable+" is older. It cannot replace test "+installed+". Wait for a newer stable version."
                        :channels!=null&&installed.equals(channels.stable)?
                        "Your installed version is stable."+
                            ("".equals(channels.test)?" No newer test is listed.":" Tap Latest including tests to check for a newer test build.")
                        :mode==Mode.LATEST?"Checked stable and test builds for "+EDITION+"."
                        :"To check prereleases, tap Latest including tests. Reinstall keeps "+installed+".");
                    showAction("Check again");
                }else if(checked.renameTo(UpdateProvider.apk(app))){
                    ready=true;
                    verifiedVersion=next.version;
                    testBuild=next.test;
                    status.setText("Quiet Drive "+verifiedVersion+(testBuild?" (test build)":"")+
                        (reinstalling?" is ready to reinstall":" is ready"));
                    showInstallAction();
                }else{
                    checked.delete();
                    failure("Could not save the verified update. Check available storage.");
                }
            });
        }catch(IOException|RuntimeException error){
            if(temp!=null)temp.delete();
            String message=error instanceof GitHubRelease.Problem?error.getMessage():
                "Check the stereo’s internet connection and free space, then try again.";
            app.runOnUiThread(()->{
                if(request==job){job=null;failure(message);}
            });
        }
    }

    @SuppressWarnings("deprecation")
    static Download fetch(Context context,String current,File target,Progress progress,Mode mode) throws IOException {
        boolean reinstall=mode==Mode.REINSTALL;
        GitHubRelease release=reinstall?GitHubRelease.reinstall(current,CarMotion.ENABLED):
            GitHubRelease.check(current,CarMotion.ENABLED,mode==Mode.LATEST,progress::channels);
        if(release==null)return null;
        progress.show("Downloading "+release.version+"  ·  "+((release.size+999)/1000)+" kB");
        release.download(target);
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        progress.show("Verifying "+EDITION+" download…");
        PackageManager pm=context.getPackageManager();
        // Android 9's archive parser only collects certificates if GET_SIGNATURES is also set.
        int flags=PackageManager.GET_SIGNATURES;
        if(Build.VERSION.SDK_INT>=28)flags|=PackageManager.GET_SIGNING_CERTIFICATES;
        try{
            PackageInfo local=pm.getPackageInfo(context.getPackageName(),flags);
            PackageInfo incoming=pm.getPackageArchiveInfo(target.getAbsolutePath(),flags|PackageManager.GET_META_DATA);
            if(compatible(local,incoming,release.version,reinstall))return new Download(release.version,release.prerelease);
        }catch(PackageManager.NameNotFoundException|RuntimeException invalid){ /* Fail closed. */ }
        throw new GitHubRelease.Problem("The APK does not match this app, edition, version or signing key. It was discarded.");
    }

    @SuppressWarnings("deprecation")
    static boolean compatible(PackageInfo local,PackageInfo incoming,String version,boolean reinstall){
        if(incoming==null||!local.packageName.equals(incoming.packageName)
                ||!version.equals(incoming.versionName)||incoming.applicationInfo==null
                ||incoming.applicationInfo.metaData==null
                ||!EDITION.equals(incoming.applicationInfo.metaData.getString("in.quietdrive.home.edition")))return false;
        long oldCode=Build.VERSION.SDK_INT>=28?local.getLongVersionCode():local.versionCode;
        long newCode=Build.VERSION.SDK_INT>=28?incoming.getLongVersionCode():incoming.versionCode;
        if(reinstall?(newCode!=oldCode||!version.equals(local.versionName)):newCode<=oldCode)return false;
        Signature[] before,after;
        if(Build.VERSION.SDK_INT>=28){
            if(local.signingInfo==null||incoming.signingInfo==null)return false;
            before=local.signingInfo.getApkContentsSigners();
            after=incoming.signingInfo.getApkContentsSigners();
        }else{
            before=local.signatures;
            after=incoming.signatures;
        }
        return before!=null&&after!=null&&before.length==1&&after.length==1
                &&before[0]!=null&&before[0].equals(after[0]);
    }

    private void failure(String reason){
        ready=false;
        status.setText(reinstalling?"Reinstall unavailable":"Update unavailable");
        detail.setText(reason);
        showAction(reinstalling?"Check for updates":"Try again");
    }
    private void showAction(String label){
        action.setText(label);
        action.setVisibility(View.VISIBLE);
        latest.setVisibility(installed==null?View.GONE:View.VISIBLE);
        reinstall.setVisibility(installed==null||(reinstalling&&ready)?View.GONE:View.VISIBLE);
        releases.setVisibility(View.VISIBLE);
    }
    private boolean needsPermission(){
        return Build.VERSION.SDK_INT>=26&&!app.getPackageManager().canRequestPackageInstalls();
    }
    private void showInstallAction(){
        if(Build.VERSION.SDK_INT<24){unsupported();return;}
        try{
            if(needsPermission()){
                detail.setText("Download verified. Android needs permission for Quiet Drive to request installation. Review it, then return here.");
                showAction("Review permission");
            }else{
                detail.setText(testBuild?"Verified test build. It may be unstable. Android will ask for confirmation.":
                    reinstalling?"Same version verified. Confirm in Android without uninstalling Quiet Drive.":
                    EDITION+" download verified. Android will ask you to confirm the update.");
                showAction(reinstalling?"Confirm reinstall":testBuild?"Install test build":"Install update");
            }
        }catch(RuntimeException unavailable){unsupported();}
    }
    @SuppressWarnings("deprecation")
    private void install(){
        if(!UpdateProvider.apk(app).isFile()){failure("The cached update expired. Download it again.");return;}
        try{
            if(needsPermission()){
                app.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+app.getPackageName())));
                return;
            }
            for(String action:new String[]{Intent.ACTION_INSTALL_PACKAGE,Intent.ACTION_VIEW}){
                Intent installer=new Intent(action).setDataAndType(UpdateProvider.URI,UpdateProvider.MIME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                int flags=PackageManager.MATCH_DEFAULT_ONLY|PackageManager.MATCH_SYSTEM_ONLY;
                for(ResolveInfo match:app.getPackageManager().queryIntentActivities(installer,flags)){
                    android.content.pm.ActivityInfo info=match.activityInfo;
                    if(info!=null&&info.exported&&info.applicationInfo!=null
                            &&(info.applicationInfo.flags&android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0){
                        app.startActivity(installer.setClassName(info.packageName,info.name));
                        return;
                    }
                }
            }
            unsupported();
        }catch(RuntimeException blocked){unsupported();}
    }
    private void unsupported(){
        failure("This stereo needs a manual install. Download the "+EDITION+" APK from the Quiet Drive GitHub release in a browser or use a USB drive.");
        showAction("Open GitHub release");
        reinstall.setVisibility(View.GONE);
        action.setOnClickListener(v->openRelease(testBuild?"/tag/v"+verifiedVersion:reinstalling?"/tag/v"+installed:"/latest"));
    }
    private void openRelease(String path){
        try{app.startActivity(new Intent(Intent.ACTION_VIEW,
            Uri.parse("https://github.com/vijayindalkar/quiet-drive/releases"+path)));}
        catch(RuntimeException missing){detail.setText("Use a USB drive to transfer the "+EDITION+" APK from GitHub.");}
    }
}
