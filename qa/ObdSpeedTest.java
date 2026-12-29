package in.quietdrive.home;

import android.Manifest;
import android.app.Application;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.os.Looper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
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
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowBluetoothAdapter;
import org.robolectric.shadows.ShadowBluetoothDevice;
import org.robolectric.shadows.ShadowBluetoothSocket;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.*;

/** A simulated radio and canned responses. No external connection. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ObdSpeedTest {
    private static final String ADDRESS="02:00:00:00:00:06";
    private static final String BANNER="ATI\r\rELM327 v1.5\r>ATD\rOK\r>ATH0\r\nOK\r>";
    private final ByteArrayOutputStream requests=new ByteArrayOutputStream();
    private Application app;
    private ShadowBluetoothAdapter radio;
    private BluetoothDevice adapter;
    private ObdSpeed reader;
    private int speed;
    private String detail;

    @Before public void setup(){
        app=RuntimeEnvironment.getApplication();
        ShadowApplication permissions=Shadow.extract(app);
        permissions.grantPermissions(Manifest.permission.BLUETOOTH);
        BluetoothManager manager=(BluetoothManager)app.getSystemService(Context.BLUETOOTH_SERVICE);
        radio=Shadow.extract(manager.getAdapter());
        radio.setState(BluetoothAdapter.STATE_ON);
        adapter=device(ADDRESS,"My ELM",BluetoothDevice.DEVICE_TYPE_CLASSIC);
        BluetoothDevice le=device("02:00:00:00:00:07","BLE",BluetoothDevice.DEVICE_TYPE_LE);
        radio.setBondedDevices(new HashSet<>(Arrays.asList(adapter,le)));
        reader=new ObdSpeed(app,(value,status)->{
            assertSame(Looper.getMainLooper(),Looper.myLooper());
            speed=value;detail=status;
        });
    }
    @After public void cleanUp(){
        reader.stop();
        ShadowLooper.idleMainLooper();
    }

    private static BluetoothDevice device(String address,String name,int type){
        BluetoothDevice result=ShadowBluetoothDevice.newInstance(address);
        ShadowBluetoothDevice sim=Shadow.extract(result);
        sim.setBondState(BluetoothDevice.BOND_BONDED);
        sim.setName(name);
        sim.setType(type);
        return result;
    }
    private static byte[] bytes(String text){return text.getBytes(StandardCharsets.US_ASCII);}
    private ObdSpeed.Elm protocol(String responses){
        return new ObdSpeed.Elm(new ByteArrayInputStream(bytes(responses)),requests);
    }

    @Test public void queriesOnlySpeedAfterExplicitHandshake() throws IOException {
        ObdSpeed.Elm elm=protocol(BANNER+"01 0D\rSEARCHING...\r41 0D 2A\r>BUS INIT: ... OK\r410d00\r>41 0D FF\n41 0d ff>");
        assertTrue(elm.ready());
        assertEquals(42,elm.readSpeed());
        assertEquals(0,elm.readSpeed());
        assertEquals(255,elm.readSpeed());
        assertEquals("ATI\rATD\rATH0\r010D\r010D\r010D\r",requests.toString("US-ASCII"));
    }

    @Test public void rejectsWrongDeviceOrIncompleteHandshake() throws IOException {
        assertFalse(protocol("ATI\rPrinter v2\r>").ready());
        assertEquals("ATI\r",requests.toString("US-ASCII"));
        requests.reset();
        assertFalse(protocol("ELM327 v2.1\r>OK>?>").ready());
        assertEquals("ATI\rATD\rATH0\r",requests.toString("US-ASCII"));
    }

    @Test public void ignoresMalformedDataInsteadOfShowingZeroOrConflictingSpeeds() throws IOException {
        for(String answer:new String[]{"","010D","NO DATA","STOPPED","BUS INIT: ...ERROR\r410D42","UNABLE TO CONNECT","7F 01 12",
                "41 0C 24","41 0D 23 45","410D2","410D-1","410D2Z","garbage410D33",
                "410D31\r410D32","410D42\rCAN ERROR","NO DATA\r410D30"}){
            assertEquals(answer,-1,protocol(answer+">").readSpeed());
        }
    }

    @Test public void discardsMissingPromptBinaryAndExcessivelyLongResponses(){
        for(String answer:new String[]{"41 0D 50\r","\0\r410D32>",new String(new char[512]).replace('\0',' ')+"410D18>"}){
            assertThrows(IOException.class,()->protocol(answer).readSpeed());
        }
    }

    @Test public void pickerExcludesBleOnlyAndHidesNamesWithoutPermission(){
        List<ObdSpeed.Adapter> choices=ObdSpeed.paired(app);
        assertEquals(1,choices.size());
        assertEquals("My ELM",choices.get(0).name);
        assertEquals(ADDRESS,choices.get(0).address);
        radio.setState(BluetoothAdapter.STATE_OFF);
        assertTrue(ObdSpeed.paired(app).isEmpty());
        radio.setState(BluetoothAdapter.STATE_ON);
        ShadowApplication permissions=Shadow.extract(app);
        permissions.denyPermissions(Manifest.permission.BLUETOOTH);
        assertTrue(ObdSpeed.paired(app).isEmpty());
    }

    private void await(String status) throws InterruptedException {
        for(int i=0;i<150&&!status.equals(detail);i++){
            Thread.sleep(5);
            ShadowLooper.idleMainLooper();
        }
        assertEquals(status,detail);
    }

    @Test public void unpairedAndMissingSelectionRemainUnavailable() throws InterruptedException {
        reader.start("02:00:00:00:00:09");
        await("Check pairing");
        assertEquals(-1,speed);
        reader.start(null);
        assertEquals(-1,speed);
        assertEquals("Off",detail);
    }

    @Test public void liveStaleAndStopOnSimulatedSerialLink() throws Exception {
        BluetoothSocket link=adapter.createRfcommSocketToServiceRecord(
                UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));
        ShadowBluetoothSocket simulation=Shadow.extract(link);
        simulation.getInputStreamFeeder().write(bytes(BANNER+"410D30\r>"));
        reader.start(ADDRESS);
        assertEquals(-1,speed);
        await("OBD-II");
        assertEquals(48,speed);
        assertTrue(link.isConnected());
        ShadowLooper.idleMainLooper(2100,TimeUnit.MILLISECONDS);
        assertEquals(-1,speed);
        assertEquals("No response",detail);
        assertFalse(link.isConnected());
        reader.stop();
        reader.stop();
    }

    @Test public void stopInterruptsHandshakeAndDoesNotPublishLateTimeout() throws Exception {
        BluetoothSocket link=adapter.createRfcommSocketToServiceRecord(
                UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));
        ShadowBluetoothSocket simulation=Shadow.extract(link);
        reader.start(ADDRESS);
        for(int i=0;i<150&&simulation.getOutputStreamSink().available()==0;i++)Thread.sleep(5);
        assertTrue(link.isConnected());
        reader.stop();
        assertFalse(link.isConnected());
        ShadowLooper.idleMainLooper(25,TimeUnit.SECONDS);
        assertEquals(-1,speed);
        assertEquals("Off",detail);
    }
}
