package com.veloster.vehicle;

import java.io.IOException;
import java.io.OutputStream;

/** 데이터 엔진 6단계: an outlet for screens outside the head unit (the car Pi, or a phone, over adb:
\s*  `adb forward tcp:7310 localabstract:i30pd_engine`, then read lines from 127.0.0.1:7310). Each client gets
\s*  {"labels":[...]} and then CarEngine.state as one JSON line, at most HZ a second and only when it changed.
\s*  Off unless /sdcard/i30pd_engine_out exists when the tick starts; the socket (a local one: the app needs no INTERNET
\s*  permission, nothing listens on the network) is VehicleDash.outlet's. Reads the published state only.\s*/
public final class CarOutlet {
    private CarOutlet(){}
    public static final String NAME="i30pd_engine";public static final int HZ=10,MAX_CLIENTS=2;
    /** The outlet is up: the client loops end when it goes false.\s*/
    public static volatile boolean open;

    /** The state as one JSON line (no newline). Signal values in Telemetry.LABELS order, null when not valid.\s*/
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
    /** CarBtOut: the Bluetooth outlet is up; its stream loop ends when it goes false.\s*/
    public static volatile boolean btOpen;
    public static final int BT_CH=22;
    /** CarBtOut: address and channel from the first line of /sdcard/i30pd_bt_out ("B8:27:EB:80:30:90 22"), null when it
    \s*  holds no address. A missing or bad channel is BT_CH. "sdp" in place of the channel is channel 0: connect by the SPP
    \s*  UUID through SDP (an Android receiver, apps/seconddisplay, whose channel the system picks).\s*/
    public static String[] btTarget(String line){
        if(line==null)return null;String[] p=line.trim().split("\\s+");
        if(!p[0].matches("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}"))return null;
        int ch=BT_CH;if(p.length>1&&p[1].equalsIgnoreCase("sdp"))return new String[]{p[0].toUpperCase(java.util.Locale.US),"0"};
        if(p.length>1)try{ch=Integer.parseInt(p[1]);}catch(NumberFormatException e){/* default\s*/}
        if(ch<1||ch>30)ch=BT_CH;
        return new String[]{p[0].toUpperCase(java.util.Locale.US),String.valueOf(ch)};
    }
    /** Protocol version in the hello line. 2 (2026-12-07): {"hello":2,..} first, then {"labels":[..]} (the key list), state
    \s*  lines, {"hb":at} after a second without one, and commands from the client (command). Receivers skip lines they do not
    \s*  know (the Pi's bt_engine_rx.py keeps every line as it is).\s*/
    public static final int PROTO=2;
    public static String hello(){return "{\"hello\":"+PROTO+",\"hz\":"+HZ+",\"torque\":"+Telemetry.torqueUnit+",\"keys\":"+Telemetry.LABELS.length+"}";}
    /** A command from the client (one JSON line) and the line to send back, or null. {"cmd":"ping","t":x} -> {"pong":x}
    \s*  (the client's round trip); {"cmd":"rec","on":true|false} -> {"ack":"rec","on":..} and remoteRec (the phone keeps its
    \s*  own recording; nothing on the head unit acts on it yet). Anything else: null.\s*/
    public static String command(String line){
        if(line==null)return null;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\"cmd\"\\s*:\\s*\"(\\w+)\"").matcher(line);if(!m.find())return null;
        String c=m.group(1);
        if(c.equals("ping")){java.util.regex.Matcher t=java.util.regex.Pattern.compile("\"t\"\\s*:\\s*(-?\\d+)").matcher(line);return "{\"pong\":"+(t.find()?t.group(1):"0")+"}";}
        if(c.equals("rec")){boolean on=line.matches(".*\"on\"\\s*:\\s*true.*");remoteRec=on;return "{\"ack\":\"rec\",\"on\":"+on+"}";}
        return null;
    }
    /** The client asked for a recording (command "rec").\s*/
    public static volatile boolean remoteRec;
    /** One client, until it goes away (IOException) or the outlet closes.\s*/
    public static void stream(OutputStream out)throws IOException{stream(null,out,false);}
    /** bt: the Bluetooth outlet's client (loops on btOpen instead of open). in: the client's commands (null: none read).\s*/
    public static void stream(final java.io.InputStream in,final OutputStream out,boolean bt)throws IOException{
        send(out,hello());send(out,labels());
        Thread rx=null;
        if(in!=null){rx=new Thread("car-outlet-cmd"){public void run(){
            try{java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(in,"UTF-8"));String l;
                while((l=r.readLine())!=null){String a=command(l);if(a!=null)send(out,a);}}
            catch(IOException e){/* the client went away: the writer finds out on its next line\s*/}}};rx.setDaemon(true);rx.start();}
        try{
            long sent=-1,last=System.currentTimeMillis();
            while(bt?btOpen:open){
                CarEngine.CarState s=CarEngine.state;long now=System.currentTimeMillis();
                if(s!=null&&s.seq!=sent){sent=s.seq;send(out,json(s));last=now;}
                else if(now-last>=1000){send(out,"{\"hb\":"+(s==null?0:s.at)+"}");last=now;}   // the client tells a quiet engine from a lost link
                try{Thread.sleep(1000/HZ);}catch(InterruptedException e){return;}
            }
        }finally{if(rx!=null)rx.interrupt();}
    }
    private static void send(OutputStream out,String line)throws IOException{byte[] b=(line+"\n").getBytes("UTF-8");synchronized(out){out.write(b);out.flush();}}
}
