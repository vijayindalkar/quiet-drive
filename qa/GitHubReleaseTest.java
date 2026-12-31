package in.quietdrive.home;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.SQLiteMode;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** Real Android JSON parser, fixed release fixtures and in-memory HTTP responses. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class GitHubReleaseTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();
    private static final String ROOT="https://github.com/vijayindalkar/quiet-drive/releases/download/v2.10/";
    private static final String CDN="https://release-assets.githubusercontent.com/github-production-release-asset/123/456?sig=opaque";
    private static final String HASH="sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"; // abc
    private static String asset(String name,int size){
        return "{\"name\":\""+name+"\",\"state\":\"uploaded\",\"size\":"+size+
            ",\"digest\":\""+HASH+"\",\"browser_download_url\":\""+ROOT+name+"\"}";
    }
    private static String release(String... assets){
        return "{\"draft\":false,\"prerelease\":false,\"tag_name\":\"v2.10\",\"assets\":["+
            String.join(",",assets)+"]}";
    }
    private static final String ANIMATED=asset("QuietDrive-2.10.apk",3);
    private static final String STILL=asset("QuietDrive-2.10-Static.apk",4);
    private static final String BOTH=release(asset("QuietDrive.apk",9),STILL,ANIMATED);
    private static final String TEST=BOTH.replace("prerelease\":false","prerelease\":true");
    private static GitHubRelease update() throws IOException {
        return GitHubRelease.select(BOTH,"2.9",true);
    }

    @Test public void staysOnEditionAndComparesNumericComponents() throws Exception {
        assertEquals("2.10",update().version);
        assertEquals(3,update().size);
        assertEquals(4,GitHubRelease.select(BOTH,"2.9.99",false).size);
        for(String version:new String[]{"2.10","2.10.0","2.10.1","3.0"})
            assertNull(GitHubRelease.select(BOTH,version,true));
        assertEquals("2.10.1",GitHubRelease.select(BOTH.replace("2.10","2.10.1"),"2.10",true).version);
    }

    @Test public void reinstallIsExplicitAndOnlyAcceptsTheExactPublishedTagAndEdition() throws Exception {
        GitHubRelease.Connect tagged=url->{
            assertEquals("https://api.github.com/repos/vijayindalkar/quiet-drive/releases/tags/v2.10",url.toString());
            return new Response(url,200,null,stream(BOTH));
        };
        assertEquals(3,GitHubRelease.lookup("2.10",true,true,tagged).size);
        assertEquals(4,GitHubRelease.lookup("2.10",false,true,tagged).size);
        for(String installed:new String[]{"2.9","2.11","2.10.0","../latest"}){
            assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.lookup(installed,true,true,
                url->new Response(url,200,null,stream(BOTH))));
        }
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.lookup("2.10",true,true,
            url->new Response(url,302,CDN,null)));
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.lookup("2.10",true,true,
            url->new Response(url,200,null,stream(BOTH.replace("false","true")))));
    }

    @Test public void stableCheckRejectsTestBuildsButAllowsTheirExactReinstall() throws Exception {
        GitHubRelease.Connect tagged=url->new Response(url,200,null,stream(TEST));
        assertEquals(3,GitHubRelease.lookup("2.10",true,true,tagged).size);
        assertTrue(GitHubRelease.lookup("2.10",true,true,tagged).prerelease);
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.lookup("2.9",true,true,tagged));
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.select(TEST,"2.9",true));
    }

    @Test public void optInChoosesHighestPublishedNumericTagWithoutChangingStableLookup() throws Exception {
        String test=TEST.replace("2.10","2.10.1");
        String list="["+BOTH+",{\"draft\":true},"+test+","+BOTH.replace("2.10","2.9.9")+","+
            BOTH.replace("2.10","99.1-beta")+","+BOTH.replace("2.10","3.0")
                    .replace("\"draft\"","\"published_at\":null,\"draft\"")+"]";
        GitHubRelease.Connect recent=url->{
            assertEquals("https://api.github.com/repos/vijayindalkar/quiet-drive/releases?per_page=7",url.toString());
            return new Response(url,200,null,stream(list));
        };
        GitHubRelease result=GitHubRelease.newest("2.10",false,recent);
        assertEquals("2.10.1",result.version);
        assertTrue(result.prerelease);
        assertEquals(4,result.size);
        assertEquals(3,GitHubRelease.newest("2.9",true,recent).size);
        assertNull(GitHubRelease.newest("2.10.1",true,recent));
        assertNull(GitHubRelease.newest("3.0",true,recent));
        assertNull(GitHubRelease.selectNewest("[]","2.9",true));
        assertFalse(GitHubRelease.lookup("2.9",true,false,url->{
            assertEquals("https://api.github.com/repos/vijayindalkar/quiet-drive/releases/latest",url.toString());
            return new Response(url,200,null,stream(BOTH));
        }).prerelease);
    }

    @Test public void newestAlsoOffersStableWhenItWinsOrTies() throws Exception {
        for(String test:new String[]{"2.9.99","2.10.0"}){
            String candidate=TEST.replace("2.10",test);
            for(String list:new String[]{"["+candidate+","+BOTH+"]","["+BOTH+","+candidate+"]"}){
                GitHubRelease result=GitHubRelease.selectNewest(list,"2.8",true);
                assertEquals("2.10",result.version);
                assertFalse(result.prerelease);
                assertNull(GitHubRelease.selectNewest(list,"2.10",true));
            }
        }
    }

    private static GitHubRelease.Connect feeds(String stable,String recent){
        return url->{
            assertEquals("https://api.github.com/repos/vijayindalkar/quiet-drive/releases"+
                (url.getQuery()==null?"/latest":"?per_page=7"),url.toString());
            return new Response(url,200,null,stream(url.getQuery()==null?stable:recent));
        };
    }

    @Test public void displaysBothChannelsAndOnlyOffersTestOnRequest() throws Exception {
        String stable=BOTH.replace("2.10","2.6.10"),test=TEST.replace("2.10","3.0");
        GitHubRelease.Connect data=feeds(stable,"["+TEST.replace("2.10","3.0-lab1")+","+
            TEST.replace("2.10","2.6.9")+","+test+","+stable+"]");
        for(boolean animated:new boolean[]{true,false}){
            assertNull(GitHubRelease.check("2.6.10",animated,false,c->{
                assertEquals("2.6.10",c.stable);
                assertEquals("3.0",c.test);
                assertEquals(Boolean.FALSE,c.installedTest);
                assertFalse(c.olderStable);
            },data));
            GitHubRelease next=GitHubRelease.check("2.6.10",animated,true,c->{},data);
            assertTrue(next.prerelease);
            assertEquals("3.0",next.version);
            assertEquals(animated?3:4,next.size);
            for(boolean tests:new boolean[]{false,true}){
                assertNull(GitHubRelease.check("3.0",animated,tests,c->{
                    assertEquals(Boolean.TRUE,c.installedTest);
                    assertTrue(c.olderStable);
                },data));
            }
        }
    }

    @Test public void sameTagPromotionOverridesStaleTestListWithoutReinstall() throws Exception {
        String promoted=BOTH.replace("2.10","3.0");
        GitHubRelease.Connect data=feeds(promoted,"["+TEST.replace("2.10","3.0")+","+
            TEST.replace("2.10","2.9.9")+","+TEST.replace("2.10","3.0.0")+"]");
        for(boolean tests:new boolean[]{false,true}){
            assertNull(GitHubRelease.check("3.0",true,tests,c->{
                assertEquals("3.0",c.stable);
                assertEquals("",c.test);
                assertEquals(Boolean.FALSE,c.installedTest);
            },data));
            assertFalse(GitHubRelease.check("2.6.10",true,tests,c->{},data).prerelease);
        }
    }

    @Test public void unavailableListingLeavesStableUsableAndExplicitTestsFailClosed() throws Exception {
        GitHubRelease.Connect broken=feeds(BOTH,"not JSON");
        assertEquals("2.10",GitHubRelease.check("2.9",true,false,c->assertNull(c.test),broken).version);
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.check("2.9",true,true,c->{},broken));
        GitHubRelease.Connect bad=feeds(BOTH,"["+TEST.replace("2.10","3.0").replace(HASH,"sha256:bad")+"]");
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.check("2.9",true,true,c->{},bad));
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.check("2.9",true,false,c->{},feeds(TEST,"[]")));
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.check("3.0-lab1",true,true,c->{},
            url->{throw new AssertionError("Lab app must not query in-place releases");}));
    }

    @Test public void newestRejectsInvalidWinnerWithoutOfferingOlderOrWrongEdition(){
        for(String bad:new String[]{TEST.replace(ROOT,"https://example.org/"),
                TEST.replace(HASH,"sha256:abcd"),TEST.replace("uploaded","pending"),
                TEST.replace("prerelease\":true","prerelease\":\"true\""),
                TEST.replace("draft\":false","draft\":\"false\""),release(STILL),release(ANIMATED,ANIMATED)}){
            String list="["+BOTH.replace("2.10","2.8")+","+bad+"]";
            assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.selectNewest(list,"2.7",true));
        }
    }

    @Test public void releaseListRejectsRedirectsInvalidInputAndOversizedData(){
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.newest("../latest",true,url->{
            throw new AssertionError("Invalid installed version reached GitHub");
        }));
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.newest("2.9",true,
                url->new Response(url,302,CDN,null)));
        String large="["+TEST+"]"+" ".repeat(512*1024);
        for(String bad:new String[]{large,"not JSON",BOTH})
            assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.newest("2.9",true,
                    url->new Response(url,200,null,stream(bad))));
    }

    @Test public void refusesUnpublishedAmbiguousOrUntrustedMetadata(){
        for(String data:new String[]{"not JSON",BOTH.replace("false","true"),
                BOTH.replace("prerelease\":false","prerelease\":true"),
                BOTH.replace("v2.10","v2.10-beta"),BOTH.replace("v2.10","v2.10.3.6"),
                BOTH.replace("uploaded","new"),BOTH.replace(ROOT,"https://example.org/"),
                BOTH.replace("vijayindalkar","another-owner"),BOTH.replace(HASH,"sha256:f00d"),
                BOTH.replace("sha256:","sha512:"),release(STILL),release(ANIMATED,ANIMATED),
                release(asset("QuietDrive-2.10.apk",0)),release(asset("QuietDrive-2.10.apk",9*1024*1024))})
            assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.select(data,"2.9",true));
        assertThrows(GitHubRelease.Problem.class,()->GitHubRelease.select(release(ANIMATED),"2.9",false));
    }

    private static class Response extends HttpURLConnection {
        final String location;
        final InputStream body;
        boolean closed;
        Response(URL url,int code,String location,InputStream body){
            super(url);responseCode=code;this.location=location;this.body=body;
        }
        @Override public int getResponseCode(){return responseCode;}
        @Override public String getHeaderField(String key){return "Location".equals(key)?location:null;}
        @Override public InputStream getInputStream(){return body;}
        @Override public void connect(){}
        @Override public void disconnect(){closed=true;}
        @Override public boolean usingProxy(){return false;}
    }
    private static InputStream stream(String body){
        return new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
    }
    @Test public void acceptsOneGitHubAssetRedirectAndVerifiesDigest() throws Exception {
        File target=temp.newFile();
        List<Response> visits=new ArrayList<>();
        update().download(target,url->{
            Response r=visits.isEmpty()?new Response(url,302,CDN,null):new Response(url,200,null,stream("abc"));
            visits.add(r);
            return r;
        });
        assertEquals(2,visits.size());
        assertEquals(ROOT+"QuietDrive-2.10.apk",visits.get(0).getURL().toString());
        assertEquals(CDN,visits.get(1).getURL().toString());
        for(Response request:visits){
            assertTrue(request.closed);
            assertFalse(request.getInstanceFollowRedirects());
            assertFalse(request.getUseCaches());
            assertTrue(request.getReadTimeout()>0&&request.getConnectTimeout()>0);
        }
        assertArrayEquals(new byte[]{97,98,99},Files.readAllBytes(target.toPath()));
    }

    @Test public void blocksOffsiteRedirectsAndLoops() throws Exception {
        for(String location:new String[]{null,CDN.replace("https:","http:"),CDN.replace(".com/",".com.evil.org/"),
                CDN.replace(".com/",".com@evil.org/"),CDN.replace(".com/",".com:444/"),CDN}){
            File target=temp.newFile();
            List<URL> visits=new ArrayList<>();
            assertThrows(GitHubRelease.Problem.class,()->update().download(target,url->{
                visits.add(url);
                return new Response(url,302,location,null);
            }));
            assertEquals(CDN.equals(location)?2:1,visits.size());
            assertFalse(target.exists());
        }
    }

    @Test public void discardsTruncatedOversizedCorruptAndFailedResponses() throws Exception {
        for(String body:new String[]{"ab","abcd","abd"}){
            File file=temp.newFile();
            assertThrows(GitHubRelease.Problem.class,
                ()->update().download(file,url->new Response(url,200,null,stream(body))));
            assertFalse(file.exists());
        }
        for(int status:new int[]{206,403,404,429,500}){
            File file=temp.newFile();
            assertThrows(GitHubRelease.Problem.class,
                ()->update().download(file,url->new Response(url,status,null,stream("abc"))));
            assertFalse(file.exists());
        }
    }

    @Test public void cancellationAndDisconnectRemovePartialFiles() throws Exception {
        for(boolean cancel:new boolean[]{false,true}){
            File file=temp.newFile();
            InputStream broken=new InputStream(){
                @Override public int read() throws IOException {throw new IOException("Disconnect");}
                @Override public int read(byte[] b,int off,int len) throws IOException {
                    if(file.length()>0)throw new IOException("Disconnect");
                    b[off]='a';
                    if(cancel)Thread.currentThread().interrupt();
                    return 1;
                }
            };
            try{
                IOException failure=assertThrows(IOException.class,
                    ()->update().download(file,url->new Response(url,200,null,broken)));
                assertEquals(cancel,failure instanceof InterruptedIOException);
            }finally{
                Thread.interrupted();
            }
            assertFalse(file.exists());
        }
    }
}
