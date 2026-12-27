package com.nks.aolonnavi;
import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.os.*;
import java.util.UUID;
import java.util.Locale;
import java.util.function.Consumer;
@SuppressLint("MissingPermission")
public final class BleDiagnostics {
    private static UUID id(String shortId){return UUID.fromString("0000"+shortId+"-0000-1000-8000-00805f9b34fb");}
    private static final UUID CMD=id("55ff"), TX=id("33f1"), RX=id("33f2"), BULK=id("56ff"), BULK_RX=id("34f2"), CCCD=id("2902");
    private final Context context;
    private final Consumer<String> log;
    private final Handler h=new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic tx;
    private int step=0;
    private boolean scanning=false, writeOk=false, replyOk=false;
    private final Runnable timeout=()->fail("Timed out at stage "+step);
    public BleDiagnostics(Context c,Consumer<String> logger){context=c;log=logger;}
    private void out(String s){log.accept(s);}
    private void arm(){h.removeCallbacks(timeout);h.postDelayed(timeout,20000);}
    private void fail(String s){out("ERROR: "+s);close();}
    private final ScanCallback scan=new ScanCallback(){
        @Override public void onScanResult(int type,ScanResult result){
            h.post(()->{
                if(!scanning)return;
                String name=result.getScanRecord()==null?null:result.getScanRecord().getDeviceName();
                if(name==null)name=result.getDevice().getName();
                if(name==null)return;
                String normalized=name.toUpperCase(Locale.US).replace(" ","");
                if(!normalized.contains("AOLON")||!normalized.contains("GTR3"))return;
                stopScan();out("Found "+name+"; connecting");
                try{step=1;gatt=result.getDevice().connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE);if(gatt==null)fail("connectGatt returned null");else arm();}
                catch(Exception e){fail(e.toString());}
            });
        }
        @Override public void onScanFailed(int code){h.post(()->fail("Scan failed "+code));}
    };
    public void start(){
        close();
        try{
            BluetoothManager bm=context.getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter=bm==null?null:bm.getAdapter();
            if(adapter==null||!adapter.isEnabled()){fail("Enable Bluetooth first");return;}
            scanner=adapter.getBluetoothLeScanner();
            if(scanner==null){fail("No BLE scanner");return;}
            scanning=true;step=0;
            out("Scanning for Aolon GTR3 (12 seconds)...");
            scanner.startScan(scan);
            h.postDelayed(()->{if(scanning){stopScan();out("No matching watch found. Check permissions and force-stop Aolon temporarily.");}},12000);
        }catch(Exception e){fail(e.toString());}
    }
    private void stopScan(){if(scanning){scanning=false;try{if(scanner!=null)scanner.stopScan(scan);}catch(Exception ignored){}}}
    public void close(){
        stopScan();h.removeCallbacksAndMessages(null);step=0;tx=null;writeOk=false;replyOk=false;
        BluetoothGatt old=gatt;gatt=null;
        if(old!=null){try{old.disconnect();}catch(Exception ignored){}try{old.close();}catch(Exception ignored){}out("BLE disconnected");}
    }
    private void run(BluetoothGatt g,Runnable r){h.post(()->{if(g!=gatt)return;try{r.run();}catch(Exception e){fail(e.toString());}});}
    private final BluetoothGattCallback callback=new BluetoothGattCallback(){
        @Override public void onConnectionStateChange(BluetoothGatt g,int status,int state){run(g,()->{
            if(status!=0||state==BluetoothProfile.STATE_DISCONNECTED){fail("Connection status "+status);return;}
            if(state==BluetoothProfile.STATE_CONNECTED){out("Connected; discovering GATT");step=2;arm();if(!g.discoverServices())fail("Service discovery not started");}
        });}
        @Override public void onServicesDiscovered(BluetoothGatt g,int status){run(g,()->{
            if(step!=2)return;
            if(status!=0){fail("Service discovery "+status);return;}
            for(BluetoothGattService s:g.getServices()){
                out("Service "+s.getUuid());
                for(BluetoothGattCharacteristic c:s.getCharacteristics())out("  "+c.getUuid()+" properties 0x"+Integer.toHexString(c.getProperties()));
            }
            BluetoothGattService cmd=g.getService(CMD), bulk=g.getService(BULK);
            tx=cmd==null?null:cmd.getCharacteristic(TX);
            if(tx==null||(tx.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)==0||cmd.getCharacteristic(RX)==null||bulk==null||bulk.getCharacteristic(BULK_RX)==null){fail("Required GTR3 profile missing");return;}
            step=3;arm();if(!g.requestMtu(247)){fail("MTU request not started");}
        });}
        @Override public void onMtuChanged(BluetoothGatt g,int mtu,int status){run(g,()->{
            if(step!=3)return;
            if(status!=0){fail("MTU status "+status);return;}
            out("Negotiated MTU "+mtu+" (247 documented for Face Studio uploads)");step=4;subscribe(g.getService(CMD).getCharacteristic(RX));
        });}
        @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int status){run(g,()->{
            if(step!=4&&step!=5)return;
            UUID expected=step==4?RX:BULK_RX;
            if(!CCCD.equals(d.getUuid())||!expected.equals(d.getCharacteristic().getUuid()))return;
            if(status!=0){fail("CCCD status "+status);return;}
            out("Subscribed "+expected);
            if(step==4){step=5;subscribe(g.getService(BULK).getCharacteristic(BULK_RX));}
            else probe();
        });}
        @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int status){run(g,()->{
            if(step!=6||!TX.equals(c.getUuid()))return;
            if(status!=0){fail("A1 write failed "+status);return;}
            writeOk=true;finish();
        });}
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){receive(g,c,value.clone());}
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){byte[] v=c.getValue();if(v!=null)receive(g,c,v.clone());}
    };
    private void subscribe(BluetoothGattCharacteristic c){
        BluetoothGattDescriptor d=c.getDescriptor(CCCD);
        if(d==null||(c.getProperties()&BluetoothGattCharacteristic.PROPERTY_NOTIFY)==0||!gatt.setCharacteristicNotification(c,true)){fail("Missing notify/CCCD");return;}
        arm();boolean ok;
        if(Build.VERSION.SDK_INT>=33)ok=gatt.writeDescriptor(d,BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)==0;
        else{d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);ok=gatt.writeDescriptor(d);}
        if(!ok)fail("CCCD write not started");
    }
    private void probe(){
        step=6;arm();byte[] data={(byte)0xA1};out("TX 33F1: A1 (firmware query only)");
        boolean ok;
        if(Build.VERSION.SDK_INT>=33)ok=gatt.writeCharacteristic(tx,data,BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)==0;
        else{tx.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);tx.setValue(data);ok=gatt.writeCharacteristic(tx);}
        if(!ok)fail("Firmware query not started");
    }
    private void receive(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){run(g,()->{
        // Only log expected firmware frames; unrelated watch notifications may be private.
        if(step!=6||!RX.equals(c.getUuid())||value.length==0||(value[0]&255)!=0xA1)return;
        String firmware=NavText.firmware(value);
        out("RX 33F2: "+NavText.hex(value));out("Firmware: "+firmware);
        if(!"AB503AV001161".equals(firmware)){fail("Firmware differs from documented profile");return;}
        replyOk=true;finish();
    });}
    private void finish(){if(writeOk&&replyOk){out("PASS: documented GTR3 firmware verified. No navigation or watch-face write attempted.");close();}}
}
