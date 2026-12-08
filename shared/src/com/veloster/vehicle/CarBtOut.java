package com.veloster.vehicle;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

/** CarOutlet over Bluetooth serial (RFCOMM) to a paired receiver (the car Pi, later a display box), no USB needed.
 *  On while /sdcard/i30pd_bt_out exists when the tick starts; the file holds the receiver's address and, optionally,
 *  the RFCOMM channel: "B8:27:EB:80:30:90 22". The receiver must be paired through the stock 신규 기기 추가 screen
 *  (an app's createBond is refused by the stock stack, 2026-12-07). Sends the same lines as the local outlet
 *  (hello, {"labels":..}, one state line at most CarOutlet.HZ a second, a heartbeat; commands back: CarOutlet.command). Reconnects with a back-off of 5..30 s. */
public final class CarBtOut {
    private CarBtOut(){}
    public static final String FLAG="i30pd_bt_out";
    static final java.util.UUID SPP=java.util.UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static volatile Thread thread;private static volatile BluetoothSocket sock;

    static synchronized void set(boolean on){
        java.io.File f=new java.io.File(android.os.Environment.getExternalStorageDirectory(),FLAG);
        String[] t=null;
        if(on&&f.exists())try{java.io.BufferedReader r=new java.io.BufferedReader(new java.io.FileReader(f));try{t=CarOutlet.btTarget(r.readLine());}finally{r.close();}}
            catch(java.io.IOException e){android.util.Log.w("VehicleDash","BTOUT flag: "+e);}
        boolean want=t!=null;
        if(want==(thread!=null))return;
        if(!want){CarOutlet.btOpen=false;BluetoothSocket s=sock;if(s!=null)try{s.close();}catch(java.io.IOException e){}
            Thread th=thread;thread=null;if(th!=null)th.interrupt();android.util.Log.i("VehicleDash","BTOUT off");return;}
        final String mac=t[0];final int ch=Integer.parseInt(t[1]);CarOutlet.btOpen=true;
        thread=new Thread("car-bt-out"){public void run(){loop(mac,ch);}};thread.start();
        android.util.Log.i("VehicleDash","BTOUT on: "+mac+(ch==0?" sdp":" ch "+ch));
    }

    private static void loop(String mac,int ch){
        long wait=5000;
        while(CarOutlet.btOpen&&Thread.currentThread()==thread){   // an old thread left by a quick off/on stops here
            BluetoothSocket s=null;long t0=System.currentTimeMillis();
            try{
                BluetoothAdapter ad=BluetoothAdapter.getDefaultAdapter();
                if(ad==null||!ad.isEnabled())throw new java.io.IOException("bluetooth off");
                BluetoothDevice d=ad.getRemoteDevice(mac);
                if(d.getBondState()!=BluetoothDevice.BOND_BONDED)throw new java.io.IOException("not paired (stock 신규 기기 추가)");
                s=ch==0?d.createRfcommSocketToServiceRecord(SPP)   // "sdp": an Android receiver, its channel from SDP
                    :(BluetoothSocket)d.getClass().getMethod("createRfcommSocket",int.class).invoke(d,ch);   // hidden on API 17: fixed channel, no SDP
                sock=s;if(Thread.currentThread()!=thread)throw new java.io.IOException("replaced");   // off (or off→on) came before sock=s:
                // its close missed this socket, so this old thread stops here, not a second stream beside the new one
                s.connect();
                android.util.Log.i("VehicleDash","BTOUT connected "+mac+" in "+(System.currentTimeMillis()-t0)+" ms");wait=5000;
                CarOutlet.stream(s.getInputStream(),s.getOutputStream(),true);
            }catch(Throwable e){
                Throwable c=e instanceof java.lang.reflect.InvocationTargetException&&e.getCause()!=null?e.getCause():e;
                if(CarOutlet.btOpen)android.util.Log.i("VehicleDash","BTOUT "+c+" (after "+(System.currentTimeMillis()-t0)+" ms), retry in "+wait/1000+" s");
            }finally{sock=null;if(s!=null)try{s.close();}catch(java.io.IOException e){}}
            if(!CarOutlet.btOpen||Thread.currentThread()!=thread)return;
            try{Thread.sleep(wait);}catch(InterruptedException e){return;}
            wait=Math.min(wait*2,30000);
        }
    }
}
