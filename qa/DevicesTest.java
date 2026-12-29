package in.quietdrive.home;

import android.Manifest;
import android.app.Application;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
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
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.*;

/** Simulated Android 9 Bluetooth, with no real peers or Bluetooth hardware. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class DevicesTest {
    private Application app;
    private ShadowApplication permissions;
    private ShadowBluetoothAdapter radio;
    private BluetoothDevice phone;
    private Devices devices;
    private int changes;

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        permissions = Shadow.extract(app);
        permissions.grantPermissions(Manifest.permission.BLUETOOTH);
        BluetoothManager manager = (BluetoothManager) app.getSystemService(Context.BLUETOOTH_SERVICE);
        radio = Shadow.extract(manager.getAdapter());
        radio.setState(BluetoothAdapter.STATE_ON);
        radio.setProfileProxy(BluetoothProfile.A2DP, null); // No profile service by default.
        phone = peer("02:00:00:00:00:01", "Zeta phone");
        BluetoothDevice other = peer("02:00:00:00:00:02", "Alpha phone");
        radio.setBondedDevices(new HashSet<>(Arrays.asList(phone, other)));
        devices = new Devices(app, () -> changes++);
    }
    @After public void teardown() {
        if (devices != null) devices.stop();
        ShadowLooper.idleMainLooper();
    }
    private static BluetoothDevice peer(String address, String name) {
        BluetoothDevice device = ShadowBluetoothDevice.newInstance(address);
        ShadowBluetoothDevice shadow = Shadow.extract(device);
        shadow.setName(name);
        shadow.setBondState(BluetoothDevice.BOND_BONDED);
        return device;
    }
    private void send(String action) {
        app.sendBroadcast(new Intent(action).putExtra(BluetoothDevice.EXTRA_DEVICE, phone));
        ShadowLooper.idleMainLooper();
    }
    private void assertPairedOnly() {
        List<Devices.Entry> entries = devices.list();
        assertEquals(2, entries.size());
        assertEquals("Alpha phone", entries.get(0).name);
        assertEquals("Zeta phone", entries.get(1).name);
        for (Devices.Entry entry : entries) {
            assertFalse(entry.connected);
            assertEquals("Paired", entry.detail);
        }
    }
    private void assertPhoneFirstAndConnected() {
        List<Devices.Entry> entries = devices.list();
        assertEquals(2, entries.size());
        assertEquals("Zeta phone", entries.get(0).name);
        assertTrue(entries.get(0).connected);
        assertEquals("Connected", entries.get(0).detail);
        assertFalse(entries.get(1).connected);
    }
    private void withActiveProfile() {
        radio.setProfileProxy(BluetoothProfile.A2DP, new BluetoothProfile() {
            @Override public List<BluetoothDevice> getConnectedDevices() {
                return Collections.singletonList(phone);
            }
            @Override public List<BluetoothDevice> getDevicesMatchingConnectionStates(int[] states) {
                throw new AssertionError("Only the list of connected peers is needed");
            }
            @Override public int getConnectionState(BluetoothDevice device) {
                return phone.equals(device) ? STATE_CONNECTED : STATE_DISCONNECTED;
            }
        });
    }

    @Test public void onlyLiveLinkChangesPairedStatus() {
        devices.start();
        devices.start();
        assertPairedOnly();
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        assertEquals(1, changes);
        assertPhoneFirstAndConnected();
        send(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        assertEquals(2, changes);
        assertPairedOnly();
    }

    @Test public void existingAudioProfileCountsEvenWithoutAnAclBroadcast() {
        withActiveProfile();
        devices.start();
        ShadowLooper.idleMainLooper();
        assertPhoneFirstAndConnected();
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        assertPhoneFirstAndConnected(); // A single device appears once across all sources.
        devices.stop();
        assertFalse(radio.hasActiveProfileProxy(BluetoothProfile.A2DP));
    }

    @Test public void deniedPermissionHidesNamesAndAllowsRetry() {
        assertEquals(Manifest.permission.BLUETOOTH, Devices.permission());
        permissions.denyPermissions(Manifest.permission.BLUETOOTH);
        devices.start();
        assertTrue(devices.supported());
        assertFalse(devices.allowed());
        assertFalse(devices.enabled());
        assertTrue(devices.list().isEmpty());
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        assertEquals(0, changes);
        permissions.grantPermissions(Manifest.permission.BLUETOOTH);
        devices.start();
        assertPairedOnly();
    }

    @Test public void radioRestartForgetsOldLinks() {
        devices.start();
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        assertPhoneFirstAndConnected();
        radio.setState(BluetoothAdapter.STATE_OFF);
        send(BluetoothAdapter.ACTION_STATE_CHANGED);
        assertFalse(devices.enabled());
        assertTrue(devices.list().isEmpty());
        radio.setState(BluetoothAdapter.STATE_ON);
        send(BluetoothAdapter.ACTION_STATE_CHANGED);
        assertPairedOnly();
    }

    @Test public void stopDropsLinksAndIgnoresLaterBroadcasts() {
        devices.start();
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        devices.stop();
        devices.stop();
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        assertEquals(1, changes);
        devices.start();
        assertPairedOnly();
    }

    @Test public void stopBeforeProfileCallbackClosesLateProxy() {
        withActiveProfile();
        devices.start();
        devices.stop();
        ShadowLooper.idleMainLooper();
        assertEquals(0, changes);
        assertFalse(radio.hasActiveProfileProxy(BluetoothProfile.A2DP));
    }
}
