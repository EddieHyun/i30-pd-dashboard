package com.veloster.vehicle;

/** Circuit laps are timed and saved to 기록실 from the GPS fixes alone (CircuitTrack, fed in Gps.fix): no CircuitCluster made,
 *  nothing drawn, as with another page, the settings or only the floating window up. Until 2026-12 the laps were fed from the
 *  screen's tick, so a lap driven while the dashboard did not draw was lost. */
public final class CircuitTrackTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        final java.util.HashMap<String,String> saved=new java.util.HashMap<String,String>();
        Records.store(new Records.Store(){public String get(String k){return saved.get(k);}public void put(String k,String l){saved.put(k,l);}public void clear(){saved.clear();}});
        int ci=0;String key=Records.lapKey(Circuits.name(ci));
        CircuitTrack run=CircuitTrack.NOW;
        // the circuit's own track at ~120 km/h, one fix a second: a lap and a half from just before the line
        int n=Circuits.points(ci);double t=0,next=0;double[] at=Circuits.point(ci,n-3);
        run.fix(at[0],at[1],0);
        check(run.circuit==ci,"자동 picks the circuit the car is at");
        for(int lap=0;lap<3;lap++)for(int i=0;i<n;i++){
            if(lap==2&&i>n*0.45)break;
            double[] a=Circuits.point(ci,i),b=Circuits.point(ci,(i+1)%n);
            double kx=111320*Math.cos(Math.toRadians(a[0])),len=Math.hypot((b[1]-a[1])*kx,(b[0]-a[0])*110540),v=lap==1?33.3*1.03:33.3;
            for(double d=next;d<len;d+=v){double f=d/len;t+=1000;run.speed(lap==1?123:120);run.fix(a[0]+f*(b[0]-a[0]),a[1]+f*(b[1]-a[1]),(long)t);next=d+v-len;}
            if(next<0)next=0;
        }
        check(run.lap.laps==2,"two laps timed: "+run.lap.laps);
        String[] e=Records.entries(key);
        check(e.length==2,"both laps in 기록실 without a screen: "+saved);
        check(Records.value(e[0])<Records.value(e[1])&&Math.abs(Records.value(e[0])*1000-run.lap.best)<1,"best first, the lap's own time");
        check(run.lastVmax==123f,"top speed of the last lap: "+run.lastVmax);
        // 초기화 (or a pick from the list) starts over on the same circuit, from the last fix; the saved laps stay
        run.choose(run.chosen,true);
        check(run.lap.laps==0&&run.circuit==ci&&Records.entries(key).length==2,"reset: laps over, records kept");
        // the screen only shows: no Records.add or feeding of its own; the fix path feeds CircuitTrack
        String cl=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/CircuitCluster.java")),"UTF-8");
        check(!cl.contains("Records.add")&&!cl.contains("lap.fix("),"CircuitCluster does not time or save laps");
        String gps=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/Gps.java")),"UTF-8");
        check(gps.contains("CircuitTrack.NOW.fix(GpsFix.lat,GpsFix.lon,GpsFix.at)"),"each GPS fix times the laps");
        String fl=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("apps/dashboard/src/com/veloster/dashboard/FloatService.java")),"UTF-8");
        check(fl.contains("VehicleDataClient.hold(FloatService.this,FloatService.class,true)")&&fl.contains("VehicleDash.recordsAttach(this)"),"the floating window holds the car data (GPS with it) and 기록실");
        String vd=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/VehicleDash.java")),"UTF-8");
        check(vd.contains("Gps.hold(engineCtx,ENGINE,on)"),"GPS runs with the engine tick (데이터 엔진 2단계)");
        System.out.println("PASS: CircuitTrackTest");
    }
}
