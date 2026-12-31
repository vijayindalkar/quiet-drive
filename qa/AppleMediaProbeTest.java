package in.quietdrive.home;

import android.Manifest;
import android.app.Application;
import android.bluetooth.*;
import android.content.Context;
import android.content.pm.PackageManager;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class AppleMediaProbeTest {
    private static final String AMS="89d3502b-0f36-433a-8ef4-c502ad55f8dc";
    private static final String ENTITY="2f7cabce-808d-411f-9a0c-bb92ba96c102";
    private final List<String> samples=new ArrayList<>();
    private final List<String> results=new ArrayList<>();
    private AppleMediaProbe probe;
    private ShadowBluetoothAdapter radio;
    private ShadowBluetoothDevice phone;
    private ShadowApplication permissions;
    private BluetoothGatt gatt;
    private ShadowBluetoothGatt link;
    private BluetoothGattCharacteristic updates;
    private BluetoothGattDescriptor descriptor;

    @Before public void setup(){
        Application app=RuntimeEnvironment.getApplication();
        permissions=Shadow.extract(app);
        permissions.grantPermissions(Manifest.permission.BLUETOOTH);
        ShadowPackageManager pm=Shadow.extract(app.getPackageManager());
        pm.setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE,true);
        BluetoothManager m=(BluetoothManager)app.getSystemService(Context.BLUETOOTH_SERVICE);
        radio=Shadow.extract(m.getAdapter());
        radio.setState(BluetoothAdapter.STATE_ON);
        BluetoothDevice handset=peer("01","Phone",BluetoothDevice.DEVICE_TYPE_DUAL);
        phone=Shadow.extract(handset);
        radio.setBondedDevices(Collections.singleton(handset));
        probe=new AppleMediaProbe(app);
    }
    @After public void end(){probe.stop();ShadowLooper.idleMainLooper();}
    private BluetoothDevice peer(String suffix,String name,int type){
        BluetoothDevice d=ShadowBluetoothDevice.newInstance("02:00:00:00:00:"+suffix);
        ShadowBluetoothDevice x=Shadow.extract(d);
        x.setName(name);x.setBondState(BluetoothDevice.BOND_BONDED);x.setType(type);
        return d;
    }
    private void report(String text,boolean done){(done?results:samples).add(text);}
    private void start(){
        assertArrayEquals(new String[]{"Phone"},probe.choices());
        assertTrue(phone.getBluetoothGatts().isEmpty());
        probe.start(0,this::report);
        assertTrue(probe.running());
        gatt=phone.getBluetoothGatts().get(0);
        link=Shadow.extract(gatt);
    }
    private void connect(){
        link.getGattCallback().onConnectionStateChange(gatt,0,BluetoothProfile.STATE_CONNECTED);
        ShadowLooper.idleMainLooper();
    }
    private void prepare(){prepare(null);}
    private void prepare(BluetoothGattCharacteristic attribute){
        BluetoothGattService service=new BluetoothGattService(UUID.fromString(AMS),BluetoothGattService.SERVICE_TYPE_PRIMARY);
        updates=new BluetoothGattCharacteristic(UUID.fromString(ENTITY),
                BluetoothGattCharacteristic.PROPERTY_WRITE|BluetoothGattCharacteristic.PROPERTY_NOTIFY,0);
        descriptor=new BluetoothGattDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"),0);
        updates.addDescriptor(descriptor);
        service.addCharacteristic(updates);
        if(attribute!=null)service.addCharacteristic(attribute);
        link.addDiscoverableService(service);
        link.allowCharacteristicNotification(updates);
        connect();
        assertTrue(results.toString(),probe.running());
        assertArrayEquals(new byte[]{1,0},descriptor.getValue());
        assertArrayEquals(new byte[]{0,1},updates.getValue());
    }
    private static byte[] packet(int entity,int field,int flags,String value){
        byte[] bytes=("   "+value).getBytes(StandardCharsets.UTF_8);
        bytes[0]=(byte)entity;bytes[1]=(byte)field;bytes[2]=(byte)flags;return bytes;
    }
    private void notify(int entity,int attribute,String text){
        byte[] event=packet(entity,attribute,0,text);
        updates.setValue(event);
        link.getGattCallback().onCharacteristicChanged(gatt,updates);
        Arrays.fill(event,(byte)0); // Android 8 mutates a shared characteristic.
    }
    @Test public void bondedPhoneOnlyAndNoImplicitProbe(){
        BluetoothDevice paired=peer("02","BLE",BluetoothDevice.DEVICE_TYPE_LE);
        BluetoothDevice classic=peer("03","Stereo",BluetoothDevice.DEVICE_TYPE_CLASSIC);
        BluetoothDevice lost=peer("04","Unpaired",BluetoothDevice.DEVICE_TYPE_DUAL);
        ((ShadowBluetoothDevice)Shadow.extract(lost)).setBondState(BluetoothDevice.BOND_NONE);
        radio.setBondedDevices(new HashSet<>(Arrays.asList(paired,classic,lost)));
        assertArrayEquals(new String[]{"BLE"},probe.choices());
        assertFalse(probe.running());
        assertTrue(((ShadowBluetoothDevice)Shadow.extract(paired)).getBluetoothGatts().isEmpty());
        ((ShadowBluetoothDevice)Shadow.extract(paired)).setBondState(BluetoothDevice.BOND_NONE);
        probe.start(0,this::report);
        assertFalse(probe.running());
        assertEquals(1,results.size());
    }
    @Test public void regularMusicPairingDoesNotStartTheOptionalLeTest(){
        BluetoothDevice classic=peer("03","Phone",BluetoothDevice.DEVICE_TYPE_CLASSIC);
        radio.setBondedDevices(Collections.singleton(classic));
        assertEquals(0,probe.choices().length);
        assertTrue(probe.unavailable().contains("No paired Bluetooth LE phone"));
        assertTrue(probe.unavailable().contains("Auto titles"));
        assertFalse(probe.running());
        assertTrue(((ShadowBluetoothDevice)Shadow.extract(classic)).getBluetoothGatts().isEmpty());
    }
    @Test public void duplicateNamesDoNotChooseOneAtRandom(){
        radio.setBondedDevices(new HashSet<>(Arrays.asList(peer("02","Phone",2),peer("03","Phone",2))));
        assertEquals(0,probe.choices().length);
        assertTrue(probe.unavailable().contains("duplicate"));
    }
    @Test public void accessCanBeRevokedBetweenChoiceAndStart(){
        assertEquals(1,probe.choices().length);
        permissions.denyPermissions(Manifest.permission.BLUETOOTH);
        probe.start(0,this::report);
        assertTrue(results.get(0).contains("access"));
        assertFalse(probe.running());
        assertTrue(phone.getBluetoothGatts().isEmpty());
        assertEquals(0,probe.choices().length);
    }
    @Test public void trackChangesAndPlaybackReachDisplayWithBoundedLifetime(){
        start();prepare();
        notify(2,2,"River");notify(2,0,"Jules");notify(2,3,"212.04");notify(0,1,"1,1.0,42.5");
        ShadowLooper.idleMainLooper();
        assertEquals("Playing · 0:42 / 3:32\nRiver\nJules",samples.get(samples.size()-1));
        ShadowLooper.idleMainLooper(20,TimeUnit.SECONDS);
        assertTrue(probe.running());
        notify(2,2,"Blue");notify(0,1,"0,0.0,1.5");ShadowLooper.idleMainLooper();
        assertTrue(samples.get(samples.size()-1).startsWith("Paused · 0:01"));
        assertFalse(samples.get(samples.size()-1).contains("River"));
        ShadowLooper.idleMainLooper(26,TimeUnit.SECONDS);
        assertEquals(Collections.singletonList("Apple Media works. Title and playback received."),results);
        assertFalse(probe.running());assertTrue(link.isClosed());
    }
    @Implements(BluetoothGatt.class)
    public static class PendingReadGatt extends ShadowBluetoothGatt {
        @Implementation protected boolean readCharacteristic(BluetoothGattCharacteristic c){return true;}
    }
    @Test @Config(shadows=PendingReadGatt.class)
    public void absentOptionalReadPreservesNewTrackAndContinuesQueue(){
        BluetoothGattCharacteristic attribute=new BluetoothGattCharacteristic(
                UUID.fromString("c6b2f38c-23ab-46d8-a6ab-a3a870bbd5d7"),
                BluetoothGattCharacteristic.PROPERTY_READ|BluetoothGattCharacteristic.PROPERTY_WRITE,0);
        start();prepare(attribute);
        updates.setValue(packet(2,2,1,"Old"));
        link.getGattCallback().onCharacteristicChanged(gatt,updates);
        ShadowLooper.idleMainLooper();
        assertArrayEquals(new byte[]{2,2},attribute.getValue());
        notify(2,2,"New title");
        updates.setValue(packet(2,0,1,"Short"));
        link.getGattCallback().onCharacteristicChanged(gatt,updates);
        attribute.setValue("stale bytes");
        link.getGattCallback().onCharacteristicRead(gatt,attribute,0xA2);
        ShadowLooper.idleMainLooper();
        assertTrue(results.toString(),probe.running());
        assertArrayEquals(new byte[]{2,0},attribute.getValue());
        attribute.setValue("Full artist");
        link.getGattCallback().onCharacteristicRead(gatt,attribute,0);
        ShadowLooper.idleMainLooper();
        assertEquals("New title\nFull artist",samples.get(samples.size()-1));
        link.getGattCallback().onCharacteristicWrite(gatt,updates,0xA2);
        ShadowLooper.idleMainLooper();
        assertFalse(probe.running());
    }
    @Test public void emptyAccessDoesNotClaimPlayback(){
        start();prepare();ShadowLooper.idleMainLooper(46,TimeUnit.SECONDS);
        assertTrue(results.get(0).contains("No media data"));assertTrue(link.isClosed());
    }
    @Test public void cancellationSuppressesLateReplies(){
        start();prepare();
        notify(2,2,"Late");
        int count=samples.size(); probe.stop();probe.stop();
        ShadowLooper.idleMainLooper(60,TimeUnit.SECONDS);
        assertEquals(count,samples.size());assertTrue(results.isEmpty());assertTrue(link.isClosed());
    }
    @Test public void connectionTimeoutIsTerminal(){
        start();ShadowLooper.idleMainLooper(16,TimeUnit.SECONDS);
        assertTrue(results.get(0).contains("reach"));assertTrue(link.isClosed());assertFalse(probe.running());
        connect();ShadowLooper.idleMainLooper(45,TimeUnit.SECONDS);
        assertEquals(1,results.size());assertEquals(1,phone.getBluetoothGatts().size());
    }
    @Test public void absenceOfServiceDoesNotClaimAccess(){
        start();link.addDiscoverableService(new BluetoothGattService(UUID.randomUUID(),0));connect();
        assertTrue(results.get(0).contains("not offered"));assertTrue(link.isClosed());
    }
    @Test public void securityFailureStopsWithoutRetry(){
        start();prepare();
        link.getGattCallback().onCharacteristicWrite(gatt,updates,BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION);
        ShadowLooper.idleMainLooper();assertFalse(probe.running());
        assertTrue(results.get(0).contains("denied"));assertTrue(link.isClosed());
        assertEquals(1,phone.getBluetoothGatts().size());
    }
    @Test public void disconnectClosesOnlyTheProbe(){
        start();prepare();
        link.getGattCallback().onConnectionStateChange(gatt,0,BluetoothProfile.STATE_DISCONNECTED);
        ShadowLooper.idleMainLooper();
        assertTrue(results.get(0).contains("disconnected"));assertTrue(link.isClosed());
    }
}
