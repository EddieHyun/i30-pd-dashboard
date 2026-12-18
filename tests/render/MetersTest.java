package com.veloster.vehicle;

/** 데이터 엔진 3단계: the running totals (택시 fare and km, VFD·워프 trip km, 에코 trip) count on CarEngine's tick alone —
 *  ClusterRenderer.meters with no screen drawn (only the floating window up, 내 차 3D, no dashboard view) — and drawing
 *  a screen adds nothing of its own. */
public final class MetersTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static float f(Object o,String name)throws Exception{java.lang.reflect.Field x=o instanceof Class?((Class<?>)o).getDeclaredField(name):o.getClass().getDeclaredField(name);x.setAccessible(true);return ((Number)x.get(o instanceof Class?null:o)).floatValue();}
    public static void main(String[] args)throws Exception{
        Telemetry m=new Telemetry();long t=100000;TripSummary trip=new TripSummary();
        for(int i=0;i<=1200;i++){t+=50;m.tm(7,60,true,t);m.tm(Telemetry.FUEL_RATE,6,true,t);   // 60 s at 60 km/h, 6 L/h
            Telemetry.Sample[] s=m.snapshot(t);trip.feed(s,t,t);trip.publish();ClusterRenderer.meters(s,VehicleProfile.PETROL_DCT,t);}   // as VehicleDash.engineMain
        // VFD · 워프 have no sum of their own since 12-18 (all_dup 2A): TripSummary.driveKm
        float taxi=f(ClusterRenderer.TAXI,"km"),vfd=TripSummary.driveKm,warp=TripSummary.driveKm,eco=f(EcoCluster.class,"km");
        check(Math.abs(taxi-1)<.02f&&Math.abs(vfd-1)<.02f&&Math.abs(warp-1)<.02f&&Math.abs(eco-1)<.02f,"1 km on the tick alone: taxi "+taxi+" vfd "+vfd+" warp "+warp+" eco "+eco);
        String pr=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/PitRenderer.java")),"UTF-8"),
            cr=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/ClusterRenderer.java")),"UTF-8");
        check(!pr.contains("eco.background(")&&!pr.contains("clusterRenderer.tick(")&&!cr.contains("].background("),"the frame does not count (the engine does)");
        System.out.println("PASS MetersTest: taxi "+taxi+" km, eco "+eco+" km without a frame");
    }
}
