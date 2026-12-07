package com.i30pd.seconddisplay;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Map;
import java.util.UUID;

/** 세컨드 디스플레이: waits as an RFCOMM server (SPP UUID, so the head unit's flag reads "MAC sdp") for the dashboard's
 *  CarBtOut lines and shows many values large, landscape, screen kept on. After a drop it listens again.
 *  Test path: `adb push x.jsonl /sdcard/Android/data/com.i30pd.seconddisplay/files/` then
 *  `am start -S -n com.i30pd.seconddisplay/.MainActivity --es replay x.jsonl` plays the file in a loop at 10 lines a second. */
public final class MainActivity extends Activity {
    static final String TAG="SecondDisplay";
    static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    final Frame frame=new Frame();
    volatile Map<String,Double> values;volatile String shift="false",status="시작 중";volatile long lastAt;volatile int lines;
    volatile boolean alive=true;volatile BluetoothServerSocket server;volatile BluetoothSocket client;Thread reader;Board board;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        board=new Board(this);setContentView(board);
        final String replay=getIntent().getStringExtra("replay");
        reader=new Thread("bt-rx"){public void run(){if(replay!=null)replay(replay);else listen();}};reader.start();
    }
    @Override protected void onResume(){super.onResume();
        board.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);}
    @Override protected void onDestroy(){alive=false;close();if(reader!=null)reader.interrupt();super.onDestroy();}
    void close(){try{if(server!=null)server.close();}catch(IOException e){}try{if(client!=null)client.close();}catch(IOException e){}}

    void listen(){
        while(alive){
            try{
                BluetoothAdapter ad=BluetoothAdapter.getDefaultAdapter();
                if(ad==null||!ad.isEnabled()){status="블루투스 꺼짐";Thread.sleep(3000);continue;}
                status="대기 중 · "+ad.getName();
                server=ad.listenUsingRfcommWithServiceRecord("i30pd",SPP);
                BluetoothSocket s=server.accept();server.close();server=null;client=s;
                String who=s.getRemoteDevice().getName();status="연결됨 · "+(who!=null?who:s.getRemoteDevice().getAddress());
                Log.i(TAG,"connected "+s.getRemoteDevice().getAddress());
                read(s.getInputStream(),0);
            }catch(InterruptedException e){return;}
            catch(IOException e){Log.i(TAG,"dropped: "+e);}
            finally{close();client=null;server=null;}
            if(alive){status="끊김 · 다시 대기";SystemClock.sleep(1000);}
        }
    }
    void replay(String name){
        java.io.File f=new java.io.File(getExternalFilesDir(null),name);
        while(alive){status="시험 재생 · "+name;
            try{InputStream in=new java.io.FileInputStream(f);try{read(in,100);}finally{in.close();}}
            catch(IOException e){status="시험 파일 없음 · "+f;SystemClock.sleep(2000);}
        }
    }
    /** Lines until the stream ends; pace>0 sleeps that many ms after each line (replay). */
    void read(InputStream in,int pace)throws IOException{
        BufferedReader r=new BufferedReader(new InputStreamReader(in,"UTF-8"));String line;
        while(alive&&(line=r.readLine())!=null){
            if(frame.feed(line)&&frame.values!=null){values=frame.values;String sh=frame.fields.get("shift");shift=sh!=null?sh:"false";}
            lastAt=SystemClock.uptimeMillis();lines++;
            if(pace>0)SystemClock.sleep(pace);
        }
    }

    /** The screen: a status line, speed · gear · rpm on the left, a 4 × 4 grid of tiles on the right. Redrawn 10 times a second. */
    static final class Board extends View {
        final MainActivity a;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final RectF r=new RectF();
        // label in the outlet, shown name, unit, format. ponytail: units fixed here (the outlet sends none); torque follows the
        // head unit's 토크 단위 setting, so this reads N·m only at the default.
        static final String[][] TILES={
            {"부스트 (계산)","부스트","bar","%.2f"},{"냉각수 온도","수온","°C","%.0f"},{"유온 (ECU 후보)|유온","유온","°C","%.0f"},{"흡기 온도","흡기온","°C","%.0f"},
            {"스로틀 개도","스로틀","%","%.0f"},{"가속 페달","가속 페달","%","%.0f"},{"브레이크 압력","브레이크","bar","%.1f"},{"엔진 부하","엔진 부하","%","%.0f"},
            {"횡가속","횡 G","G","%.2f"},{"종가속","종 G","G","%.2f"},{"출력 (계산)","출력","PS","%.0f"},{"토크 (계산)","토크","N·m","%.0f"},
            {"배터리 전압","배터리","V","%.1f"},{"외기 온도","외기온","°C","%.1f"},{"DCT 홀수단 클러치 온도","클러치 홀/짝","°C","%.0f|DCT 짝수단 클러치 온도"},{"연료 잔량","연료","%","%.0f"}};
        Board(MainActivity a){super(a);this.a=a;setBackgroundColor(0xff000000);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));}

        static Double pick(Map<String,Double> v,String keys){
            if(v==null)return null;for(String k:keys.split("\\|")){Double d=v.get(k);if(d!=null)return d;}return null;}
        static String fmt(String f,Double d){if(d==null)return "—";String s=String.format(java.util.Locale.US,f,d);return s.matches("-0[.0]*")?s.substring(1):s;}

        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();float u=h/100f;Map<String,Double> v=a.values;
            long age=a.lastAt==0?-1:SystemClock.uptimeMillis()-a.lastAt;boolean fresh=age>=0&&age<2000;
            // status line
            p.setTextAlign(Paint.Align.LEFT);p.setTextSize(4.2f*u);p.setColor(fresh?0xff4caf50:0xffff9800);
            c.drawText("● "+a.status,2*u,5.5f*u,p);
            p.setTextAlign(Paint.Align.RIGHT);p.setColor(0xff9e9e9e);
            c.drawText(age<0?"수신 없음":"마지막 수신 "+(age<1000?age+" ms":age/1000+" 초")+" 전 · "+a.lines+"줄",w-2*u,5.5f*u,p);
            boolean stale=!fresh;int fg=stale?0xff616161:0xffffffff;
            // left: speed, gear, rpm bar
            float lw=w*0.36f;Double rpm=pick(v,"엔진 회전수"),spd=pick(v,"차량 속도");
            p.setTextAlign(Paint.Align.CENTER);p.setColor(fg);p.setTextSize(34*u);
            c.drawText(spd==null?"—":String.valueOf(Math.round(spd)),lw/2,45*u,p);
            p.setTextSize(5*u);p.setColor(0xff9e9e9e);c.drawText("km/h",lw/2,52*u,p);
            p.setTextSize(20*u);p.setColor(stale?fg:0xff29b6f6);c.drawText(gear(v),lw/2,76*u,p);
            float bx=3*u,by=84*u,bw=lw-6*u,bh=7*u,f=rpm==null?0:(float)Math.min(1,rpm/7000);
            p.setColor(0xff212121);r.set(bx,by,bx+bw,by+bh);c.drawRoundRect(r,u,u,p);
            p.setColor("true".equals(a.shift)?0xffff1744:f>0.8f?0xffffc400:0xff29b6f6);r.set(bx,by,bx+bw*f,by+bh);c.drawRoundRect(r,u,u,p);
            p.setTextSize(5.5f*u);p.setColor(fg);c.drawText(rpm==null?"— rpm":Math.round(rpm)+" rpm",lw/2,98*u,p);
            // right: 4 x 4 tiles
            float gx=lw,gy=9*u,cw=(w-gx-u)/4,ch=(h-gy-u)/4;
            for(int i=0;i<TILES.length;i++){String[] t=TILES[i];float x=gx+(i%4)*cw,y=gy+(i/4)*ch;
                p.setColor(0xff151515);r.set(x+u*0.6f,y+u*0.6f,x+cw-u*0.6f,y+ch-u*0.6f);c.drawRoundRect(r,1.5f*u,1.5f*u,p);
                p.setTextAlign(Paint.Align.LEFT);p.setTextSize(3.6f*u);p.setColor(0xff9e9e9e);c.drawText(t[1],x+2.2f*u,y+5.6f*u,p);
                p.setTextAlign(Paint.Align.RIGHT);c.drawText(t[2],x+cw-2.2f*u,y+5.6f*u,p);
                String[] f2=t[3].split("\\|");String txt=fmt(f2[0],pick(v,t[0]));if(f2.length>1)txt+=" / "+fmt(f2[0],pick(v,f2[1]));
                p.setTextAlign(Paint.Align.CENTER);p.setColor(fg);p.setTextSize((f2.length>1?8:11)*u);c.drawText(txt,x+cw/2,y+ch-5*u,p);}
            postInvalidateDelayed(100);
        }
        /** EMS gear 1..7 when driving, else the lever (0 P, 1 R, 2 N, 3 D, 4 M), as Telemetry.gearLabel / selectorLabel. */
        static String gear(Map<String,Double> v){
            Double g=pick(v,"EMS 기어"),l=pick(v,"변속 레버");
            if(g!=null&&g>=1&&g<=7)return String.valueOf(Math.round(g));
            if(l!=null){int k=(int)Math.round(l);if(k>=0&&k<=4)return "PRNDM".substring(k,k+1);}
            return g!=null&&g==0?"N":"—";
        }
    }
}
