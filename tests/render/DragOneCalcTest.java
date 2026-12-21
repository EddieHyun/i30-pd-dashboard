package com.veloster.vehicle;

import java.awt.image.BufferedImage;
import java.util.HashMap;

/** One calculation for a launch (owner 12-18, A + E): one launch from a standstill through the 드래그 tree, and the 드래그 screen,
 *  the 기록 screen (DriveStats) and 출력·토크's 풀가속 run show the same 0-100; 드래그's 0-60 · 201 m are DriveStats' too, and
 *  기록실 keeps the 0-100 and the 201 m. */
public final class DragOneCalcTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static Telemetry m=new Telemetry();
    static final DriveStats st=CarEngine.stats;
    static void set(long t,float kmh,float rpm,float pedal){
        m.tm(7,kmh,true,t);m.tm(0,rpm,true,t);m.tm(8,1,true,t);m.tm(9,pedal,true,t);m.tm(Telemetry.BRAKE_SWITCH,kmh==0&&pedal==0?1:0,true,t);   // on the brake while standing (the tree stages on it)
        m.tm(Telemetry.TORQUE,pedal>0?300:20,true,t);m.tm(Telemetry.POWER,pedal>0?300*rpm/7023f:2,true,t);m.tm(Telemetry.ENGINE_LOAD,pedal>0?95:15,true,t);
        Telemetry.Sample[] s=m.snapshot(t);st.update(s,t);
        PowerCluster.learn(rpm,pedal>0?300:20,pedal>0?300*rpm/7023f:2,pedal,pedal>0?95:15,kmh,t);
        PowerCurve.shared().launch(st.launchAt,st.launch100);   // VehicleDash.powerTick, after DriveStats
    }
    static void frame(PitRenderer r,long t){BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,m,t,0,false,null);}
    public static void main(String[] a){
        final HashMap<String,String> kept=new HashMap<String,String>();
        Records.store(new Records.Store(){public String get(String k){return kept.get(k);}public void put(String k,String l){kept.put(k,l);}public void clear(){kept.clear();}});
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.DRAG));
        DragCluster d=r.drag();long t=1_000_000;
        for(long e=t+2000;t<e;t+=20){set(t,0,800,0);if(t%40==0)frame(r,t);}
        check(d.tap(130,433)&&d.noticeTap(520,350,520,350),"측정 준비, then 확인 · 준비 arms");
        for(long e=t+2350;t<e;t+=20){set(t,0,800,0);if(t%40==0)frame(r,t);}   // green 2 s after the tree, the launch 0.35 s later
        // the pedal goes down with the launch: 풀가속's run starts ON_MS later, past 5 km/h, and still takes this launch's 0-100
        double v=0,dist=0;
        while(dist<450){v+=(v*3.6<100?5.2:3.0)*0.02;dist+=v*0.02;float kmh=(float)(v*3.6);set(t,kmh,Math.min(6300,2500+kmh*40),100);if(t%40==0)frame(r,t);t+=20;}
        while(v>0){v=Math.max(0,v-9*0.02);set(t,(float)(v*3.6),1500,0);if(t%40==0)frame(r,t);t+=20;}
        for(long e=t+1000;t<e;t+=20){set(t,0,800,0);if(t%40==0)frame(r,t);}
        float drag100=d.cur[2],rec100=st.last[0],pow100=PowerCurve.shared().last==null?Float.NaN:PowerCurve.shared().last.t0100;
        check(!Float.isNaN(rec100)&&rec100>5&&rec100<7.5f,"기록's 0-100: "+rec100);
        check(drag100==rec100&&st.launch100==rec100,"드래그 0-100 = 기록's: "+drag100+" vs "+rec100);
        check(pow100==rec100,"풀가속 0-100 = 기록's: "+pow100+" vs "+rec100);
        check(d.cur[1]==st.launch60&&d.cur[3]==st.eighthS&&d.cur[4]==st.eighthTrap&&st.eighthS>0&&st.eighthS<st.quarterLastS,"드래그 0-60 · 201 m are DriveStats': "+d.cur[3]+" vs "+st.eighthS);
        check(Math.abs(d.cur[0]-0.35f)<0.05f,"reaction from green to the accelerator's packet (upstream 85e7f167): "+d.cur[0]);
        check(d.best[2]==rec100,"the screen's best is this run");
        check(Records.best(Records.runKey(0))==Records.value(String.format(java.util.Locale.US,"%.3f@x",rec100)),"기록실 keeps the 0-100: "+kept);
        check(Records.best(Records.EIGHTH)==Records.value(String.format(java.util.Locale.US,"%.3f@x",st.eighthS)),"기록실 keeps the 201 m: "+kept);
        System.out.println("PASS: one launch, 0-100 "+rec100+" s on 드래그 · 기록 · 풀가속, 201 m "+st.eighthS+" s, kept in 기록실");
    }
}
