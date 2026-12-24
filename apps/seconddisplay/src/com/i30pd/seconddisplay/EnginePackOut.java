package com.i30pd.seconddisplay;

import com.veloster.vehicle.BtUpdate;
import com.veloster.vehicle.EnginePackIn;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** 녹음 엔진음 음원팩 (from upstream 1fbe28d3): 설정 → 소리 → 녹음 음원팩. The car has no internet: the phone fetches upstream's
 *  release asset (EnginePackIn.URL: NEMESIS recordings, AGPL-3.0, its license and SOURCE.json inside, not in this app),
 *  keeps it only when it is the pinned size and SHA-256, and sends it to the car over the link (EnginePackIn has the
 *  protocol and the car's checks), one part at a time. Nothing is fetched or sent without a tap. */
final class EnginePackOut {
    private EnginePackOut(){}
    static final String FILE="vn-engine-nemesis-v1.zip";
    static final int PART=6144;
    /** What the row says while something runs ("" idle). */
    static volatile String busy="";
    /** The car's answer to ask: 1 has it, 0 not, -1 not known (no car yet, or an older car that does not answer). */
    static volatile int carHas=-1;
    private static final LinkedBlockingQueue<Map<String,Object>> acks=new LinkedBlockingQueue<Map<String,Object>>();

    static File file(MainActivity a){return new File(a.getFilesDir(),FILE);}
    static boolean kept(MainActivity a){return file(a).length()==EnginePackIn.SIZE;}   // its sha256 was checked before it was kept
    /** The row's value. */
    static String state(MainActivity a){
        if(!busy.isEmpty())return busy;
        if(carHas==1)return "차에 있음";
        if(!kept(a))return "받기 · 2.1 MB";
        return a.link!=null?"차로 보내기":"폰에 있음 · 연결 시 보내기";
    }
    /** Ask the car whether it has the pack (SoundSheet, when the rows are built with a car). */
    static void ask(MainActivity a){if(a.link!=null&&busy.isEmpty())a.send("{\"cmd\":\"pack\",\"a\":\"ask\"}");}
    /** {"ack":"pack",..} from the car (the reader thread). */
    static void ack(final MainActivity a,Map<String,Object> v){
        if(!busy.isEmpty()){acks.offer(v);return;}
        if("idle".equals(v.get("r"))){Object h=v.get("have");int was=carHas;carHas=h instanceof Number&&((Number)h).intValue()==1?1:0;
            if(was!=carHas)refresh(a);}
    }
    /** The open 설정 group again (its rows only: the scroll stays). */
    static void refresh(final MainActivity a){a.runOnUiThread(new Runnable(){public void run(){if(a.screen!=null)a.screen.refresh();}});}
    private static void progress(MainActivity a,String what,long done){String was=busy;busy=what+" "+done*100/EnginePackIn.SIZE/5*5+" %";if(!busy.equals(was))refresh(a);}
    static void tap(final MainActivity a){
        if(!busy.isEmpty()){a.toast(busy);return;}
        if(!kept(a)){
            a.dlg("녹음 엔진음 음원팩").setMessage("NEMESIS 녹음 6종 · 2.1 MB\nAGPL-3.0 · 원작 릴리스에서 받기\n인터넷 필요")
                .setNegativeButton("취소",null).setPositiveButton("받기",new android.content.DialogInterface.OnClickListener(){
                    public void onClick(android.content.DialogInterface x,int w){fetch(a);}}).show();return;}
        if(a.link==null){a.toast("차 연결 시 보내기");return;}
        if(carHas==1){a.dlg("녹음 엔진음 음원팩").setMessage("차에 있음").setNegativeButton("닫기",null)
            .setPositiveButton("다시 보내기",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface x,int w){send(a);}}).show();return;}
        send(a);
    }
    private static void fetch(final MainActivity a){
        if(!a.online()){a.toast("인터넷 필요");return;}
        busy="받는 중";refresh(a);
        new Thread("engine-pack-get"){public void run(){String said;
            try{byte[] b=get(a,EnginePackIn.URL);
                if(b.length!=EnginePackIn.SIZE||!EnginePackIn.SHA.equals(sha(b)))throw new IOException("sha256");
                File t=new File(a.getFilesDir(),FILE+".new");FileOutputStream o=new FileOutputStream(t);try{o.write(b);}finally{o.close();}
                if(!t.renameTo(file(a)))throw new IOException("rename");
                said="음원팩 받음";}
            catch(IOException|RuntimeException e){android.util.Log.i(MainActivity.TAG,"engine pack get: "+e);said="받기 실패";}
            busy="";a.toast(said);refresh(a);}}.start();
    }
    private static byte[] get(MainActivity a,String url)throws IOException{
        java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
        try{c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(true);
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            InputStream in=c.getInputStream();java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream(EnginePackIn.SIZE);byte[] b=new byte[16384];int n;
            try{while((n=in.read(b))>0){o.write(b,0,n);if(o.size()>EnginePackIn.SIZE)throw new IOException("too big");
                progress(a,"받는 중",o.size());}}finally{in.close();}
            return o.toByteArray();}
        finally{c.disconnect();}
    }
    static String sha(byte[] b){
        try{StringBuilder s=new StringBuilder();for(byte v:java.security.MessageDigest.getInstance("SHA-256").digest(b))s.append(String.format(java.util.Locale.US,"%02x",v&255));return s.toString();}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    /** One part, then its answer: the car says how far it has (a resume, or back to it after a gap). */
    private static void send(final MainActivity a){
        busy="보내는 중";acks.clear();refresh(a);
        new Thread("engine-pack-send"){public void run(){String said="보내기 실패";
            try{RandomAccessFile f=new RandomAccessFile(file(a),"r");
                try{Map<String,Object> v=say(a,"{\"cmd\":\"pack\",\"a\":\"begin\",\"sha\":\""+EnginePackIn.SHA+"\",\"size\":"+EnginePackIn.SIZE+"}",8);
                    byte[] b=new byte[PART];long got=got(v);
                    while(v!=null&&"recv".equals(v.get("r"))&&got<EnginePackIn.SIZE&&a.link!=null){
                        int n=(int)Math.min(PART,EnginePackIn.SIZE-got);f.seek(got);f.readFully(b,0,n);
                        v=say(a,"{\"cmd\":\"pack\",\"a\":\"part\",\"o\":"+got+",\"d\":\""+BtUpdate.b64(b,0,n)+"\"}",10);got=got(v);
                        progress(a,"보내는 중",Math.max(0,got));}
                    if(got==EnginePackIn.SIZE){busy="차에서 확인 중";refresh(a);v=say(a,"{\"cmd\":\"pack\",\"a\":\"end\"}",60);}
                    if(v!=null&&"done".equals(v.get("r"))){carHas=1;said="차에 음원팩 넣음";}
                    else android.util.Log.i(MainActivity.TAG,"engine pack send: "+v);}
                finally{f.close();}}
            catch(IOException|InterruptedException|RuntimeException e){android.util.Log.i(MainActivity.TAG,"engine pack send: "+e);}
            busy="";a.toast(said);refresh(a);}}.start();
    }
    private static Map<String,Object> say(MainActivity a,String line,int seconds)throws InterruptedException{
        acks.clear();a.send(line);return acks.poll(seconds,TimeUnit.SECONDS);
    }
    private static long got(Map<String,Object> v){Object g=v==null?null:v.get("got");return g instanceof Number?((Number)g).longValue():-1;}
}
