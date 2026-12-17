package com.i30pd.seconddisplay;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.veloster.vehicle.SettingsLayout;

/** 설정 → 차 화면: CarScreen's rows (▶: changed here), changed in place or by a short list, sent with the [차에 적용] bar as
 *  소리 · 플로팅; the changes kept in the preferences (a change made without the car stays). */
final class CarSheet implements ApplyBar.Src {
    private final MainActivity a;private CarScreen dr;private final ApplyState st=new ApplyState();
    CarSheet(MainActivity a){this.a=a;}
    private CarScreen dr(){if(dr==null){dr=new CarScreen();dr.load(a.prefs.getString("draft_car",null));}return dr;}
    private void save(){a.prefs.edit().putString("draft_car",dr().save()).apply();}
    private Map<String,Object> car(){return a.cfg.car;}
    void open(){a.settings(SettingsScreen.CAR);}
    void carChanged(){if(dr!=null&&dr.prune(car()))save();st.carCame(a.edits);}

    void rows(List<String> it,List<Runnable> ac){
        if(car().isEmpty()){it.add("ⓘ "+com.veloster.vehicle.PhoneText.tr("차 값 받기 전 · 기본값 표시"));ac.add(null);}
        for(int i=0;i<CarScreen.KEYS.length;i++){final String k=CarScreen.KEYS[i];
            if(CarScreen.HEADS[i]!=null){it.add("## "+CarScreen.HEADS[i]);ac.add(null);}
            if(k.equals("header_logo_n"))continue;   // in 로고's chips
            if(k.equals("header_logo")){   // 로고: 끔 · i30 PD · N, two keys (owner 12-14, M7)
                int at=CarScreen.logo(dr().view(car(),"header_logo"),dr().view(car(),"header_logo_n"));
                SettingsScreen.Chips c=new SettingsScreen.Chips(CarScreen.NAMES[i],CarScreen.LOGOS,at,dr().changed(car(),"header_logo")||dr().changed(car(),"header_logo_n"),new MainActivity.Pick(){public void picked(int w){
                    dr().put(car(),"header_logo",Boolean.valueOf(w>0));dr().put(car(),"header_logo_n",Boolean.valueOf(w==2));save();open();}});
                it.add(c.key());ac.add(c);continue;}
            if(CarScreen.kind(k)==CarScreen.CHOICE){Object v=dr().view(car(),k);   // a few choices: chips (점검 5단계)
                SettingsScreen.Chips c=new SettingsScreen.Chips(CarScreen.NAMES[i],CarScreen.choices(k),v instanceof Number?((Number)v).intValue():-1,dr().changed(car(),k),new MainActivity.Pick(){public void picked(int w){put(k,w);}});
                it.add(c.key());ac.add(c);continue;}
            if(k.equals("clock_12h")){   // 시계: 24 | 12 as the car's 화면 옵션 (owner 12-14), was a 시계 12시간 switch
                SettingsScreen.Chips c=new SettingsScreen.Chips(CarScreen.NAMES[i],SettingsLayout.CLOCKS,Boolean.TRUE.equals(dr().view(car(),k))?1:0,dr().changed(car(),k),new MainActivity.Pick(){public void picked(int w){put(k,Boolean.valueOf(w==1));}});
                it.add(c.key());ac.add(c);continue;}
            int kd=CarScreen.kind(k);
            it.add((dr().changed(car(),k)?"▶ ":"")+CarScreen.NAMES[i]+" — "+CarScreen.show(k,dr().view(car(),k))+(kd==CarScreen.THEME||kd==CarScreen.RPM?Sheet.OPENS:""));   // ›: a list or a dialog opens
            ac.add(new Runnable(){public void run(){edit(k);}});}
    }
    private void put(String k,Object v){dr().put(car(),k,v);save();open();}
    void edit(final String k){
        final Object v=dr().view(car(),k);final String name=CarScreen.NAMES[CarScreen.index(k)];
        switch(CarScreen.kind(k)){
            case CarScreen.BOOL:put(k,!(v==null?CarScreen.defaultOn(k):Boolean.TRUE.equals(v)));return;
            case CarScreen.THEME:{final String[] ids=com.veloster.vehicle.Theme.IDS;   // with its preview; the pick stays a draft for [차에 적용]
                a.chooseTheme(name,String.valueOf(v),"선택",new MainActivity.Pick(){public void picked(int w){put(k,ids[w]);}});return;}
            case CarScreen.CHOICE:{String[] c=CarScreen.choices(k);String[] nm=new String[c.length];int at=v instanceof Number?((Number)v).intValue():-1;
                for(int i=0;i<c.length;i++)nm[i]=(i==at?"▶ ":"")+com.veloster.vehicle.PhoneText.tr(c[i]);
                a.choose(name,nm,new MainActivity.Pick(){public void picked(int w){put(k,w);}});return;}
            default:{android.widget.LinearLayout box=new android.widget.LinearLayout(a);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad/2,pad,0);
                final android.widget.EditText t=a.field(box,"rpm · 0 = 자동",v instanceof Number?String.valueOf(((Number)v).intValue()):"0",true);
                a.dlg(name).setView(box).setPositiveButton("저장",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){
                    int r=MainActivity.num(t,-2);if(r<0||r>9000){a.toast("0 ~ 9000 rpm");return;}put(k,r);}}).setNegativeButton("취소",null).show();}
        }
    }

    public ApplyState state(){
        Map<String,String> names=new TreeMap<String,String>();for(int i=0;i<CarScreen.KEYS.length;i++)names.put(CarScreen.KEYS[i],com.veloster.vehicle.PhoneText.tr(CarScreen.NAMES[i]));
        st.update(dr().changes(car()),names,Arrays.asList(CarScreen.KEYS),a.edits,a.link!=null,System.currentTimeMillis());return st;
    }
    public void apply(){
        if(a.link!=null){long at=System.currentTimeMillis();List<String> un=new java.util.ArrayList<String>(state().unsent);Map<String,String> kv=new TreeMap<String,String>();
            for(String k:un){Object v=dr().get(k);if(v==null)continue;a.edits.setting(k,v,at,com.veloster.vehicle.PhoneText.tr(CarScreen.NAMES[CarScreen.index(k)]));kv.put(k,CarScreen.js(v));}
            st.sent(kv);a.saveEdits();a.sendEdits();}
        open();
    }
    public void revert(){dr().clear();save();open();}
}
