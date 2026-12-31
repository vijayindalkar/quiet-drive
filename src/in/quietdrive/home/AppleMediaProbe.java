package in.quietdrive.home;

import static android.bluetooth.BluetoothGattCharacteristic.PROPERTY_READ;
import static android.bluetooth.BluetoothGattCharacteristic.PROPERTY_NOTIFY;
import static android.bluetooth.BluetoothGattCharacteristic.PROPERTY_WRITE;
import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Manual, foreground-only Apple Media Service check. Never scans, pairs, selects audio
 * or writes a remote command. Writes configure metadata notifications and reads only. */
@SuppressWarnings("deprecation")
final class AppleMediaProbe {
    interface Result {void report(String text,boolean done);}
    private static final UUID AMS=UUID.fromString("89D3502B-0F36-433A-8EF4-C502AD55F8DC");
    private static final UUID UPDATE=UUID.fromString("2F7CABCE-808D-411F-9A0C-BB92BA96C102");
    private static final UUID ATTR=UUID.fromString("C6B2F38C-23AB-46D8-A6AB-A3A870BBD5D7");
    private static final UUID CCCD=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final int ABSENT_ATTRIBUTE=0xA2;
    private static final String PERMISSION="Allow Bluetooth access in Android settings.";
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Context app;
    private final List<BluetoothDevice> peers=new ArrayList<>();
    private String reason="No paired iPhone available.";
    private Session active;
    AppleMediaProbe(Context context){app=context.getApplicationContext();}
    boolean running(){return active!=null;}
    String unavailable(){return reason;}
    private boolean permitted(){
        String permission=Build.VERSION.SDK_INT>=31?Manifest.permission.BLUETOOTH_CONNECT:Manifest.permission.BLUETOOTH;
        return app.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;
    }
    private static boolean eligible(BluetoothDevice d){
        if(d==null||d.getBondState()!=BluetoothDevice.BOND_BONDED
                ||d.getType()==BluetoothDevice.DEVICE_TYPE_CLASSIC)return false;
        BluetoothClass c=d.getBluetoothClass();
        return c==null||c.getMajorDeviceClass()==BluetoothClass.Device.Major.PHONE
                ||c.getMajorDeviceClass()==BluetoothClass.Device.Major.UNCATEGORIZED
                ||c.getMajorDeviceClass()==BluetoothClass.Device.Major.MISC;
    }
    String[] choices(){
        peers.clear();
        List<String> names=new ArrayList<>();
        Set<String> seen=new HashSet<>(),ambiguous=new HashSet<>();
        reason="No paired Bluetooth LE phone found. You can still use Factory controls and Auto titles.";
        try{
            if(!permitted())reason=PERMISSION;
            else if(!app.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE))
                reason="This stereo does not report Bluetooth LE.";
            else{
                BluetoothManager manager=(BluetoothManager)app.getSystemService(Context.BLUETOOTH_SERVICE);
                BluetoothAdapter radio=manager==null?null:manager.getAdapter();
                if(radio==null||!radio.isEnabled())reason="Android Bluetooth is off or unavailable.";
                else for(BluetoothDevice d:radio.getBondedDevices()){
                    if(!eligible(d))continue;
                    String name=AppleMediaData.label(d.getName());
                    if(name.isEmpty())continue;
                    if(!seen.add(name)){ambiguous.add(name);continue;}
                    peers.add(d);
                    names.add(name);
                }
            }
        }catch(RuntimeException failed){
            reason=failed instanceof SecurityException?PERMISSION:"Could not list paired phones.";
            peers.clear();
            names.clear();
        }
        // Do not guess between two identically named devices.
        for(int i=names.size()-1;i>=0;i--){
            if(!ambiguous.contains(names.get(i)))continue;
            names.remove(i);
            peers.remove(i);
            reason="Rename duplicate paired phones before testing.";
        }
        return names.toArray(new String[0]);
    }
    void start(int index,Result result){
        stop();
        if(index<0||index>=peers.size()){result.report(reason,true);return;}
        Session s=active=new Session(result);
        try{
            BluetoothDevice phone=peers.get(index);
            if(!permitted()){s.finish(PERMISSION);return;}
            if(!eligible(phone)){s.finish("Select a paired phone again.");return;}
            s.gatt=phone.connectGatt(app,false,s,BluetoothDevice.TRANSPORT_LE);
            if(s.gatt==null){s.finish("Could not start a Bluetooth LE connection.");return;}
            main.postDelayed(s.deadline,45000);
            main.postDelayed(s.connectTimeout,15000);
            s.sample("Connecting to the selected phone over Bluetooth LE…");
        }catch(RuntimeException failed){s.failed(failed);}
    }
    void stop(){
        Session s=active;
        active=null;
        if(s!=null)s.close();
    }

    private final class Session extends BluetoothGattCallback implements AppleMediaData.Port {
        BluetoothGatt gatt;
        BluetoothGattCharacteristic updates,attribute;
        BluetoothGattDescriptor cccd;
        Result result;
        boolean connected,subscribed;
        final AppleMediaData data=new AppleMediaData(this);
        final Runnable deadline=()->finish(data.result());
        final Runnable connectTimeout=()->finish(connected?"Apple Media setup timed out.":"Could not reach the phone over Bluetooth LE.");
        Session(Result r){result=r;}
        public void sample(String text){if(active==this)result.report(text,false);}
        public void finish(String text){
            if(active!=this)return;
            Result r=result;
            stop();
            r.report(text,true);
        }
        void failed(RuntimeException failure){
            finish(failure instanceof SecurityException?PERMISSION:"Bluetooth LE unavailable. Keep the factory player.");
        }
        void close(){
            main.removeCallbacks(deadline);
            main.removeCallbacks(connectTimeout);
            result=null;
            if(gatt==null)return;
            try{if(updates!=null)gatt.setCharacteristicNotification(updates,false);}catch(RuntimeException ignored){}
            try{gatt.disconnect();}catch(RuntimeException ignored){}
            try{gatt.close();}catch(RuntimeException ignored){}
            gatt=null;
        }
        // Vendor callbacks can race cancellation or a new probe, including before connectGatt returns.
        void deliver(BluetoothGatt source,int status,Runnable event){
            main.post(()->{
                if(active!=this||gatt!=source)return;
                try{
                    if(!permitted()){finish(PERMISSION);return;}
                    if(status!=BluetoothGatt.GATT_SUCCESS){
                        if(status==BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION
                           ||status==BluetoothGatt.GATT_INSUFFICIENT_ENCRYPTION)
                            finish("Bluetooth LE access denied. Check iPhone pairing.");
                        else finish("Bluetooth LE error "+status+". Check the selected phone.");
                        return;
                    }
                    event.run();
                }catch(RuntimeException failed){failed(failed);}
            });
        }
        @Override public void onConnectionStateChange(BluetoothGatt source,int status,int state){
            deliver(source,status,()->{
                if(state==BluetoothProfile.STATE_DISCONNECTED)finish("Phone disconnected from Bluetooth LE.");
                else if(state==BluetoothProfile.STATE_CONNECTED&&!connected){
                    connected=true;
                    if(!gatt.discoverServices())finish("Could not check iPhone services.");
                    else sample("Checking for Apple Media Service…");
                }
            });
        }
        @Override public void onServiceChanged(BluetoothGatt source){
            deliver(source,0,()->finish("iPhone services changed. Start the check again."));
        }
        @Override public void onServicesDiscovered(BluetoothGatt source,int status){
            deliver(source,status,()->{
                if(!connected||updates!=null)return;
                BluetoothGattService service=gatt.getService(AMS);
                if(service==null){finish("Apple Media was not offered on this connection.");return;}
                updates=service.getCharacteristic(UPDATE);
                attribute=service.getCharacteristic(ATTR);
                if(!supports(attribute,PROPERTY_READ|PROPERTY_WRITE))attribute=null;
                cccd=updates==null?null:updates.getDescriptor(CCCD);
                if(cccd==null||!supports(updates,PROPERTY_NOTIFY|PROPERTY_WRITE)||!gatt.setCharacteristicNotification(updates,true)){
                    finish("Apple Media updates unavailable.");return;
                }
                byte[] enable=BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE.clone();
                boolean started=Build.VERSION.SDK_INT>=33?gatt.writeDescriptor(cccd,enable)==0
                        :cccd.setValue(enable)&&gatt.writeDescriptor(cccd);
                if(!started)finish("Could not enable Apple Media updates.");
            });
        }
        private boolean supports(BluetoothGattCharacteristic c,int required){
            return c!=null&&(c.getProperties()&required)==required;
        }
        @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int status){
            deliver(g,status,()->{
                if(d!=cccd||subscribed)return;
                subscribed=true;
                data.start(attribute!=null);
            });
        }
        public boolean subscribe(byte[] fields){return write(updates,fields);}
        public boolean select(byte[] field){return write(attribute,field);}
        public boolean read(){return gatt.readCharacteristic(attribute);}
        private boolean write(BluetoothGattCharacteristic c,byte[] payload){
            int mode=BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
            if(Build.VERSION.SDK_INT>=33)return gatt.writeCharacteristic(c,payload,mode)==0;
            c.setWriteType(mode);
            return c.setValue(payload)&&gatt.writeCharacteristic(c);
        }
        @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int status){
            deliver(g,status,()->{
                if(c==updates||c==attribute){
                    data.written(c==attribute);
                    if(c==updates&&data.ready())main.removeCallbacks(connectTimeout);
                }
            });
        }
        @Override public void onCharacteristicRead(BluetoothGatt g,BluetoothGattCharacteristic c,int status){
            onCharacteristicRead(g,c,c.getValue(),status);
        }
        @Override public void onCharacteristicRead(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value,int status){
            // AMS may lose a value between a truncated notification and its optional
            // full read. Keep the newer sample and release the queue without retrying.
            boolean absent=status==ABSENT_ATTRIBUTE&&ATTR.equals(c.getUuid());
            byte[] copy=absent?null:copy(value);
            deliver(g,absent?BluetoothGatt.GATT_SUCCESS:status,()->{if(c==attribute)data.read(copy);});
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){
            onCharacteristicChanged(g,c,c.getValue());
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){
            byte[] copy=copy(value);
            deliver(g,0,()->{if(c==updates&&subscribed)data.notification(copy);});
        }
        private byte[] copy(byte[] bytes){return bytes==null||bytes.length>512?null:bytes.clone();}
    }
}
