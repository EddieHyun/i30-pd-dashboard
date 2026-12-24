package com.veloster.vehicle;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 녹음 엔진음 음원팩 (from upstream 1662568e · 1fbe28d3 · e1540180): the car has no internet, so the phone fetches upstream's
 *  release asset vn-engine-nemesis-v1.zip (NEMESIS recordings, AGPL-3.0, its license and SOURCE.json inside; not in any
 *  APK) and hands it over the outlet's line link in parts. Only the pinned bytes are kept: size and SHA-256 at begin and
 *  again at end, then EnginePackZip unpacks the known names and checks every recording before it replaces the old folder.
 *  <pre>
 *  {"cmd":"pack","a":"ask"}  → {"ack":"pack","r":"idle","have":0|1,"got":BYTES}   (have: installed; got: a part kept to resume)
 *  {"cmd":"pack","a":"begin","sha":SHA,"size":N}  → {"ack":"pack","r":"recv","got":X}   (another sha or size: r bad)
 *  {"cmd":"pack","a":"part","o":OFFSET,"d":"&lt;b64&gt;"}  → {"ack":"pack","r":"recv","got":X} (X ≠ OFFSET+len: go back to X)
 *  {"cmd":"pack","a":"end"}  → {"ack":"pack","r":"done","n":FILES} or {"ack":"pack","r":"fail","why":..}
 *  </pre>
 *  Plain Java: host-tested (EnginePackInTest). */
public final class EnginePackIn {
    private EnginePackIn(){}
    public static final String URL="https://github.com/reikop/veloster-n-dashboard/releases/download/v1.19.6/vn-engine-nemesis-v1.zip",
        SHA="1854f5eb175a274b55133362caab8f504fa5a102b2ef25fc32dadb18664ff7d4",PART="engine-pack.part";
    public static final int SIZE=2063281,MAX_PART=8192;
    /** The app's files folder (VehicleDash); null: not ready. */
    public static volatile File files;
    /** Bumped after each install: EngineSound reopens the pack. */
    public static volatile int gen;
    private static final Pattern A=Pattern.compile("\"a\"\\s*:\\s*\"(\\w+)\""),O=Pattern.compile("\"o\"\\s*:\\s*(\\d+)"),
        D=Pattern.compile("\"d\"\\s*:\\s*\"([A-Za-z0-9+/=]*)\""),S=Pattern.compile("\"sha\"\\s*:\\s*\"([0-9a-f]{64})\""),N=Pattern.compile("\"size\"\\s*:\\s*(\\d+)");
    static String ack(String r,String more){return "{\"ack\":\"pack\",\"r\":\""+r+"\""+more+"}";}
    public static boolean installed(){File f=files;return f!=null&&EngineSamplePack.installed(EngineSamplePack.folder(f));}
    /** installed() as last looked (the settings row reads it: no file access while drawing). */
    public static volatile boolean ready;
    /** The files folder, and ready from it (VehicleDash at the engine's start). */
    public static void use(File dir){files=dir;ready=installed();}
    private static File part(){return new File(files,PART);}
    public static synchronized String command(String line){
        File f=files;if(f==null)return ack("busy","");
        Matcher a=A.matcher(line);String act=a.find()?a.group(1):"";
        File p=part();long got=p.length();
        try{
            if(act.equals("ask"))return ack("idle",",\"have\":"+(installed()?1:0)+",\"got\":"+got);
            if(act.equals("begin")){Matcher s=S.matcher(line),n=N.matcher(line);
                if(!s.find()||!n.find()||!SHA.equals(s.group(1))||Long.parseLong(n.group(1))!=SIZE)return ack("bad","");
                if(got>SIZE){p.delete();got=0;}
                return ack("recv",",\"got\":"+got);}
            if(act.equals("part")){Matcher o=O.matcher(line),d=D.matcher(line);
                if(!o.find()||!d.find())return ack("bad","");
                byte[] b=BtUpdate.unb64(d.group(1));long at=Long.parseLong(o.group(1));
                if(b==null||b.length>MAX_PART||at+b.length>SIZE)return ack("bad","");
                if(at==got){RandomAccessFile w=new RandomAccessFile(p,"rw");try{w.seek(at);w.write(b);}finally{w.close();}got+=b.length;}
                return ack("recv",",\"got\":"+got);}
            if(act.equals("end")){
                if(got!=SIZE)return ack("recv",",\"got\":"+got);
                byte[] zip=new byte[SIZE];RandomAccessFile r=new RandomAccessFile(p,"r");try{r.readFully(zip);}finally{r.close();}
                p.delete();   // checked or not, it is not kept: a bad one starts again from 0
                if(!SHA.equals(sha(zip)))return ack("fail",",\"why\":\"sha256\"");
                int n=EnginePackZip.install(zip,EngineSamplePack.folder(f));ready=true;gen++;
                return ack("done",",\"n\":"+n);}
            if(act.equals("cancel")){p.delete();return ack("idle",",\"have\":"+(installed()?1:0)+",\"got\":0");}
        }catch(IOException|RuntimeException e){return ack("fail",",\"why\":"+quote(String.valueOf(e.getMessage())));}
        return ack("bad","");
    }
    static String sha(byte[] b){
        try{StringBuilder s=new StringBuilder();for(byte v:java.security.MessageDigest.getInstance("SHA-256").digest(b)){s.append(Character.forDigit((v>>4)&15,16));s.append(Character.forDigit(v&15,16));}return s.toString();}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static String quote(String s){StringBuilder b=new StringBuilder();MediaLine.json(b,s.length()>80?s.substring(0,80):s);return b.toString();}
}
