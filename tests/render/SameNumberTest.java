package com.veloster.vehicle;

import java.awt.image.BufferedImage;

/** One calculation a value (owner 12-18 all_dup, 11 pairs → A): the same input gives the same number on every screen that
 *  shows it. 1 단별 목표 RPM (RPM · 람다 · 파워트레인 · 수동 코치), 6 SHIFT (HUD · 80년대 · 레트로 · 8비트 follow the cue),
 *  7 예열 (레이스 WARM-UP = 냉간 한계), 8 G 최대 (레이스 · G 원 · 쇼), 9 최고 출력 (MAX · 곡선 · 런), 2 · 3 거리와 차 숫자
 *  (80년대 · 워프 · 플로팅 · 에코, the phone's from the car's line). 4 · 10 · 11 are in DriveLogTest, PowerCurveTest, DynoScanTest. */
public final class SameNumberTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static Object get(Object o,String f)throws Exception{java.lang.reflect.Field x=o.getClass().getDeclaredField(f);x.setAccessible(true);return x.get(o);}
    static void draw(ClusterKit k,Telemetry m,long t,VehicleProfile p){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        k.frame(new android.graphics.Canvas(img.createGraphics()),m.snapshot(t),m,CarEngine.stats,p,t,null);
    }
    public static void main(String[] a)throws Exception{
        // ---- 1: 단별 목표 RPM, with learned ratios 3 % off the table and the GPS factor on (the 12-18 case: 3,750 / 3,650 / 3,850)
        VehicleProfile mt=VehicleProfile.PETROL_MT;DriveStats st=CarEngine.stats;
        StringBuilder lr=new StringBuilder("MT:");for(int g=1;g<=8;g++){if(g>1)lr.append(',');lr.append(g<=6?Telemetry.mtPerKmh(g)*1.03f:0);}
        st.ratios.restore(lr.toString(),"MT");Telemetry.speedScale=0.968f;
        Telemetry m=new Telemetry();long t=1_000_000;
        m.tm(0,2500,true,t);m.tm(7,80,true,t);m.tm(8,5,true,t);m.tm(Telemetry.CLUTCH,1,true,t);
        Telemetry.Sample[] s=m.snapshot(t);int[] gl=new int[4];float[] rl=new float[4];
        int n=RevMatch.targets(s,mt,st.ratios,gl,rl);check(n>=2,"targets: "+n);
        TachoCluster tacho=new TachoCluster();draw(tacho,m,t,mt);
        float[] tr=(float[])get(tacho,"tr");int[] tg=(int[])get(tacho,"tg");int tn=(Integer)get(tacho,"n");
        check(tn==n,"RPM screen lists as many: "+tn+" vs "+n);
        float[] pk=GearRpm.fill(mt,st.ratios,new float[9]);
        for(int i=0;i<n;i++){
            check(tg[i]==gl[i]&&tr[i]==rl[i],"RPM screen = 람다's list, gear "+gl[i]+": "+tr[i]+" vs "+rl[i]);
            check(Math.round(80*pk[gl[i]]/50f)*50f==rl[i],"파워트레인 (GearRpm.fill, the car's speed) = "+rl[i]);
            check(RevMatch.rpmIn(mt,st.ratios,80,gl[i])==rl[i],"수동 코치's target = "+rl[i]);
        }
        m.tm(0,rl[0]+40,true,t+10);check(RevMatch.matched(m.snapshot(t+10),mt)==gl[0],"람다 블립: matched at the RPM screen's number");
        Telemetry.speedScale=1;st.ratios.reset();

        // ---- 6: SHIFT is the cue's (설정 목표 RPM), on every screen that writes it
        ShiftGuide.Cue cue=CarEngine.judge(s,mt,3000,t).cue;ClusterKit.shiftCue=cue;
        check(ClusterKit.shiftNow()==cue.shift,"shiftNow follows the cue");
        for(String f:new String[]{"HudCluster","VfdCluster","RetroCluster","PixelCluster"}){
            String src=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/"+f+".java")),"UTF-8");
            check(src.contains("shiftNow()"),f+" reads the one SHIFT");}
        ClusterKit.shiftCue=null;

        // ---- 7: 예열 = 냉간 한계's judgement (oil first, under 80 °C)
        boolean was=ColdRpm.on;ColdRpm.on=true;DriveStats w=new DriveStats();Telemetry wm=new Telemetry();
        wm.tm(1,70,true,t);wm.tm(2,85,true,t);w.update(wm.snapshot(t),t);
        check(w.warmUp&&ColdRpm.warming(wm.snapshot(t)),"oil 70, coolant 85: WARM-UP as the cold limit");
        wm.tm(1,85,true,t+100);wm.tm(2,60,true,t+100);w.update(wm.snapshot(t+100),t+100);
        check(!w.warmUp&&!ColdRpm.warming(wm.snapshot(t+100)),"oil 85: warm, whatever the coolant");
        ColdRpm.on=was;

        // ---- 8: G 최대, DriveStats' per direction; G 원 and 쇼 keep none of their own
        DriveStats g=new DriveStats();float[][] gs={{0.3f,0.1f},{-0.6f,-0.2f},{0.1f,0.45f},{0,-0.8f}};long gt=t;
        for(float[] x:gs){gt+=50;g.update(gt,50,gt,2000,0,x[0],x[1],gt,90);}
        check(g.maxLeft==0.3f&&g.maxRight==0.6f&&g.maxAcc==0.45f&&g.maxDecel==0.8f&&g.maxLat==0.6f,"per direction: "+g.maxLeft+" "+g.maxRight+" "+g.maxAcc+" "+g.maxDecel);
        for(String f:new String[]{"pkAcc","pkBrk","pkL","pkR"})try{GCircleCluster.class.getDeclaredField(f);check(false,"G 원 has its own "+f);}catch(NoSuchFieldException e){/* none: good */}
        try{ShowRenderer.class.getDeclaredField("peakG");check(false,"쇼 has its own peakG");}catch(NoSuchFieldException e){/* good */}

        // ---- 9: 최고 출력: MAX 이번 주행, the learned curve's best bin and the run's peak, one spike in the pull
        Telemetry.POWER_PEAK.reset();PowerCurve c=new PowerCurve();Telemetry pm=new Telemetry();long pt=t+100000;float spike=0;
        for(int i=0;i<200;i++){float rpm=2000+i*20,ps=Math.min(200,80+i*0.8f);if(i==120){ps+=25;spike=ps;}
            pm.tm(0,rpm,true,pt);pm.tm(Telemetry.POWER,ps,true,pt);
            c.learn(pt,rpm,300,ps,95,90);c.frame(pt,rpm,300,ps,95,60);pt+=25;}
        for(int i=0;i<60;i++){c.frame(pt,3000,0,0,0,60);pt+=25;}
        float max=Telemetry.POWER_PEAK.value,curve=PowerCurve.peak(c.ps)[0],run=c.last==null?Float.NaN:c.last.peakPs;
        check(max==curve&&curve==run&&max<spike,"MAX "+max+" = 곡선 "+curve+" = 런 "+run+", the "+spike+" spike in none");

        // ---- 2 · 3: one distance; the phone shows the car's numbers from one small line
        TripSummary trip=new TripSummary();Telemetry dm=new Telemetry();long dt=t+300000;EcoCluster.reset(dt);
        for(int i=0;i<=1200;i++){dt+=50;dm.tm(0,2000,true,dt);dm.tm(7,60,true,dt);dm.tm(Telemetry.FUEL_RATE,6,true,dt);dm.tm(11,i==600?0.5f:0,true,dt);dm.tm(12,0,true,dt);
            Telemetry.Sample[] q=dm.snapshot(dt);st.update(q,dt);trip.feed(q,dt,dt);trip.publish();ClusterRenderer.meters(q,VehicleProfile.PETROL_DCT,dt);}
        float km=TripSummary.driveKm,eco=(Float)get(ClusterRenderer.ECO,"km"),ecoL=(Float)get(ClusterRenderer.ECO,"litres");
        check(Math.abs(km-1)<0.02f&&eco==km,"80년대 · 워프 · 플로팅 TRIP "+km+" = 에코 "+eco);
        String line=CarSums.line();check(line.length()<600,"the line stays small: "+line.length()+" bytes");
        float[] car=st.numbers();
        TripSummary.driveKm=0;TripSummary.sumKm=TripSummary.sumFuelKm=TripSummary.sumFuelL=0;EcoCluster.k0=EcoCluster.f0=EcoCluster.l0=0;
        DriveStats phone=new DriveStats();check(CarSums.take(line,phone),"the phone reads it");
        // 기록's 역대 최고 (12-23): 기록실's bests ride in the same line; an older car's has none, and is read as before
        String five="\"r\":[8.42,null,3.9,38.4,16.21]",with=line.replaceFirst("\"r\":\\[[^]]*]",five);check(with.contains(five)&&with.length()<600&&CarSums.take(with,new DriveStats()),"the bests in the line: "+with);
        for(int pass=0;pass<2;pass++){check(Records.best(Records.SHOWN[0])==8.42f&&Float.isNaN(Records.best(Records.SHOWN[1]))&&Records.best(Records.SHOWN[2])==3.9f&&Records.best(Records.SHOWN[3])==38.4f&&Records.best(Records.SHOWN[4])==16.21f,"역대 최고 on the phone"+(pass==0?"":" stay"));
            check(CarSums.take(with.replace(","+five,""),new DriveStats()),"an older car's line");}
        ClusterRenderer.trips(dm.snapshot(dt),VehicleProfile.PETROL_DCT,dt+50);
        float[] got=phone.numbers();boolean same=true;for(int i=0;i<car.length;i++)same&=Float.isNaN(car[i])?Float.isNaN(got[i]):Math.abs(car[i]-got[i])<1e-3f;   // the line keeps 4 places
        check(same&&phone.maxLat==0.5f,"기록 · 세션 최대 · G MAX: the car's ("+phone.maxLat+")");
        check(Math.abs(TripSummary.driveKm-km)<1e-3f&&Math.abs((Float)get(ClusterRenderer.ECO,"km")-eco)<1e-3f&&Math.abs((Float)get(ClusterRenderer.ECO,"litres")-ecoL)<1e-4f,
            "the phone's TRIP and 에코 are the car's: "+TripSummary.driveKm+" / "+get(ClusterRenderer.ECO,"km"));

        // ---- 5: two names for two meanings
        check(Tiles.label(Telemetry.AVG_FUEL).equals("차 평균 연비"),"the trip computer's is 차 평균 연비");
        check(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/EcoCluster.java")),"UTF-8").contains("t(\"구간 연비\")"),"에코's own is 구간 연비");
        System.out.println("PASS SameNumberTest: 목표 RPM "+(int)rl[0]+", SHIFT, 예열, G, 출력 "+max+" PS, 거리 "+km+" km on every screen and the phone");
    }
}
