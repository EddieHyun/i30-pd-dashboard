package com.i30pd.seconddisplay;

import com.veloster.carplayhub.usb.UsbBundle;
import com.veloster.vehicle.BtUpdate;
import com.veloster.vehicle.CarOutlet;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.List;

/** 폰으로 차 앱 업데이트: the phone's sender (CarUpdate) against the car's receiver (BtUpdate) through the outlet's command path,
 *  with the car's checks done as BtInstall does them (UsbBundle: the signed manifest, the newer rule, the APK's signer).
 *  Base64, parts in order, a cut link resumed from what the car has, the end sha256, a manifest signed with another key, a
 *  lower versionCode, an APK signed by someone else, too little space, the speed test, and the release info. */
public final class BtUpdateTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static KeyPair kp,other;static File carDir;
    static int installed=6;static String installedName="v1.29.5",signer;static long free=Long.MAX_VALUE;
    static final List<String> logs=new ArrayList<String>();

    /** The car's checks, as BtInstall makes them (no PackageManager on the host: installed is a field). */
    static final BtUpdate.Check CAR=new BtUpdate.Check(){
        UsbBundle.App app(File dir)throws Exception{
            UsbBundle b=UsbBundle.verify(Files.readAllBytes(new File(dir,"manifest.txt").toPath()),Files.readAllBytes(new File(dir,"manifest.sig").toPath()),kp.getPublic());
            b.checkDevice("pd_kr",17);UsbBundle.App d=b.apps.get(0);
            if(!UsbBundle.newer(d,installed,installedName))throw new IOException(d.version<installed?"낮은 판":"이미 같은 판 "+d.name);
            UsbBundle.require(b.signer.equals(signer),"the installed app is signed differently");
            return d;}
        public void first(File dir,String sha,long size)throws Exception{if(!new File(dir,"manifest.txt").isFile())return;UsbBundle.App d=app(dir);if(!d.sha256.equals(sha)||d.bytes!=size)throw new IOException("서명 목록과 다른 파일");}
        public String full(File dir)throws Exception{
            if(!new File(dir,"manifest.txt").isFile()){   // a picked APK: BtInstall.bareCheck's signer rule (package and version need PackageManager)
                if(!UsbBundle.apkSigner(new File(dir,"dashboard.apk")).equals(signer))throw new IOException("서명 다름");return "file";}
            UsbBundle.App d=app(dir);
            UsbBundle b=UsbBundle.verify(Files.readAllBytes(new File(dir,"manifest.txt").toPath()),Files.readAllBytes(new File(dir,"manifest.sig").toPath()),kp.getPublic());
            b.checkApk(new File(dir,"dashboard.apk"),d);return d.name;}
        public long free(File dir){return free;}
    };

    /** The link: each command line to the car's outlet path, its answer (and later ones from CarOutlet.replies) back. cut: the
     *  link fails after that many lines. */
    static final class Wire implements CarUpdate.Link{
        final CarUpdate phone;int left;final Frame f=new Frame();Thread pump;volatile boolean on=true;
        Wire(CarUpdate p,int cut){phone=p;left=cut;
            pump=new Thread(){public void run(){while(on){String r=CarOutlet.replies.poll();if(r!=null)back(r);else try{Thread.sleep(5);}catch(InterruptedException e){return;}}}};pump.setDaemon(true);pump.start();}
        synchronized void back(String l){f.feed(l);if(f.kind==Frame.UP)phone.line(f.fields);}
        public void send(String line)throws IOException{
            if(left--==0)throw new IOException("link cut");
            phone.stateLine(System.currentTimeMillis());   // state lines keep coming meanwhile
            String r=CarOutlet.command(line);if(r!=null)back(r);}
    }

    static byte[] sign(java.security.PrivateKey k,byte[] d)throws Exception{Signature s=Signature.getInstance("SHA256withRSA");s.initSign(k);s.update(d);return s.sign();}
    static File signedApk(File dir,String alias,String pass)throws Exception{
        File jar=new File(dir,alias+".apk");
        java.util.jar.JarOutputStream o=new java.util.jar.JarOutputStream(new java.io.FileOutputStream(jar));
        java.util.Random r=new java.util.Random(3);byte[] dex=new byte[100000];r.nextBytes(dex);   // ~17 parts: not a multiple of PART
        o.putNextEntry(new java.util.zip.ZipEntry("AndroidManifest.xml"));o.write("<manifest/>".getBytes("UTF-8"));o.closeEntry();
        o.putNextEntry(new java.util.zip.ZipEntry("classes.dex"));o.write(dex);o.closeEntry();o.close();
        String bin=System.getProperty("java.home")+File.separator+"bin"+File.separator;File ks=new File(dir,alias+".jks");
        run(bin+"keytool","-genkeypair","-keystore",ks.getPath(),"-storepass",pass,"-keypass",pass,"-alias",alias,"-keyalg","RSA","-keysize","2048","-dname","CN="+alias,"-validity","3650");
        run(bin+"jarsigner","-keystore",ks.getPath(),"-storepass",pass,"-sigalg","SHA256withRSA","-digestalg","SHA-256",jar.getPath(),alias);
        return jar;
    }
    static void run(String... c)throws Exception{Process p=new ProcessBuilder(c).redirectErrorStream(true).start();byte[] o=p.getInputStream().readAllBytes();check(p.waitFor()==0,String.join(" ",c)+": "+new String(o));}
    static String certSha(File apk)throws Exception{
        try(java.util.jar.JarFile j=new java.util.jar.JarFile(apk,true)){java.util.jar.JarEntry e=j.getJarEntry("classes.dex");j.getInputStream(e).readAllBytes();
            return UsbBundle.hex(java.security.MessageDigest.getInstance("SHA-256").digest(e.getCertificates()[0].getEncoded()));}}
    static CarUpdate.Bundle bundle(File apk,String name,int code,java.security.PrivateKey key,String signerSha)throws Exception{
        CarUpdate.Bundle b=new CarUpdate.Bundle();b.apk=apk;b.size=apk.length();b.sha=BtUpdate.sha256(apk);b.name=name;
        b.man=("I30USB1\nrelease="+name+"\nproduct=pd_kr\nsdk=17\nsigner="+signerSha+"\napp=com.veloster.dashboard,"+code+","+b.size+","+b.sha+",dashboard.apk,"+name+"\n").getBytes("US-ASCII");
        b.sig=sign(key,b.man);return b;
    }
    static String waitState(String want)throws Exception{for(int i=0;i<400;i++){String s=BtUpdate.state();if(s.equals(want))return s;Thread.sleep(10);}return BtUpdate.state();}

    public static void main(String[] a)throws Exception{
        // base64 both ways, every tail length
        java.util.Random r=new java.util.Random(5);
        for(int n=0;n<40;n++){byte[] d=new byte[n];r.nextBytes(d);String e=BtUpdate.b64(d,0,n);
            check(e.equals(java.util.Base64.getEncoder().encodeToString(d)),"b64 "+n);check(java.util.Arrays.equals(BtUpdate.unb64(e),d),"unb64 "+n);}
        check(BtUpdate.unb64("abc")==null&&BtUpdate.unb64("ab!d")==null&&BtUpdate.unb64("a=bc")==null,"not base64: null");

        KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);kp=g.generateKeyPair();other=g.generateKeyPair();
        File tmp=Files.createTempDirectory("btup").toFile(),dir=new File(tmp,"car");carDir=dir;
        File apk=signedApk(tmp,"ours","pass123"),theirs=signedApk(tmp,"theirs","pass456");
        signer=certSha(apk);
        BtUpdate.out=new BtUpdate.Log(){public void i(String s){synchronized(logs){logs.add(s);}}};
        BtUpdate.appName=installedName;BtUpdate.appCode=installed;BtUpdate.appSha="11".repeat(32);
        BtUpdate.init(dir,CAR);
        check(BtUpdate.status().startsWith("{\"up\":\"idle\"")&&BtUpdate.status().contains("\"app\":\"v1.29.5\",\"code\":6,\"apk\":\""+"11".repeat(32)),"status: idle, this app's build: "+BtUpdate.status());

        // 1. a cut link, then the same file again: resumes from what the car has, ends checked
        CarUpdate.Bundle b=bundle(apk,"v1.29.6",6,kp.getPrivate(),signer);
        CarUpdate phone=new CarUpdate(new CarUpdate.Log(){public void i(String s){synchronized(logs){logs.add(s);}}});
        boolean cut=false;try{phone.send(new Wire(phone,8),b,10000);}catch(IOException e){cut=e.getMessage().equals("link cut");}
        check(cut&&BtUpdate.state().equals("recv"),"cut mid-way: "+BtUpdate.state());
        long part=new File(dir,BtUpdate.PART).length();check(part>0&&part<b.size&&part%CarUpdate.PART==0,"the car kept whole parts: "+part);
        BtUpdate.init(dir,CAR);check(BtUpdate.status().contains("\"have\":"+part),"after a restart the car still knows how far: "+BtUpdate.status());
        String end=phone.send(new Wire(phone,-1),b,10000);
        check(end.equals("park")&&BtUpdate.name().equals("v1.29.6"),"checked, waits for 정차: "+end);
        synchronized(logs){check(logs.contains("BTUP resume at "+part+" of "+b.size),"resumed at the car's have: "+logs);}
        check(BtUpdate.sha256(new File(dir,"dashboard.apk")).equals(b.sha),"the car's file is the APK");
        check(BtUpdate.command("{\"cmd\":\"up\",\"a\":\"begin\",\"sha\":\""+b.sha+"\",\"size\":"+b.size+",\"man\":\"\",\"sig\":\"\"}").startsWith("{\"up\":\"park\""),"the same file again: where it stands");
        BtUpdate.to("ask");BtUpdate.to("install");BtUpdate.result(true,"v1.29.6");
        BtUpdate.init(dir,CAR);check(BtUpdate.status().startsWith("{\"up\":\"done\",\"name\":\"v1.29.6\"")&&!new File(dir,"dashboard.apk").exists(),"the result survives a restart, the files go: "+BtUpdate.status());

        // 2. refusals: each reaches the phone with its reason, nothing is left on the car
        String why=refused(phone,bundle(apk,"v1.29.6",6,other.getPrivate(),signer));check(why.contains("signature"),"manifest signed with another key: "+why);
        why=refused(phone,bundle(apk,"v1.29.6",5,kp.getPrivate(),signer));check(why.equals("낮은 판"),"lower versionCode: "+why);
        why=refused(phone,bundle(apk,"v1.29.5",6,kp.getPrivate(),signer));check(why.startsWith("이미 같은 판"),"the same build: "+why);
        why=refused(phone,bundle(apk,"v1.29.6",6,kp.getPrivate(),"ab".repeat(32)));check(why.contains("signed differently"),"another certificate than the installed app's: "+why);
        why=refused(phone,bundle(theirs,"v1.29.6",6,kp.getPrivate(),signer));check(why.contains("APK signer"),"an APK signed by someone else, listed in a good manifest: "+why);
        free=1000;why=refused(phone,b);free=Long.MAX_VALUE;check(why.equals("저장 공간 부족"),"no space: "+why);
        CarUpdate.Bundle bad=bundle(apk,"v1.29.6",6,kp.getPrivate(),signer);bad.sha="00".repeat(32);
        why=refused(phone,bad);check(why.equals("서명 목록과 다른 파일"),"a file the manifest does not name: "+why);

        // 2b. a file picked on the phone (no manifest): our certificate goes through, another one is refused on the car
        BtUpdate.command("{\"cmd\":\"up\",\"a\":\"cancel\"}");
        check(phone.send(new Wire(phone,-1),CarUpdate.apk(apk,"v1.29.6"),10000).equals("park")&&BtUpdate.name().equals("file")&&!new File(dir,"manifest.txt").exists(),"picked APK, our certificate: checked");
        BtUpdate.command("{\"cmd\":\"up\",\"a\":\"cancel\"}");
        why=refused(phone,CarUpdate.apk(theirs,"v1.29.6"));check(why.equals("서명 다름"),"picked APK signed by someone else: "+why);
        // 3. a changed byte on the way (the end sha256 catches what the parts did not)
        BtUpdate.command("{\"cmd\":\"up\",\"a\":\"cancel\"}");
        CarUpdate.Bundle tamper=bundle(apk,"v1.29.6",6,kp.getPrivate(),signer);File copy=new File(tmp,"copy.apk");Files.copy(apk.toPath(),copy.toPath());
        byte[] c=Files.readAllBytes(copy.toPath());c[c.length/2]^=1;Files.write(copy.toPath(),c);tamper.apk=copy;
        why=refused(phone,tamper);check(why.equals("sha256 다름"),"changed on the way: "+why);

        // 4. the speed test: 1 MB each way, numbers into the car's log
        String sp=phone.probe(new Wire(phone,-1));
        check(sp.startsWith("↑ ")&&sp.contains("KB/s · ↓ "),"probe: "+sp);
        synchronized(logs){boolean up=false,note=false;for(String l:logs){up|=l.startsWith("BTUP probe up 1024 KB in ");note|=l.startsWith("BTUP phone: 1 MB up ");}check(up&&note,"car log has the speed: "+logs);}

        // 5. the release info (GitHub API shape, trimmed), and newer by the car's APK sha256
        String json="{\"tag_name\":\"v1.29.6\",\"name\":\"v1.29.6\",\"assets\":[{\"url\":\"x\",\"name\":\""+CarUpdate.DASH+"\",\"uploader\":{\"login\":\"a\"},\"size\":20368607,\"digest\":\"sha256:"+"ac".repeat(32)+"\",\"updated_at\":\"2026-12-08T01:02:03Z\",\"browser_download_url\":\""+CarUpdate.DL+"v1.29.6/"+CarUpdate.DASH+"\"},"
            +"{\"name\":\""+CarUpdate.ZIP+"\",\"size\":20514079,\"digest\":\"sha256:"+"d9".repeat(32)+"\",\"browser_download_url\":\""+CarUpdate.DL+"v1.29.6/"+CarUpdate.ZIP+"\"}]}";
        CarUpdate.Rel rel=CarUpdate.parse(json,false);
        check(rel!=null&&rel.title.equals("v1.29.6")&&rel.apkSha.equals("ac".repeat(32))&&rel.zipSha.equals("d9".repeat(32))&&rel.zipSize==20514079&&rel.zipUrl.endsWith("/v1.29.6/"+CarUpdate.ZIP),"release read");
        check(CarUpdate.parse(json,true).title.equals("테스트 · 2026-12-08"),"test: its APK's date");
        check(CarUpdate.newer(rel.apkSha,null,"11".repeat(32),"v1.29.5")&&!CarUpdate.newer(rel.apkSha,null,"ac".repeat(32),"v1.29.5")&&!CarUpdate.newer(rel.apkSha,null,null,null),"newer = another APK than the car's");
        check(!CarUpdate.newer(rel.apkSha,"v1.29.5","11".repeat(32),"v1.29.6")&&CarUpdate.newer(rel.apkSha,"test-1209-28d9ac65","11".repeat(32),"v1.29.6")&&CarUpdate.newer(rel.apkSha,"v1.29.6","11".repeat(32),"test-1209-28d9ac65"),"two release names: only a later one; a test build either way");
        rel.name="v1.29.6";CarUpdate.Rel back=CarUpdate.Rel.load(rel.save());
        check(back!=null&&back.name.equals("v1.29.6")&&back.zipSize==rel.zipSize&&back.zipSha.equals(rel.zipSha)&&back.zipUrl.equals(rel.zipUrl)&&back.title.equals("v1.29.6"),"kept release (offline compare) reads back");
        check(CarUpdate.Rel.load(rel.save().replace(CarUpdate.DL,"https://evil.example/"))==null&&CarUpdate.Rel.load("x")==null,"a kept release from elsewhere: dropped");
        check(CarUpdate.parse(json.replace(CarUpdate.DL,"https://evil.example/"),false)==null,"a bundle from another host refused");
        check(CarUpdate.parse(json.replace("sha256:d9","md5:d9"),false)==null&&CarUpdate.parse("<html>",false)==null,"no digest, not json: null");

        // 6. the bundle: manifest, signature and the dashboard out of the zip, its sha256 checked
        File zip=new File(tmp,"b.zip");
        try(java.util.zip.ZipOutputStream z=new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(zip))){
            z.putNextEntry(new java.util.zip.ZipEntry("i30-update/manifest.txt"));z.write(b.man);z.putNextEntry(new java.util.zip.ZipEntry("i30-update/manifest.sig"));z.write(b.sig);
            z.putNextEntry(new java.util.zip.ZipEntry("i30-update/dashboard.apk"));z.write(Files.readAllBytes(apk.toPath()));}
        check(CarUpdate.isBundle(zip)&&!CarUpdate.isBundle(apk),"bundle or APK");
        CarUpdate.Bundle x=CarUpdate.extract(zip,new File(tmp,"x"));
        check(x.sha.equals(b.sha)&&x.name.equals("v1.29.6")&&java.util.Arrays.equals(x.man,b.man)&&BtUpdate.sha256(x.apk).equals(b.sha),"bundle extracted");
        check(phone.eta()>=-1&&phone.gaps()!=null,"screen numbers");
        System.out.println("PASS: BtUpdateTest");
    }
    static String refused(CarUpdate phone,CarUpdate.Bundle b)throws Exception{
        try{String s=phone.send(new Wire(phone,-1),b,10000);return "not refused: "+s;}
        catch(CarUpdate.Refused e){String[] left=carDir.list();
            check(BtUpdate.state().equals("fail")&&left!=null&&java.util.Arrays.equals(left,new String[]{BtUpdate.RESULT}),"refused: only the result is left: "+java.util.Arrays.toString(left));
            return e.getMessage();}
    }
}
