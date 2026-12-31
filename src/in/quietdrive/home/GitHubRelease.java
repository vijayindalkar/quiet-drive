package in.quietdrive.home;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import javax.net.ssl.HttpsURLConnection;

/** One user-requested release check, followed by an optional download. Worker thread only. */
final class GitHubRelease {
    private static final String REPO="vijayindalkar/quiet-drive";
    private static final String LATEST="https://api.github.com/repos/"+REPO+"/releases/latest";
    private static final String RECENT="https://api.github.com/repos/"+REPO+"/releases?per_page=7";
    private static final String BY_TAG="https://api.github.com/repos/"+REPO+"/releases/tags/v";
    private static final String DOWNLOAD="https://github.com/"+REPO+"/releases/download/";
    private static final String VERSION="[0-9]{1,9}(\\.[0-9]{1,9}){1,2}";
    private static final int MAX_APK=8*1024*1024;
    private static final String INVALID="GitHub returned an invalid release. Try again later.";
    private static final String DAMAGED="The download failed verification. Try again.";
    static final class Problem extends IOException {
        Problem(String message){super(message);}
    }
    interface Connect { HttpURLConnection open(URL url) throws IOException; }
    private static final Connect HTTPS=url->(HttpsURLConnection)url.openConnection();

    final String version;
    final boolean prerelease;
    final int size;
    private final String url;
    private final byte[] digest=new byte[32];

    private GitHubRelease(String version,boolean prerelease,String url,int size,String hash){
        this.version=version;
        this.prerelease=prerelease;
        this.url=url;
        this.size=size;
        for(int i=0;i<digest.length;i++)digest[i]=(byte)Integer.parseInt(hash.substring(7+i*2,9+i*2),16);
    }

    static GitHubRelease latest(String installedVersion,boolean animated) throws IOException {
        return lookup(installedVersion,animated,false,HTTPS);
    }

    static GitHubRelease reinstall(String installedVersion,boolean animated) throws IOException {
        return lookup(installedVersion,animated,true,HTTPS);
    }

    /** One explicit check including test builds. Never changes the ordinary stable channel. */
    static GitHubRelease newest(String installed,boolean animated) throws IOException {
        return newest(installed,animated,HTTPS);
    }

    static GitHubRelease newest(String installed,boolean animated,Connect connect) throws IOException {
        components(installed);
        return selectNewest(metadata(RECENT,connect),installed,animated);
    }

    static GitHubRelease lookup(String installed,boolean animated,boolean reinstall,Connect connect) throws IOException {
        components(installed);
        return select(metadata(reinstall?BY_TAG+installed:LATEST,connect),installed,animated,reinstall);
    }

    private static String metadata(String source,Connect connect) throws IOException {
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        receive(source,data,RECENT.equals(source)?512*1024:256*1024,connect);
        return new String(data.toByteArray(),StandardCharsets.UTF_8);
    }

    // A missing patch is zero. Compare components numerically, so 2.10 follows 2.9.
    private static int[] components(String version) throws Problem {
        if(version==null||!version.matches(VERSION))throw new Problem(INVALID);
        String[] parts=version.split("\\.");
        return new int[]{Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),
            parts.length==3?Integer.parseInt(parts[2]):0};
    }

    private static int compare(int[] left,int[] right){
        for(int i=0;i<3;i++)if(left[i]!=right[i])return Integer.compare(left[i],right[i]);
        return 0;
    }

    /** A short, display-only summary. The picker still verifies the chosen APK separately. */
    static final class Channels {
        final String stable,test;
        final Boolean installedTest;
        final boolean olderStable;
        Channels(String stable,String test,Boolean installedTest,boolean olderStable){
            this.stable=stable;
            this.test=test;
            this.installedTest=installedTest;
            this.olderStable=olderStable;
        }
    }

    interface Report { void show(Channels channels); }

    static GitHubRelease check(String installed,boolean animated,boolean includeTests,Report report) throws IOException {
        return check(installed,animated,includeTests,report,HTTPS);
    }

    static GitHubRelease check(String installed,boolean animated,boolean includeTests,Report report,Connect connect)
            throws IOException {
        int[] local=components(installed);
        // Only /latest authorises the default stable download. A failed preview listing must
        // neither block a stable update nor silently change the user's explicit test request.
        JSONObject stable;
        try{
            stable=new JSONObject(metadata(LATEST,connect));
            if(!Boolean.FALSE.equals(stable.get("draft"))||!Boolean.FALSE.equals(stable.get("prerelease"))
                    ||(stable.has("published_at")&&stable.isNull("published_at"))
                    ||!stable.getString("tag_name").matches("v"+VERSION))throw new Problem(INVALID);
        }catch(JSONException bad){throw new Problem(INVALID);}
        String version=stable.optString("tag_name").substring(1);
        int order=compare(components(version),local);
        Recent recent=null;
        try{
            recent=new Recent(metadata(RECENT,connect),installed,version);
        }catch(IOException unavailable){
            checkCancelled();
            if(includeTests)throw unavailable;
        }
        Boolean current=version.equals(installed)?Boolean.FALSE:recent==null?null:recent.installedTest;
        report.show(new Channels(version,recent==null?null:recent.test,current,order<0));
        JSONObject winner=order>0?stable:null;
        if(includeTests&&recent.newest!=null&&
                (winner==null||compare(recent.best,components(version))>0))winner=recent.newest;
        try{return winner==null?null:asset(winner,animated);}
        catch(JSONException bad){throw new Problem(INVALID);}
    }

    static GitHubRelease selectNewest(String response,String installed,boolean animated) throws Problem {
        JSONObject selected=new Recent(response,installed,null).newest;
        try{return selected==null?null:asset(selected,animated);}
        catch(JSONException bad){throw new Problem(INVALID);}
    }

    private static final class Recent {
        JSONObject newest;
        int[] best;
        Boolean installedTest;
        String test="";

        Recent(String response,String installed,String stable) throws Problem {
            best=components(installed);
            try{
                JSONArray releases=new JSONArray(response);
                for(int i=0;i<releases.length();i++){
                    JSONObject candidate=releases.getJSONObject(i);
                    if(Boolean.TRUE.equals(candidate.get("draft")))continue;
                    if(!Boolean.FALSE.equals(candidate.get("draft"))
                            ||!(candidate.get("prerelease") instanceof Boolean))throw new Problem(INVALID);
                    if(candidate.has("published_at")&&candidate.isNull("published_at"))continue;
                    String tag=candidate.getString("tag_name");
                    if(!tag.matches("v"+VERSION))continue;
                    String version=tag.substring(1);
                    boolean preview=candidate.getBoolean("prerelease");
                    // /latest wins if GitHub's list still labels a newly promoted tag as a test.
                    if(preview&&version.equals(stable))continue;
                    if(version.equals(installed))installedTest=preview;
                    int[] remote=components(version);
                    if(preview&&stable!=null&&compare(remote,components(stable))>0
                            &&(test.isEmpty()||compare(remote,components(test))>0))test=version;
                    int order=compare(remote,best);
                    if(order>0||(order==0&&newest!=null&&newest.getBoolean("prerelease")&&!preview)){
                        newest=candidate;
                        best=remote;
                    }
                }
            }catch(JSONException bad){throw new Problem(INVALID);}
        }
    }

    static GitHubRelease select(String response,String installed,boolean animated) throws Problem {
        return select(response,installed,animated,false);
    }

    private static GitHubRelease select(String response,String installed,boolean animated,boolean reinstall) throws Problem {
        try{
            JSONObject release=new JSONObject(response);
            String tag=release.getString("tag_name");
            // Stable checks reject test builds. An exact reinstall preserves the installed tag.
            Object preview=release.get("prerelease");
            if(!tag.startsWith("v")||!Boolean.FALSE.equals(release.get("draft"))
                    ||!(preview instanceof Boolean)||((Boolean)preview&&!reinstall))throw new Problem(INVALID);
            String version=tag.substring(1);
            int[] remote=components(version),local=components(installed);
            if(reinstall){
                if(!version.equals(installed))throw new Problem(INVALID);
            }else if(compare(remote,local)<=0)return null;
            return asset(release,animated);
        }catch(JSONException bad){throw new Problem(INVALID);}
    }

    private static GitHubRelease asset(JSONObject release,boolean animated) throws JSONException,Problem {
        String tag=release.getString("tag_name"),version=tag.substring(1);
        String name="QuietDrive-"+version+(animated?"":"-Static")+".apk";
        String expected=DOWNLOAD+tag+"/"+name;
        JSONArray assets=release.getJSONArray("assets");
        GitHubRelease match=null;
        for(int i=0;i<assets.length();i++){
            JSONObject asset=assets.getJSONObject(i);
            if(!name.equals(asset.get("name")))continue;
            Object size=asset.get("size");
            String hash=asset.getString("digest");
            if(match!=null||!"uploaded".equals(asset.get("state"))
                    ||!expected.equals(asset.get("browser_download_url"))
                    ||!(size instanceof Integer)||(int)size<1||(int)size>MAX_APK
                    ||!hash.matches("sha256:[0-9a-fA-F]{64}"))throw new Problem(INVALID);
            match=new GitHubRelease(version,release.getBoolean("prerelease"),expected,(int)size,hash);
        }
        if(match==null)throw new Problem("This edition is missing from the release. Try again later.");
        return match;
    }

    /** Only pass a new, disposable private file. A failed transfer removes it. */
    void download(File target) throws IOException { download(target,HTTPS); }

    void download(File target,Connect connect) throws IOException {
        boolean verified=false;
        try{
            MessageDigest sha=MessageDigest.getInstance("SHA-256");
            int received;
            try(OutputStream out=new DigestOutputStream(new FileOutputStream(target),sha)){
                received=receive(url,out,size,connect);
            }
            checkCancelled();
            if(received!=size||!MessageDigest.isEqual(sha.digest(),digest))throw new Problem(DAMAGED);
            verified=true;
        }catch(NoSuchAlgorithmException unavailable){
            throw new Problem("This stereo cannot verify updates.");
        }finally{
            if(!verified)target.delete();
        }
    }

    private static void checkCancelled() throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }

    private static int receive(String source,OutputStream out,int limit,Connect connect) throws IOException {
        boolean metadata=LATEST.equals(source)||RECENT.equals(source)||source.startsWith(BY_TAG);
        String next=source;
        for(int hop=0;;hop++){
            checkCancelled();
            HttpURLConnection connection=connect.open(new URL(next));
            try{
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(12000);
                connection.setUseCaches(false);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("User-Agent","QuietDrive");
                connection.setRequestProperty("Accept",metadata?"application/vnd.github+json":"application/octet-stream");
                int code=connection.getResponseCode();
                // Metadata never redirects. GitHub issues a temporary signed CDN URL for the asset.
                if(!metadata&&hop==0&&(code==301||code==302||code==303||code==307||code==308)){
                    next=connection.getHeaderField("Location");
                    if(next==null||!(next.startsWith("https://release-assets.githubusercontent.com/github-production-release-asset/")
                            ||next.startsWith("https://objects.githubusercontent.com/github-production-release-asset/")))
                        throw new Problem(INVALID);
                    continue;
                }
                if(code==403||code==429)throw new Problem("GitHub is limiting requests. Try again later.");
                if(code!=200)throw new Problem("GitHub could not provide the update. Try again later.");
                int total=0;
                byte[] buffer=new byte[8192];
                try(InputStream in=connection.getInputStream()){
                    while(true){
                        checkCancelled();
                        int count=in.read(buffer);
                        if(count<0)break;
                        if(count>limit-total)throw new Problem(metadata?INVALID:DAMAGED);
                        out.write(buffer,0,count);
                        total+=count;
                    }
                }
                checkCancelled();
                return total;
            }finally{
                connection.disconnect();
            }
        }
    }
}
