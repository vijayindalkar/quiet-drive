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
    private final TextView status, detail;
    private final Button action;
    private final Fetch fetch;
    private Thread job;
    private boolean ready;
    private String installed;

    interface Progress { void show(String message); }
    interface Fetch {
        String get(Context context,String current,File target,Progress progress) throws IOException;
    }

    UpdatePanel(HomeActivity app,LinearLayout content,Fetch fetch){
        this.app=app;
        this.fetch=fetch;
        try{installed=app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionName;}
        catch(PackageManager.NameNotFoundException ignored){}
        TextView label=app.note("Quiet Drive "+(installed==null?"":installed)+"    ·    "+EDITION);
        label.setTextColor(app.palette.accent);
        content.addView(label);
        status=app.note("");
        status.setTextColor(app.palette.ink);
        status.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,app.px(24));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(status);
        detail=app.note("");
        content.addView(detail);
        action=app.button("",()->{if(ready)install();else start();});
        action.setTextColor(app.palette.accent);
        action.setGravity(Gravity.CENTER);
        app.addRow(content,action);
        content.addView(app.note("Update only while parked. Keep Play Protect on."));
    }

    void start(){
        if(job!=null)return;
        ready=false;
        if(installed==null){failure("Cannot read the installed version.");return;}
        status.setText("Checking GitHub…");
        detail.setText("A newer "+EDITION+" release will download automatically. Back cancels the check.");
        action.setVisibility(View.GONE);
        job=new Thread(this::check,"QuietDrive update");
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

    private void check(){
        Thread request=Thread.currentThread();
        File temp=null;
        try{
            temp=File.createTempFile("qd-update-", ".apk",app.getCacheDir());
            String next=fetch.get(app.getApplicationContext(),installed,temp,message->app.runOnUiThread(()->{
                if(request==job)status.setText(message);
            }));
            File checked=temp;
            app.runOnUiThread(()->{
                if(request!=job){checked.delete();return;}
                job=null;
                if(next==null){
                    checked.delete();
                    status.setText("You’re up to date");
                    detail.setText("GitHub has no newer "+EDITION+" release for this stereo.");
                    showAction("Check again");
                }else if(checked.renameTo(UpdateProvider.apk(app))){
                    ready=true;
                    status.setText("Quiet Drive "+next+" is ready");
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
    static String fetch(Context context,String current,File target,Progress progress) throws IOException {
        GitHubRelease release=GitHubRelease.latest(current,CarMotion.ENABLED);
        if(release==null)return null;
        progress.show("Downloading "+release.version+"  ·  "+((release.size+999)/1000)+" kB");
        release.download(target);
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        progress.show("Verifying "+EDITION+" update…");
        PackageManager pm=context.getPackageManager();
        // Android 9's archive parser only collects certificates if GET_SIGNATURES is also set.
        int flags=PackageManager.GET_SIGNATURES;
        if(Build.VERSION.SDK_INT>=28)flags|=PackageManager.GET_SIGNING_CERTIFICATES;
        try{
            PackageInfo local=pm.getPackageInfo(context.getPackageName(),flags);
            PackageInfo incoming=pm.getPackageArchiveInfo(target.getAbsolutePath(),flags|PackageManager.GET_META_DATA);
            if(compatible(local,incoming,release.version))return release.version;
        }catch(PackageManager.NameNotFoundException|RuntimeException invalid){ /* Fail closed. */ }
        throw new GitHubRelease.Problem("The APK does not match this app, edition, version or signing key. It was discarded.");
    }

    @SuppressWarnings("deprecation")
    static boolean compatible(PackageInfo local,PackageInfo incoming,String version){
        if(incoming==null||!local.packageName.equals(incoming.packageName)
                ||!version.equals(incoming.versionName)||incoming.applicationInfo==null
                ||incoming.applicationInfo.metaData==null
                ||!EDITION.equals(incoming.applicationInfo.metaData.getString("in.quietdrive.home.edition")))return false;
        Signature[] before,after;
        if(Build.VERSION.SDK_INT>=28){
            if(incoming.getLongVersionCode()<=local.getLongVersionCode()
                    ||local.signingInfo==null||incoming.signingInfo==null)return false;
            before=local.signingInfo.getApkContentsSigners();
            after=incoming.signingInfo.getApkContentsSigners();
        }else{
            if(incoming.versionCode<=local.versionCode)return false;
            before=local.signatures;
            after=incoming.signatures;
        }
        return before!=null&&after!=null&&before.length==1&&after.length==1
                &&before[0]!=null&&before[0].equals(after[0]);
    }

    private void failure(String reason){
        ready=false;
        status.setText("Update unavailable");
        detail.setText(reason);
        showAction("Try again");
    }
    private void showAction(String label){
        action.setText(label);
        action.setVisibility(View.VISIBLE);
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
                detail.setText(EDITION+" download verified. Android will ask you to confirm the update.");
                showAction("Install update");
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
        action.setOnClickListener(v->{
            try{app.startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://github.com/vijayindalkar/quiet-drive/releases/latest")));}
            catch(RuntimeException missing){detail.setText("Use a USB drive to transfer the "+EDITION+" APK from GitHub.");}
        });
    }
}
