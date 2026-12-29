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
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read-only view of Android Bluetooth. A stereo's private radio can be invisible here. */
final class Devices {
    static final class Entry {
        final String name,detail;
        final boolean connected;
        Entry(String name,boolean connected) {
            this.name=name;
            this.connected=connected;
            detail=connected?"Connected":"Paired";
        }
    }

    private final Context context;
    private final Runnable onChange;
    private final BluetoothAdapter adapter;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Set<BluetoothDevice> links=new HashSet<>();
    private final Map<Integer,BluetoothProfile> profiles=new HashMap<>();
    private final Set<Integer> ready=new HashSet<>();
    private boolean registered;
    private Listener listener;

    Devices(Context ctx,Runnable onChange) {
        context=ctx.getApplicationContext();
        this.onChange=onChange;
        BluetoothAdapter found=null;
        try {
            BluetoothManager manager=(BluetoothManager)context.getSystemService(Context.BLUETOOTH_SERVICE);
            if(manager!=null)found=manager.getAdapter();
        } catch(RuntimeException ignored) { /* Some vendor builds omit Android Bluetooth. */ }
        adapter=found;
    }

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
        if(listener!=null)return;
        listener=new Listener();
        for(int id:new int[]{BluetoothProfile.A2DP,BluetoothProfile.HEADSET}) {
            // Obtaining a local service proxy never initiates a connection to a peer.
            try {adapter.getProfileProxy(context,listener,id);}
            catch(RuntimeException ignored) { /* The firmware may omit individual profiles. */ }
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
        links.clear();
        ready.clear();
        for(Map.Entry<Integer,BluetoothProfile> entry:profiles.entrySet())close(entry.getKey(),entry.getValue());
        profiles.clear();
    }
    private void close(int id,BluetoothProfile proxy){
        try {adapter.closeProfileProxy(id,proxy);}
        catch(RuntimeException ignored) { /* Service stopped or permission revoked. */ }
    }

    private final class Listener implements BluetoothProfile.ServiceListener {
        @Override public void onServiceConnected(int id,BluetoothProfile proxy){
            main.post(()->{
                if(listener!=this){close(id,proxy);return;}
                BluetoothProfile old=profiles.put(id,proxy);
                if(old!=null && old!=proxy)close(id,old);
                ready.add(id);
                onChange.run();
            });
        }
        @Override public void onServiceDisconnected(int id){
            main.post(()->{
                if(listener!=this)return;
                // Keep the proxy for closeProfileProxy at stop and possible rebind.
                ready.remove(id);
                onChange.run();
            });
        }
    }

    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override @SuppressWarnings("deprecation")
        public void onReceive(Context ctx,Intent intent){
            if(!registered)return;
            String action=intent.getAction();
            if(BluetoothAdapter.ACTION_STATE_CHANGED.equals(action))start();
            // Adapter broadcasts cover the first and last connection across *all*
            // devices. Only ACL broadcasts maintain individual link state.
            else if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
                    || BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)){
                BluetoothDevice device=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if(device==null)return;
                if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action))links.add(device);
                else links.remove(device);
            }
            onChange.run();
        }
    };

    List<Entry> list() {
        if(!enabled())return Collections.emptyList();
        // A bond alone never proves a live link. ACL events only cover this observation
        // window. Public profile snapshots can also identify already-connected peers.
        Set<BluetoothDevice> active=new HashSet<>(links);
        for(int id:ready) {
            try {active.addAll(profiles.get(id).getConnectedDevices());}
            catch(RuntimeException ignored) { /* Profile unavailable during a state change. */ }
        }
        Set<BluetoothDevice> known=new HashSet<>(active);
        try {known.addAll(adapter.getBondedDevices());}
        catch(RuntimeException ignored) { /* Radio unavailable or access withdrawn. */ }
        List<Entry> items=new ArrayList<>();
        for(BluetoothDevice device:known) {
            if(device==null)continue;
            String name=null;
            try {name=device.getName();}
            catch(RuntimeException ignored) { /* Unknown name. Never display an address. */ }
            if(name==null || name.trim().isEmpty())name="Bluetooth device";
            items.add(new Entry(name.trim(),active.contains(device)));
        }
        Collections.sort(items,(a,b)->a.connected!=b.connected?(a.connected?-1:1):a.name.compareToIgnoreCase(b.name));
        return items;
    }
}
