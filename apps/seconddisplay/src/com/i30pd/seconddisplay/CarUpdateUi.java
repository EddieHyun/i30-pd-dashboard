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

/** 설정 → 업데이트, the car's rows (CarUpdate): its build, the release to compare with (정식 / 테스트), 차 업데이트 (the bundle
 *  from GitHub, then the parts over Bluetooth with %, KB/s and the time left), what the car says (정차 시 설치, 차 화면에서
 *  확인, 설치됨, 실패 · why), 속도 측정. A send cut by the link goes on by itself when the car is back and says how far it got. */
final class CarUpdateUi {
    private final MainActivity a;
    final CarUpdate up=new CarUpdate(new CarUpdate.Log(){public void i(String s){Log.i(MainActivity.TAG,s);}});
    /** The car's last {"up"} line (reader thread writes). */
    private volatile Map<String,String> car;
    private volatile CarUpdate.Rel rel;private volatile String relState,msg,speed;private volatile boolean relChecking,resume;
    private Thread work;
    CarUpdateUi(MainActivity a){this.a=a;speed=a.prefs.getString("car_speed",null);}

    private File dir(){return new File(a.getExternalFilesDir(null),"carupdate");}
    private boolean test(){Map<String,String> c=car;String ch=a.prefs.getString("car_ch",null);
        return ch!=null?ch.equals("test"):c!=null&&c.get("app")!=null&&c.get("app").startsWith("test-");}   // 자동: the channel the car's build came from

    /** An {"up"} line (reader thread). */
    void line(Frame f){
        Map<String,String> c=new HashMap<String,String>(f.fields);boolean first=car==null;car=c;up.line(c);
        if(first&&rel==null)check(false);
        if(resume&&"recv".equals(c.get("up"))&&!busy())send();   // the car is back and says how far: on from there
        if("done".equals(c.get("up")))clean();   // installed: the phone's copy goes (a refusal cleans in send)
        refresh();
    }
    private boolean busy(){Thread w=work;return w!=null&&w.isAlive();}
    void offline(){car=null;}

    private void refresh(){a.runOnUiThread(new Runnable(){public void run(){if(a.screen!=null&&a.screen.open()&&a.screen.group==SettingsScreen.UPDATE)a.screen.refresh();}});}
    private final Runnable tick=new Runnable(){public void run(){refresh();if(busy())a.board.postDelayed(this,500);}};

    void rows(List<String> it,List<Runnable> ac){
        final Map<String,String> c=car;final CarUpdate.Rel r=rel;
        put(it,ac,"ⓘ 차 판 "+(c==null?"연결 시 표시":c.get("app")),null);
        put(it,ac,"차 채널: "+(test()?"테스트":"정식"),new Runnable(){public void run(){
            a.prefs.edit().putString("car_ch",test()?"stable":"test").apply();rel=null;check(true);}});
        boolean fresh=c!=null&&CarUpdate.newer(r,c.get("apk"));
        put(it,ac,fresh?"▶ 차 새 판: "+r.title:"차 새 판: "+(relChecking?"확인 중":relState!=null?relState:r==null?"지금 확인":c==null?r.title:c.get("apk")==null?"차 확인 중":"최신 판"),new Runnable(){public void run(){
            Map<String,String> c=car;
            if(c!=null&&CarUpdate.newer(rel,c.get("apk"))){ask();return;}
            check(true);}});
        if(busy()){long pc=up.size>0?up.have*100/up.size:0,eta=up.eta();
            put(it,ac,up.phase+" "+pc+" %"+(up.kbs>0?String.format(Locale.US," · %.0f KB/s",up.kbs):"")+(eta>=0?String.format(Locale.US," · 남은 %d:%02d",eta/60,eta%60):""),new Runnable(){public void run(){
                a.dlg("보내기 멈춤").setMessage("받은 데까지 차에 남음 · 다시 누르면 이어 보내기").setPositiveButton("멈춤",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){up.stop=true;resume=false;}}).setNegativeButton("취소",null).show();}});
            put(it,ac,"줄 간격: "+up.gaps(),null);}
        String s=c==null?null:carState(c);
        if(s!=null)put(it,ac,"차: "+s,"recv".equals(c.get("up"))&&!busy()?new Runnable(){public void run(){if(rel!=null)send();else check(true);}}:null);
        if(msg!=null&&!busy())put(it,ac,msg,null);
        put(it,ac,"속도 측정: "+(speed==null?"1 MB 왕복":speed),new Runnable(){public void run(){probe();}});
    }
    private static void put(List<String> it,List<Runnable> ac,String s,Runnable r){it.add(s);ac.add(r);}
    /** The car's state in a few words; null when there is nothing to say. */
    static String carState(Map<String,String> c){
        String u=c.get("up");if(u==null)return null;
        if(u.equals("recv"))return String.format(Locale.US,"받은 데까지 %.1f / %.1f MB",num(c,"have")/1048576.0,num(c,"size")/1048576.0);
        if(u.equals("check"))return "확인 중";
        if(u.equals("park"))return "정차 시 설치 · "+c.get("name");
        if(u.equals("ask"))return "차 화면에서 설치 확인";
        if(u.equals("install"))return "설치 중";
        if(u.equals("done"))return "설치됨 "+c.get("name");
        if(u.equals("fail"))return "실패 · "+c.get("why");
        return null;
    }
    private static long num(Map<String,String> c,String k){try{return Long.parseLong(c.get(k));}catch(RuntimeException e){return 0;}}

    /** The release of the chosen channel (GitHub API, one small GET). */
    void check(final boolean manual){
        if(relChecking)return;relChecking=true;relState=null;refresh();
        final boolean t=test();
        new Thread("car-rel"){public void run(){
            try{CarUpdate.Rel r=CarUpdate.parse(Update.get(CarUpdate.API+(t?"tags/test":"latest"),1<<20),t);
                if(r==null)throw new IOException("release");rel=r;relState=null;}
            catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"car release: "+e);relState=manual?"확인 실패":null;}
            finally{relChecking=false;refresh();}}}.start();
    }
    private void ask(){
        final Map<String,String> c=car;final CarUpdate.Rel r=rel;if(c==null||r==null)return;
        a.dlg("차 업데이트").setMessage(c.get("app")+" → "+r.title+"\n"+String.format(Locale.US,"%.0f MB",r.zipSize/1048576.0)+" · "+com.veloster.vehicle.PhoneText.tr("블루투스로 보냄 · 정차 시 차에서 설치"))
            .setPositiveButton("보내기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){send();}}).setNegativeButton("취소",null).show();
    }
    /** 차 업데이트: the bundle (kept until the car says done or refused), then the parts. */
    void send(){
        if(busy())return;if(a.link==null){a.toast("연결 안 됨");return;}
        final CarUpdate.Rel r=rel;if(r==null){check(true);return;}
        msg=null;up.stop=false;
        work=new Thread("car-up"){public void run(){
            try{File d=dir();d.mkdirs();File zip=new File(d,"bundle.zip");
                if(!zip.isFile()||zip.length()!=r.zipSize||!com.veloster.vehicle.BtUpdate.sha256(zip).equals(r.zipSha))fetch(r,zip);
                CarUpdate.Bundle b=CarUpdate.extract(zip,d);
                final Transport.Link l=a.link;if(l==null)throw new IOException("연결 안 됨");
                resume=true;
                String st=up.send(new CarUpdate.Link(){public void send(String line)throws IOException{if(up.stop)throw new IOException("멈춤");l.send(line);}},b,300000);
                resume=false;up.note(new CarUpdate.Link(){public void send(String line)throws IOException{l.send(line);}},"phone rtt "+a.rtt+" ms");
                Log.i(MainActivity.TAG,"BTUP car says "+st);}
            catch(CarUpdate.Refused e){resume=false;msg="거절 · "+e.getMessage();clean();}
            catch(IOException e){Log.i(MainActivity.TAG,"BTUP send: "+e);msg=up.stop?"멈춤 · 받은 데까지 차에 남음":a.link==null?"끊김 · 연결 시 이어 보내기":"실패 · "+e.getMessage();if(up.stop)resume=false;}
            catch(InterruptedException e){resume=false;}
            finally{refresh();}}};
        work.start();a.board.post(tick);
    }
    private void fetch(CarUpdate.Rel r,File zip)throws IOException{
        up.phase="받는 중";up.size=r.zipSize;up.have=0;
        java.net.HttpURLConnection c=Update.open(r.zipUrl);
        try{InputStream in=c.getInputStream();FileOutputStream o=new FileOutputStream(zip);
            try{byte[] b=new byte[65536];int n;long got=0;while((n=in.read(b))>0){if(up.stop)throw new IOException("멈춤");o.write(b,0,n);got+=n;up.have=got;if(got>r.zipSize)throw new IOException("크기 다름");}}
            finally{in.close();o.close();}}
        finally{c.disconnect();}
        if(zip.length()!=r.zipSize||!com.veloster.vehicle.BtUpdate.sha256(zip).equals(r.zipSha)){zip.delete();throw new IOException("파일 확인 실패");}   // the release's size and sha256, as the PC installer checks
    }
    private void clean(){File[] f=dir().listFiles();if(f!=null)for(File x:f)x.delete();}
    /** 속도 측정 (1 MB each way): the screen, prefs, the phone's log and the car's. */
    void probe(){
        if(busy())return;final Transport.Link l=a.link;if(l==null){a.toast("연결 안 됨");return;}
        up.stop=false;
        work=new Thread("car-probe"){public void run(){
            try{String s=up.probe(new CarUpdate.Link(){public void send(String line)throws IOException{if(up.stop)throw new IOException("멈춤");l.send(line);}})+" · rtt "+a.rtt+" ms";
                speed=s;a.prefs.edit().putString("car_speed",s).apply();up.note(new CarUpdate.Link(){public void send(String line)throws IOException{l.send(line);}},"phone rtt "+a.rtt+" ms");}
            catch(IOException|InterruptedException e){speed="실패 · "+e.getMessage();}
            finally{refresh();}}};
        work.start();a.board.post(tick);
    }
}
