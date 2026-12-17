package com.veloster.carplayhub;

import com.veloster.i18n.UiText;
import com.veloster.vehicle.UsbDebugControl;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Hidden USB 디버깅 A/B 시험 (USB 디버깅 card held, docs/USB_DEBUG_AB_ko.md). A = the Factory Test lines the USB 디버깅 button
 * sends on the PD (UsbDebugControl), B = MiscManager.setSystem(5/6) alone, as upstream does. After each press the values
 * below are read every 100 ms for 30 s and each change is written with its ms from the press; the lines go to logcat
 * (`USBAB`) and to /sdcard/i30pd_usbab/ for the Pi to pull. Changes nothing by itself: only its buttons switch the port.
 */
final class UsbAbPanel {
    private static final String TAG="VNCarPlayHub";
    static final File DIR=new File("/sdcard/i30pd_usbab");
    private static final String[] NAMES={"sys.usb.config","sys.usb.state","persist.sys.dipo.state","persist.sys.usb.config",
        "android0/state","android0/functions","android0/enable","dwc"};
    private static final int[] WAITS={5,10,20,30};
    private final Activity activity;
    private final UsbWatch watch=new UsbWatch();
    private final List<String> lines=new ArrayList<String>();
    private final String file="usbab-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date())+".txt";
    private volatile long until;
    private volatile boolean watching,busy;
    private int wait=1;   // WAITS index: 10 s
    private TextView state,log;
    private boolean ium;
    UsbAbPanel(Activity activity){this.activity=activity;}

    void show(final LinearLayout parent){
        parent.addView(Look.note(activity,UiText.t("A = Factory Test 줄 · B = setSystem(5/6) · 누른 뒤 30초 기록")));
        LinearLayout r1=row(parent);
        button(r1,UiText.t("A 켜기"),new Runnable(){public void run(){act("A on",new Step(){public void run()throws Exception{a(true);}});}});
        button(r1,UiText.t("A 끄기"),new Runnable(){public void run(){act("A off",new Step(){public void run()throws Exception{a(false);}});}});
        button(r1,UiText.t("B 켜기"),new Runnable(){public void run(){act("B on",new Step(){public void run()throws Exception{b(true);}});}});
        button(r1,UiText.t("B 끄기 · 복구"),new Runnable(){public void run(){act("B off",new Step(){public void run()throws Exception{b(false);}});}});
        LinearLayout r2=row(parent);
        button(r2,UiText.t("자동 왕복 A"),new Runnable(){public void run(){round(true);}});
        button(r2,UiText.t("자동 왕복 B"),new Runnable(){public void run(){round(false);}});
        final TextView w=button(r2,waitText(),null);
        w.setOnClickListener(new android.view.View.OnClickListener(){public void onClick(android.view.View v){wait=(wait+1)%WAITS.length;w.setText(waitText());}});
        LinearLayout r3=row(parent);
        button(r3,UiText.t("상태 다시 읽기"),new Runnable(){public void run(){watch.reset();watchFor(0);}});
        button(r3,UiText.t("기록 저장"),new Runnable(){public void run(){new Thread(new Runnable(){public void run(){say(save());}},"vn-usbab-save").start();}});
        state=Look.note(activity,"");parent.addView(state);
        log=Look.label(activity,"",13,Look.MUT,false);log.setTypeface(android.graphics.Typeface.MONOSPACE);log.setPadding(6,4,6,8);parent.addView(log);
        ium=UsbDebugControl.immediate();watch.reset();watchFor(0);
    }
    private String waitText(){return UiText.t("대기")+" "+WAITS[wait]+UiText.t("초");}
    private LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(activity);parent.addView(r);return r;}
    private TextView button(LinearLayout row,String text,final Runnable action){
        TextView v=Look.button(activity,text);
        if(action!=null)v.setOnClickListener(new android.view.View.OnClickListener(){public void onClick(android.view.View view){action.run();}});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,46,1);p.topMargin=8;if(row.getChildCount()>0)p.leftMargin=8;row.addView(v,p);return v;}

    private interface Step{void run()throws Exception;}
    private void act(final String what,final Step step){
        if(busy){say(UiText.t("시험 진행 중"));return;}busy=true;
        new Thread(new Runnable(){public void run(){
            try{press(what);step.run();}catch(Exception e){add(watch.step(what+" failed: "+e,SystemClock.elapsedRealtime()));}
            finally{busy=false;}
        }},"vn-usbab").start();
    }
    /** 자동 왕복: off, wait, on, by itself — the Pi on this port loses adb in between and cannot press anything. */
    private void round(final boolean viaA){
        final int seconds=WAITS[wait];final String m=viaA?"A":"B";
        act(m+" round "+seconds+" s",new Step(){public void run()throws Exception{
            press(m+" off");if(viaA)a(false);else b(false);
            Thread.sleep(seconds*1000L);
            press(m+" on");if(viaA)a(true);else b(true);
        }});
    }
    private void press(String what){add(watch.press(what,SystemClock.elapsedRealtime()));watchFor(30000);}
    /** A: the PD's Factory Test lines only (no setSystem, unlike UsbDebugControl.request's OFF with a debug boot pending). */
    private void a(boolean on)throws Exception{
        for(byte[] line:UsbDebugControl.factoryLines(on)){
            activity.sendBroadcast(new Intent("intent.action.FACTORY_TEST").putExtra("intent.extra.FACTORY_TEST",line));
            add(watch.step(String.format(Locale.US,"sent %02X %02X",line[0],line[1]),SystemClock.elapsedRealtime()));
            Thread.sleep(800);
        }
    }
    /** B: upstream's MiscManager.setSystem(5 on, 6 off). On the PD this may only store persist.sys.dipo.state (4f943ef2). */
    private void b(boolean on)throws Exception{
        Class<?> type=Class.forName("com.hkmc.misc.MiscManager");
        Object manager=type.getConstructor(Context.class).newInstance(activity);
        Object ok=type.getMethod("setSystem",Integer.TYPE).invoke(manager,Integer.valueOf(on?5:6));
        add(watch.step("setSystem("+(on?5:6)+") = "+ok,SystemClock.elapsedRealtime()));
    }

    /** Reads every 100 ms until `until`; one thread, a press only moves the end. Saves the file when it stops. */
    private synchronized void watchFor(long ms){
        until=Math.max(until,SystemClock.elapsedRealtime()+ms);
        if(watching)return;watching=true;
        new Thread(new Runnable(){public void run(){
            while(true){
                String[] v=values();
                for(String line:watch.read(NAMES,v,SystemClock.elapsedRealtime()))add(line);
                draw(v);
                try{Thread.sleep(100);}catch(InterruptedException e){}
                synchronized(UsbAbPanel.this){if(SystemClock.elapsedRealtime()>=until){watching=false;break;}}   // a press now starts a new thread
            }
            if(lines.size()>1)save();
        }},"vn-usbab-watch").start();
    }
    private String[] values(){
        String a="/sys/class/android_usb/android0/";
        return new String[]{HubActivity.prop(NAMES[0]),HubActivity.prop(NAMES[1]),HubActivity.prop(NAMES[2]),HubActivity.prop(NAMES[3]),
            first(a+"state"),first(a+"functions"),first(a+"enable"),dwc()};
    }
    private static String first(String path){
        try{BufferedReader r=new BufferedReader(new FileReader(path));try{String s=r.readLine();return s==null?"":s.trim();}finally{r.close();}}
        catch(Exception e){return "-";}
    }
    /** The DWC3 modules rsd loads at boot (dwc_usb3, dwc3_tcc): loaded or not, from /proc/modules. */
    private static String dwc(){
        StringBuilder b=new StringBuilder();
        try{BufferedReader r=new BufferedReader(new FileReader("/proc/modules"));
            try{for(String s;(s=r.readLine())!=null;)if(s.startsWith("dwc"))b.append(b.length()>0?",":"").append(s.substring(0,s.indexOf(' ')<0?s.length():s.indexOf(' ')));}
            finally{r.close();}}
        catch(Exception e){return "-";}
        return b.length()==0?"none":b.toString();
    }

    private void add(String line){
        String stamped=new SimpleDateFormat("HH:mm:ss.SSS",Locale.US).format(new Date())+" "+line;
        Log.i(TAG,line);
        synchronized(lines){lines.add(stamped);}
    }
    private String save(){
        try{
            if(!DIR.isDirectory()&&!DIR.mkdirs())throw new java.io.IOException("mkdir");
            FileWriter out=new FileWriter(new File(DIR,file));
            try{synchronized(lines){for(String s:lines)out.write(s+"\n");}}finally{out.close();}
            return UiText.t("저장됨")+" "+DIR+"/"+file;
        }catch(Exception e){return UiText.t("저장 실패")+" "+e.getClass().getSimpleName();}
    }
    private void say(final String text){activity.runOnUiThread(new Runnable(){public void run(){
        android.widget.Toast.makeText(activity,text,android.widget.Toast.LENGTH_LONG).show();}});}
    private void draw(final String[] v){
        final String tail;
        synchronized(lines){StringBuilder b=new StringBuilder();for(int i=Math.max(0,lines.size()-14);i<lines.size();i++)b.append(lines.get(i)).append('\n');tail=b.toString();}
        activity.runOnUiThread(new Runnable(){public void run(){
            if(state==null||log==null)return;
            StringBuilder s=new StringBuilder();
            for(int i=0;i<NAMES.length;i++)s.append(NAMES[i]).append(": ").append(v[i]).append(i%2==0?"   ":"\n");
            s.append("ium: ").append(ium?"yes":"no");
            boolean pending="debug".equals(v[2]);
            if(pending)s.append('\n').append(UiText.t("persist = debug · 다음 부팅 디버깅 · B 끄기로 복구"));
            state.setText(s);state.setTextColor(pending?Look.RED:Look.MUT);
            log.setText(tail);
        }});
    }
}
