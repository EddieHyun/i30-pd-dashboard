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

/** 설정 → 업데이트, the car's rows (CarUpdate; owner 12-09: for someone who sees it the first time). On top the order in one
 *  line (차에 연결 → 차에 설치 → 차 화면 확인) and the car's build; then the bundles kept on the phone, the chosen channel's first
 *  (the newest of each channel: CarUpdate.KEEP, and the one being sent while it is; owner 12-10: a channel switch fetches
 *  nothing it has), each with its name, channel, commit time, size and what it is to the car (차에 설치됨, 새 버전, 다른 버전, 이전
 *  버전, 저장됨 before a car was seen: CarUpdate.state, the car's own rule), a fetch under way as 받는 중 n %, and under one that
 *  may go a single button, 차에 설치, with what it does under it (블루투스 전송 · 정차 시 차 화면에서 확인); no car on the link:
 *  the button dimmed, 차 연결 없음 (owner 12-10). The button reads the bundle again
 *  (CarUpdate.extract: signed manifest, the dashboard in it, the APK's sha256) and asks once (confirm: the car's build → the
 *  one to send); then the parts over Bluetooth with %, KB/s and the time left in the button's place, and what the car says
 *  (정차 시 설치, 차 화면에서 설치 확인, 설치됨, 실패 · why). A send cut by the link goes on by itself when the car is back.
 *  Nothing is picked by hand: the phone fetches the release's bundle by itself (정식 / 테스트, the channel of the car's build), on
 *  an unmetered network (Wi-Fi) at most every 6 h, checks its size and sha256 and keeps it. The phone in the car often has no
 *  internet: then the list is all there is, and sending needs none. The car away: the list against the car last seen. */
final class CarUpdateUi {
    private final MainActivity a;
    final CarUpdate up=new CarUpdate(new CarUpdate.Log(){public void i(String s){Log.i(MainActivity.TAG,s);}});
    /** The car's last {"up"} line (reader thread writes). */
    volatile Map<String,String> car;
    /** The release last seen (kept in prefs car_rel: what to fetch when Wi-Fi is back). */
    private volatile CarUpdate.Rel rel;
    /** The bundles on the phone, the newest fetch first (prefs car_kept; replaced whole, never changed in place). */
    private volatile List<CarUpdate.Kept> shelf;
    /** What the work thread is at: "fetch", "probe", or the APK sha256 of the build being read and sent. */
    private volatile String job;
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
    CarUpdateUi(MainActivity a){this.a=a;speed=a.prefs.getString("car_speed",null);rel=CarUpdate.Rel.load(a.prefs.getString("car_rel",null));
        // once at the start: a file gone (storage cleared) not listed, the older ones an app before 0.37 kept deleted
        shelf=CarUpdate.tidy(dir(),CarUpdate.shelf(a.prefs.getString("car_kept",null)),sending());
        a.prefs.edit().putString("car_kept",CarUpdate.lines(shelf)).apply();
        final File old=new File(dir(),"bundle.zip");   // the one bundle a phone app before 0.22 kept: onto the shelf
        if(old.isFile()){job="fetch";up.phase="확인 중";work=new Thread("car-keep"){public void run(){
            try{keep(old,old.length(),com.veloster.vehicle.BtUpdate.sha256(old));}catch(IOException|RuntimeException e){old.delete();}
            finally{CarUpdateUi.this.a.prefs.edit().remove("car_zip_ok").apply();refresh();}}};work.start();}
    }

    private File dir(){return new File(a.getExternalFilesDir(null),"carupdate");}
    /** The car as it is now, else as it was when last seen (prefs car_last: app, code, built, apk). */
    private Map<String,String> seen(){Map<String,String> c=car;if(c!=null)return c;
        String[] f=a.prefs.getString("car_last","").split("\n");if(f.length<4)return null;
        c=new HashMap<String,String>();c.put("app",f[0]);c.put("code",f[1]);c.put("built",f[2]);c.put("apk",f[3].trim());return c;}
    /** The release's build is the one on the car: nothing to fetch. */
    private boolean onCar(CarUpdate.Rel r){Map<String,String> c=seen();return r!=null&&c!=null&&r.apkSha.equals(c.get("apk"));}
    private boolean test(){Map<String,String> c=car;String ch=a.prefs.getString("car_ch",null),app=c!=null?c.get("app"):a.prefs.getString("car_app",null);
        return ch!=null?ch.equals("test"):app!=null&&app.startsWith("test-");}   // 자동: the channel the car's build came from
    private boolean wifi(){try{android.net.ConnectivityManager m=(android.net.ConnectivityManager)a.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
        return a.online()&&!m.isActiveNetworkMetered();}catch(RuntimeException e){return false;}}
    private static String at(long ms){return new java.text.SimpleDateFormat("MM-dd HH:mm",Locale.US).format(new java.util.Date(ms));}
    /** The channel's name on the screen. */
    private static String chName(String ch){return ch==null?"기타":ch.equals("test")?"테스트":"정식";}
    private CarUpdate.Kept keptFor(CarUpdate.Rel r){return r==null?null:CarUpdate.newest(shelf,r.ch());}
    private String offlineText(){long t=a.prefs.getLong("car_rel_at",0);return "오프라인"+(t>0?" · 마지막 확인 "+at(t):"");}

    /** An {"up"} line (reader thread). */
    void line(Frame f){
        Map<String,String> c=new HashMap<String,String>(f.fields),was=car;boolean first=was==null;
        if(was!=null)for(String k:new String[]{"app","code","apk","built"})if(!c.containsKey(k)&&was.containsKey(k))c.put(k,was.get(k));   // a reply line says only where it stands
        car=c;up.line(c);
        String app=c.get("app");
        if(app!=null&&(first||!app.equals(was.get("app"))))a.prefs.edit().putString("car_app",app).putString("car_last",app+"\n"+CarUpdate.num(c,"code")+"\n"+CarUpdate.num(c,"built")+"\n"+c.get("apk")).apply();
        if(first)auto();
        if(resume&&"recv".equals(c.get("up"))&&!busy())send(lastPicked);   // the car is back and says how far: on from there
        if("done".equals(c.get("up"))&&!busy()){new File(dir(),"dashboard.apk").delete();sent();}   // installed: what was sent goes, the newest bundle stays listed (차에 설치됨)
        refresh();
    }
    private boolean busy(){Thread w=work;return w!=null&&w.isAlive();}
    void offline(){car=null;}

    /** At the start, when a network comes up (MainActivity's receiver) and when the car connects: on Wi-Fi only, at most every
     *  6 h unless the release's bundle is neither kept nor the car's build, the release and its bundle. Never on mobile data,
     *  never offline. */
    void auto(){
        if(relFile!=null||!wifi())return;
        if(System.currentTimeMillis()-a.prefs.getLong("car_rel_at",0)<AUTO_MS&&(!CarUpdate.need(keptFor(rel),rel)||onCar(rel)))return;
        check(false);
    }

    private void refresh(){a.runOnUiThread(new Runnable(){public void run(){if(a.screen!=null&&a.screen.open()&&a.screen.group==SettingsScreen.UPDATE)a.screen.refresh();}});}
    private final Runnable tick=new Runnable(){public void run(){refresh();if(busy())a.board.postDelayed(this,500);}};
    private void go(String what,Thread t){job=what;work=t;t.start();if(a.board!=null)a.board.post(tick);}

    private static final String[] STATE={"저장됨","차에 설치됨","새 버전","다른 버전","이전 버전"};
    void rows(List<String> it,List<Runnable> ac){
        final Map<String,String> live=car,c=seen();final CarUpdate.Rel r=rel;final boolean busy=busy();final String j=job;
        put(it,ac,"## 차 앱 업데이트",null);
        put(it,ac,"ⓘ 차에 연결 → 차에 설치 → 차 화면 확인",null);
        put(it,ac,"ⓘ 차 앱 버전 "+(c==null?"—":c.get("app")+when(num(c,"built")))+(live==null?" · 연결 안 됨":""),null);
        List<CarUpdate.Kept> l=shelf;
        String u=live==null?null:live.get("up");final boolean held=u!=null&&(u.equals("check")||u.equals("park")||u.equals("ask")||u.equals("install"));   // the car has one to install: no other goes until it is done (the 차: row says where it stands)
        String mine=test()?"test":"stable";boolean fetching=busy&&"fetch".equals(j);
        if(l.isEmpty()&&!fetching&&(r==null||onCar(r)))put(it,ac,"ⓘ 저장된 버전 없음 · "+(a.online()||relFile!=null?"Wi-Fi에서 자동 받기":"오프라인"),null);
        for(String ch:new String[]{mine,mine.equals("test")?"stable":"test",null}){   // the chosen channel first, the other's kept one still offered (no internet: what is kept is all there is)
            for(final CarUpdate.Kept k:l){if(ch==null?CarUpdate.channel(k.name)!=null:!ch.equals(CarUpdate.channel(k.name)))continue;
                int st=CarUpdate.state(c,k);boolean may=st==CarUpdate.NEW;   // owner 12-09: a button only for a later build; 다른 버전 (order unknown) is shown, not offered
                put(it,ac,k.name+"\n"+chName(ch)+" · "+(k.built>0?at(k.built*1000)+" · ":"")+String.format(Locale.US,"%.1f MB",k.zipSize/1048576.0)+": "+STATE[st],null);
                if(busy&&k.apkSha.equals(j)){
                    put(it,ac,progress(),up.running?new Runnable(){public void run(){
                        a.dlg("보내기 중지").setMessage("보낸 부분은 차에 남음 · 다시 누르면 이어서 보내기").setPositiveButton("중지",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){up.stop=true;resume=false;}}).setNegativeButton("취소",null).show();}}:null);
                    if(up.gapN>0)put(it,ac,"수신 간격: "+up.gaps(),null);}
                else if(may&&live==null)put(it,ac,"⊘ 차에 설치: 차 연결 없음",null);
                else if(may&&!busy&&!held)put(it,ac,"▶ 차에 설치\n블루투스 전송 · 정차 시 차 화면에서 확인",new Runnable(){public void run(){ask(k);}});}
            if(ch==null||r==null||!ch.equals(r.ch()))continue;
            if(fetching&&ch.equals(fetchCh))put(it,ac,r.title+"\n"+chName(ch)+String.format(Locale.US," · %.1f MB",r.zipSize/1048576.0)+": "+up.phase+(up.size>0?" "+up.have*100/up.size+" %":""),null);
            else if(!busy&&CarUpdate.need(keptFor(r),r)&&!onCar(r))put(it,ac,r.title+"\n"+chName(ch)+String.format(Locale.US," · %.1f MB",r.zipSize/1048576.0)+": 새 버전 받기",new Runnable(){public void run(){prefetch(r);}});}   // not fetched by itself (mobile data, a fetch that failed)
        String s=live==null?null:carState(live);
        if(s!=null)put(it,ac,"차: "+s,"recv".equals(live.get("up"))&&!busy?new Runnable(){public void run(){again();}}:null);
        // 설치됨 <build>: that build's own 업데이트 내역, kept when it was sent (the summaries inside the bundle's APK, the car's section)
        if(live!=null&&"done".equals(live.get("up"))&&live.get("name")!=null&&live.get("name").equals(a.prefs.getString("car_news_for",null))){
            final List<com.veloster.vehicle.Changes.Entry> news=com.veloster.vehicle.Changes.parse(a.prefs.getString("car_news",null),com.veloster.vehicle.Changes.CAR);
            String brief=com.veloster.vehicle.Changes.brief(news,"ko".equals(com.veloster.i18n.UiText.language()));
            final String nm=live.get("name");
            if(brief!=null)put(it,ac,"차 업데이트 내역: "+brief,new Runnable(){public void run(){a.newsDialog("차 업데이트 내역 · "+nm,com.veloster.vehicle.Changes.recent(news));}});}
        if(msg!=null&&!busy&&(live==null||live.get("why")==null||!msg.endsWith(live.get("why"))))put(it,ac,msg,null);   // the car's 실패 line says it already
        long t=a.prefs.getLong("car_rel_at",0);
        put(it,ac,"새 버전 확인: "+(relChecking?"확인 중":relState!=null?relState:t>0?at(t):"지금 확인"),new Runnable(){public void run(){check(true);}});
        put(it,ac,"차 채널: "+(test()?"테스트":"정식"),new Runnable(){public void run(){
            a.prefs.edit().putString("car_ch",test()?"stable":"test").remove("car_rel").apply();rel=null;check(true);}});
        if(live==null)put(it,ac,"⊘ 속도 측정: 차 연결 없음",null);
        else put(it,ac,"속도 측정: "+(busy&&"probe".equals(j)?progress():speed==null?"1 MB 왕복":speed),new Runnable(){public void run(){probe();}});
    }
    private static void put(List<String> it,List<Runnable> ac,String s,Runnable r){it.add(s);ac.add(r);}
    /** The work under way in a few words: its phase, % once its size is known, KB/s, the time left. */
    private String progress(){long eta=up.eta();
        return up.phase+(up.size>0?" "+up.have*100/up.size+" %":"")+(up.kbs>0?String.format(Locale.US," · %.0f KB/s",up.kbs):"")+(up.size>0&&eta>=0?String.format(Locale.US," · 남은 시간 %d:%02d",eta/60,eta%60):"");}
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
    private static long num(Map<String,String> c,String k){return CarUpdate.num(c,k);}

    /** The release of the chosen channel (GitHub API, one small GET), then its bundle when it is neither kept nor the car's
     *  build: on Wi-Fi, or when asked (새 버전 확인). Offline: nothing, the row says so. A failure is quiet unless asked. */
    void check(final boolean manual){
        if(relChecking)return;
        if(relFile==null&&!a.online()){relState=offlineText();refresh();return;}
        relChecking=true;relState=null;refresh();
        final boolean t=test();
        new Thread("car-rel"){public void run(){
            CarUpdate.Rel got=null;
            try{CarUpdate.Rel r=CarUpdate.parse(relFile!=null?file(relFile):Update.get(CarUpdate.API+(t?"tags/test":"latest"),1<<20),t);
                if(r==null)throw new IOException("release");
                rel=got=r;a.prefs.edit().putString("car_rel",r.save()).putLong("car_rel_at",System.currentTimeMillis()).apply();}
            catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"car release: "+e);relState=manual?"확인 실패":null;}
            finally{relChecking=false;refresh();}
            if(got!=null&&CarUpdate.need(keptFor(got),got)&&!onCar(got)&&(manual||wifi()))prefetch(got);}}.start();
    }
    /** The bundle onto the phone, kept for sending without internet. */
    private void prefetch(final CarUpdate.Rel r){
        a.runOnUiThread(new Runnable(){public void run(){
            if(busy())return;up.stop=false;fetchCh=r.ch();
            go("fetch",new Thread("car-prefetch"){public void run(){
                try{fetch(r);msg=null;}
                catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"car bundle: "+e);msg=a.online()?"받기 실패 · "+e.getMessage():offlineText();}
                finally{refresh();}}});}});
    }
    /** The channel of the fetch under way. */
    private volatile String fetchCh;
    /** 차에 설치: the kept bundle read and checked again, then the question. */
    private void ask(final CarUpdate.Kept k){
        Log.i(MainActivity.TAG,"BTUP send tapped: "+k.name+(busy()?" · busy "+job:"")+(a.link==null?" · no link":""));
        if(busy())return;if(a.link==null){a.toast("차 연결 없음");return;}
        msg=null;up.stop=false;up.phase="확인 중";up.size=0;up.kbs=0;
        go(k.apkSha,new Thread("car-ask"){public void run(){
            try{confirm(CarUpdate.extract(new File(dir(),k.file()),dir(),key()));}
            catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"BTUP bundle: "+e);msg="실패 · "+e.getMessage();drop(k);}   // a kept bundle that does not read: gone, fetched again next time
            finally{refresh();}}});
    }
    /** 차: 받음 …, tapped: on with what the car has part of (the bundle sent last; after a restart of this app the kept
     *  one whose APK the car names). */
    private void again(){
        Map<String,String> c=car;CarUpdate.Bundle b=lastPicked;
        if(b!=null&&c!=null&&b.sha.equals(c.get("sha"))){send(b);return;}
        if(c!=null)for(CarUpdate.Kept k:shelf)if(k.apkSha.equals(c.get("sha"))){ask(k);return;}
        msg="저장된 버전 없음";refresh();
    }
    private static String when(long built){return built>0?" · "+at(built*1000):"";}
    /** The one question before anything goes: the car's build → the one to send (name, commit time) and its size. One that
     *  may not go (the car's build by now, an older one, a car that cannot take it) has no 보내기, only why. */
    private void confirm(final CarUpdate.Bundle b){
        a.runOnUiThread(new Runnable(){public void run(){
            Map<String,String> c=car;String no=CarUpdate.refuse(c,b);
            String m=com.veloster.vehicle.PhoneText.tr("차 앱 버전")+" "+(c==null||c.get("app")==null?"—":c.get("app")+when(num(c,"built")))
                +"\n→ "+com.veloster.vehicle.PhoneText.tr("보낼 버전")+" "+b.name+when(b.built)
                +"\n"+String.format(Locale.US,"%.1f MB · ",b.size/1048576.0)+(no!=null?com.veloster.vehicle.PhoneText.tr("보낼 수 없음")+" · "+com.veloster.vehicle.PhoneText.tr(no):com.veloster.vehicle.PhoneText.tr("블루투스로 전송 · 정차 시 차에서 설치"));
            Log.i(MainActivity.TAG,"BTUP ask: "+m.replace('\n',' ')+" · versionCode "+b.code);
            Sheet s=a.dlg("차에 설치").setMessage(m).setNegativeButton(no!=null?"닫기":"취소",null);
            if(no==null)s.setPositiveButton("보내기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){send(b);}});
            s.show();}});
    }
    /** The checked bundle (confirm's, or the one a cut link left: lastPicked) in parts. Never past the car's rule, the resume
     *  by itself neither. */
    void send(final CarUpdate.Bundle picked){
        if(busy()||picked==null)return;if(a.link==null){a.toast("차 연결 없음");return;}
        String no=CarUpdate.refuse(car,picked);if(no!=null){sent();msg="보낼 수 없음 · "+no;refresh();return;}
        msg=null;up.stop=false;
        if(picked.changes==null)a.prefs.edit().remove("car_news").remove("car_news_for").apply();
        else a.prefs.edit().putString("car_news",picked.changes).putString("car_news_for",picked.name).apply();   // shown beside 설치됨 once the car has it
        go(picked.sha,new Thread("car-up"){public void run(){
            try{CarUpdate.Bundle b=picked;
                final Transport.Link l=a.link;if(l==null)throw new IOException("연결 안 됨");
                resume=true;lastPicked=picked;a.prefs.edit().putString("car_sending",picked.sha).apply();   // its bundle stays on the phone until this ends (a fetch meanwhile does not take it)
                CarUpdate.Link k=new CarUpdate.Link(){public void send(String line)throws IOException{if(up.stop)throw new IOException("중지됨");l.send(line);}};
                String st=up.send(k,b,300000);
                sent();up.note(k,"phone rtt "+a.rtt+" ms");
                Log.i(MainActivity.TAG,"BTUP car says "+st);}
            catch(CarUpdate.Refused e){sent();msg="거부 · "+e.getMessage();picked.apk.delete();}
            catch(IOException e){Log.i(MainActivity.TAG,"BTUP send: "+e);msg=up.stop?"중지됨 · 보낸 부분은 차에 남음":a.link==null?"보내기 실패 · 연결 시 이어서 보내기":"보내기 실패 · "+e.getMessage();if(up.stop)sent();else a.toast("보내기 실패");}   // owner 12-10: a cut send is never shown as sent
            catch(InterruptedException e){sent();}
            finally{refresh();}}});
    }
    /** The release's bundle from GitHub: its size and sha256 as the release says (the PC installer's check), then kept. */
    private void fetch(CarUpdate.Rel r)throws IOException{
        File d=dir();d.mkdirs();File part=new File(d,"bundle.part");
        up.phase="받는 중";up.size=r.zipSize;up.have=0;up.kbs=0;
        java.net.HttpURLConnection c=relFile!=null?null:Update.open(r.zipUrl);long t0=System.currentTimeMillis();   // carrel test path: a local zip, the emulator has no TLS to GitHub
        try{InputStream in=c!=null?c.getInputStream():new java.io.FileInputStream(new File(a.getExternalFilesDir(null),"bundle-src.zip"));FileOutputStream o=new FileOutputStream(part);
            try{byte[] b=new byte[65536];int n;long got=0;while((n=in.read(b))>0){if(up.stop)throw new IOException("중지됨");o.write(b,0,n);got+=n;up.have=got;
                long ms=System.currentTimeMillis()-t0;if(ms>500)up.kbs=got/1024.0*1000/ms;if(got>r.zipSize)throw new IOException("크기 다름");}}
            finally{in.close();o.close();}}
        finally{if(c!=null)c.disconnect();}
        up.phase="확인 중";up.size=0;   // size · sha256 · signature: the row says so, not 받는 중 100 %
        keep(part,r.zipSize,r.zipSha);
    }
    /** A bundle that came (zip, of that size and sha256) onto the shelf (CarUpdate.store: whole and readable first, then the
     *  older one goes; the one being sent stays). */
    private synchronized void keep(File zip,long size,String zipSha)throws IOException{
        List<CarUpdate.Kept> l=CarUpdate.store(dir(),shelf,zip,size,zipSha,sending(),key());
        shelf=l;a.prefs.edit().putString("car_kept",CarUpdate.lines(l)).apply();
        Log.i(MainActivity.TAG,"BTUP bundle kept: "+l.get(0).name+" "+size+" B, "+l.size()+" on the phone");
    }
    /** The APK sha256 of the bundle being sent (prefs car_sending, set when its parts start), null: none. */
    private String sending(){return a.prefs.getString("car_sending",null);}
    /** A send is over (the car has it, refused it, or it was stopped): its bundle no longer held, the shelf down to the newest. */
    private synchronized void sent(){
        resume=false;a.prefs.edit().remove("car_sending").apply();
        shelf=CarUpdate.tidy(dir(),shelf,null);a.prefs.edit().putString("car_kept",CarUpdate.lines(shelf)).apply();
    }
    private synchronized void drop(CarUpdate.Kept k){
        List<CarUpdate.Kept> l=new java.util.ArrayList<CarUpdate.Kept>(shelf);l.remove(k);new File(dir(),k.file()).delete();
        shelf=l;a.prefs.edit().putString("car_kept",CarUpdate.lines(l)).apply();
    }
    /** Test path (--es carkeep a.zip,b.zip, debug builds): files/NAME onto the shelf as if fetched, in that order (the last
     *  one the newest fetch). */
    void keepFiles(final String[] names){
        go("fetch",new Thread("car-keep"){public void run(){up.phase="확인 중";up.size=0;
            for(String n:names)try{File f=new File(a.getExternalFilesDir(null),n.trim());dir().mkdirs();keep(f,f.length(),com.veloster.vehicle.BtUpdate.sha256(f));}
                catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"carkeep "+n+": "+e);}
            refresh();}});
    }
    private String file(String n)throws IOException{InputStream in=new java.io.FileInputStream(new File(a.getExternalFilesDir(null),n));
        try{java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int k;while((k=in.read(b))>0)o.write(b,0,k);return o.toString("UTF-8");}finally{in.close();}}

    /** 속도 측정 (1 MB each way): the screen, prefs, the phone's log and the car's. */
    void probe(){
        if(busy())return;final Transport.Link l=a.link;if(l==null){a.toast("차 연결 없음");return;}
        up.stop=false;
        go("probe",new Thread("car-probe"){public void run(){
            try{CarUpdate.Link k=new CarUpdate.Link(){public void send(String line)throws IOException{if(up.stop)throw new IOException("중지됨");l.send(line);}};
                String s=up.probe(k);   // rtt goes to the car log (note)
                speed=s;a.prefs.edit().putString("car_speed",s).apply();up.note(k,"phone rtt "+a.rtt+" ms");}
            catch(IOException|InterruptedException e){speed="실패 · "+e.getMessage();}
            finally{refresh();}}});
    }
}
