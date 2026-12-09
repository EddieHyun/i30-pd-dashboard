package com.veloster.vehicle;

import android.content.Context;
import com.veloster.carplayhub.usb.UsbBundle;
import com.veloster.carplayhub.usb.UsbInstaller;
import java.io.File;
import java.io.IOException;

/** 폰으로 차 앱 업데이트, the head unit's checks and install (BtUpdate has the transfer). The trust boundary is the USB
 *  update's (docs/USB_UPDATE.md): manifest.txt signed with the update key, for this head unit, the dashboard newer than the one
 *  installed and signed with the same certificate, the APK's size, sha256, signer, package and version as the manifest says
 *  (UsbInstaller.check / UsbBundle.checkApk; My Apps' code, compiled in here). The phone is only the carrier.
 *  Installs at 정차 only, after one tap on the car's screen; replacing this app ends the process, MY_PACKAGE_REPLACED brings
 *  the floating window back (BootReceiver), and the result is told to the phone on its next connection (BtUpdate.init). */
public final class BtInstall {
    private BtInstall(){}
    private static Context app;private static android.app.AlertDialog asking;private static boolean asked;
    static final String PREFS="bt_update";

    /** Once a process, at the engine's first start (VehicleDash.engine). */
    public static synchronized void start(Context c){
        if(app!=null)return;app=c.getApplicationContext();
        BtUpdate.out=new BtUpdate.Log(){public void i(String s){android.util.Log.i("VehicleDash",s);}};
        final File dir=new File(app.getFilesDir(),"bt-update");
        android.content.SharedPreferences p=app.getSharedPreferences(PREFS,0);
        String want=p.getString("pending",null);
        if(want!=null){   // the last process started an install and ended (replaced, or killed): what is installed now says how it went
            p.edit().remove("pending").commit();UsbInstaller.clean(app);
            BtUpdate.dir=dir;dir.mkdirs();
            boolean ok=want.equals(myName());BtUpdate.result(ok,ok?want:"설치 안 됨 · "+myName());}
        BtUpdate.init(dir,CHECK);
        new Thread("bt-update-self"){public void run(){   // this app's APK sha256: the phone compares it with the release's
            try{android.content.pm.PackageInfo pi=app.getPackageManager().getPackageInfo(app.getPackageName(),0);
                BtUpdate.appName=pi.versionName;BtUpdate.appCode=pi.versionCode;BtUpdate.appSha=BtUpdate.sha256(new File(pi.applicationInfo.sourceDir));}
            catch(Exception e){android.util.Log.w("VehicleDash","BTUP self: "+e);}}}.start();
    }
    private static String myName(){try{return app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionName;}catch(Exception e){return "?";}}

    /** The signed manifest checked against this head unit and what is installed; the dashboard's line in it. */
    static UsbBundle.App offer(File dir,UsbInstaller.Offer[] out)throws Exception{
        UsbInstaller.Offer o=new UsbInstaller(app).check(dir);
        UsbBundle.App d=null;for(UsbBundle.App a:o.bundle.apps)if(a.packageName.equals(UsbBundle.DASHBOARD))d=a;
        if(d==null)throw new IOException("계기판 없음");
        if(!o.apps.contains(d)){int have=app.getPackageManager().getPackageInfo(UsbBundle.DASHBOARD,0).versionCode;
            throw new IOException(d.version<have?"낮은 판 · 되돌리기는 PC 설치기":"이미 같은 판 "+d.name);}
        o.apps.retainAll(java.util.Collections.singletonList(d));   // only the dashboard: My Apps comes another way
        if(out!=null)out[0]=o;
        return d;
    }
    /** A file from the phone's storage (no signed manifest; owner 12-09: a second phone without internet): this package, one
     *  signer whose certificate is the installed app's, no lower versionCode, not the build installed. Weaker than the bundle
     *  (the platform test key is public), so the car's question says 서명 목록 없음 before the tap. */
    static boolean bare(File dir){return !new File(dir,BtUpdate.MAN).isFile();}
    static android.content.pm.PackageInfo bareCheck(File f)throws Exception{
        android.content.pm.PackageInfo me=app.getPackageManager().getPackageInfo(UsbBundle.DASHBOARD,android.content.pm.PackageManager.GET_SIGNATURES);
        if(me.signatures==null||me.signatures.length!=1)throw new IOException("설치된 앱 서명");
        if(!UsbBundle.apkSigner(f).equals(UsbBundle.hex(java.security.MessageDigest.getInstance("SHA-256").digest(me.signatures[0].toByteArray()))))throw new IOException("서명 다름");
        android.content.pm.PackageInfo a=app.getPackageManager().getPackageArchiveInfo(f.getPath(),0);
        if(a==null||!UsbBundle.DASHBOARD.equals(a.packageName))throw new IOException("다른 앱");
        long n=UsbBundle.release(a.versionName),h=UsbBundle.release(me.versionName);
        if(a.versionCode<me.versionCode||a.versionCode==me.versionCode&&n>=0&&h>=0&&n<h)throw new IOException("낮은 판 · 되돌리기는 PC 설치기");
        if(a.versionCode==me.versionCode&&a.versionName!=null&&a.versionName.equals(me.versionName))throw new IOException("이미 같은 판 "+a.versionName);
        return a;
    }
    static final BtUpdate.Check CHECK=new BtUpdate.Check(){
        public void first(File dir,String sha,long size)throws Exception{
            if(bare(dir))return;   // a picked file: nothing to check before it is here
            UsbBundle.App d=offer(dir,null);
            if(!d.sha256.equals(sha)||d.bytes!=size)throw new IOException("서명 목록과 다른 파일");}
        public String full(File dir)throws Exception{
            if(bare(dir))return bareCheck(new File(dir,"dashboard.apk")).versionName;
            UsbInstaller.Offer[] o=new UsbInstaller.Offer[1];UsbBundle.App d=offer(dir,o);
            File f=new File(dir,"dashboard.apk");
            if(!d.file.equals("dashboard.apk"))if(!f.renameTo(new File(dir,d.file)))throw new IOException("저장 실패");
            f=new File(dir,d.file);
            o[0].bundle.checkApk(f,d);   // size, sha256, one signer = the manifest's = the installed app's (check), every entry
            android.content.pm.PackageInfo a=app.getPackageManager().getPackageArchiveInfo(f.getPath(),0);
            if(a==null||!UsbBundle.DASHBOARD.equals(a.packageName)||a.versionCode!=d.version||!d.name.equals(a.versionName))throw new IOException("패키지 · 판 다름");
            return d.name;}
        public long free(File dir){android.os.StatFs s=new android.os.StatFs(dir.getPath());return (long)s.getAvailableBlocks()*s.getBlockSize();}
    };

    /** Main thread, once per engine state (VehicleDash.engineMain): checked and parked → the question on the screen, once a
     *  stop; moving again → it goes, the install waits for the next stop. */
    public static void tick(float kmh){
        if(app==null)return;
        String st=BtUpdate.state();boolean parked=RemoteEdits.parked(kmh);
        if(!parked){asked=false;if(st.equals("ask")){BtUpdate.to("park");dismiss();}return;}
        if(st.equals("park")&&!asked){asked=true;BtUpdate.to("ask");ask();}
    }
    private static void dismiss(){if(asking!=null){try{asking.dismiss();}catch(RuntimeException e){/* gone */}asking=null;}}
    private static void ask(){
        final String n=BtUpdate.name();
        try{android.app.AlertDialog d=new android.app.AlertDialog.Builder(app,android.app.AlertDialog.THEME_HOLO_DARK)
                .setTitle(com.veloster.i18n.UiText.t("폰에서 받은 새 판"))
                .setMessage(myName()+" → "+n+(bare(BtUpdate.dir)?" · "+com.veloster.i18n.UiText.t("파일 · 서명 목록 없음"):"")+"\n"+com.veloster.i18n.UiText.t("설치 중 계기판 잠시 닫힘"))
                .setPositiveButton(com.veloster.i18n.UiText.t("설치"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface x,int w){asking=null;install();}})
                .setNegativeButton(com.veloster.i18n.UiText.t("나중에"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface x,int w){asking=null;BtUpdate.to("park");CarOutlet.reply(BtUpdate.status());}})
                .setCancelable(false).create();
            d.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_SYSTEM_ALERT);d.show();asking=d;
            CarOutlet.reply(BtUpdate.status());}
        catch(RuntimeException e){android.util.Log.w("VehicleDash","BTUP ask: "+e);BtUpdate.to("park");}
    }
    /** After the tap: the dashboard through My Apps' silent install (INSTALL_PACKAGES, hidden installPackage on API 17); refused,
     *  the system installer screen with the checked copy. Replacing this app ends the process: the result comes from start(). */
    static void install(){
        BtUpdate.to("install");CarOutlet.reply(BtUpdate.status());
        new Thread("bt-update-install"){public void run(){
            UsbInstaller inst=new UsbInstaller(app);UsbInstaller.Offer[] o=new UsbInstaller.Offer[1];
            if(bare(BtUpdate.dir)){File f=new File(BtUpdate.dir,"dashboard.apk");String name=null;   // a picked file: checked again, the same silent install
                try{android.content.pm.PackageInfo p=bareCheck(f);name=p.versionName;
                    BtUpdate.dir.setExecutable(true,false);app.getFilesDir().setExecutable(true,false);   // the package manager reads it by path
                    app.getSharedPreferences(PREFS,0).edit().putString("pending",name).commit();android.util.Log.i("VehicleDash","BTUP install file "+name);
                    inst.installOne(f,UsbBundle.DASHBOARD,p.versionCode,p.versionName);
                    app.getSharedPreferences(PREFS,0).edit().remove("pending").commit();BtUpdate.result(true,name);}
                catch(Exception e){
                    if(UsbInstaller.refused(e)&&name!=null){   // no INSTALL_PACKAGES: the stock installer screen
                        app.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(android.net.Uri.fromFile(f),"application/vnd.android.package-archive").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                        BtUpdate.to("park");CarOutlet.reply(BtUpdate.status());android.util.Log.i("VehicleDash","BTUP silent install refused, installer screen: "+e);return;}
                    app.getSharedPreferences(PREFS,0).edit().remove("pending").commit();
                    BtUpdate.result(false,"설치 실패 · "+(e.getMessage()==null?e.toString():e.getMessage()));}
                return;}
            try{UsbBundle.App d=offer(BtUpdate.dir,o);
                app.getSharedPreferences(PREFS,0).edit().putString("pending",d.name).commit();
                android.util.Log.i("VehicleDash","BTUP install "+d.name);
                inst.install(o[0],new UsbInstaller.Progress(){public void step(int a,int p){}public void percent(int p){}});
                app.getSharedPreferences(PREFS,0).edit().remove("pending").commit();BtUpdate.result(true,d.name);}   // only when the process lived through it
            catch(Exception e){app.getSharedPreferences(PREFS,0).edit().remove("pending").commit();
                if(UsbInstaller.refused(e)&&o[0]!=null)try{   // no INSTALL_PACKAGES: the stock installer screen, one tap
                    android.content.Intent i=inst.installerIntent(o[0],o[0].apps.get(0));
                    app.getSharedPreferences(PREFS,0).edit().putString("pending",o[0].apps.get(0).name).commit();
                    app.startActivity(i);BtUpdate.to("park");CarOutlet.reply(BtUpdate.status());android.util.Log.i("VehicleDash","BTUP silent install refused, installer screen: "+e);return;}   // not installed there: the next stop asks again
                    catch(Exception x){e=x;}
                BtUpdate.result(false,"설치 실패 · "+(e.getMessage()==null?e.toString():e.getMessage()));}}}.start();
    }
}
