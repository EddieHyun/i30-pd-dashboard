package com.i30pd.seconddisplay;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import java.io.IOException;
import java.util.UUID;

/** Waits as an RFCOMM server under the SPP UUID: the head unit's /sdcard/i30pd_bt_out reads "<phone MAC> sdp" (CarBtOut
 *  finds the channel through SDP). The phone is paired with the head unit beforehand (this app's 차에 연결: the phone searches, picks i30, the car confirms). Bluetooth off:
 *  waits for it to come on, never switches it on itself. */
final class BtTransport implements Transport {
    static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private volatile BluetoothServerSocket server;private volatile BluetoothSocket sock;private volatile boolean closed;
    private volatile String waiting="블루투스 확인 중";
    /** The car's address, once it connected. */
    volatile String peer;

    public Link open()throws IOException,InterruptedException{
        while(!closed){   // close() is for good (the activity's end): a reset here undid one that came while the link loop was between tries, and a destroyed display kept listening
            BluetoothAdapter ad=BluetoothAdapter.getDefaultAdapter();
            if(ad==null){waiting="블루투스 없음";Thread.sleep(5000);continue;}
            if(!ad.isEnabled()){waiting="블루투스 꺼짐 · 켜지면 대기";synchronized(this){wait(2000);}continue;}   // woken by on() the moment it is on (12-18)
            BluetoothServerSocket s;
            try{waiting="대기 중 · "+ad.getName();s=ad.listenUsingRfcommWithServiceRecord("i30pd",SPP);}
            catch(SecurityException e){waiting="블루투스 권한 없음";Thread.sleep(2000);continue;}   // Android 12+: 근처 기기 not allowed (yet): 0.14 and 0.15 died here at the start (12-09)
            server=s;
            if(closed){server=null;s.close();break;}   // close() came between listen and server=s: accept would wait for ever
            try{final BluetoothSocket c=s.accept();sock=c;peer=c.getRemoteDevice().getAddress();
                String n=c.getRemoteDevice().getName();
                try{return new Link(c.getInputStream(),c.getOutputStream(),n!=null?n:c.getRemoteDevice().getAddress(),c);}
                catch(IOException e){sock=null;try{c.close();}catch(IOException x){/* gone */}throw e;}}
            finally{server=null;try{s.close();}catch(IOException e){/* closed */}}
        }
        throw new InterruptedException("closed");
    }
    /** MainActivity.btWatch: Bluetooth on again: listen now, not at the next 2 s look (the car tries at once too, CarBtOut.watch). */
    synchronized void on(){notifyAll();}
    /** "bt cut": stops a waiting accept (open() throws; the link loop holds, then listens again). */
    void drop(){try{BluetoothServerSocket s=server;if(s!=null)s.close();}catch(IOException e){/* gone */}}
    public void close(){closed=true;
        try{BluetoothServerSocket s=server;if(s!=null)s.close();}catch(IOException e){/* gone */}
        try{BluetoothSocket c=sock;if(c!=null)c.close();}catch(IOException e){/* gone */}}
    public String waiting(){return waiting;}
}
