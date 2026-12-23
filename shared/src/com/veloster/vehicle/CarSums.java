package com.veloster.vehicle;

/** The car's running totals for the phone (owner 12-18 all_dup 3A): this drive's distance and time, the sums 에코's fare counts
 *  from and where it began, DriveStats' finished values and peaks, and 기록실's best of 기록's five runs (r, 12-23; a line
 *  without it is an older car's). {"sums":1,"t":[..],"d":[..],"r":[..]}, at most once a second
 *  (VehicleDash.engineMain, a phone connected), about 400 bytes: the phone draws these instead of counting its own from the
 *  20-a-second state lines it heard since it connected. A replay or the demo (no car) keeps the phone's own counting.
 *  Plain Java: host-tested (SameNumberTest). */
public final class CarSums {
    private CarSums(){}
    public static String line(){return line(CarEngine.stats);}
    static String line(DriveStats st){
        StringBuilder b=new StringBuilder(480).append("{\"sums\":1,\"t\":[");
        double[] t={TripSummary.driveKm,TripSummary.driveMs,TripSummary.sumKm,TripSummary.sumFuelKm,TripSummary.sumFuelL,EcoCluster.k0,EcoCluster.f0,EcoCluster.l0};
        for(int i=0;i<t.length;i++){if(i>0)b.append(',');n(b,t[i]);}
        b.append("],\"d\":[");float[] d=st.numbers();
        for(int i=0;i<d.length;i++){if(i>0)b.append(',');n(b,d[i]);}
        b.append("],\"r\":[");for(int i=0;i<Records.SHOWN.length;i++){if(i>0)b.append(',');n(b,Records.best(Records.SHOWN[i]));}
        return b.append("]}").toString();
    }
    private static void n(StringBuilder b,double v){if(Double.isNaN(v)||Double.isInfinite(v))b.append("null");else if(v==Math.rint(v)&&Math.abs(v)<1e15)b.append((long)v);else b.append(Math.round(v*10000)/10000.0);}
    /** The phone: a line() into TripSummary's and 에코's numbers and DriveStats st. False when it is not one. */
    public static boolean take(String line,DriveStats st){
        double[] t=list(line,"\"t\":[");float[] d=null;double[] dd=list(line,"\"d\":[");
        if(t==null||t.length!=8||dd==null||dd.length!=DriveStats.NUMBERS)return false;
        d=new float[dd.length];for(int i=0;i<dd.length;i++)d[i]=(float)dd[i];
        TripSummary.driveKm=(float)t[0];TripSummary.driveMs=(long)t[1];TripSummary.sumKm=t[2];TripSummary.sumFuelKm=t[3];TripSummary.sumFuelL=t[4];
        EcoCluster.k0=t[5];EcoCluster.f0=t[6];EcoCluster.l0=t[7];fromCar=true;
        double[] r=list(line,"\"r\":[");if(r!=null&&r.length==Records.SHOWN.length)for(int i=0;i<r.length;i++)Records.fromCar(Records.SHOWN[i],r[i]);
        return st.take(d);
    }
    private static volatile boolean fromCar;
    /** The phone without the car's line (a replay, the demo, a car before 12-18): its own drive t, published. Right after the car's
     *  numbers, 에코 starts at t's sums (the car's base would leave it below zero). */
    public static void own(TripSummary t,Telemetry.Sample[] s,long now,long wall){
        t.feed(s,now,wall);t.publish();
        if(fromCar){fromCar=false;EcoCluster.k0=TripSummary.sumKm;EcoCluster.f0=TripSummary.sumFuelKm;EcoCluster.l0=TripSummary.sumFuelL;}
    }
    private static double[] list(String line,String key){
        int a=line.indexOf(key);if(a<0)return null;a+=key.length();int z=line.indexOf(']',a);if(z<0)return null;
        String[] p=line.substring(a,z).split(",");double[] o=new double[p.length];
        try{for(int i=0;i<p.length;i++)o[i]=p[i].equals("null")?Double.NaN:Double.parseDouble(p[i]);}catch(NumberFormatException e){return null;}
        return o;
    }
}
