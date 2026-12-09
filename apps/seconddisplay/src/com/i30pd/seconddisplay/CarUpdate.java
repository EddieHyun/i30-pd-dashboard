package com.i30pd.seconddisplay;

import com.veloster.carplayhub.usb.UsbBundle;
import com.veloster.vehicle.BtUpdate;
import com.veloster.vehicle.BuildOrder;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** 차 업데이트 (owner 12-09): the phone takes the release's USB update bundle (i30-usb-update.zip: the signed manifest and the
 *  dashboard APK, checked against the release's size and sha256 as the PC installer does) and hands it to the car over the
 *  outlet's Bluetooth link in numbered parts (BtUpdate has the protocol and the car's half; the car checks the signature).
 *  Before anything is sent the phone checks the bundle itself (extract: the manifest's signature with the update key, the
 *  dashboard in it, the APK's size and sha256) and asks the car's own rule whether this build may go onto the car's
 *  (refuse: BuildOrder): a wrong file costs a tap, not the minutes of sending it.
 *  While it sends, the car's state lines go on: at most `win` parts in flight, halved when a state line is late (GAP_BAD),
 *  grown again after 16 good answers. Speed, the time left and the line gaps are kept for the screen and the logs.
 *  Plain Java: host-tested (BtUpdateTest, the round trip against the car's BtUpdate). */
final class CarUpdate {
    static final String API="https://api.github.com/repos/sung9155/i30-pd-dashboard/releases/",
        DL="https://github.com/sung9155/i30-pd-dashboard/releases/download/",DASH="dashboard-i30pd-platform.apk",ZIP="i30-usb-update.zip";
    static final int PART=6144,WIN=4,WIN_MAX=16;static final long GAP_BAD=400,PROBE=1<<20;

    /** A release (정식: latest, 테스트: tag test): its name, the dashboard APK's sha256, the bundle's address, size and sha256. */
    static final class Rel{String title,apkSha,zipUrl,zipSha,name;long zipSize,built;
        /** name, built: the build name from the kept bundle's manifest and its APK's commit time (null, 0 until fetched). One
         *  line per field, for prefs (six lines: kept by a phone app before 0.20, no commit time). */
        String save(){return title+"\n"+apkSha+"\n"+zipUrl+"\n"+zipSha+"\n"+zipSize+"\n"+(name==null?"":name)+"\n"+built;}
        static Rel load(String s){if(s==null)return null;String[] f=s.split("\n",-1);if(f.length!=6&&f.length!=7)return null;
            Rel r=new Rel();r.title=f[0];r.apkSha=f[1];r.zipUrl=f[2];r.zipSha=f[3];r.name=f[5].trim().isEmpty()?null:f[5].trim();   // prefs XML may pad an empty last line
            try{r.zipSize=Long.parseLong(f[4]);if(f.length==7)r.built=Long.parseLong(f[6].trim());}catch(NumberFormatException e){return null;}
            return r.apkSha.matches("[0-9a-f]{64}")&&r.zipSha.matches("[0-9a-f]{64}")&&r.zipUrl.startsWith(DL)?r:null;}}
    static Rel parse(String json,boolean test){
        if(json==null)return null;Rel r=new Rel();
        int d=json.indexOf("\""+DASH+"\""),z=json.indexOf("\""+ZIP+"\"");if(d<0||z<0)return null;
        r.apkSha=digest(json,d);r.zipSha=digest(json,z);r.zipUrl=after(json,z,"browser_download_url");
        try{r.zipSize=Long.parseLong(json.substring(z).replaceFirst("(?s)^.*?\"size\"\\s*:\\s*(\\d+).*$","$1"));}catch(NumberFormatException e){return null;}
        String tag=after(json,0,"tag_name"),up=after(json,d,"updated_at");
        r.title=test?"테스트 · "+(up==null?"":up.substring(0,Math.min(10,up.length()))):tag;
        if(r.apkSha==null||r.zipSha==null||r.zipUrl==null||r.title==null||!r.zipUrl.startsWith(DL))return null;   // only a file of this repository's releases
        return r;
    }
    private static String digest(String j,int from){String s=after(j,from,"digest");return s!=null&&s.matches("sha256:[0-9a-f]{64}")?s.substring(7):null;}
    private static String after(String j,int from,String key){java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+key+"\"\\s*:\\s*\"([^\"]*)\"").matcher(j);return m.find(from)?m.group(1):null;}
    /** A new build for this car: the release's APK is not the one installed (the car's sha256 known) and, once its name is
     *  known (the bundle kept), not an older build than the car's (BuildOrder: the car refuses those). */
    static boolean newer(String relSha,String relName,long relBuilt,String carSha,String carName,long carBuilt){
        if(relSha==null||carSha==null||carSha.equals(relSha))return false;
        return relName==null||!relName.equals(carName)&&BuildOrder.order(carName,carBuilt,relName,relBuilt)>=0;}

    /** What goes to the car: the signed manifest, its signature, the dashboard APK out of the bundle; the dashboard's build
     *  as the manifest names it (name, code) and its commit time out of the APK (built, 0: a build before 12-09). */
    static final class Bundle{byte[] man,sig;File apk;String sha,name,changes;long size,built;int code;}   // changes: the APK's own 업데이트 내역 (Changes), null before it
    /** Why this bundle does not go to this car, in a few words, or null: it may (the car's own rule, BuildOrder.refuse, on
     *  what the car said of itself: app, code, built). */
    static String refuse(Map<String,String> car,Bundle b){
        if(car==null||car.get("app")==null)return "차에서 받을 수 없음";   // a dashboard without 폰으로 차 앱 업데이트 says nothing of itself
        if(b.sha.equals(car.get("apk")))return "이미 같은 버전 "+b.name;
        return BuildOrder.refuse(car.get("app"),(int)num(car,"code"),num(car,"built"),b.name,b.code,b.built);
    }
    /** A release bundle (i30-usb-update.zip) rather than an APK. */
    static boolean isBundle(File f){try{java.util.zip.ZipFile z=new java.util.zip.ZipFile(f);try{return z.getEntry("i30-update/manifest.txt")!=null;}finally{z.close();}}catch(IOException e){return false;}}
    /** The bundle's dashboard out of the zip, checked: manifest.txt signed with the update key (key: UsbUpdateKey's, the car's
     *  check), the dashboard named in it, the APK of that size and sha256. Throws with the reason the screen shows. */
    static Bundle extract(File zip,File dir,java.security.PublicKey key)throws IOException{
        Bundle b=new Bundle();dir.mkdirs();b.apk=new File(dir,"dashboard.apk");String file=null;
        java.util.zip.ZipFile z=new java.util.zip.ZipFile(zip);
        try{if(z.getEntry("i30-update/manifest.txt")==null||z.getEntry("i30-update/manifest.sig")==null)throw new IOException("서명 정보 없음");
            b.man=read(z,"i30-update/manifest.txt",2048);b.sig=read(z,"i30-update/manifest.sig",512);
            UsbBundle u;try{u=UsbBundle.verify(b.man,b.sig,key);}catch(Exception e){throw new IOException("서명 확인 실패");}
            for(UsbBundle.App d:u.apps)if(d.packageName.equals(UsbBundle.DASHBOARD)){b.size=d.bytes;b.sha=d.sha256;file=d.file;b.name=d.name;b.code=d.version;}
            if(file==null)throw new IOException("업데이트 파일에 계기판 없음");
            java.util.zip.ZipEntry e=z.getEntry("i30-update/"+file);if(e==null)throw new IOException("업데이트 파일에 계기판 없음");
            InputStream in=z.getInputStream(e);FileOutputStream o=new FileOutputStream(b.apk);
            try{byte[] buf=new byte[65536];int n;long got=0;while((n=in.read(buf))>0){got+=n;if(got>b.size)throw new IOException("업데이트 파일 손상");o.write(buf,0,n);}}finally{in.close();o.close();}}
        finally{z.close();}
        if(b.apk.length()!=b.size||!BtUpdate.sha256(b.apk).equals(b.sha)){b.apk.delete();throw new IOException("업데이트 파일 손상");}
        b.built=BuildOrder.built(b.apk);b.changes=com.veloster.vehicle.Changes.fromApk(b.apk);
        return b;
    }
    private static byte[] read(java.util.zip.ZipFile z,String name,int max)throws IOException{
        java.util.zip.ZipEntry e=z.getEntry(name);if(e==null)throw new IOException("업데이트 파일에 "+name+" 없음");
        InputStream in=z.getInputStream(e);java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();
        try{byte[] b=new byte[1024];int n;while((n=in.read(b))>0){o.write(b,0,n);if(o.size()>max)throw new IOException("업데이트 파일 손상");}}finally{in.close();}
        return o.toByteArray();
    }

    // ---- the link ----
    interface Link{void send(String line)throws IOException;}
    interface Log{void i(String s);}
    /** The car refused (its reason, for the screen). */
    static final class Refused extends IOException{Refused(String w){super(w);}}
    private final LinkedBlockingQueue<Map<String,String>> in=new LinkedBlockingQueue<Map<String,String>>();
    final Log log;CarUpdate(Log l){log=l;}
    /** An {"up":..} line from the car (MainActivity.handle, the reader thread): the fields. */
    void line(Map<String,String> f){if(running)in.add(new HashMap<String,String>(f));}
    /** A state line came (reader thread): its gap since the last one, while sending. */
    void stateLine(long now){long l=lastState;lastState=now;if(running&&l>0){long g=now-l;gapMax=Math.max(gapMax,g);gapSum+=g;gapN++;if(g>300)gapLate++;}}
    private volatile long lastState;

    // ---- for the screen (read on the UI thread) ----
    volatile boolean running,stop;volatile String phase="";volatile long have,size;volatile double kbs;volatile int win;
    volatile long gapMax,gapSum,gapN,gapLate;
    /** Seconds left at the current speed; -1 not known. */
    long eta(){double k=kbs;return k>0?(long)((size-have)/1024.0/k):-1;}
    String gaps(){return gapN==0?"—":String.format(Locale.US,"%d / %d ms",gapSum/gapN,gapMax);}

    /** Sends the bundle (from where the car has it) and waits for the car's checks. The car's last answer: park, ask, …; a
     *  refusal throws Refused. Blocks: its own thread. */
    String send(Link k,Bundle b,final long timeoutMs)throws IOException,InterruptedException{
        start("보내는 중",b.size);
        try{in.clear();
            k.send("{\"cmd\":\"up\",\"a\":\"begin\",\"sha\":\""+b.sha+"\",\"size\":"+b.size
                +(b.man==null?"":",\"man\":\""+BtUpdate.b64(b.man,0,b.man.length)+"\",\"sig\":\""+BtUpdate.b64(b.sig,0,b.sig.length)+"\"")+"}");
            // begin never answers "done" (from done it starts over): one is an earlier install's result still on its way
            // (CarOutlet.replies), not this answer. Taken as it, send returned "done" for a file the car was refusing.
            Map<String,String> r;do r=answer(30000);while("done".equals(r.get("up")));String up=r.get("up");
            if(!up.equals("recv"))return up;   // checked or installing already: where it stands
            long from=num(r,"have");if(from>0)log.i("BTUP resume at "+from+" of "+b.size);
            final RandomAccessFile f=new RandomAccessFile(b.apk,"r");
            try{pump(k,"part",from,b.size,new Src(){public byte[] at(long o,int n)throws IOException{byte[] d=new byte[n];f.seek(o);f.readFully(d);return d;}},"recv");}
            finally{f.close();}
            note(k,String.format(Locale.US,"sent %d KB from %d, %.1f KB/s at the end, win %d, state gaps avg/max %s, late>300ms %d",(b.size-from)/1024,from,kbs,win,gaps(),gapLate));
            phase="차에서 확인 중";k.send("{\"cmd\":\"up\",\"a\":\"end\",\"sha\":\""+b.sha+"\"}");
            for(long until=System.currentTimeMillis()+timeoutMs;;){Map<String,String> a=answer(Math.max(1,until-System.currentTimeMillis()));
                if(!"check".equals(a.get("up"))&&!"recv".equals(a.get("up")))return a.get("up");}
        }finally{done();}
    }
    /** 속도 측정: 1 MB to the car and 1 MB back, as KB/s each way; the line gaps meanwhile. Also into the car's log. */
    String probe(Link k)throws IOException,InterruptedException{
        start("속도 측정 · 보내기",PROBE);
        try{in.clear();final byte[] junk=new byte[PART];new java.util.Random(1).nextBytes(junk);
            long t0=System.currentTimeMillis();
            pump(k,"probe",0,PROBE,new Src(){public byte[] at(long o,int n){return n==junk.length?junk:java.util.Arrays.copyOf(junk,n);}},"probe");
            long up=System.currentTimeMillis()-t0;phase="속도 측정 · 받기";have=0;
            t0=System.currentTimeMillis();long got=0,next=0;int fly=0;
            while(got<PROBE){
                while(fly<WIN&&next<PROBE){int n=(int)Math.min(PART,PROBE-next);k.send("{\"cmd\":\"up\",\"a\":\"echo\",\"o\":"+next+",\"n\":"+n+",\"t\":"+PROBE+"}");next+=n;fly++;}
                Map<String,String> r=answer(15000);if(!"echo".equals(r.get("up")))continue;
                byte[] d=BtUpdate.unb64(r.get("d"));fly--;if(d!=null)got+=d.length;have=got;speed(got);}
            long down=System.currentTimeMillis()-t0;
            String s=String.format(Locale.US,"1 MB up %d KB/s (%.1f s), down %d KB/s (%.1f s), state gaps avg/max %s, late>300ms %d",
                PROBE/1024*1000/Math.max(1,up),up/1000.0,PROBE/1024*1000/Math.max(1,down),down/1000.0,gaps(),gapLate);
            log.i("BTUP probe "+s);note(k,s);
            return String.format(Locale.US,"↑%d ↓%d KB/s",PROBE/1024*1000/Math.max(1,up),PROBE/1024*1000/Math.max(1,down));
        }finally{done();}
    }
    void note(Link k,String s){try{k.send("{\"cmd\":\"up\",\"a\":\"note\",\"s\":\""+s.replace("\"","'").replace("\\","/")+"\"}");}catch(IOException e){/* gone */}}

    interface Src{byte[] at(long o,int n)throws IOException;}
    private long mark,markB,t0;
    private void start(String p,long n){running=true;phase=p;have=0;size=n;kbs=0;win=WIN;gapMax=gapSum=gapN=gapLate=0;t0=mark=System.currentTimeMillis();markB=0;}
    private void done(){running=false;}
    private void speed(long acked){long now=System.currentTimeMillis();
        if(now-mark>=2000){kbs=(acked-markB)/1024.0*1000/(now-mark);mark=now;markB=acked;}
        else if(kbs==0&&now-t0>=500)kbs=acked/1024.0*1000/(now-t0);}
    /** The parts from..size, at most win in flight; each answered by the car's have (its file length). An answer that is not
     *  the part's end (a part lost or out of order) sends again from the car's have once those in flight are answered. */
    private void pump(Link k,String a,long from,long total,Src src,String ack)throws IOException,InterruptedException{
        long next=from,acked=from;ArrayDeque<Long> ends=new ArrayDeque<Long>();boolean resync=false;int good=0;long logAt=System.currentTimeMillis();
        have=from;markB=from;
        while(acked<total){
            while(!resync&&next<total&&ends.size()<win){
                long g=System.currentTimeMillis()-lastState;
                if(!ends.isEmpty()&&lastState>0&&g>GAP_BAD&&g<5000){win=Math.max(1,win/2);good=0;break;}   // a state line is late: fewer parts in the air
                int n=(int)Math.min(PART,total-next);byte[] d=src.at(next,n);
                k.send("{\"cmd\":\"up\",\"a\":\""+a+"\",\"o\":"+next+",\"n\":"+n+(a.equals("probe")?",\"t\":"+total:"")+",\"d\":\""+BtUpdate.b64(d,0,n)+"\"}");
                ends.add(next+n);next+=n;}
            Map<String,String> r=answer(15000);
            if(!ack.equals(r.get("up")))continue;
            long h=num(r,"have");Long e=ends.poll();
            if(e==null||h!=e)resync=true;
            acked=h;have=h;
            if(resync&&ends.isEmpty()){next=acked;resync=false;}
            if(++good>=16&&win<WIN_MAX){win++;good=0;}
            speed(acked);
            long now=System.currentTimeMillis();
            if(now-logAt>=5000){logAt=now;log.i(String.format(Locale.US,"BTUP %s %d/%d kbs=%.1f win=%d gaps=%s late=%d",a,acked,total,kbs,win,gaps(),gapLate));}
        }
        long ms=Math.max(1,System.currentTimeMillis()-t0);
        log.i(String.format(Locale.US,"BTUP %s done %d B in %d ms = %d KB/s, win=%d, state gaps avg/max %s, late>300ms %d",a,total-from,ms,(total-from)/1024*1000/ms,win,gaps(),gapLate));
    }
    /** The car's next answer; a refusal throws, none in time throws (the link is gone or the car stopped reading). */
    private Map<String,String> answer(long ms)throws IOException,InterruptedException{
        Map<String,String> r=in.poll(ms,TimeUnit.MILLISECONDS);
        if(r==null)throw new IOException("응답 없음");
        if("fail".equals(r.get("up")))throw new Refused(r.get("why")==null?"거절":r.get("why"));
        return r;
    }
    static long num(Map<String,String> r,String k){try{return Long.parseLong(r.get(k));}catch(RuntimeException e){return 0;}}
}
