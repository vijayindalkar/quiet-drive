package in.quietdrive.home;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Opt-in speed only. Start and stop on the UI thread. A negative sample means unavailable. */
final class ObdSpeed {
    interface Listener { void onSpeed(int kmh,String status); }
    static final class Adapter {
        final String name,address;
        private final BluetoothDevice device;
        private Adapter(BluetoothDevice device) {
            this.device=device;
            address=device.getAddress();
            String label=device.getName();
            label=label==null?"":label.trim();
            name=label.isEmpty()||address.equalsIgnoreCase(label)?"Bluetooth device":label;
        }
    }
    static List<Adapter> paired(Context c) {
        List<Adapter> list=new ArrayList<>();
        try {
            if(c.checkSelfPermission(Devices.permission())!=PackageManager.PERMISSION_GRANTED)return list;
            BluetoothManager manager=(BluetoothManager)c.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter radio=manager==null?null:manager.getAdapter();
            if(radio==null||!radio.isEnabled())return list;
            for(BluetoothDevice d:radio.getBondedDevices()) {
                if(d!=null&&d.getType()!=BluetoothDevice.DEVICE_TYPE_LE&&
                        d.getBondState()==BluetoothDevice.BOND_BONDED&&
                        BluetoothAdapter.checkBluetoothAddress(d.getAddress()))list.add(new Adapter(d));
            }
        } catch(RuntimeException unavailable) {
            // Vendor radios may omit Android Bluetooth or revoke permission mid-read.
            return Collections.emptyList();
        }
        Collections.sort(list,(a,b)->a.name.compareToIgnoreCase(b.name));
        return list;
    }

    private static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final int STARTUP_MS=20000,STALE_MS=2000,POLL_MS=500;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Context context;
    private final Listener listener;
    private volatile Session current;

    ObdSpeed(Context c,Listener l) {
        context=c.getApplicationContext();
        listener=l;
    }

    void start(String address) {
        cancel();
        if(address==null||address.isEmpty()){listener.onSpeed(-1,"Off");return;}
        Session session=new Session(address);
        current=session;
        main.postDelayed(session.timeout,STARTUP_MS);
        listener.onSpeed(-1,"Connecting…");
        if(current==session)session.start();
    }

    void stop() { if(current!=null){cancel();listener.onSpeed(-1,"Off");} }

    private void cancel() {
        Session session=current;
        current=null;
        if(session==null)return;
        main.removeCallbacks(session.timeout);
        session.interrupt();
        session.closeSocket(); // Aborts a blocking connect or read.
    }

    private final class Session extends Thread {
        final String address;
        volatile BluetoothSocket socket;
        final Runnable timeout=()->fail("No response");

        Session(String address){super("OBD speed");this.address=address;}

        void closeSocket() {
            BluetoothSocket opened=socket;
            if(opened!=null)try{opened.close();}catch(IOException|RuntimeException ignored){}
        }
        void fail(String status) {
            if(current!=this)return;
            cancel();
            listener.onSpeed(-1,status);
        }
        void publish(int kmh,long receivedAt) {
            if(current!=this)return;
            long remaining=STALE_MS-(SystemClock.elapsedRealtime()-receivedAt);
            if(remaining<=0){fail("No response");return;}
            main.removeCallbacks(timeout);
            main.postDelayed(timeout,remaining);
            listener.onSpeed(kmh,"OBD-II");
        }
        @Override public void run() {
            try {
                Adapter selected=null;
                for(Adapter d:paired(context))if(address.equals(d.address))selected=d;
                if(current!=this)return;
                if(selected==null){main.post(()->fail("Check pairing"));return;}
                socket=selected.device.createRfcommSocketToServiceRecord(SPP);
                if(current!=this)return;
                socket.connect();
                if(current!=this)return;
                Elm elm=new Elm(new BufferedInputStream(socket.getInputStream(),512),socket.getOutputStream());
                if(!elm.ready()){main.post(()->fail("Check adapter"));return;}
                while(current==this) {
                    int kmh=elm.readSpeed();
                    if(kmh<0){main.post(()->fail("No speed data"));return;}
                    long receivedAt=SystemClock.elapsedRealtime();
                    main.post(()->publish(kmh,receivedAt));
                    Thread.sleep(POLL_MS);
                }
            } catch(InterruptedException stopped) {
                Thread.currentThread().interrupt();
            } catch(IOException|RuntimeException lost) {
                main.post(()->fail("Disconnected"));
            } finally {closeSocket();}
        }
    }

    /** ELM replies end at the '>' prompt. Never use an empty command, which repeats a request. */
    static final class Elm {
        private final InputStream in;
        private final OutputStream out;
        Elm(InputStream in,OutputStream out){this.in=in;this.out=out;}

        private String request(String command) throws IOException {
            out.write((command+"\r").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            StringBuilder answer=new StringBuilder(48);
            while(answer.length()<512) {
                int b=in.read();
                if(b=='>')return answer.toString().toUpperCase(Locale.ROOT).replace(" ","").replace("\t","").replace('\r','\n').trim();
                if((b<32&&b!='\r'&&b!='\n'&&b!='\t')||b>126)throw new IOException("Invalid adapter reply");
                answer.append((char)b);
            }
            throw new IOException("Adapter reply too long");
        }
        boolean ready() throws IOException {
            String id=request("ATI");
            if(id.startsWith("ATI\n"))id=id.substring(4).trim();
            if(!id.startsWith("ELM327"))return false;
            // Restore stock request formatting for this session. Do not set a saved protocol.
            return ok("ATD")&&ok("ATH0");
        }
        private boolean ok(String cmd) throws IOException {
            String response=request(cmd);
            if(response.startsWith(cmd+"\n"))response=response.substring(cmd.length()).trim();
            return response.equals("OK");
        }
        int readSpeed() throws IOException {
            String response=request("010D");
            int value=-1;
            for(String line:response.split("\n")) {
                if(line.startsWith("SEARCHING..."))line=line.substring("SEARCHING...".length());
                if(line.isEmpty()||line.equals("010D")||line.equals("BUSINIT:OK")||line.equals("BUSINIT:...OK"))continue;
                // Require a complete positive response, with one unsigned byte in km/h.
                if(line.length()!=6||!line.startsWith("410D"))return -1;
                int high=Character.digit(line.charAt(4),16),low=Character.digit(line.charAt(5),16);
                if(high<0||low<0)return -1;
                int speed=high*16+low;
                if(value>=0&&value!=speed)return -1; // conflicting ECU responses
                value=speed;
            }
            return value;
        }
    }
}
