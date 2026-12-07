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
    /** Protocol version in the hello line. 2 (2026-12-07): {"hello":2,..} first, then {"labels":[..]} (the key list), state
     *  lines, {"hb":at} after a second without one, and commands from the client (command). Receivers skip lines they do not
     *  know (the Pi's bt_engine_rx.py keeps every line as it is). */
    public static final int PROTO=5;
    /** 3 (2026-12-07): after the labels {"cfg":CFG,"full":true,"v":{..}}, the dashboard settings that change how a screen
     *  looks (synced()), all of them once; then {"cfg":CFG,"v":{..}} with only what changed (null: gone back to its default),
     *  when one changes. Never per frame. */
    public static final int CFG=1;
    /** 4 (2026-12-07): {"taxi":1,..} the taxi meter (TaxiCluster.line): once after the cfg line, then when it changes, at
     *  once for 운행·종료 and at most once a second for the counting. The head unit counts; the phone only shows it.
     *  Command {"cmd":"taxi","a":"button"|"receipt"}: the meter's 운행 button or its receipt pressed (taxiCmds, done on the
     *  main thread like a tap on the screen). */
    private static volatile String taxi;private static volatile int taxiSeq;
    /** VehicleDash, on the main thread: the meter's line now (the same line again sends nothing). */
    public static void taxi(String line){if(line!=null&&!line.equals(taxi)){taxi=line;taxiSeq++;}}
    /** Presses from clients, for the main thread (VehicleDash.engineMain); a few at most. */
    public static final java.util.concurrent.ConcurrentLinkedQueue<String> taxiCmds=new java.util.concurrent.ConcurrentLinkedQueue<String>();
    /** 5 (2026-12-07): {"maint":1,..} the car's 정비 records, odometer and change times (RemoteEdits.line): once after the
     *  taxi line, then when they change. Command {"cmd":"edit",..}: an edit made on the phone (editCmds, done on the main
     *  thread by RemoteEdits); its answer {"ack":"edit",..} comes back through reply(). */
    private static volatile String maint;private static volatile int maintSeq;
    public static void maint(String line){if(line!=null&&!line.equals(maint)){maint=line;maintSeq++;}}
    public static final java.util.concurrent.ConcurrentLinkedQueue<String> editCmds=new java.util.concurrent.ConcurrentLinkedQueue<String>();
    /** Lines for the client, from the main thread (the edits' answers). ponytail: one queue, the first client takes them (one phone). */
    public static final java.util.concurrent.ConcurrentLinkedQueue<String> replies=new java.util.concurrent.ConcurrentLinkedQueue<String>();
    public static void reply(String line){if(line!=null&&replies.size()<64)replies.add(line);}
    public static final String[] SYNC={"theme","mode_color","car_paint","sky_8bit","torque_unit","rpm_step","clock_12h","header_logo",
        "shift_target","redline","analog_look","retro_style","lambda_down_always","eco_l100","eco_coins","speed_cal","speed_cal_ratio",
        "speed_cal_samples","language"};
    public static final String[] SYNC_PREFIX={"overview_style_","tile_"};
    public static boolean synced(String k){
        if(k==null)return false;for(String x:SYNC)if(x.equals(k))return true;for(String x:SYNC_PREFIX)if(k.startsWith(x))return true;return false;
    }
    private static volatile java.util.Map<String,Object> cfg=java.util.Collections.emptyMap();private static volatile int cfgSeq;
    /** VehicleDash, once when the outlet starts and then on a settings change (no polling): the synced values out of
     *  pit_vehicle_ui's, and the language (ui_language). Clients get what differs from what they were sent. */
    public static synchronized void config(java.util.Map<String,?> ui,String language){
        java.util.TreeMap<String,Object> m=new java.util.TreeMap<String,Object>();
        if(ui!=null)for(java.util.Map.Entry<String,?> e:ui.entrySet()){Object v=e.getValue();
            if(synced(e.getKey())&&(v instanceof String||v instanceof Boolean||v instanceof Number))m.put(e.getKey(),v);}
        if(language!=null)m.put("language",language);
        if(!m.equals(cfg)){cfg=java.util.Collections.unmodifiableMap(m);cfgSeq++;}
    }
    /** The cfg line for now against what was sent (null: all, "full"); null when nothing differs. */
    public static String cfgLine(java.util.Map<String,Object> now,java.util.Map<String,Object> sent){
        StringBuilder b=new StringBuilder("{\"cfg\":").append(CFG).append(sent==null?",\"full\":true":"").append(",\"v\":{");int n=0;
        java.util.TreeSet<String> keys=new java.util.TreeSet<String>(now.keySet());if(sent!=null)keys.addAll(sent.keySet());
        for(String k:keys){Object v=now.get(k);if(sent!=null&&(v==null?!sent.containsKey(k):v.equals(sent.get(k))))continue;
            if(n++>0)b.append(',');str(b,k);b.append(':');
            if(v instanceof String)str(b,(String)v);else if(v instanceof Float||v instanceof Double){double d=((Number)v).doubleValue();b.append(Double.isNaN(d)||Double.isInfinite(d)?"null":String.valueOf(v));}
            else b.append(v);}   // Boolean, Integer, Long; null
        if(n==0&&sent!=null)return null;
        return b.append("}}").toString();
    }
    private static void str(StringBuilder b,String s){b.append('"');for(char c:s.toCharArray()){if(c=='"'||c=='\\')b.append('\\').append(c);else if(c<0x20)b.append(String.format("\\u%04x",(int)c));else b.append(c);}b.append('"');}
    public static String hello(){return "{\"hello\":"+PROTO+",\"hz\":"+HZ+",\"torque\":"+Telemetry.torqueUnit+",\"keys\":"+Telemetry.LABELS.length+"}";}
    /** A command from the client (one JSON line) and the line to send back, or null. {"cmd":"ping","t":x} -> {"pong":x}
     *  (the client's round trip); {"cmd":"rec","on":true|false} -> {"ack":"rec","on":..} and remoteRec (the phone keeps its
     *  own recording; nothing on the head unit acts on it yet). Anything else: null. */
    public static String command(String line){
        if(line==null)return null;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\"cmd\"\\s*:\\s*\"(\\w+)\"").matcher(line);if(!m.find())return null;
        String c=m.group(1);
        if(c.equals("ping")){java.util.regex.Matcher t=java.util.regex.Pattern.compile("\"t\"\\s*:\\s*(-?\\d+)").matcher(line);return "{\"pong\":"+(t.find()?t.group(1):"0")+"}";}
        if(c.equals("taxi")){java.util.regex.Matcher a=java.util.regex.Pattern.compile("\"a\"\\s*:\\s*\"(button|receipt)\"").matcher(line);
            if(!a.find()||taxiCmds.size()>=4)return "{\"ack\":\"taxi\",\"ok\":false}";
            taxiCmds.add(a.group(1));return "{\"ack\":\"taxi\",\"a\":\""+a.group(1)+"\"}";}
        if(c.equals("edit")){if(editCmds.size()>=32)return "{\"ack\":\"edit\",\"id\":-1,\"state\":\"refused\",\"what\":\"\",\"why\":\"요청 과다\"}";
            editCmds.add(line);return null;}   // answered from the main thread (reply)
        if(c.equals("rec")){boolean on=line.matches(".*\"on\"\\s*:\\s*true.*");remoteRec=on;return "{\"ack\":\"rec\",\"on\":"+on+"}";}
        return null;
    }
    /** readLine with a cap: a client's line over 16 KB is dropped whole ("", not a command), so a client that never sends
     *  a newline cannot grow the head unit's memory. null at the end of the stream. */
    static String readLine(java.io.Reader r,StringBuilder b)throws IOException{
        b.setLength(0);boolean over=false;int c;
        while((c=r.read())>=0){if(c=='\n')return over?"":b.toString();if(c=='\r')continue;if(b.length()<16384)b.append((char)c);else over=true;}
        return b.length()>0&&!over?b.toString():null;
    }
    /** The client asked for a recording (command "rec"). */
    public static volatile boolean remoteRec;
    /** One client, until it goes away (IOException) or the outlet closes. */
    public static void stream(OutputStream out)throws IOException{stream(null,out,false);}
    /** bt: the Bluetooth outlet's client (loops on btOpen instead of open). in: the client's commands (null: none read). */
    public static void stream(final java.io.InputStream in,final OutputStream out,boolean bt)throws IOException{
        send(out,hello());send(out,labels());
        int cs=cfgSeq;java.util.Map<String,Object> sentCfg=cfg;send(out,cfgLine(sentCfg,null));
        int ts=-1,ms=-1;
        Thread rx=null;
        if(in!=null){rx=new Thread("car-outlet-cmd"){public void run(){
            try{java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(in,"UTF-8"));String l;StringBuilder buf=new StringBuilder();
                while((l=readLine(r,buf))!=null){String a=command(l);if(a!=null)send(out,a);}}
            catch(IOException e){/* the client went away: the writer finds out on its next line */}}};rx.setDaemon(true);rx.start();}
        try{
            long sent=-1,last=System.currentTimeMillis();
            while(bt?btOpen:open){
                CarEngine.CarState s=CarEngine.state;long now=System.currentTimeMillis();
                if(cfgSeq!=cs){cs=cfgSeq;java.util.Map<String,Object> m=cfg;String l=cfgLine(m,sentCfg);sentCfg=m;if(l!=null)send(out,l);}   // a settings change: what differs only
                if(taxiSeq!=ts){ts=taxiSeq;String l=taxi;if(l!=null)send(out,l);}   // the meter: what the head unit counted
                if(maintSeq!=ms){ms=maintSeq;String l=maint;if(l!=null)send(out,l);}   // 정비 records and change times
                for(String r;(r=replies.poll())!=null;)send(out,r);
                if(s!=null&&s.seq!=sent){sent=s.seq;send(out,json(s));last=now;}
                else if(now-last>=1000){send(out,"{\"hb\":"+(s==null?0:s.at)+"}");last=now;}   // the client tells a quiet engine from a lost link
                try{Thread.sleep(1000/HZ);}catch(InterruptedException e){return;}
            }
        }finally{if(rx!=null)rx.interrupt();}
    }
    private static void send(OutputStream out,String line)throws IOException{byte[] b=(line+"\n").getBytes("UTF-8");synchronized(out){out.write(b);out.flush();}}
}
