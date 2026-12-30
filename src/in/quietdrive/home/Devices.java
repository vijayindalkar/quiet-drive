package in.quietdrive.home;

import android.Manifest;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Read-only view of Android Bluetooth. A stereo's private radio can be invisible here. */
final class Devices {
    static final class Entry {
        final String name,detail;
        final boolean connected,paired;
        private final int priority;
        Entry(String name,boolean profile,boolean link,boolean data,boolean paired) {
            this.name=name;
            this.connected=profile||link||data;
            this.paired=paired;
            // A data connection is not evidence that this device supplies calls or music.
            priority=profile?0:data?2:link?1:3;
            detail=profile?"Connected":data?"Data link":link?"Connected":"Paired";
        }
    }

    private final Context context;
    private Runnable onChange;
    private final BluetoothManager manager;
    private final BluetoothAdapter adapter;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Set<BluetoothDevice> links=new HashSet<>();
    private final Set<BluetoothDevice> a2dp=new HashSet<>(),headset=new HashSet<>();
    private final Map<Integer,BluetoothProfile> profiles=new HashMap<>();
    private final Set<Integer> ready=new HashSet<>();
    private boolean registered;
    private Listener listener;
    private BluetoothDevice firstPeer;
    private AudioManager audio;

    Devices(Context ctx,Runnable onChange) {
        context=ctx.getApplicationContext();
        this.onChange=onChange;
        BluetoothAdapter found=null;
        BluetoothManager service=null;
        try {
            service=(BluetoothManager)context.getSystemService(Context.BLUETOOTH_SERVICE);
            if(service!=null)found=service.getAdapter();
        } catch(RuntimeException ignored) { /* Some vendor builds omit Android Bluetooth. */ }
        manager=service;
        adapter=found;
    }

    // Home can hear a connection before the device list opens. Only the visible
    // device list needs a callback. stop() discards the foreground observation.
    void setOnChange(Runnable callback){onChange=callback;}
    private void changed(){if(onChange!=null)onChange.run();}

    static String permission() {
        return Build.VERSION.SDK_INT>=31?Manifest.permission.BLUETOOTH_CONNECT:Manifest.permission.BLUETOOTH;
    }
    boolean supported(){return adapter!=null;}
    boolean allowed(){return context.checkSelfPermission(permission())==PackageManager.PERMISSION_GRANTED;}
    boolean enabled(){
        try { return supported() && allowed() && adapter.isEnabled(); }
        catch(RuntimeException unavailable){return false;}
    }

    void start() {
        if(!supported() || !allowed()){stop();return;}
        if(!registered) {
            IntentFilter filter=new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
            filter.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
            filter.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
            filter.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
            filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
            filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
            filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
            filter.addAction(BluetoothDevice.ACTION_NAME_CHANGED);
            try {
                // Bluetooth broadcasts can originate from a privileged, non-system UID.
                if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);
                else context.registerReceiver(receiver,filter);
                registered=true;
            } catch(RuntimeException ignored) { /* Paired list can still be available. */ }
        }
        if(!enabled()){releaseProfiles();return;}
        if(listener==null)listener=new Listener();
        if(audio==null && Build.VERSION.SDK_INT>=28) {
            try {
                AudioManager service=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
                if(service!=null) {
                    service.registerAudioDeviceCallback(routes,main);
                    audio=service;
                }
            } catch(RuntimeException ignored) { /* Some stereos expose only Bluetooth profiles. */ }
        }
        for(int id:new int[]{BluetoothProfile.A2DP,BluetoothProfile.HEADSET}) {
            // On refresh retry only local services that declined the last request.
            // An accepted proxy request may still be waiting for a callback.
            if(listener.requested.contains(id))continue;
            try {
                if(adapter.getProfileProxy(context,listener,id))listener.requested.add(id);
            } catch(RuntimeException ignored) { /* The firmware may omit individual profiles. */ }
        }
    }

    void stop() {
        if(registered) {
            registered=false;
            try {context.unregisterReceiver(receiver);}
            catch(IllegalArgumentException ignored) { /* Already unregistered. */ }
        }
        releaseProfiles();
    }
    private void releaseProfiles(){
        listener=null;
        firstPeer=null;
        if(audio!=null) {
            AudioManager service=audio;
            audio=null;
            try {service.unregisterAudioDeviceCallback(routes);}
            catch(RuntimeException ignored) { /* Audio service stopped. */ }
        }
        links.clear();
        a2dp.clear();
        headset.clear();
        ready.clear();
        for(Map.Entry<Integer,BluetoothProfile> entry:profiles.entrySet())close(entry.getKey(),entry.getValue());
        profiles.clear();
    }
    private void close(int id,BluetoothProfile proxy){
        try {adapter.closeProfileProxy(id,proxy);}
        catch(RuntimeException ignored) { /* Service stopped or permission revoked. */ }
    }

    private final class Listener implements BluetoothProfile.ServiceListener {
        final Set<Integer> requested=new HashSet<>();
        @Override public void onServiceConnected(int id,BluetoothProfile proxy){
            main.post(()->{
                if(listener!=this){close(id,proxy);return;}
                BluetoothProfile old=profiles.put(id,proxy);
                if(old!=null && old!=proxy)close(id,old);
                ready.add(id);
                changed();
            });
        }
        @Override public void onServiceDisconnected(int id){
            main.post(()->{
                if(listener!=this)return;
                // Keep the proxy for closeProfileProxy at stop and possible rebind.
                ready.remove(id);
                changed();
            });
        }
    }

    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override @SuppressWarnings("deprecation")
        public void onReceive(Context ctx,Intent intent){
            if(!registered||intent==null)return;
            String action=intent.getAction();
            if(BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)||!enabled())start();
            // The adapter reports only the first and last profile connection across
            // all peers. Never infer the identity of any other connected devices.
            else if(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED.equals(action)){
                int state=intent.getIntExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE,-1);
                if(state==BluetoothAdapter.STATE_CONNECTED)
                    firstPeer=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                else if(state==BluetoothAdapter.STATE_DISCONNECTED){
                    firstPeer=null;
                    a2dp.clear();
                    headset.clear();
                }
            }
            else if(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)
                    || BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED.equals(action)){
                // Some radios send these events but have no working profile proxy.
                // A call profile can close while a music connection remains open.
                BluetoothDevice device=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if(device==null)return;
                Set<BluetoothDevice> peers=BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)?a2dp:headset;
                int state=intent.getIntExtra(BluetoothProfile.EXTRA_STATE,-1);
                if(state==BluetoothProfile.STATE_CONNECTED)peers.add(device);
                else if(state==BluetoothProfile.STATE_DISCONNECTED){
                    peers.remove(device);
                    if(device.equals(firstPeer))firstPeer=null;
                }
            }
            else if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
                    || BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)){
                BluetoothDevice device=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if(device==null)return;
                if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action))links.add(device);
                else {
                    links.remove(device);
                    a2dp.remove(device);
                    headset.remove(device);
                    if(device.equals(firstPeer))firstPeer=null;
                }
            }
            changed();
        }
    };

    private final AudioDeviceCallback routes=new AudioDeviceCallback(){
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] devices){changed(devices);}
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] devices){changed(devices);}
        private void changed(AudioDeviceInfo[] devices){
            if(audio==null || devices==null)return;
            for(AudioDeviceInfo device:devices)if(bluetoothAudio(device)){Devices.this.changed();return;}
        }
    };
    private static boolean bluetoothAudio(AudioDeviceInfo info) {
        return info!=null && (info.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                || info.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_SCO);
    }
    // Android 9+ can expose an incoming phone as an audio input even if the
    // standard headset and A2DP proxies do not include the car's receiver role.
    // Require an exact bonded address. A route says nothing about playback.
    private void addInputs(Set<BluetoothDevice> paired,Set<BluetoothDevice> active){
        if(Build.VERSION.SDK_INT<28 || audio==null || paired.isEmpty())return;
        try {
            for(AudioDeviceInfo info:audio.getDevices(AudioManager.GET_DEVICES_INPUTS)){
                if(!bluetoothAudio(info))continue;
                String address=info.getAddress();
                if(address==null)continue;
                address=address.toUpperCase(Locale.ROOT);
                if(!BluetoothAdapter.checkBluetoothAddress(address) || "02:00:00:00:00:00".equals(address)
                        || "00:00:00:00:00:00".equals(address) || "FF:FF:FF:FF:FF:FF".equals(address))continue;
                for(BluetoothDevice device:paired)
                    if(device!=null && address.equalsIgnoreCase(device.getAddress()))active.add(device);
            }
        } catch(RuntimeException ignored) { /* Missing audio service or access withdrawn. */ }
    }

    // BluetoothManager supports GATT roles only. Read existing bonded data links
    // without scanning, initiating a connection or inferring a playback source.
    private Set<BluetoothDevice> dataLinks(Set<BluetoothDevice> paired){
        Set<BluetoothDevice> data=new HashSet<>();
        if(listener==null||manager==null||paired.isEmpty())return data;
        int[] connected={BluetoothProfile.STATE_CONNECTED};
        for(int id:new int[]{BluetoothProfile.GATT,BluetoothProfile.GATT_SERVER}){
            try{
                for(BluetoothDevice peer:manager.getDevicesMatchingConnectionStates(id,connected))
                    if(paired.contains(peer))data.add(peer);
            }catch(RuntimeException unavailable){ /* Bluetooth LE or permission unavailable. */ }
        }
        return data;
    }

    List<Entry> list() {
        if(!enabled()){
            if(!allowed())stop();
            else releaseProfiles();
            return Collections.emptyList();
        }
        // A bond alone never proves a live link. ACL events only cover this observation
        // window. Public profile snapshots can also identify already-connected peers.
        Set<BluetoothDevice> active=new HashSet<>(a2dp);
        active.addAll(headset);
        for(int id:ready) {
            try {active.addAll(profiles.get(id).getConnectedDevices());}
            catch(RuntimeException ignored) { /* Profile unavailable during a state change. */ }
        }
        Set<BluetoothDevice> paired=new HashSet<>();
        try {paired.addAll(adapter.getBondedDevices());}
        catch(RuntimeException ignored) { /* Radio unavailable or access withdrawn. */ }
        addInputs(paired,active);
        Set<BluetoothDevice> data=dataLinks(paired);
        Set<BluetoothDevice> known=new HashSet<>(active);
        known.addAll(links);
        if(firstPeer!=null)known.add(firstPeer);
        known.addAll(paired);
        List<Entry> items=new ArrayList<>();
        for(BluetoothDevice device:known) {
            if(device==null)continue;
            String name=null;
            try {name=device.getName();}
            catch(RuntimeException ignored) { /* Unknown name. Never display an address. */ }
            if(name==null || name.trim().isEmpty())name="Bluetooth device";
            items.add(new Entry(name.trim(),active.contains(device),links.contains(device)||device.equals(firstPeer),
                data.contains(device),paired.contains(device)));
        }
        Collections.sort(items,(a,b)->a.priority!=b.priority?Integer.compare(a.priority,b.priority):
            a.name.compareToIgnoreCase(b.name));
        return items;
    }
}
