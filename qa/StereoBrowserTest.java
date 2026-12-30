package in.quietdrive.home;

import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.os.Handler;
import android.service.media.MediaBrowserService;
import java.lang.reflect.Proxy;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Only simulated service responses. No real Bluetooth app or media. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE,shadows={StereoBrowserTest.Browser.class,StereoBrowserTest.Player.class})
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class StereoBrowserTest {
    private static final String PKG="com.tw.bt",ANDROID_BT="com.android.bluetooth";
    private Application app;
    private StereoBrowser link;
    private int changes;

    @Implements(MediaBrowser.class)
    public static class Browser {
        static Browser last;
        static boolean denied;
        ComponentName service;
        MediaBrowser.ConnectionCallback callback;
        boolean closed;
        @Implementation protected void __constructor__(Context context,ComponentName service,
                MediaBrowser.ConnectionCallback callback,Bundle hints){
            this.service=service;
            this.callback=callback;
        }
        @Implementation protected void connect(){
            last=this;
            if(denied)throw new SecurityException();
        }
        @Implementation protected void disconnect(){closed=true;}
        @Implementation protected boolean isConnected(){return !closed;}
        @Implementation protected ComponentName getServiceComponent(){return service;}
        @Implementation protected MediaSession.Token getSessionToken() throws ClassNotFoundException {
            // Android 9 delegates controller construction to the session endpoint.
            // Supply only a test stub. Any attempted communication is an error.
            Class<?> endpoint=Class.forName("android.media.session.ISessionController");
            Object session=Proxy.newProxyInstance(endpoint.getClassLoader(),new Class<?>[]{endpoint},
                    (target,method,args)->{throw new AssertionError("Unexpected call "+method.getName());});
            MediaSession.Token token=Shadow.newInstanceOf(MediaSession.Token.class);
            ReflectionHelpers.setField(token,"mBinder",session);
            return token;
        }
    }

    @Implements(MediaController.class)
    public static class Player {
        static String source;
        static MediaController.Callback observer;
        @Implementation protected String getPackageName(){return source;}
        @Implementation protected void registerCallback(MediaController.Callback callback,Handler handler){observer=callback;}
        @Implementation protected void unregisterCallback(MediaController.Callback callback){assertSame(observer,callback);observer=null;}
        @Implementation protected MediaController.TransportControls getTransportControls(){throw new AssertionError("No commands allowed");}
    }

    @Before public void setup(){
        app=RuntimeEnvironment.getApplication();
        link=new StereoBrowser(app,()->changes++);
        Browser.last=null;
        Browser.denied=false;
        Player.source=PKG;
        Player.observer=null;
    }
    @After public void cleanup(){link.stop();ShadowLooper.idleMainLooper();}

    private void offer(String name,boolean exported,boolean enabled,String permission){
        offer(PKG,name,exported,enabled,permission,0);
    }
    private void systemBrowser(int flags){
        offer(ANDROID_BT,"a2dpsink.mbs.A2dpMediaBrowserService",true,true,null,flags);
    }
    private void offer(String pkg,String name,boolean exported,boolean enabled,String permission,int flags){
        ResolveInfo result=new ResolveInfo();
        ServiceInfo service=result.serviceInfo=new ServiceInfo();
        service.packageName=pkg;
        service.name=pkg+"."+name;
        service.enabled=enabled;
        service.exported=exported;
        service.permission=permission;
        service.applicationInfo=new ApplicationInfo();
        service.applicationInfo.enabled=true;
        service.applicationInfo.packageName=pkg;
        service.applicationInfo.flags=flags;
        ShadowPackageManager packages=Shadow.extract(app.getPackageManager());
        packages.addResolveInfoForIntent(new Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg),result);
    }
    private Browser connect(){
        offer("Music",true,true,null);
        link.start();
        assertEquals("Connecting",link.status());
        assertNull(link.controller());
        assertEquals(new ComponentName(PKG,PKG+".Music"),Browser.last.service);
        return Browser.last;
    }
    @Test public void noServiceOrOnlyPrivateAndDisabledServicesDoesNotBind(){
        link.start();
        assertEquals("Not offered",link.status());
        link.stop();
        offer("Private",false,true,null);
        offer("Disabled",true,false,null);
        link.start();
        assertEquals("Not offered",link.status());
        assertNull(Browser.last);
    }
    @Test public void refusesMissingPermissionAndAmbiguousServices(){
        systemBrowser(ApplicationInfo.FLAG_SYSTEM);
        offer("Locked",true,true,"test.private.permission");
        link.start();
        assertEquals("Denied",link.status());
        link.stop();
        offer("One",true,true,null);
        offer("Two",true,true,null);
        link.start();
        assertEquals("Multiple",link.status());
        assertNull(Browser.last);
    }
    @Test public void bindDeniedDoesNotRetry(){
        offer("Music",true,true,null);
        Browser.denied=true;
        link.start();
        assertEquals("Denied",link.status());
        assertTrue(Browser.last.closed);
        Browser.denied=false;
        link.start();
        assertEquals("Denied",link.status());
        assertNull(link.controller());
    }
    @Test public void onlyAcceptsAnExactFactorySessionAndDisconnectsOnDestruction(){
        systemBrowser(ApplicationInfo.FLAG_SYSTEM);
        Browser browser=connect();
        browser.callback.onConnected();
        assertEquals("Factory connected",link.status());
        assertEquals(PKG,link.controller().getPackageName());
        ShadowLooper.getShadowMainLooper().idleFor(6,TimeUnit.SECONDS);
        assertFalse(browser.closed);
        Player.observer.onSessionDestroyed();
        assertNull(link.controller());
        assertNull(Player.observer);
        assertTrue(browser.closed);
        assertEquals("Disconnected",link.status());
    }
    @Test public void usesSystemSinkWhenThereIsNoExportedFactoryService(){
        offer("Private",false,true,null);
        systemBrowser(ApplicationInfo.FLAG_SYSTEM);
        Player.source=ANDROID_BT;
        link.start();
        assertEquals(ANDROID_BT,Browser.last.service.getPackageName());
        Browser.last.callback.onConnected();
        assertEquals("Android BT connected",link.status());
        assertEquals(ANDROID_BT,link.controller().getPackageName());
    }
    @Test public void updatedSystemAppMustProvideItsOwnToken(){
        systemBrowser(ApplicationInfo.FLAG_UPDATED_SYSTEM_APP);
        link.start();
        assertEquals(ANDROID_BT,Browser.last.service.getPackageName());
        // Even a token owned by com.tw.bt is wrong when the Android system service was selected.
        Browser.last.callback.onConnected();
        assertEquals("Wrong player",link.status());
        assertTrue(Browser.last.closed);
        assertNull(link.controller());
    }
    @Test public void rejectsNonSystemAppWithAndroidBluetoothName(){
        systemBrowser(0);
        link.start();
        assertEquals("Denied",link.status());
        assertNull(link.controller());
        assertNull(Browser.last);
    }
    @Test public void foreignTokenDoesNotGiveAccessToAnotherPlayer(){
        Browser browser=connect();
        Player.source="other.player";
        browser.callback.onConnected();
        assertEquals("Wrong player",link.status());
        assertTrue(browser.closed);
        assertNull(link.controller());
        assertNull(Player.observer);
    }
    @Test public void timeoutAndOldCallbacksCannotAffectANewConnection(){
        Browser old=connect();
        ShadowLooper.getShadowMainLooper().idleFor(6,TimeUnit.SECONDS);
        assertEquals("Timed out",link.status());
        assertTrue(old.closed);
        link.stop();
        link.start();
        Browser next=Browser.last;
        assertNotSame(old,next);
        int count=changes;
        old.callback.onConnected();
        old.callback.onConnectionFailed();
        assertEquals(count,changes);
        assertNull(link.controller());
        next.callback.onConnected();
        next.callback.onConnectionSuspended();
        assertEquals("Disconnected",link.status());
        assertTrue(next.closed);
        assertNull(link.controller());
        assertNull(Player.observer);
    }
    @Test public void stopWhileWaitingSilencesLateCallbacksAndTimeout(){
        Browser browser=connect();
        link.stop();
        int count=changes;
        browser.callback.onConnected();
        ShadowLooper.getShadowMainLooper().idleFor(6,TimeUnit.SECONDS);
        assertTrue(browser.closed);
        assertEquals(count,changes);
        assertEquals("Off",link.status());
        assertNull(link.controller());
    }
}
