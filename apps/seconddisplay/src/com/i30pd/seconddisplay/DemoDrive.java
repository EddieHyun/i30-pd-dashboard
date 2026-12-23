package com.i30pd.seconddisplay;

import com.veloster.vehicle.Telemetry;
import java.util.Locale;

/** 데모 주행: a made-up drive, the outlet's own lines (labels, then state lines in their order), so every page shows moving
 *  values without the car. A 4-minute loop: idle, a launch through the gears, a cruise, a bend, a hard stop, a town part.
 *  The app plays it like a replay (MainActivity.demo): never recorded, never a drive report. Plain Java:
 *  host-tested. */
public final class DemoDrive {
    public static final double LOOP_S=240;
    /** Gear ratio × final drive / tyre (rpm per km/h), 7DCT-ish. */
    private static final double[] RPM_PER_KMH={0,118,70,45,33,27,23,20};
    private int gear=1;private double kmh,odo=23456.7,cool=72,oil=70,fuel=63;private long seq;private double prevT;
    /** The last step's: what line() writes. */
    private double rpm,ped,brk,lat,steer,lon,boost,rate;
    /** The longest physics step (s): a fast demo (2×..8×) or a seek (a new drive, line(t): from 0 to t) steps through. */
    static final double STEP_S=0.1;

    /** --es simscene "gear,kmh,rpm,clutch,brake,pedal,mt" (test path, SimCar): every line holds those values (mt 1: a 6MT);
     *  "off" back to the drive. */
    static volatile double[] scene;
    static void scene(String s){if(s==null)return;if(s.equals("off")){scene=null;return;}
        String[] p=s.split(",");double[] d=new double[7];for(int i=0;i<7&&i<p.length;i++)d[i]=Double.parseDouble(p[i].trim());scene=d;}
    /** km/h and odometer now (SimCar: 0 km/h lets the phone's settings go in). */
    public double kmh(){return kmh;}double odo(){return odo;}
    /** rpm, boost, coolant, oil, fuel L/h now (SimCar's 주행 요약, the car's TripSummary). */
    public double[] now(){return new double[]{rpm,boost,cool,oil,rate};}
    public int gear(){return gear;}double pedal(){return ped/100;}double brake(){return brk/60;}
    /** 내 차 주행 (소리 미리듣기, owner 12-23): a minute of this same drive: idle, the launch through the gears (sooner), a cruise, the
     *  brake down through them, a stop, a town part; then again. {from, to, times as fast}, s of the loop. */
    static final double[][] LAP={{10,12,1},{12,40,1.5},{40,43,1},{120,134,1},{140,162,1}};
    private int leg;private double at=-1;
    public void lap(double dt){
        if(at<0||at>=LAP[leg][1]){if(at>=0)leg=(leg+1)%LAP.length;at=prevT=LAP[leg][0];}   // on from there: the car keeps its speed
        at+=dt*LAP[leg][2];step(at);}
    public static double lapSeconds(){double s=0;for(double[] l:LAP)s+=(l[1]-l[0])/l[2];return s;}
    /** The labels line (Telemetry.LABELS: the dashboard's own keys). */
    public static String labels(){StringBuilder b=new StringBuilder("{\"labels\":[");
        for(int i=0;i<Telemetry.LABELS.length;i++){if(i>0)b.append(',');b.append('"').append(Telemetry.LABELS[i]).append('"');}return b.append("]}").toString();}

    /** The state line t seconds into the demo (call with rising t; a new drive gets there from 0: a seek). */
    public String line(double t){
        for(double u=prevT+STEP_S;u<t;u+=STEP_S)step(u);
        step(t);
        double[] v=new double[Telemetry.LABELS.length];java.util.Arrays.fill(v,Double.NaN);
        v[0]=rpm;v[1]=oil;v[2]=cool;v[3]=v[4]=v[5]=v[6]=v[7]=kmh;v[8]=gear;v[9]=ped;v[10]=brk;v[11]=lat;v[12]=lon;v[13]=steer;v[14]=12;
        v[Telemetry.BOOST]=boost;v[Telemetry.TPMS_FL]=35;v[Telemetry.TPMS_FR]=35;v[Telemetry.TPMS_RL]=34;v[Telemetry.TPMS_RR]=34;
        v[Telemetry.BAT_VOLTAGE]=14.1;v[Telemetry.BAT_SOC]=78;v[Telemetry.BAT_CURRENT]=ped>60?-4.5:6;v[Telemetry.BAT_TEMP]=24;v[Telemetry.BAT_REF]=0;v[Telemetry.INTAKE]=28;v[Telemetry.GEAR_SELECTOR]=3;v[Telemetry.ODOMETER]=odo;v[Telemetry.ENGINE_LOAD]=Math.min(100,20+ped*0.8);
        v[Telemetry.PARK_BRAKE]=0;v[Telemetry.THROTTLE_POS]=ped;v[Telemetry.FUEL_RATE]=rate;v[Telemetry.RANGE]=fuel*5.5;v[Telemetry.AVG_FUEL]=12.8;v[Telemetry.FUEL_LEVEL]=fuel;
        v[Telemetry.BRAKE_SWITCH]=brk>0?1:0;v[Telemetry.TCS]=0;v[Telemetry.ESC]=0;v[Telemetry.ABS]=0;v[Telemetry.DRIVE_MODE]=0;
        v[Telemetry.CLUTCH_ODD]=95+kmh*0.2;v[Telemetry.CLUTCH_EVEN]=90+kmh*0.15;v[Telemetry.OIL_ECU]=oil;v[Telemetry.AMBIENT]=12;v[Telemetry.GRADE]=Math.round(6*Math.sin(odo*8));
        double[] sc=scene;boolean mt=false;   // a held moment (test path): gear, km/h, rpm, clutch, brake, pedal, 6MT
        if(sc!=null){v[8]=sc[0];v[3]=v[4]=v[5]=v[6]=v[7]=sc[1];v[0]=sc[2];v[Telemetry.CLUTCH]=sc[3];v[10]=sc[4];v[9]=v[Telemetry.THROTTLE_POS]=sc[5];v[Telemetry.BRAKE_SWITCH]=sc[4]>0?1:0;mt=sc[6]>0;}
        StringBuilder b=new StringBuilder("{\"seq\":").append(++seq).append(",\"at\":").append(Math.round(t*1000)).append(",\"fuel\":\"PETROL\",\"trans\":\"").append(mt?"MT":"DCT").append("\",\"shift\":").append(rpm>6200).append(",\"v\":[");
        for(int i=0;i<v.length;i++){if(i>0)b.append(',');b.append(Double.isNaN(v[i])?"null":String.format(Locale.US,"%.3f",v[i]));}
        return b.append("]}").toString();
    }
    /** The car moved on to t (s): speed, gear, rpm and the rest. */
    private void step(double t){
        double dt=t<prevT?0:Math.min(1,t-prevT);prevT=t;
        double s=t%LOOP_S,target;brk=0;lat=0;steer=0;
        if(s<12){target=0;ped=0;}
        else if(s<40){target=Math.min(130,(s-12)*5.2);ped=s<36?85:30;}
        else if(s<90){target=110+8*Math.sin(s/6);ped=22;}
        else if(s<120){target=75;ped=18;lat=0.55*Math.sin(Math.PI*(s-90)/30);steer=-lat*160;}
        else if(s<132){target=0;ped=0;brk=s<128?55:20;}
        else if(s<140){target=0;ped=0;brk=12;}
        else{double z=(s-140)%25;target=z<15?Math.min(55,z*7):Math.max(0,55-(z-15)*9);ped=z<15?40:0;brk=z<15?0:22;}
        double acc=Math.max(-9,Math.min(4.5,(target-kmh)*0.9))*(brk>40?1.4:1);
        kmh=Math.max(0,kmh+acc*dt);if(target==0&&kmh<1.5)kmh=0;
        double up=ped>70?6300:2400;   // a hard launch holds each gear to 6300 rpm, a cruise shifts early
        while(gear<7&&kmh*RPM_PER_KMH[gear]>up)gear++;
        while(gear>1&&kmh*RPM_PER_KMH[gear]<1250)gear--;
        if(kmh<1)gear=1;
        rpm=kmh<1?780+20*Math.sin(t*3):Math.max(1100,kmh*RPM_PER_KMH[gear]);
        lon=acc/3.6/9.81;boost=ped>60&&rpm>=2000?1.3:ped>25?0.35:ped>0?0:kmh<1?-0.02:-0.05;   // full boost needs revs: the launch at 780 rpm showed 최고 +1.30 @ 760 rpm (12-16); idle and coasting as the PD's signal reads (about -0.02 bar, it hardly goes into vacuum: owner 12-16), not -0.55
        odo+=kmh*dt/3600;cool=Math.min(91,cool+dt*0.08);oil=Math.min(103,oil+dt*0.06);fuel=Math.max(5,fuel-kmh*dt/3600/13/0.5);
        rate=kmh<1?0.8:0.8+ped*0.18;
    }
}
