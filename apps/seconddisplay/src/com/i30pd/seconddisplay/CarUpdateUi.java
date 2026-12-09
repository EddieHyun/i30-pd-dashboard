package com.i30pd.seconddisplay;

import android.content.DialogInterface;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 설정 → 업데이트, the car's rows (CarUpdate): its build, the release to compare with (정식 / 테스트), 차 업데이트 (the parts over
 *  Bluetooth with %, KB/s and the time left), what the car says (정차 시 설치, 차 화면에서 확인, 설치됨, 실패 · why), 파일에서
 *  보내기, 속도 측정. A send cut by the link goes on by itself when the car is back and says how far it got.
 *  Nothing is sent unasked or unchecked: 차 앱 새 버전 and 파일에서 보내기 both read the bundle first (CarUpdate.extract: signed
 *  manifest, the dashboard in it, the APK's sha256) and show one question (confirm: the car's build → the file's, with their
 *  commit times); a file that is the car's build or an older one has no 보내기, only why (CarUpdate.refuse, the car's rule).
 *  The phone in the car often has no internet (owner 12-09): the release is looked up and its bundle fetched ahead, on an
 *  unmetered network (Wi-Fi) at most every 6 h, and kept; sending needs no internet. Offline nothing is tried: the row says
 *  오프라인 and when it last looked. */
final class CarUpdateUi {
    private final MainActivity a;
    final CarUpdate up=new CarUpdate(new CarUpdate.Log(){public void i(String s){Log.i(MainActivity.TAG,s);}});
    /** The car's last {"up"} line (reader thread writes). */
    volatile Map<String,String> car;
    /** The release last seen (kept in prefs car_rel: offline the phone still compares with it). */
    private volatile CarUpdate.Rel rel;
    private volatile String relState,msg,speed;private volatile boolean relChecking,resume;
    private volatile CarUpdate.Bundle lastPicked;
    private Thread work;
    /** The update key's public half (My Apps' UsbUpdateKey: what the car checks the manifest with); tests put their own. */
    java.security.PublicKey key;
    private java.security.PublicKey key()throws IOException{
        if(key==null)try{key=com.veloster.carplayhub.usb.UsbBundle.key(com.veloster.carplayhub.usb.UsbUpdateKey.DER);}catch(java.security.GeneralSecurityException e){throw new IOException("서명 확인 실패");}
        return key;}
    static final long AUTO_MS=6*3600000L;
    /** Test path (--es carrel name, debug builds): the release JSON from files/name, not GitHub (the API 24 emulator has no
     *  trust anchor for it). */
    String relFile;
    CarUpdateUi(MainActivity a){this.a=a;speed=a.prefs.getString("car_speed",null);rel=CarUpdate.Rel.load(a.prefs.getString("car_rel",null));}

    private File dir(){return new File(a.getExternalFilesDir(null),"carupdate");}
    private File zip(){return new File(dir(),"bundle.zip");}
    /** The release's bundle is on the phone, checked (size and sha256 at the download, its sha256 kept). */
    private boolean kept(CarUpdate.Rel r){return r!=null&&zip().length()==r.zipSize&&r.zipSha.equals(a.prefs.getString("car_zip_ok",null));}
    private boolean test(){Map<String,String> c=car;String ch=a.prefs.getString("car_ch",null),app=c!=null?c.get("app"):a.prefs.getString("car_app",null);
        return ch!=null?ch.equals("test"):app!=null&&app.startsWith("test-");}   // 자동: the channel the car's build came from
    private boolean wifi(){try{android.net.ConnectivityManager m=(android.net.ConnectivityManager)a.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
        return a.online()&&!m.isActiveNetworkMetered();}catch(RuntimeException e){return false;}}
    private String offlineText(){long t=a.prefs.getLong("car_rel_at",0);
        return "오프라인"+(t>0?" · 마지막 확인 "+new java.text.SimpleDateFormat("MM-dd HH:mm",Locale.US).format(new java.util.Date(t)):"");}

    /** An {"up"} line (reader thread). */
    void line(Frame f){
        Map<String,String> c=new HashMap<String,String>(f.fields),was=car;boolean first=was==null;
        if(was!=null)for(String k:new String[]{"app","code","apk","built"})if(!c.containsKey(k)&&was.containsKey(k))c.put(k,was.get(k));   // a reply line says only where it stands
        car=c;up.line(c);
        if(first&&c.get("app")!=null)a.prefs.edit().putString("car_app",c.get("app")).apply();
        if(first)auto();
        if(resume&&"recv".equals(c.get("up"))&&!busy())send(lastPicked);   // the car is back and says how far: on from there
        if("done".equals(c.get("up"))&&!busy())clean(true);   // installed: the phone's copy goes
        refresh();
    }
    private boolean busy(){Thread w=work;return w!=null&&w.isAlive();}
    void offline(){car=null;}

    /** At the start, when a network comes up (MainActivity's receiver) and when the car connects: on Wi-Fi only, at most every
     *  6 h unless the kept bundle is not the release's, the release and its bundle. Never on mobile data, never offline. */
    void auto(){
        if(relFile!=null||!wifi())return;
        if(System.currentTimeMillis()-a.prefs.getLong("car_rel_at",0)<AUTO_MS&&kept(rel))return;
        check(false);
    }

    private void refresh(){a.runOnUiThread(new Runnable(){public void run(){if(a.screen!=null&&a.screen.open()&&a.screen.group==SettingsScreen.UPDATE)a.screen.refresh();}});}
    private final Runnable tick=new Runnable(){public void run(){refresh();if(busy())a.board.postDelayed(this,500);}};

    void rows(List<String> it,List<Runnable> ac){
        final Map<String,String> c=car;final CarUpdate.Rel r=rel;
        put(it,ac,"ⓘ 차 앱 버전 "+(c==null?"연결 시 표시":c.get("app")),null);
        put(it,ac,"차 채널: "+(test()?"테스트":"정식"),new Runnable(){public void run(){
            a.prefs.edit().putString("car_ch",test()?"stable":"test").remove("car_rel").apply();rel=null;check(true);}});
        boolean fresh=fresh(c,r);
        String name=r==null?null:r.name!=null?r.name:r.title;
        put(it,ac,fresh?"▶ 차 앱 새 버전: "+name+(kept(r)?" · 저장됨":""):"차 앱 새 버전: "+(relChecking?"확인 중":relState!=null?relState:r==null?"지금 확인":c==null||c.get("apk")==null?name+(kept(r)?" · 저장됨":""):"최신 버전"),new Runnable(){public void run(){
            if(fresh(car,rel)){ask();return;}
            check(true);}});
        if(busy()){long pc=up.size>0?up.have*100/up.size:0,eta=up.eta();
            put(it,ac,up.phase+" "+pc+" %"+(up.kbs>0?String.format(Locale.US," · %.0f KB/s",up.kbs):"")+(eta>=0?String.format(Locale.US," · 남은 시간 %d:%02d",eta/60,eta%60):""),new Runnable(){public void run(){
                a.dlg("보내기 중지").setMessage("보낸 부분은 차에 남음 · 다시 누르면 이어서 보내기").setPositiveButton("중지",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){up.stop=true;resume=false;}}).setNegativeButton("취소",null).show();}});
            if(up.gapN>0)put(it,ac,"수신 간격: "+up.gaps(),null);}
        String s=c==null?null:carState(c);
        if(s!=null)put(it,ac,"차: "+s,"recv".equals(c.get("up"))&&!busy()?new Runnable(){public void run(){send(lastPicked);}}:null);
        // 설치됨 <build>: that build's own 업데이트 내역, kept when it was sent (the summaries inside the bundle's APK, the car's section)
        if(c!=null&&"done".equals(c.get("up"))&&c.get("name")!=null&&c.get("name").equals(a.prefs.getString("car_news_for",null))){
            final List<com.veloster.vehicle.Changes.Entry> news=com.veloster.vehicle.Changes.parse(a.prefs.getString("car_news",null),com.veloster.vehicle.Changes.CAR);
            String brief=com.veloster.vehicle.Changes.brief(news,"ko".equals(com.veloster.i18n.UiText.language()));
            if(brief!=null)put(it,ac,"차 업데이트 내역: "+brief,new Runnable(){public void run(){a.newsDialog("차 업데이트 내역 · "+c.get("name"),com.veloster.vehicle.Changes.recent(news));}});}
        if(msg!=null&&!busy()&&(c==null||c.get("why")==null||!msg.endsWith(c.get("why"))))put(it,ac,msg,null);   // the car's 실패 line says it already
        put(it,ac,"파일에서 보내기",new Runnable(){public void run(){
            if(a.link==null){a.toast("연결 안 됨");return;}
            try{a.startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*"),MainActivity.REQ_CAR_FILE);}
            catch(RuntimeException e){a.toast("파일 선택 앱 없음");}}});
        put(it,ac,"속도 측정: "+(speed==null?"1 MB 왕복":speed),new Runnable(){public void run(){probe();}});
    }
    private static void put(List<String> it,List<Runnable> ac,String s,Runnable r){it.add(s);ac.add(r);}
    private static boolean fresh(Map<String,String> c,CarUpdate.Rel r){
        return c!=null&&r!=null&&CarUpdate.newer(r.apkSha,r.name,r.built,c.get("apk"),c.get("app"),num(c,"built"));}
    /** The car's state in a few words; null when there is nothing to say. */
    static String carState(Map<String,String> c){
        String u=c.get("up");if(u==null)return null;
        if(u.equals("recv"))return String.format(Locale.US,"받음 %.1f / %.1f MB",num(c,"have")/1048576.0,num(c,"size")/1048576.0);
        if(u.equals("check"))return "확인 중";
        if(u.equals("park"))return "정차 시 설치 · "+c.get("name");
        if(u.equals("ask"))return "차 화면에서 설치 확인";
        if(u.equals("install"))return "설치 중";
        if(u.equals("done"))return "설치됨 "+c.get("name");
        if(u.equals("fail"))return "실패 · "+c.get("why");
        return null;
    }
    private static long num(Map<String,String> c,String k){try{return Long.parseLong(c.get(k));}catch(RuntimeException e){return 0;}}

    /** The release of the chosen channel (GitHub API, one small GET), then its bundle ahead when it is not kept yet: on Wi-Fi, or
     *  when asked (지금 확인). Offline: nothing, the row says so. A failure is quiet unless asked. */
    void check(final boolean manual){
        if(relChecking)return;
        if(relFile==null&&!a.online()){relState=offlineText();refresh();return;}
        relChecking=true;relState=null;refresh();
        final boolean t=test();
        new Thread("car-rel"){public void run(){
            CarUpdate.Rel got=null;
            try{CarUpdate.Rel r=CarUpdate.parse(relFile!=null?file(relFile):Update.get(CarUpdate.API+(t?"tags/test":"latest"),1<<20),t);
                if(r==null)throw new IOException("release");
                CarUpdate.Rel was=rel;if(was!=null&&was.zipSha.equals(r.zipSha)){r.name=was.name;r.built=was.built;}   // the build name and commit time read from the kept bundle
                rel=got=r;a.prefs.edit().putString("car_rel",r.save()).putLong("car_rel_at",System.currentTimeMillis()).apply();}
            catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"car release: "+e);relState=manual?"확인 실패":null;}
            finally{relChecking=false;refresh();}
            if(got!=null&&!kept(got)&&(manual||wifi()))prefetch(got);}}.start();
    }
    /** The bundle onto the phone, kept for sending without internet. */
    private void prefetch(final CarUpdate.Rel r){
        a.runOnUiThread(new Runnable(){public void run(){
            if(busy())return;up.stop=false;
            work=new Thread("car-prefetch"){public void run(){
                try{fetch(r);msg=null;}
                catch(IOException e){Log.i(MainActivity.TAG,"car bundle: "+e);msg=a.online()?"받기 실패 · "+e.getMessage():offlineText();}
                finally{refresh();}}};
            work.start();a.board.post(tick);}});
    }
    /** 차 앱 새 버전: the release's bundle (kept, or fetched now when online) read and checked, then the question. */
    private void ask(){
        final CarUpdate.Rel r=rel;if(busy())return;
        if(r==null||!kept(r)&&!a.online()){msg=r==null?"저장된 버전 없음 · 파일에서 보내기":offlineText()+" · 저장된 버전 없음";refresh();return;}
        msg=null;up.stop=false;
        work=new Thread("car-ask"){public void run(){
            try{if(!kept(r))fetch(r);confirm("차 업데이트",CarUpdate.extract(zip(),dir(),key()));}
            catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"BTUP bundle: "+e);msg=up.stop?"중지됨":"실패 · "+e.getMessage();
                if(!up.stop)a.prefs.edit().remove("car_zip_ok").apply();}   // a kept bundle that does not check: fetched again next time
            finally{refresh();}}};
        work.start();a.board.post(tick);
    }
    private static String when(long built){return built>0?" · "+new java.text.SimpleDateFormat("MM-dd HH:mm",Locale.US).format(new java.util.Date(built*1000)):"";}
    /** The one question before anything goes: the car's build → the file's (name, commit time), versionCode and size. A
     *  file that may not go (the car's build, an older one, a car that cannot take it) has no 보내기, only why. */
    private void confirm(final String title,final CarUpdate.Bundle b){
        a.runOnUiThread(new Runnable(){public void run(){
            Map<String,String> c=car;String no=CarUpdate.refuse(c,b);
            String m=com.veloster.vehicle.PhoneText.tr("차")+" "+(c==null||c.get("app")==null?"—":c.get("app")+when(num(c,"built")))
                +"\n→ "+com.veloster.vehicle.PhoneText.tr("파일")+" "+b.name+when(b.built)
                +"\n"+String.format(Locale.US,"versionCode %d · %.1f MB",b.code,b.size/1048576.0)
                +"\n"+(no!=null?com.veloster.vehicle.PhoneText.tr("보낼 수 없음")+" · "+com.veloster.vehicle.PhoneText.tr(no):com.veloster.vehicle.PhoneText.tr("블루투스로 전송 · 정차 시 차에서 설치"));
            Log.i(MainActivity.TAG,"BTUP ask: "+m.replace('\n',' '));
            Sheet s=a.dlg(title).setMessage(m).setNegativeButton(no!=null?"닫기":"취소",null);
            if(no==null)s.setPositiveButton("보내기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){send(b);}});
            s.show();}});
    }
    /** The checked bundle (confirm's, or the one a cut link left: lastPicked) in parts; none: the question first. Never past
     *  the car's rule, the resume by itself neither. */
    void send(final CarUpdate.Bundle picked){
        if(busy())return;if(a.link==null){a.toast("연결 안 됨");return;}
        if(picked==null){ask();return;}
        String no=CarUpdate.refuse(car,picked);if(no!=null){resume=false;msg="보낼 수 없음 · "+no;refresh();return;}
        msg=null;up.stop=false;
        if(picked.changes==null)a.prefs.edit().remove("car_news").remove("car_news_for").apply();
        else a.prefs.edit().putString("car_news",picked.changes).putString("car_news_for",picked.name).apply();   // shown beside 설치됨 once the car has it
        work=new Thread("car-up"){public void run(){
            try{CarUpdate.Bundle b=picked;
                final Transport.Link l=a.link;if(l==null)throw new IOException("연결 안 됨");
                resume=true;lastPicked=picked;
                CarUpdate.Link k=new CarUpdate.Link(){public void send(String line)throws IOException{if(up.stop)throw new IOException("중지됨");l.send(line);}};
                String st=up.send(k,b,300000);
                resume=false;up.note(k,"phone rtt "+a.rtt+" ms");
                Log.i(MainActivity.TAG,"BTUP car says "+st);}
            catch(CarUpdate.Refused e){resume=false;msg="거절 · "+e.getMessage();clean(false);}
            catch(IOException e){Log.i(MainActivity.TAG,"BTUP send: "+e);msg=up.stop?"중지됨 · 보낸 부분은 차에 남음":a.link==null?"연결 끊김 · 연결 시 이어서 보내기":"실패 · "+e.getMessage();if(up.stop)resume=false;}
            catch(InterruptedException e){resume=false;}
            finally{refresh();}}};
        work.start();a.board.post(tick);
    }
    /** The bundle from the release into zip(): its size and sha256 as the release says (the PC installer's check), then kept. */
    private void fetch(CarUpdate.Rel r)throws IOException{
        File d=dir();d.mkdirs();File part=new File(d,"bundle.part");a.prefs.edit().remove("car_zip_ok").apply();
        up.phase="미리 받는 중";up.size=r.zipSize;up.have=0;up.kbs=0;
        java.net.HttpURLConnection c=relFile!=null?null:Update.open(r.zipUrl);long t0=System.currentTimeMillis();   // carrel test path: a local zip, the emulator has no TLS to GitHub
        try{InputStream in=c!=null?c.getInputStream():new java.io.FileInputStream(new File(a.getExternalFilesDir(null),"bundle-src.zip"));FileOutputStream o=new FileOutputStream(part);
            try{byte[] b=new byte[65536];int n;long got=0;while((n=in.read(b))>0){if(up.stop)throw new IOException("중지됨");o.write(b,0,n);got+=n;up.have=got;
                long ms=System.currentTimeMillis()-t0;if(ms>500)up.kbs=got/1024.0*1000/ms;if(got>r.zipSize)throw new IOException("크기 다름");}}
            finally{in.close();o.close();}}
        finally{if(c!=null)c.disconnect();}
        if(part.length()!=r.zipSize||!com.veloster.vehicle.BtUpdate.sha256(part).equals(r.zipSha)){part.delete();throw new IOException("파일 확인 실패");}
        File z=zip();z.delete();if(!part.renameTo(z))throw new IOException("저장 실패");
        CarUpdate.Bundle b=CarUpdate.extract(z,dir(),key());r.name=b.name;r.built=b.built;b.apk.delete();   // the build name and commit time, for the rows (offline too)
        a.prefs.edit().putString("car_zip_ok",r.zipSha).putString("car_rel",r.save()).apply();
        Log.i(MainActivity.TAG,"BTUP bundle kept: "+r.name+" "+r.zipSize+" B");
    }
    /** After the car installed it (all), or refused it (what was sent; the kept bundle stays). */
    private void clean(boolean all){File[] f=dir().listFiles();if(f!=null)for(File x:f)if(all||!x.getName().equals("bundle.zip"))x.delete();if(all)a.prefs.edit().remove("car_zip_ok").apply();}

    /** 파일에서 보내기: the release bundle only (i30-usb-update.zip: its signed manifest checked here and by the car; a bare APK
     *  is refused, owner 12-09). Read on a thread, asked once (confirm), then sent. */
    void picked(final android.net.Uri u){
        if(busy())return;
        work=new Thread("car-pick"){public void run(){
            File d=dir();d.mkdirs();final File f=new File(d,"picked.bin");
            try{InputStream in=a.getContentResolver().openInputStream(u);FileOutputStream o=new FileOutputStream(f);
                try{byte[] b=new byte[65536];int n;long got=0;while((n=in.read(b))>0){got+=n;if(got>64L<<20)throw new IOException("크기 다름");o.write(b,0,n);}}finally{in.close();o.close();}
                if(!CarUpdate.isBundle(f))throw new IOException("업데이트 zip 파일만 가능");   // owner 12-09: the signed bundle only, no bare APK
                CarUpdate.Bundle b=CarUpdate.extract(f,d,key());f.delete();
                msg=null;confirm("파일에서 보내기",b);}
            catch(IOException|RuntimeException e){f.delete();msg="파일 오류 · "+e.getMessage();}
            finally{refresh();}}};
        work.start();
    }
    private String file(String n)throws IOException{InputStream in=new java.io.FileInputStream(new File(a.getExternalFilesDir(null),n));
        try{java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int k;while((k=in.read(b))>0)o.write(b,0,k);return o.toString("UTF-8");}finally{in.close();}}

    /** 속도 측정 (1 MB each way): the screen, prefs, the phone's log and the car's. */
    void probe(){
        if(busy())return;final Transport.Link l=a.link;if(l==null){a.toast("연결 안 됨");return;}
        up.stop=false;
        work=new Thread("car-probe"){public void run(){
            try{CarUpdate.Link k=new CarUpdate.Link(){public void send(String line)throws IOException{if(up.stop)throw new IOException("중지됨");l.send(line);}};
                String s=up.probe(k);   // rtt goes to the car log (note)
                speed=s;a.prefs.edit().putString("car_speed",s).apply();up.note(k,"phone rtt "+a.rtt+" ms");}
            catch(IOException|InterruptedException e){speed="실패 · "+e.getMessage();}
            finally{refresh();}}};
        work.start();a.board.post(tick);
    }
}
