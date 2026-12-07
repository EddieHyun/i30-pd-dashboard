package com.veloster.vehicle;

import java.io.IOException;
import java.io.OutputStream;

/** 데이터 엔진 6단계: an outlet for screens outside the head unit (the car Pi, or a phone, over adb:
 *  `adb forward tcp:7310 localabstract:i30pd_engine`, then read lines from 127.0.0.1:7310). Each client gets
 *  {"labels":[...]} and then CarEngine.state as one JSON line, at most HZ a second and only when it changed.
 *  Off unless /sdcard/i30pd_engine_out exists when the tick starts; the socket (a local one: the app needs no INTERNET
 *  permission, nothing listens on the network) is VehicleDash.outlet's. Reads the published state only. */
public final class CarOutlet {
    private CarOutlet(){}
    public static final String NAME="i30pd_engine";public static final int HZ=10,MAX_CLIENTS=2;
    /** The outlet is up: the client loops end when it goes false. */
    public static volatile boolean open;

    /** The state as one JSON line (no newline). Signal values in Telemetry.LABELS order, null when not valid. */
    public static String json(CarEngine.CarState s){
        StringBuilder b=new StringBuilder(1200).append("{\"seq\":").append(s.seq).append(",\"at\":").append(s.at)
            .append(",\"fuel\":\"").append(s.profile.fuel).append("\",\"trans\":\"").append(s.profile.trans)
            .append("\",\"shift\":").append(s.cue.shift).append(",\"leds\":").append(s.cue.leds).append(",\"downs\":").append(s.downs).append(",\"v\":[");
        for(int i=0;i<s.samples.length;i++){if(i>0)b.append(',');Telemetry.Sample x=s.samples[i];
            if(x==null||!x.valid||Float.isNaN(x.value)||Float.isInfinite(x.value))b.append("null");else b.append(Telemetry.displayValue(i,x.value));}
        return b.append("]}").toString();
    }
    public static String labels(){
        StringBuilder b=new StringBuilder("{\"labels\":[");
        for(int i=0;i<Telemetry.LABELS.length;i++){if(i>0)b.append(',');b.append('"').append(Telemetry.LABELS[i].replace("\\","\\\\").replace("\"","\\\"")).append('"');}
        return b.append("]}").toString();
    }
    /** CarBtOut: the Bluetooth outlet is up; its stream loop ends when it goes false. */
    public static volatile boolean btOpen;
    public static final int BT_CH=22;
    /** CarBtOut: address and channel from the first line of /sdcard/i30pd_bt_out ("B8:27:EB:80:30:90 22"), null when it
     *  holds no address. A missing or bad channel is BT_CH. "sdp" in place of the channel is channel 0: connect by the SPP
     *  UUID through SDP (an Android receiver, apps/seconddisplay, whose channel the system picks). */
    public static String[] btTarget(String line){
        if(line==null)return null;String[] p=line.trim().split("\\s+");
        if(!p[0].matches("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}"))return null;
        int ch=BT_CH;if(p.length>1&&p[1].equalsIgnoreCase("sdp"))return new String[]{p[0].toUpperCase(java.util.Locale.US),"0"};
        if(p.length>1)try{ch=Integer.parseInt(p[1]);}catch(NumberFormatException e){/* default */}
        if(ch<1||ch>30)ch=BT_CH;
        return new String[]{p[0].toUpperCase(java.util.Locale.US),String.valueOf(ch)};
    }
    /** One client, until it goes away (IOException) or the outlet closes. */
    public static void stream(OutputStream out)throws IOException{stream(out,false);}
    /** bt: the Bluetooth outlet's client (loops on btOpen instead of open). */
    public static void stream(OutputStream out,boolean bt)throws IOException{
        out.write((labels()+"\n").getBytes("UTF-8"));out.flush();
        long sent=-1;
        while(bt?btOpen:open){
            CarEngine.CarState s=CarEngine.state;
            if(s!=null&&s.seq!=sent){sent=s.seq;out.write((json(s)+"\n").getBytes("UTF-8"));out.flush();}
            try{Thread.sleep(1000/HZ);}catch(InterruptedException e){return;}
        }
    }
}
