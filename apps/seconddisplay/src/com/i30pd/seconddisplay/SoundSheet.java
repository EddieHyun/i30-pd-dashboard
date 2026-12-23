package com.i30pd.seconddisplay;

import android.content.DialogInterface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.veloster.vehicle.FloatPanel;
import com.veloster.vehicle.FloatSettings;
import com.veloster.vehicle.PhoneEngine;
import com.veloster.vehicle.SoundSettings;
import com.veloster.vehicle.SynthSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 소리 설정 (menu → 차 → 소리): the car's engine sound and 효과음 settings (SoundSettings: the dashboard's keys and ranges),
 * changed here as a draft, heard on the phone (미리듣기: PhoneEngine, the car's chosen synthesizer or old sound, driven by SoundPreview's pedal, brake and
 * gear), then sent as RemoteEdits (the car applies them at 0 km/h). 차에서 듣기 is not here yet: phone only.
 * floating: the same draft for 플로팅 설정 (FloatSettings), shown by FloatPane (the window drawn with the draft over its
 * controls); the window off and 내 앱's button hidden together is refused here (the owner's rule).
 */
final class SoundSheet implements ApplyBar.Src {
    private final MainActivity a;
    /** The phone's changes only (Draft), over the car's values; kept in the preferences (a change made without the car stays). */
    private Draft dr;
    private final boolean floating;
    /** 폰 엔진음 (owner 12-23): the same rows and sliders for the phone's own engine: kept here at once, never sent. */
    private final boolean phone;
    /** draftMap() as last built: again when the phone's changes or the car's values change (carChanged). */
    private Map<String,Object> view;
    SoundSheet(MainActivity a,boolean floating){this(a,floating,false);}
    /** The phone's own engine. */
    SoundSheet(MainActivity a){this(a,false,true);}
    private SoundSheet(MainActivity a,boolean floating,boolean phone){this.a=a;this.floating=floating;this.phone=phone;}
    /** What the changes lie over: the car's values, the phone's own engine at first. */
    private Map<String,Object> base(){return phone?PhoneVoice.BASE:a.cfg.car;}
    private static String tr(String s){return com.veloster.vehicle.PhoneText.tr(s);}

    private String prefKey(){return phone?"phone_engine":floating?"draft_float":"draft_sound";}
    private Draft dr(){if(dr==null){dr=new Draft(all().toArray(new SoundSettings.Row[0]),floating);dr.load(a.prefs.getString(prefKey(),null));}return dr;}
    private void saveDraft(){view=null;a.prefs.edit().putString(prefKey(),dr().save()).apply();if(demoing()!=0)playing=new TreeMap<String,Object>(draft());}   // a demo goes on with it
    /** The car's values came (a cfg line): what it has now shows, a change it took goes. */
    void carChanged(){view=null;if(dr!=null&&dr.prune(a.cfg.car))saveDraft();st.carCame(a.edits);}
    /** The car's values for every row (플로팅: 모양 끔 shows 버튼 숨김 끔, the dashboard's keepWayBack). */
    Map<String,Object> car(){return dr().car(base());}
    Map<String,Object> draftMap(){if(view==null)view=dr().view(base());return view;}
    private Map<String,Object> draft(){return draftMap();}
    private List<SoundSettings.Row> all(){List<SoundSettings.Row> l=new ArrayList<SoundSettings.Row>();
        if(phone)return java.util.Arrays.asList(PhoneVoice.ROWS);
        if(floating){for(SoundSettings.Row r:FloatSettings.ROWS)l.add(r);return l;}
        for(SoundSettings.Row r:SoundSettings.ENGINE)l.add(r);for(SoundSettings.Row r:SoundSettings.FX)l.add(r);for(SoundSettings.Row r:SynthSet.ROWS)l.add(r);return l;}
    /** The car has the two synthesizers (it always sends 소리 종류 then): an older car shows only the old sounds, as before. */
    private boolean synths(){return a.cfg.car.containsKey(SynthSet.KIND.key);}
    private int[] synth(Map<String,Object> d){return SynthSet.read(d);}
    /** Rows the phone changed and the car does not have yet. */
    List<SoundSettings.Row> changed(){Draft d=dr();boolean was=!d.isEmpty();List<SoundSettings.Row> l=d.changed(a.cfg.car);if(was&&d.isEmpty())saveDraft();return l;}
    static String value(SoundSettings.Row r,int v){
        if(r.kind==SoundSettings.BOOL)return v!=0?"켬":"끔";
        if(r.kind==SoundSettings.CHOICE){int i=r.index(v);return i>=0?r.names[i]:r.key.equals("engine_sound_hpf")?v+" Hz":"—";}
        if(r.key.equals("speed_chime_kmh")&&v<=0)return "끔";
        if(r.unit.equals("ms")&&v==0)return "끔";
        return v+" "+r.unit;
    }

    /** 설정's 소리 or 플로팅 group (SettingsScreen); open again after a change: only the changed rows redraw, the bar follows. */
    void open(){a.settings(phone?SettingsScreen.ENGINE:floating?SettingsScreen.FLOAT:SettingsScreen.SOUND);}
    /** The group's rows: 미리듣기, the values (▶: changed here); 차에 적용 is the bar under them (ApplyBar). */
    void rows(List<String> items,List<Runnable> acts){
        Map<String,Object> d=draft();
        if(a.cfg.car.isEmpty()){items.add("ⓘ "+tr("차 값 받기 전 · 기본값 표시"));acts.add(null);}
        if(!floating)place(items,acts);
        items.add("## 차 엔진 사운드");acts.add(null);
        if(floating)items.add("미리듣기 — ▶");else items.add("preview");
        acts.add(floating?new Runnable(){public void run(){preview();}}:new SettingsScreen.Card(){View view(Sheet look){return new PreviewBar(a,SoundSheet.this,false);}});
        int en=SoundSettings.get(d,SoundSettings.row("engine_sound_engine"));List<SoundSettings.Row> ch=changed();
        final int[] v=synth(d);final boolean syn=synths()&&v[SynthSet.KIND.at]!=SynthSet.OLD;
        for(SoundSettings.Row r:SoundSettings.ENGINE){
            if(r.key.equals("engine_sound_engine")&&synths()){row(items,acts,SynthSet.KIND,d);
                if(syn){row(items,acts,SynthSet.engine(v[SynthSet.KIND.at]),d);for(SoundSettings.Row x:SynthSet.shown(v))row(items,acts,x,d);
                    items.add("기본값으로");acts.add(new Runnable(){public void run(){for(SoundSettings.Row x:SynthSet.resets(v))put(x,x.def);open();}});}}
            if(ch.contains(r)||(syn?!SynthSet.oldOnly(r.key):!SoundSettings.unused(r.key,en)))row(items,acts,r,d);}   // the rows this engine uses, and what waits to be sent
        if(!floating){   // 녹음 엔진음 음원팩 (from upstream 1fbe28d3): fetched here, sent to the car (EnginePackOut)
            if(EnginePackOut.carHas<0)EnginePackOut.ask(a);
            items.add("녹음 음원팩 — "+EnginePackOut.state(a)+Sheet.OPENS);acts.add(new Runnable(){public void run(){EnginePackOut.tap(a);}});}
        items.add("## 차 효과음");acts.add(null);
        for(SoundSettings.Row r:SoundSettings.FX)row(items,acts,r,d);
    }
    /** 폰 엔진음's page: the synthesizer, its engines with the pages' own words, the chosen one's sliders. */
    void phoneRows(List<String> items,List<Runnable> acts){
        Map<String,Object> d=draft();final int[] v=synth(d);final int k=v[SynthSet.KIND.at];final SoundSettings.Row er=SynthSet.engine(k);
        items.add("ⓘ 이 폰이 내는 소리 · 차 설정과 별개");acts.add(null);
        SettingsScreen.Chips c=new SettingsScreen.Chips("",new String[]{SynthSet.KINDS[SynthSet.A],SynthSet.KINDS[SynthSet.B]},k-1,false,new MainActivity.Pick(){public void picked(int i){put(SynthSet.KIND,i+1);open();}});
        items.add(c.key());acts.add(c);
        String[][] e=PhoneVoice.ENGINES[k-1];
        for(int i=0;i<e.length;i++){final int n=i;items.add((i==v[er.at]?"▶ ":"")+e[i][0]+" — "+e[i][1]);acts.add(new Runnable(){public void run(){put(er,n);open();}});}
        items.add("## "+tr(PhoneVoice.name(v))+" · "+tr("소리 조절"));acts.add(null);
        for(SoundSettings.Row r:PhoneVoice.shown(v))row(items,acts,r,d);
        items.add("기본값으로");acts.add(new Runnable(){public void run(){for(SoundSettings.Row r:PhoneVoice.resets(v))put(r,r.def);open();}});
    }
    /** 소리 내는 곳 (owner 12-23): the phone's own choice, at once, never a car setting (PhoneSound). */
    private void place(List<String> items,List<Runnable> acts){
        final PhoneSound p=a.phoneSound;final boolean on=p.on();
        items.add("## 이 폰");acts.add(null);
        SettingsScreen.Chips c=new SettingsScreen.Chips("소리 내는 곳",new String[]{"차","폰 (블루투스)"},on?1:0,false,new MainActivity.Pick(){public void picked(int i){
            if(i==1&&android.os.Build.VERSION.SDK_INT<PhoneSound.MIN_SDK){a.toast("Android 7 이상 필요");return;}
            a.prefs.edit().putBoolean("phone_sound",i==1).apply();p.sync();open();}});
        items.add(c.key());acts.add(c);
        items.add("폰 엔진음 — "+tr(PhoneVoice.name(SynthSet.read(a.engineSet.draftMap())))+Sheet.OPENS);acts.add(new Runnable(){public void run(){a.settings(SettingsScreen.ENGINE);}});   // 재생 엔진음 uses it too, whatever 소리 내는 곳 says
        if(!on)return;
        items.add("상태 — "+p.state());acts.add(null);
        items.add("폰 엔진음 크기 — "+p.volume()+" %"+Sheet.OPENS);acts.add(new Runnable(){public void run(){
            String[] n=new String[10];for(int i=0;i<10;i++)n[i]=(p.volume()==(i+1)*10?"▶ ":"")+(i+1)*10+" %";
            a.choose("폰 엔진음 크기",n,new MainActivity.Pick(){public void picked(int i){a.prefs.edit().putInt("phone_sound_vol",(i+1)*10).apply();open();}});}});
        items.add("지연 재기 — "+(p.measuring()?tr("재는 중"):p.lag()>0?p.lag()+" ms":"—")+Sheet.OPENS);acts.add(new Runnable(){public void run(){
            if(a.driving()){a.toast("정차 중에만");return;}
            a.dlg("지연 재기").setMessage("차 스피커에서 짧은 소리 5번 · 음악 끄고 약 10초")
                .setPositiveButton("시작",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){
                    if(android.os.Build.VERSION.SDK_INT>=23&&!a.granted("android.permission.RECORD_AUDIO"))a.requestPermissions(new String[]{"android.permission.RECORD_AUDIO"},MainActivity.REQ_MIC);else p.measure();}})
                .setNegativeButton("닫기",null).show();}});
    }
    boolean previewing(){return player!=null;}
    // ---- the [차에 적용] bar (ApplyBar) ----
    private final ApplyState st=new ApplyState();
    /** The bar's state now (also on every car answer: the time it finished is right even when the screen is shut). */
    public ApplyState state(){
        Map<String,String> ch=new TreeMap<String,String>(),names=new TreeMap<String,String>();List<String> keys=new ArrayList<String>();Map<String,Object> d=draft();
        for(SoundSettings.Row r:all()){keys.add(r.key);names.put(r.key,tr(r.name));}
        for(SoundSettings.Row r:changed())ch.put(r.key,ApplyState.json(SoundSettings.box(r,SoundSettings.get(d,r))));
        st.update(ch,names,keys,a.edits,a.link!=null,System.currentTimeMillis());return st;
    }
    public void apply(){if(a.link!=null)send();open();}
    public void revert(){dr().clear();saveDraft();open();}
    private void row(List<String> items,List<Runnable> acts,final SoundSettings.Row r,Map<String,Object> d){
        int v=SoundSettings.get(d,r);boolean ch=!phone&&v!=SoundSettings.get(car(),r);
        if(r.kind==SoundSettings.CHOICE&&r.names.length<=5){   // a few choices: chips (점검 5단계, P6)
            SettingsScreen.Chips c=new SettingsScreen.Chips(r.name,r.names,r.index(v),ch,new MainActivity.Pick(){public void picked(int i){put(r,r.value(i));open();}});
            items.add(c.key());acts.add(c);return;}
        items.add((ch?"▶ ":"")+(r.key.equals("engine_sound")?"켜기":r.name)+" — "+(slider(r)?SynthSet.shownText(r,v,synth(d)):value(r,v))+(r.kind==SoundSettings.BOOL?"":Sheet.OPENS));   // ›: a list opens (a switch does not)   // ▶: changed, not sent (the row lit); Sheet translates each side. 엔진 사운드's switch: 켜기 under its heading of the same name (owner 12-12); the bar and the answers keep the full name
        acts.add(new Runnable(){public void run(){edit(r);}});
    }
    void edit(final SoundSettings.Row r){
        final Map<String,Object> d=draft();int v=SoundSettings.get(d,r);
        if(r.kind==SoundSettings.BOOL){put(r,v!=0?0:1);open();return;}
        if(slider(r)){slide(r,v,synth(d));return;}
        final List<Integer> vals=new ArrayList<Integer>();
        if(r.kind==SoundSettings.CHOICE)for(int i=0;i<r.names.length;i++)vals.add(r.value(i));
        else{if(r.key.equals("speed_chime_kmh")){vals.add(0);for(int k=com.veloster.vehicle.SpeedChime.MIN;k<=r.max;k+=r.step)vals.add(k);}
            else for(int k=r.min;k<=r.max;k+=r.step)vals.add(k);}
        String[] names=new String[vals.size()];
        for(int i=0;i<names.length;i++)names[i]=(vals.get(i)==v?"▶ ":"")+tr(value(r,vals.get(i)))+(r.kind==SoundSettings.RANGE&&vals.get(i)==r.def?" · "+tr("기본"):"");
        a.choose(r.name,names,new MainActivity.Pick(){public void picked(int i){put(r,vals.get(i));open();}});
    }
    private static boolean slider(SoundSettings.Row r){return r.at>=0&&r.kind==SoundSettings.RANGE;}
    /** A synthesizer's slider: the page's range and step. */
    private void slide(final SoundSettings.Row r,int v,final int[] all){
        final float dp=a.getResources().getDisplayMetrics().density;LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
        final TextView t=new TextView(a);t.setTextSize(18);t.setGravity(Gravity.CENTER);t.setPadding(0,0,0,(int)(10*dp));t.setText(SynthSet.shownText(r,v,all));box.addView(t);
        final int[] now={v};final SeekBar s=new SeekBar(a);s.setMax((r.max-r.min)/r.step);s.setProgress((v-r.min)/r.step);box.addView(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean u){now[0]=r.min+p*r.step;t.setText(SynthSet.shownText(r,now[0],all));if(u&&demoing()!=0)put(r,now[0]);}   // heard at once while a demo plays
            public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        final int[] end={v};   // 닫기, back: as it was
        a.dlg(r.name).setView(box).setPositiveButton("확인",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){end[0]=now[0];}})
            .setNeutralButton("기본값",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){end[0]=r.def;}}).setNegativeButton("닫기",null).show()
            .setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface x){if(SoundSettings.get(draft(),r)!=end[0])put(r,end[0]);open();}});
    }
    /** A draft value; 플로팅: never the window off with 내 앱's button hidden (put back, said why). */
    void put(SoundSettings.Row r,int v){
        boolean ok=dr().put(base(),r,v);saveDraft();if(phone)a.phoneSound.settings();
        if(!ok)a.toast("플로팅 끔 + 버튼 숨김은 안 됨 · 하나는 켜 두기");
    }
    /** The changed rows as edits (each its own, as the 차 설정 rows); the car takes them at 0 km/h. The bar shows where they are. */
    private void send(){
        long at=System.currentTimeMillis();Map<String,String> kv=new TreeMap<String,String>();List<String> un=new ArrayList<String>(state().unsent);
        for(SoundSettings.Row r:changed()){if(!un.contains(r.key))continue;   // already on its way: not again (its step stays)
            Object v=SoundSettings.box(r,SoundSettings.get(draft(),r));
            a.edits.setting(r.key,v,at,tr(r.name));kv.put(r.key,ApplyState.json(v));}
        st.sent(kv);a.saveEdits();if(a.link!=null)a.sendEdits();
    }
    // ---- 플로팅 미리보기 ----
    /** The draft onto FloatPanel's switches (the phone has no floating window of its own: nothing else reads them here). */
    static void onPanel(Map<String,Object> d){
        int shape=SoundSettings.get(d,FloatSettings.row("float_shape"));
        FloatPanel.shape=shape;FloatPanel.lastShape=shape==FloatPanel.OFF?FloatPanel.CARD:shape;
        FloatPanel.size=SoundSettings.get(d,FloatSettings.row("float_size"));FloatPanel.scale=FloatPanel.cleanScale(SoundSettings.get(d,FloatSettings.row("float_scale")));FloatPanel.alpha=SoundSettings.get(d,FloatSettings.row("float_alpha"));
        FloatPanel.skin=SoundSettings.get(d,FloatSettings.row("float_skin"));FloatPanel.dn=SoundSettings.get(d,FloatSettings.row("float_dn"));
        FloatPanel.skinDay=SoundSettings.get(d,FloatSettings.row("float_skin_day"));FloatPanel.skinNight=SoundSettings.get(d,FloatSettings.row("float_skin_night"));
        FloatPanel.musicStrip=SoundSettings.get(d,FloatSettings.row("float_music_strip"))!=0;FloatPanel.camSlot=SoundSettings.get(d,FloatSettings.row("float_cam_slot"));FloatPanel.lyricBar=FloatPanel.cleanLyricBar(SoundSettings.get(d,FloatSettings.row("float_lyric_bar")));FloatPanel.lyricSize=SoundSettings.get(d,FloatSettings.row("float_lyric_size"));
        SoundSettings.Row pw=FloatSettings.row("float_power_strip");FloatPanel.powerStrip=pw!=null&&SoundSettings.get(d,pw)!=0;
        for(int k=0;k<FloatSettings.MAX_CELLS;k++){FloatPanel.cells[k]=SoundSettings.get(d,FloatSettings.row("float_cell_"+k));FloatPanel.graphs[k]=SoundSettings.get(d,FloatSettings.row("float_graph_"+k));}
        int ef=FloatPanel.lastShape;FloatPanel.count=FloatPanel.fitCount(ef,SoundSettings.get(d,FloatSettings.row("float_count")));
    }
    // ---- 미리듣기 ----
    private volatile Thread player;
    private final SoundPreview pv=new SoundPreview();
    private volatile Map<String,Object> playing;
    /** 시연 주행: the synthesizer's page's own demo (lap.c), the same rpm as heard there; 내 차 주행: a minute of 데모 주행. */
    static final int LAP=1,CAR=2;
    private volatile int demo;
    /** What a demo sounds at: rpm, throttle, brake, gear, km/h. */
    final double[] now=new double[5];
    int demoing(){return player!=null?demo:0;}
    /** Starts one, or stops it when it plays; it goes on and on until then, or until this page is left. */
    void demo(final int m){
        boolean stop=demoing()==m;player=null;demo=0;if(stop)return;
        if(m==LAP&&!PhoneEngine.can()){a.toast("이 폰은 합성기 안 됨");return;}
        playing=new TreeMap<String,Object>(draft());final double red=redline();java.util.Arrays.fill(now,0);
        final Thread t=new Thread("sound-demo"){public void run(){final Thread me=this;final DemoDrive d=new DemoDrive();
            new EnginePlay(){
                private PhoneEngine was;
                boolean on(){return player==me&&a.front;}
                Map<String,Object> voice(){return playing;}
                void render(PhoneEngine en,Map<String,Object> v,short[] pcm){en.preview=true;
                    if(m==LAP){if(en!=was){en.lap(was==null?1:2);was=en;}
                        en.render(v,Double.NaN,0,Double.NaN,0,0,red,true,pcm);if(player==me)en.lapNow(now);return;}
                    d.lap(en.block/(double)en.rate);double[] n=d.now();double rpm=SoundPreview.IDLE+(n[0]-SoundPreview.IDLE)*(red-SoundPreview.IDLE)/(6500-SoundPreview.IDLE);   // the demo's car has 6500
                    en.render(v,rpm,d.pedal(),n[1],d.kmh(),d.gear(),red,true,pcm);
                    if(player==me){now[0]=rpm;now[1]=d.pedal();now[2]=Math.min(1,d.brake());now[3]=d.gear();now[4]=d.kmh();}}
            }.run(a);if(player==me)player=null;}};
        demo=m;player=t;t.start();a.ui.postDelayed(new Runnable(){public void run(){if(player!=t)return;
            if(a.screen==null||!a.screen.at(phone?SettingsScreen.ENGINE:SettingsScreen.SOUND)){player=null;return;}a.ui.postDelayed(this,150);}},150);
    }
    private double redline(){Object rl=a.cfg.car.get("redline");return rl instanceof Number&&((Number)rl).intValue()>0?((Number)rl).intValue():6500;}
    void preview(){
        player=null;demo=0;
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
        final TextView note=new TextView(a);note.setTextSize(13);note.setText(tr((synth(draft())[SynthSet.KIND.at]!=SynthSet.OLD?!PhoneEngine.can():SoundSettings.get(draft(),SoundSettings.row("engine_sound_engine"))>=com.veloster.vehicle.SettingsLayout.SOUND_SYNTH)?"이 엔진은 차에서만 · 폰은 기본 소리":"바꾼 값으로 폰에서 재생"));note.setPadding(0,(int)(10*dp),0,0);box.addView(note);
        playing=new TreeMap<String,Object>(draft());
        pv.redline=redline();
        final android.app.Dialog dl=a.dlg("미리듣기").setView(box).setNegativeButton("닫기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){open();}}).show();
        dl.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface x){player=null;}});
        start();
        read.post(new Runnable(){public void run(){if(!dl.isShowing())return;
            read.setText(String.format(Locale.US,"%s · %.0f rpm · %.0f km/h · %+.2f bar",pv.gear==0?"N":String.valueOf(pv.gear),pv.rpm,pv.kmh,pv.boost));read.postDelayed(this,100);}});
    }
    private void start(){
        final Thread t=new Thread("sound-preview"){public void run(){play(this);}};player=t;pv.rpm=SoundPreview.IDLE;pv.kmh=0;pv.pedal=0;pv.brake=false;t.start();
    }
    private void play(final Thread me){
        final Map<String,Object> set=playing;
        new EnginePlay(){
            boolean on(){return player==me;}
            Map<String,Object> voice(){return set;}
            void render(PhoneEngine en,Map<String,Object> v,short[] pcm){en.preview=true;pv.step(en.block/(double)en.rate);en.render(v,pv.rpm,pv.synthPedal(),pv.boost,pv.kmh,pv.synthGear(),pv.redline,true,pcm);}
        }.run(a);
    }
}
