package in.quietdrive.home;

import android.Manifest;
import android.app.Application;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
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
import org.robolectric.shadows.AudioDeviceInfoBuilder;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowBluetoothAdapter;
import org.robolectric.shadows.ShadowBluetoothDevice;
import org.robolectric.shadows.ShadowBluetoothManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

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
    private ShadowBluetoothManager bluetooth;
    private ShadowAudioManager audio;
    private BluetoothDevice phone;
    private Devices devices;
    private int changes;

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        permissions = Shadow.extract(app);
        permissions.grantPermissions(Manifest.permission.BLUETOOTH);
        audio = Shadow.extract((AudioManager) app.getSystemService(Context.AUDIO_SERVICE));
        BluetoothManager manager = (BluetoothManager) app.getSystemService(Context.BLUETOOTH_SERVICE);
        bluetooth = Shadow.extract(manager);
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
    private void profile(String action, int state) {
        app.sendBroadcast(new Intent(action).putExtra(BluetoothProfile.EXTRA_STATE, state)
                .putExtra(BluetoothDevice.EXTRA_DEVICE, phone));
        ShadowLooper.idleMainLooper();
    }
    private static AudioDeviceInfo route(int type, String address) {
        AudioDeviceInfo device = AudioDeviceInfoBuilder.newBuilder().setType(type).build();
        // Robolectric's builder only sets type. Give the simulated port a test address.
        Object port = ReflectionHelpers.getField(device, "mPort");
        ReflectionHelpers.setField(port, "mAddress", address);
        return device;
    }
    private void assertPairedOnly() {
        List<Devices.Entry> entries = devices.list();
        assertEquals(2, entries.size());
        assertEquals("Alpha phone", entries.get(0).name);
        assertEquals("Zeta phone", entries.get(1).name);
        for (Devices.Entry entry : entries) {
            assertTrue(entry.paired);
            assertFalse(entry.connected);
            assertEquals("Paired", entry.detail);
        }
    }
    private void assertPhoneFirstAndConnected() {
        List<Devices.Entry> entries = devices.list();
        assertEquals(2, entries.size());
        assertEquals("Zeta phone", entries.get(0).name);
        assertTrue(entries.get(0).paired);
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

    @Test public void positiveProfileEventsWorkWithoutAclOrProxyAndDisconnectIndependently() {
        devices.start();
        profile(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_CONNECTING);
        assertPairedOnly();
        profile(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_CONNECTED);
        assertPhoneFirstAndConnected();
        profile(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_CONNECTED);
        profile(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_DISCONNECTED);
        assertPhoneFirstAndConnected();
        profile(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_DISCONNECTED);
        assertPairedOnly();
        profile(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_CONNECTED);
        assertPhoneFirstAndConnected();
        send(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        assertPairedOnly();
    }

    @Test public void foregroundObserverTracksBeforeOpeningListAndDropsPreviousView() {
        devices.setOnChange(null);
        devices.start();
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        assertEquals(0, changes);
        devices.setOnChange(() -> changes++);
        devices.start();
        assertPhoneFirstAndConnected();
        send(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        assertEquals(1, changes);
        devices.setOnChange(null);
        profile(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_CONNECTED);
        assertEquals(1, changes);
        assertPhoneFirstAndConnected();
        devices.stop();
        devices.start();
        assertPairedOnly();
    }

    @Test public void revokedPermissionDropsEarlierEventsEvenIfRestoredLater() {
        devices.start();
        profile(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothProfile.STATE_CONNECTED);
        assertPhoneFirstAndConnected();
        permissions.denyPermissions(Devices.permission());
        assertTrue(devices.list().isEmpty());
        permissions.grantPermissions(Devices.permission());
        devices.start();
        assertPairedOnly();
    }

    @Test public void existingBondedGattLinksAreDistinctAndNeverDisplaceAudioProfiles() {
        BluetoothDevice other = peer("02:00:00:00:00:02", "Alpha phone");
        BluetoothDevice stranger = peer("02:00:00:00:00:03", "Other peripheral");
        bluetooth.addDevice(BluetoothProfile.GATT, BluetoothProfile.STATE_CONNECTED, other);
        bluetooth.addDevice(BluetoothProfile.GATT_SERVER, BluetoothProfile.STATE_CONNECTED, other);
        bluetooth.addDevice(BluetoothProfile.GATT, BluetoothProfile.STATE_CONNECTED, stranger);
        bluetooth.addDevice(BluetoothProfile.GATT, BluetoothProfile.STATE_CONNECTING, phone);
        devices.start();
        List<Devices.Entry> entries=devices.list();
        assertEquals(2,entries.size());
        assertEquals("Alpha phone",entries.get(0).name);
        assertEquals("Data link",entries.get(0).detail);
        assertTrue(entries.get(0).connected);
        assertFalse(entries.get(1).connected);
        profile(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,BluetoothProfile.STATE_CONNECTED);
        bluetooth.addDevice(BluetoothProfile.GATT_SERVER,BluetoothProfile.STATE_CONNECTED,phone);
        entries=devices.list();
        assertEquals(2,entries.size());
        assertEquals("Zeta phone",entries.get(0).name);
        assertEquals("Connected",entries.get(0).detail);
        assertEquals("Data link",entries.get(1).detail);
        devices.stop();
        assertPairedOnly();
        ShadowBluetoothManager.reset();
        devices.start();
        assertPairedOnly();
    }

    @Test public void refreshRetriesDeclinedProxyWithoutDuplicatingAcceptedRequests() {
        devices.start();
        assertPairedOnly();
        withActiveProfile();
        devices.start();
        devices.start();
        ShadowLooper.idleMainLooper();
        assertPhoneFirstAndConnected();
        assertEquals(1,changes);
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

    @Test public void connectedInputBeforeOpeningAndRemovalWhileOpen() {
        org.junit.Assume.assumeTrue(Build.VERSION.SDK_INT>=28); // AudioDeviceInfo.getAddress
        AudioDeviceInfo input = route(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, phone.getAddress());
        audio.setInputDevices(Collections.singletonList(input));
        devices.start();
        assertPhoneFirstAndConnected();
        int initial = changes;
        audio.removeInputDevice(input, true);
        assertTrue(changes > initial);
        assertPairedOnly();
        audio.addInputDevice(route(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, phone.getAddress()), true);
        assertPhoneFirstAndConnected();
        devices.stop();
        int afterStop = changes;
        audio.addInputDevice(input, true);
        assertEquals(afterStop, changes);
        assertPairedOnly();
    }

    @Test public void outputsNamesOtherInputsAndUnknownAddressesCannotIdentifyThePhone() {
        org.junit.Assume.assumeTrue(Build.VERSION.SDK_INT>=28); // AudioDeviceInfo.getAddress
        audio.setOutputDevices(Collections.singletonList(route(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, phone.getAddress())));
        audio.setInputDevices(Arrays.asList(route(AudioDeviceInfo.TYPE_BUILTIN_MIC, phone.getAddress()),
                route(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, phone.getName()),
                route(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "02:00:00:00:00:03"),
                route(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "")));
        devices.start();
        assertPairedOnly();
    }

    @Test public void redactedAudioAddressCannotCountAsAnActiveLink() {
        org.junit.Assume.assumeTrue(Build.VERSION.SDK_INT>=28); // AudioDeviceInfo.getAddress
        String hidden = "02:00:00:00:00:00";
        radio.setBondedDevices(Collections.singleton(peer(hidden, "Hidden phone")));
        audio.setInputDevices(Collections.singletonList(route(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, hidden)));
        devices.start();
        assertFalse(devices.list().get(0).connected);
    }

    @Test public void aLiveUnbondedLinkIsNotASavedDevice() {
        devices.start();
        radio.setBondedDevices(Collections.emptySet());
        send(BluetoothDevice.ACTION_ACL_CONNECTED);
        assertEquals(1, devices.list().size());
        assertTrue(devices.list().get(0).connected);
        assertFalse(devices.list().get(0).paired);
    }

    @Test public void firstAdapterPeerCanBeIdentifiedAndClearsAtDisconnect() {
        devices.start();
        Intent state = new Intent(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
                .putExtra(BluetoothDevice.EXTRA_DEVICE, phone);
        app.sendBroadcast(state.putExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, BluetoothAdapter.STATE_CONNECTING));
        ShadowLooper.idleMainLooper();
        assertPairedOnly();
        app.sendBroadcast(state.putExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, BluetoothAdapter.STATE_CONNECTED));
        ShadowLooper.idleMainLooper();
        assertPhoneFirstAndConnected();
        app.sendBroadcast(state.putExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, BluetoothAdapter.STATE_DISCONNECTED));
        ShadowLooper.idleMainLooper();
        assertPairedOnly();
        app.sendBroadcast(state.putExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, BluetoothAdapter.STATE_CONNECTED));
        ShadowLooper.idleMainLooper();
        send(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        assertPairedOnly();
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
