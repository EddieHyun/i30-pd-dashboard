package com.i30pd.seconddisplay;

import android.content.DialogInterface;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.veloster.vehicle.EngineSynth;
import com.veloster.vehicle.SoundSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 소리 설정 (menu → 차 → 소리): the car's engine sound and 효과음 settings (SoundSettings: the dashboard's keys and ranges),
 * changed here as a draft, heard on the phone (미리듣기: the shared EngineSynth driven by SoundPreview's pedal, brake and
 * gear), then sent as RemoteEdits (the car applies them at 0 km/h). 차에서 듣기 is not here yet: phone only.
 */
final class SoundSheet {
    private final MainActivity a;
    /** The values being changed (not sent yet); null: start from the car's. */
    private Map<String,Object> draft;
    SoundSheet(MainActivity a){this.a=a;}
    private static String tr(String s){return com.veloster.vehicle.PhoneText.tr(s);}

    private Map<String,Object> car(){return a.cfg.car;}
    private Map<String,Object> draft(){
        if(draft==null){draft=new TreeMap<String,Object>();for(SoundSettings.Row r:all())draft.put(r.key,SoundSettings.box(r,SoundSettings.get(car(),r)));}
        return draft;
    }
    private static List<SoundSettings.Row> all(){List<SoundSettings.Row> l=new ArrayList<SoundSettings.Row>();for(SoundSettings.Row r:SoundSettings.ENGINE)l.add(r);for(SoundSettings.Row r:SoundSettings.FX)l.add(r);return l;}
    /** Rows whose draft differs from the car's. */
    List<SoundSettings.Row> changed(){List<SoundSettings.Row> l=new ArrayList<SoundSettings.Row>();if(draft==null)return l;
        for(SoundSettings.Row r:all())if(SoundSettings.get(draft,r)!=SoundSettings.get(car(),r))l.add(r);return l;}
    static String value(SoundSettings.Row r,int v){
        if(r.kind==SoundSettings.BOOL)return v!=0?"켬":"끔";
        if(r.kind==SoundSettings.CHOICE)return r.names[Math.max(0,Math.min(r.names.length-1,v))];
        if(r.key.equals("speed_chime_kmh")&&v<=0)return "끔";
        if(r.unit.equals("ms")&&v==0)return "끔";
        return v+" "+r.unit;
    }

    void open(){
        final List<String> items=new ArrayList<String>();final List<Runnable> acts=new ArrayList<Runnable>();
        Map<String,Object> d=draft();int n=changed().size();
        items.add("ⓘ "+tr(a.cfg.car.isEmpty()?"차 값 없음 · 기본값에서 시작":"차 값에서 시작")+(n>0?" · "+tr("바꾼 것")+" "+n:""));acts.add(null);
        items.add("미리듣기 — ▶");acts.add(new Runnable(){public void run(){preview();}});
        items.add("## 엔진 사운드");acts.add(null);
        for(SoundSettings.Row r:SoundSettings.ENGINE)row(items,acts,r,d);
        items.add("## 효과음");acts.add(null);
        for(SoundSettings.Row r:SoundSettings.FX)row(items,acts,r,d);
        Sheet s=a.dlg("소리").setItems(items.toArray(new String[0]),new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){Runnable r=acts.get(w);if(r!=null)r.run();else open();}});
        if(n>0){s.setPositiveButton("차로 보내기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){send();}});
            s.setNeutralButton("되돌리기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){draft=null;open();}});}
        s.setNegativeButton("닫기",null).show();
    }
    private void row(List<String> items,List<Runnable> acts,final SoundSettings.Row r,Map<String,Object> d){
        int v=SoundSettings.get(d,r);boolean ch=v!=SoundSettings.get(car(),r);
        items.add((ch?"▶ ":"")+r.name+" — "+value(r,v));   // ▶: changed, not sent (the row lit); Sheet translates each side
        acts.add(new Runnable(){public void run(){edit(r);}});
    }
    private void edit(final SoundSettings.Row r){
        final Map<String,Object> d=draft();int v=SoundSettings.get(d,r);
        if(r.kind==SoundSettings.BOOL){d.put(r.key,SoundSettings.box(r,v!=0?0:1));open();return;}
        final List<Integer> vals=new ArrayList<Integer>();
        if(r.kind==SoundSettings.CHOICE)for(int i=0;i<r.names.length;i++)vals.add(i);
        else{if(r.key.equals("speed_chime_kmh")){vals.add(0);for(int k=com.veloster.vehicle.SpeedChime.MIN;k<=r.max;k+=r.step)vals.add(k);}
            else for(int k=r.min;k<=r.max;k+=r.step)vals.add(k);}
        String[] names=new String[vals.size()];
        for(int i=0;i<names.length;i++)names[i]=(vals.get(i)==v?"▶ ":"")+tr(value(r,vals.get(i)))+(r.kind==SoundSettings.RANGE&&vals.get(i)==r.def?" · "+tr("기본"):"");
        a.choose(r.name,names,new MainActivity.Pick(){public void picked(int i){d.put(r.key,SoundSettings.box(r,vals.get(i)));open();}});
    }
    /** The changed rows as edits (each its own, as the 차 설정 rows); the car takes them at 0 km/h. */
    private void send(){
        long at=System.currentTimeMillis();List<SoundSettings.Row> ch=changed();
        for(SoundSettings.Row r:ch)a.edits.setting(r.key,SoundSettings.box(r,SoundSettings.get(draft,r)),at,r.name);
        a.saveEdits();if(a.link!=null)a.sendEdits();
        a.toast(String.format(Locale.US,tr("%d개 보냄 · 정차 시 적용"),ch.size()));
    }

    // ---- 미리듣기 ----
    private volatile Thread player;
    private final SoundPreview pv=new SoundPreview();
    private volatile Map<String,Object> playing;
    void preview(){
        final float dp=a.getResources().getDisplayMetrics().density;
        LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
        final TextView read=new TextView(a);read.setTextSize(18);read.setSingleLine(true);read.setGravity(Gravity.CENTER);read.setPadding(0,0,0,(int)(10*dp));read.setText(" ");box.addView(read);
        final TextView pl=new TextView(a);pl.setText(tr("액셀")+" 0 %");box.addView(pl);
        SeekBar acc=new SeekBar(a);acc.setMax(100);box.addView(acc);
        acc.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){pv.pedal=p;pl.setText(tr("액셀")+" "+p+" %");}
            public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        final CheckBox brk=new CheckBox(a);brk.setText(tr("브레이크 (누르고 있기)"));
        brk.setOnTouchListener(new View.OnTouchListener(){public boolean onTouch(View v,MotionEvent e){
            int x=e.getActionMasked();boolean on=x==MotionEvent.ACTION_DOWN||x==MotionEvent.ACTION_MOVE;pv.brake=on;brk.setChecked(on);return true;}});
        LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(-1,-2);bl.topMargin=(int)(10*dp);box.addView(brk,bl);
        LinearLayout gears=new LinearLayout(a);gears.setOrientation(LinearLayout.HORIZONTAL);
        final CheckBox[] g=new CheckBox[7];
        for(int i=0;i<7;i++){final int k=i;g[i]=new CheckBox(a);g[i].setText(i==0?"N":String.valueOf(i));g[i].setGravity(Gravity.CENTER);g[i].setChecked(i==pv.gear);
            g[i].setOnClickListener(new View.OnClickListener(){public void onClick(View v){pv.gear=k;for(int j=0;j<7;j++)g[j].setChecked(j==k);}});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=i<6?(int)(4*dp):0;gears.addView(g[i],lp);}
        LinearLayout.LayoutParams gl=new LinearLayout.LayoutParams(-1,-2);gl.topMargin=(int)(10*dp);box.addView(gears,gl);
        final TextView note=new TextView(a);note.setTextSize(13);note.setText(tr("바꾼 값으로 폰에서 재생"));note.setPadding(0,(int)(10*dp),0,0);box.addView(note);
        playing=new TreeMap<String,Object>(draft());
        Object rl=car().get("redline");pv.redline=rl instanceof Number&&((Number)rl).intValue()>0?((Number)rl).intValue():6500;
        final android.app.Dialog dl=a.dlg("미리듣기").setView(box).setNegativeButton("닫기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){open();}}).show();
        dl.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface x){player=null;}});
        start();
        read.post(new Runnable(){public void run(){if(!dl.isShowing())return;
            read.setText(String.format(Locale.US,"%s · %.0f rpm · %.0f km/h · %+.2f bar",pv.gear==0?"N":String.valueOf(pv.gear),pv.rpm,pv.kmh,pv.boost));read.postDelayed(this,100);}});
    }
    private void start(){
        final Thread t=new Thread("sound-preview"){public void run(){play(this);}};player=t;pv.rpm=SoundPreview.IDLE;pv.kmh=0;pv.pedal=0;pv.brake=false;t.start();
    }
    private void play(Thread me){
        final int blk=512;AudioTrack tr=null;
        try{
            int min=AudioTrack.getMinBufferSize(EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
            tr=new AudioTrack(AudioManager.STREAM_MUSIC,EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,blk*2*3),AudioTrack.MODE_STREAM);
            if(tr.getState()!=AudioTrack.STATE_INITIALIZED){a.toast("소리 안 됨");return;}
            tr.play();
            EngineSynth s=new EngineSynth();double vol=SoundSettings.apply(playing,s);float[] f=new float[blk];short[] pcm=new short[blk];
            while(player==me){
                pv.step(blk/(double)EngineSynth.RATE);s.redline=pv.redline;
                s.set(pv.rpm,pv.synthPedal(),pv.boost,pv.synthGear(),true);
                s.render(f,0,blk,vol);
                for(int i=0;i<blk;i++)pcm[i]=(short)Math.round(Math.max(-1,Math.min(1,f[i]))*32767);
                tr.write(pcm,0,blk);
            }
        }catch(RuntimeException e){android.util.Log.w("SecondDisplay","sound preview",e);}
        finally{if(tr!=null){try{tr.stop();}catch(IllegalStateException e){}tr.release();}}
    }
}
