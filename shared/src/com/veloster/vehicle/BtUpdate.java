package com.veloster.vehicle;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 폰으로 차 앱 업데이트 (owner 12-09): the head unit's half of the transfer over the outlet's line link (CarBtOut ↔ the phone).
 *  Plain Java, host-tested (BtUpdateTest); the checks and the install itself are the car's (BtInstall, Check).
 *
 *  The phone sends the USB update bundle's signed manifest.txt / manifest.sig (docs/USB_UPDATE.md: the update key, not the
 *  public platform key, is what makes a file ours) and then the dashboard APK in numbered parts, one command line each:
 *  <pre>
 *  {"cmd":"up","a":"begin","sha":"&lt;apk sha256&gt;","size":N,"man":"&lt;b64&gt;","sig":"&lt;b64&gt;"}  → {"up":"recv","have":X}: resume from X
 *    (no man / sig: an APK picked from the phone's files; the car then checks package, certificate and version alone)
 *  {"cmd":"up","a":"part","o":OFFSET,"n":LEN,"d":"&lt;b64&gt;"}  → {"up":"recv","have":X} (X ≠ OFFSET+LEN: the phone goes back to X)
 *  {"cmd":"up","a":"end","sha":"&lt;apk sha256&gt;"}  → {"up":"check"}, later {"up":"park"} or {"up":"fail","why":..} (CarOutlet.replies)
 *  {"cmd":"up","a":"ask"} → the state; {"cmd":"up","a":"cancel"} → gone, {"up":"idle"}
 *  {"cmd":"up","a":"probe","o":..,"n":..,"t":TOTAL,"d":..} → {"up":"probe","have":X}: the speed test, nothing kept
 *  {"cmd":"up","a":"echo","o":..,"n":..} → {"up":"echo","o":..,"d":..}: the speed test back to the phone
 *  </pre>
 *  States: idle, recv (have), check (sha256 and signatures), park (checked, waits for 정차), ask (the car's screen asks),
 *  install, done (name), fail (why). The state (with this app's name, versionCode, APK sha256 and commit time: app, code,
 *  apk, built; its newest 업데이트 내역: news) goes to every client when it
 *  connects (CarOutlet.stream), so a result made before a restart (the install ends this process) reaches the phone. */
public final class BtUpdate {
    private BtUpdate(){}
    /** The car's checks (BtInstall). first: the signed manifest names this sha and size as a dashboard newer than the one
     *  installed (BuildOrder, by the names) and signed as it is (before any part comes); full: the received APK as well (its
     *  sha256, signer, package, version, and newer by its commit time). Each throws with the reason the phone shows. free: bytes free where the parts go. */
    public interface Check{void first(File dir,String sha,long size)throws Exception;String full(File dir)throws Exception;long free(File dir);}
    public static final String MAN="manifest.txt",SIG="manifest.sig",PART="apk.part",META="meta.txt",RESULT="result.txt";
    /** A part is at most this (raw bytes): its line, base64, stays under CarOutlet.readLine's 16 KB. */
    public static final int MAX_PART=8192;
    static File dir;static Check check;
    static String state="idle",why="",name="";static long size,have;static String sha;
    /** This app as installed (BtInstall): versionName, versionCode, APK sha256 (null until hashed), its commit time
     *  (BuildOrder.built: 0 for a build before 12-09 or until read). */
    public static volatile String appName="",appSha;public static volatile int appCode;public static volatile long appBuilt;
    /** This app's newest 업데이트 내역 (the top [car ..] of its own changes.txt, null: none or not read yet): the phone lists a
     *  kept build's 업데이트 내역 above it (owner 12-10). */
    public static volatile String appNews;
    private static long probeHave,probeT0,partT0,echoT0;

    /** The car side starts it once a process: where the parts go, the checks, and a result left by the last process. */
    public static synchronized void init(File d,Check c){
        dir=d;check=c;d.mkdirs();
        String[] r=read(new File(d,RESULT));
        if(r!=null&&r.length>=2){state=r[0];if(state.equals("done"))name=r[1];else why=r[1];return;}
        String[] m=read(new File(d,META));File p=new File(d,PART);
        if(m!=null&&m.length==2&&p.isFile()){sha=m[0];try{size=Long.parseLong(m[1]);}catch(NumberFormatException e){size=0;}have=p.length();state="recv";}
        else if(new File(d,"dashboard.apk").isFile())clear();   // a check or an install cut short: the phone sends it again
    }
    /** The line every client gets when it connects, and the answer to ask. */
    public static synchronized String status(){
        StringBuilder b=new StringBuilder("{\"up\":\"").append(state).append('"');
        if(state.equals("recv"))b.append(",\"have\":").append(have).append(",\"size\":").append(size).append(",\"sha\":\"").append(sha).append('"');
        if(state.equals("fail"))b.append(",\"why\":").append(q(why));
        if(state.equals("done")||state.equals("park")||state.equals("ask")||state.equals("install"))b.append(",\"name\":").append(q(name));
        b.append(",\"app\":").append(q(appName)).append(",\"code\":").append(appCode);
        if(appSha!=null)b.append(",\"apk\":\"").append(appSha).append('"');
        if(appBuilt>0)b.append(",\"built\":").append(appBuilt);
        if(appNews!=null)b.append(",\"news\":").append(q(appNews));
        return b.append('}').toString();
    }
    private static String q(String s){StringBuilder b=new StringBuilder("\"");for(char c:(s==null?"":s).toCharArray()){if(c=='"'||c=='\\')b.append('\\');if(c>=0x20)b.append(c);}return b.append('"').toString();}

    private static final Pattern A=Pattern.compile("\"a\"\\s*:\\s*\"(\\w+)\"");
    static String str(String l,String k){Matcher m=Pattern.compile("\""+k+"\"\\s*:\\s*\"([^\"]*)\"").matcher(l);return m.find()?m.group(1):null;}
    static long num(String l,String k){Matcher m=Pattern.compile("\""+k+"\"\\s*:\\s*(-?\\d{1,12})").matcher(l);return m.find()?Long.parseLong(m.group(1)):-1;}

    /** One {"cmd":"up",..} line (CarOutlet.command, the client's reader thread) and its answer. */
    public static synchronized String command(String l){
        Matcher m=A.matcher(l);if(!m.find())return null;String a=m.group(1);
        if(dir==null)return "{\"up\":\"fail\",\"why\":\"차에서 받을 수 없음\"}";
        try{
            if(a.equals("ask"))return status();
            if(a.equals("cancel")){if(!busy())clear();return status();}
            if(a.equals("probe"))return probe(l);
            if(a.equals("note")){String t=str(l,"s");if(t!=null)log("phone: "+(t.length()>300?t.substring(0,300):t));return null;}   // the phone's own numbers (speed, line gaps) into this log
            if(a.equals("echo")){long o=num(l,"o"),n=Math.min(num(l,"n"),MAX_PART),t=num(l,"t");if(o<0||n<=0)return null;
                long now=System.currentTimeMillis();if(o==0)echoT0=now;
                if(t>0&&o+n>=t){long ms=Math.max(1,now-echoT0);log("probe down "+t/1024+" KB asked in "+ms+" ms (sent: the phone times it)");}
                byte[] d=new byte[(int)n];for(int i=0;i<d.length;i++)d[i]=(byte)(o+i);return "{\"up\":\"echo\",\"o\":"+o+",\"d\":\""+b64(d,0,d.length)+"\"}";}
            if(a.equals("begin"))return begin(l);
            if(a.equals("part"))return part(l);
            if(a.equals("end"))return end(l);
        }catch(Exception e){fail(e.getMessage()==null?e.toString():e.getMessage());return status();}
        return null;
    }
    static boolean busy(){return state.equals("check")||state.equals("install");}

    private static String begin(String l)throws Exception{
        String s=str(l,"sha");long n=num(l,"size");
        if(s==null||!s.matches("[0-9a-f]{64}")||n<=0||n>64L*1024*1024)throw new IOException("잘못된 요청");
        if(busy()||s.equals(sha)&&(state.equals("park")||state.equals("ask")))return status();   // the same file again: where it stands
        if(s.equals(sha)&&state.equals("recv")&&n==size){log("resume at "+have+" of "+size);return recv();}
        clear();
        String m=str(l,"man"),g=str(l,"sig");
        byte[] man=unb64(m),sig=unb64(g);   // the release bundle's signed manifest, always (owner 12-09: no APK without it)
        if(man==null||sig==null||man.length==0||sig.length==0)throw new IOException("서명 정보 없음 · 업데이트 zip 파일만 가능");
        if(man.length>2048||sig.length>512)throw new IOException("잘못된 요청");
        write(new File(dir,MAN),man);write(new File(dir,SIG),sig);
        if(check.free(dir)<2*n+(8L<<20))throw new IOException("저장 공간 부족");   // the parts, then the installer's own copy
        check.first(dir,s,n);
        write(new File(dir,META),(s+"\n"+n+"\n").getBytes("US-ASCII"));new File(dir,PART).delete();
        sha=s;size=n;have=0;state="recv";partT0=System.currentTimeMillis();log("begin "+n+" B");
        return recv();
    }
    private static String recv(){return "{\"up\":\"recv\",\"have\":"+have+",\"size\":"+size+"}";}
    private static String part(String l)throws Exception{
        if(!state.equals("recv"))return status();
        long o=num(l,"o"),n=num(l,"n");
        if(o!=have)return recv();   // a part again or one after a lost one: the phone goes on from have
        byte[] d=unb64(str(l,"d"));
        if(d==null||d.length!=n||n<=0||n>MAX_PART||have+n>size)throw new IOException("데이터 손상 "+o);
        FileOutputStream f=new FileOutputStream(new File(dir,PART),true);try{f.write(d);}finally{f.close();}
        have+=n;return recv();
    }
    private static String end(String l)throws Exception{
        if(!state.equals("recv"))return status();
        if(have!=size)return recv();
        if(!sha.equals(str(l,"sha")))throw new IOException("sha256 다름");
        state="check";final long took=System.currentTimeMillis()-partT0;
        log("got "+size+" B in "+took+" ms"+(took>0?" = "+size*1000/1024/took+" KB/s":""));
        new Thread("bt-update-check"){public void run(){checkAll();}}.start();   // seconds on the head unit: not on the link's reader
        return status();
    }
    static void checkAll(){
        String out;
        try{File p=new File(dir,PART);
            if(!sha256(p).equals(sha))throw new IOException("sha256 다름");
            File apk=new File(dir,"dashboard.apk");apk.delete();if(!p.renameTo(apk))throw new IOException("저장 실패");
            String n=check.full(dir);
            synchronized(BtUpdate.class){name=n;state="park";}log("checked: "+n);}
        catch(Exception e){fail(e.getMessage()==null?e.toString():e.getMessage());}
        out=status();CarOutlet.reply(out);
    }
    /** The car: parked (park → ask: the screen asks), moving again before the answer (ask → park), or what came of it. */
    public static synchronized void to(String st){state=st;}
    public static synchronized String state(){return state;}
    public static synchronized String name(){return name;}
    /** The install ended (the process lived through it) or failed: kept for the next connection, the files gone. */
    public static synchronized void result(boolean ok,String text){
        clear();state=ok?"done":"fail";if(ok)name=text;else why=text;
        try{write(new File(dir,RESULT),(state+"\n"+text.replace('\n',' ')+"\n").getBytes("UTF-8"));}catch(IOException e){/* the state in memory still goes */}
        log((ok?"done ":"fail ")+text);CarOutlet.reply(status());
    }
    static synchronized void fail(String w){clear();state="fail";why=w;log("refused: "+w);
        try{write(new File(dir,RESULT),("fail\n"+w.replace('\n',' ')+"\n").getBytes("UTF-8"));}catch(IOException e){/* in memory */}}
    /** The pending install ("name" or "name\nsha256" since 12-16) against what runs now: null when it is that build,
     *  else why not. The sha256 is checked when both are known (from upstream 61c961de's verifyRestart, the idea only). */
    public static String installed(String want,String name,String sha){
        String[] w=want.split("\n");
        if(!w[0].equals(name))return "설치 안 됨 · "+name;
        if(w.length>1&&sha!=null&&!w[1].equalsIgnoreCase(sha))return "설치 확인 실패 · 다른 파일";
        return null;
    }
    /** Everything received goes (the result too: a new transfer starts clean). */
    static void clear(){File[] fs=dir.listFiles();if(fs!=null)for(File f:fs)f.delete();state="idle";sha=null;size=have=0;why="";name="";}

    private static String probe(String l)throws IOException{
        long o=num(l,"o"),n=num(l,"n"),t=num(l,"t");
        if(o==0){probeHave=0;probeT0=System.currentTimeMillis();}
        if(o!=probeHave)return "{\"up\":\"probe\",\"have\":"+probeHave+"}";
        byte[] d=unb64(str(l,"d"));if(d==null||d.length!=n||n>MAX_PART)throw new IOException("데이터 손상 "+o);
        probeHave+=n;
        if(probeHave==t){long ms=Math.max(1,System.currentTimeMillis()-probeT0);log("probe up "+t/1024+" KB in "+ms+" ms = "+t*1000/1024/ms+" KB/s");}
        return "{\"up\":\"probe\",\"have\":"+probeHave+"}";
    }
    /** Where the BTUP lines go (BtInstall: logcat VehicleDash); the host: standard out. */
    public interface Log{void i(String s);}
    public static volatile Log out=new Log(){public void i(String s){System.out.println(s);}};
    static void log(String s){out.i("BTUP "+s);}

    // ---- small helpers (API 17 and the host: no java.util.Base64) ----
    static void write(File f,byte[] b)throws IOException{FileOutputStream o=new FileOutputStream(f);try{o.write(b);}finally{o.close();}}
    static String[] read(File f){if(!f.isFile()||f.length()>4096)return null;
        try{byte[] b=new byte[(int)f.length()];java.io.FileInputStream i=new java.io.FileInputStream(f);try{int n=0;while(n<b.length){int k=i.read(b,n,b.length-n);if(k<0)break;n+=k;}}finally{i.close();}
            return new String(b,"UTF-8").trim().split("\n");}catch(IOException e){return null;}}
    public static String sha256(File f)throws IOException{
        try{java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256");java.io.InputStream in=new java.io.FileInputStream(f);
            try{byte[] b=new byte[65536];int n;while((n=in.read(b))>0)d.update(b,0,n);}finally{in.close();}
            StringBuilder s=new StringBuilder();for(byte x:d.digest())s.append(String.format(Locale.US,"%02x",x&255));return s.toString();}
        catch(java.security.NoSuchAlgorithmException e){throw new IOException(e.toString());}
    }
    private static final char[] B="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
    public static String b64(byte[] d,int off,int len){
        StringBuilder s=new StringBuilder((len+2)/3*4);
        for(int i=off;i<off+len;i+=3){int r=off+len-i,v=(d[i]&255)<<16|(r>1?(d[i+1]&255)<<8:0)|(r>2?d[i+2]&255:0);
            s.append(B[v>>18&63]).append(B[v>>12&63]).append(r>1?B[v>>6&63]:'=').append(r>2?B[v&63]:'=');}
        return s.toString();
    }
    /** null when not base64. */
    public static byte[] unb64(String s){
        if(s==null||s.length()%4!=0)return null;
        int pad=s.endsWith("==")?2:s.endsWith("=")?1:0;byte[] o=new byte[s.length()/4*3-pad];int k=0;
        for(int i=0;i<s.length();i+=4){int v=0;
            for(int j=0;j<4;j++){char c=s.charAt(i+j);int x=c>='A'&&c<='Z'?c-'A':c>='a'&&c<='z'?c-'a'+26:c>='0'&&c<='9'?c-'0'+52:c=='+'?62:c=='/'?63:c=='='&&i+j>=s.length()-pad?0:-1;
                if(x<0)return null;v=v<<6|x;}
            for(int j=0;j<3&&k<o.length;j++)o[k++]=(byte)(v>>16-8*j);}
        return o;
    }
}
