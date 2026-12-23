package com.veloster.vehicle;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;

/** 미리듣기 (설정 → 엔진 사운드) on the dashboard's own view, no sound anywhere: test_rev_preview.py compiles the real VehicleDash
 *  against android.jar, answers every android call with 0 / null, and has EngineSound.play() only tell asked(). */
public final class RevPreviewLive {
    static final List<Integer> plays=new ArrayList<Integer>();
    /** EngineSound.play(r) as asked for: a route, or -1 = silent. */
    static void asked(int r){plays.add(r);}
    static int now(){return plays.isEmpty()?-1:plays.get(plays.size()-1);}
    static final Map<String,Object> saved=new TreeMap<String,Object>();static int writes,checks;

    static final class Act extends android.app.Activity {
        @Override public android.content.SharedPreferences getSharedPreferences(String n,int m){return PREFS;}
        @Override public android.content.Context getApplicationContext(){return this;}
        @Override public String getPackageName(){return "test";}
    }
    static final android.content.SharedPreferences PREFS=(android.content.SharedPreferences)Proxy.newProxyInstance(RevPreviewLive.class.getClassLoader(),
        new Class<?>[]{android.content.SharedPreferences.class},new InvocationHandler(){public Object invoke(Object p,Method m,Object[] a){
            if(m.getName().equals("getAll"))return new TreeMap<String,Object>(saved);
            if(m.getName().equals("contains"))return saved.containsKey(a[0]);
            if(m.getName().equals("edit"))return EDIT;
            if(m.getName().startsWith("get"))return saved.containsKey(a[0])?saved.get(a[0]):a[1];
            return null;}});
    static final android.content.SharedPreferences.Editor EDIT=(android.content.SharedPreferences.Editor)Proxy.newProxyInstance(RevPreviewLive.class.getClassLoader(),
        new Class<?>[]{android.content.SharedPreferences.Editor.class},new InvocationHandler(){public Object invoke(Object p,Method m,Object[] a){
            if(m.getName().startsWith("put")){writes++;saved.put((String)a[0],a[1]);}
            return m.getReturnType()==boolean.class?(Object)true:m.getReturnType()==void.class?null:p;}});

    static Field field(String n)throws Exception{Field f=VehicleDash.class.getDeclaredField(n);f.setAccessible(true);return f;}
    static void set(String n,Object v)throws Exception{field(n).set(dash,v);}
    static Object call(String n,Class<?>[] t,Object... a)throws Exception{Method m=VehicleDash.class.getDeclaredMethod(n,t);m.setAccessible(true);return m.invoke(dash,a);}
    static VehicleDash dash;static Act act;static Telemetry data;
    static void check(boolean ok,String w){checks++;if(!ok)throw new AssertionError(w+" (held "+RevPreview.held+", last asked "+now()+")");}
    static void speed(float kmh){data.tm(7,kmh,true,android.os.SystemClock.elapsedRealtime());}
    static void tick()throws Exception{call("soundTick",new Class<?>[]{android.content.Context.class},act);}
    /** A finger on the button: the pane's own cell through the pane's own tap. */
    static void tap()throws Exception{
        for(SoundPane.Cell c:(SoundPane.Cell[])call("soundCells",new Class<?>[0]))if(c.type==SoundPane.LISTEN){
            call("soundTap",new Class<?>[]{SoundPane.Cell.class,int.class,android.content.SharedPreferences.Editor.class},c,0,EDIT);return;}
        throw new AssertionError("no 미리듣기 in the pane");}
    static String note()throws Exception{return ((PitRenderer)field("renderer").get(dash)).revNote;}
    /** 설정 → 엔진 사운드 open on a resumed dashboard, standing still. */
    static void open()throws Exception{
        android.os.SystemClock.now+=10000;RevPreview.held=false;
        set("resumed",true);set("picker",true);set("editing",true);set("pickSlot",-1);set("floatEdit",-1);SettingsLayout.spick=-1;set("settingsCat",SettingsLayout.SOUND);
        speed(0);tick();((PitRenderer)field("renderer").get(dash)).revNote=null;}

    public static void main(String[] x)throws Exception{
        act=new Act();
        java.lang.reflect.Constructor<VehicleDash> k=VehicleDash.class.getDeclaredConstructor(android.app.Activity.class);k.setAccessible(true);
        dash=k.newInstance(act);field("current").set(null,new java.lang.ref.WeakReference<VehicleDash>(dash));
        data=(Telemetry)field("DATA").get(null);set("sound",EngineSound.shared(act,data));
        for(boolean on:new boolean[]{false,true}){
            set("soundOn",on);SettingsLayout.floatSound=false;saved.clear();saved.put("engine_sound",on);writes=0;
            final int rest=on?0:-1;String w="엔진 사운드 "+(on?"켬":"끔")+": ";
            open();tick();check(now()==rest,w+"nothing changed by opening the pane");

            open();tap();check(RevPreview.held&&now()>=0,w+"a tap at a standstill starts it");
            for(int i=0;i<200;i++){android.os.SystemClock.now+=50;speed(0);tick();}check(RevPreview.held&&now()>=0,w+"it goes on for 10 s");
            tap();check(!RevPreview.held&&now()==rest,w+"another tap stops it at once");

            open();tap();speed(0.4f);tick();check(RevPreview.held,w+"0.4 km/h is still a standstill");
            speed(1);tick();check(!RevPreview.held&&now()==rest,w+"moving stops it, one tick later");
            speed(0);tick();check(!RevPreview.held&&now()==rest,w+"and a stop does not bring it back");

            open();speed(30);tap();check(!RevPreview.held&&now()==rest&&"정차 중에만".equals(note()),w+"refused while moving, with the reason");
            open();android.os.SystemClock.now+=2500;tap();check(!RevPreview.held&&"정차 중에만".equals(note()),w+"refused without a fresh speed");
            open();tap();android.os.SystemClock.now+=2500;tick();check(!RevPreview.held&&now()==rest,w+"the speed lost stops it");

            open();tap();call("closeSettingsNow",new Class<?>[0]);check(!RevPreview.held&&now()==rest,w+"settings closed");
            open();tap();set("settingsCat",SettingsLayout.SCREENS);tick();check(!RevPreview.held&&now()==rest,w+"another category");
            open();tap();VehicleDash.pauseStandalone(act);check(!RevPreview.held&&now()==-1,w+"the app left (onPause): silent, with 켬 = 계기판 too");
            tick();check(now()==-1,w+"and stays silent");

            check((Boolean)field("soundOn").get(dash)==on&&saved.get("engine_sound").equals(on),w+"as it was before");
            for(String key:saved.keySet())check(!key.contains("sound")||key.equals("engine_sound"),w+"no sound setting written: "+key);
        }
        System.out.println("PASS RevPreviewLive: "+checks+" checks");
    }
}
