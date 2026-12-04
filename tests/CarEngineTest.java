import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.ClusterPicker;
import com.veloster.vehicle.Records;
import com.veloster.vehicle.ShiftGuide;
import com.veloster.vehicle.Telemetry;

/** 데이터 엔진 1단계: CarEngine's tick alone — no dashboard view, no PitRenderer frame, as with only the floating window up or
 *  under 내 차 3D — records a 0-100 run in 기록실 and fires the shift beep's edge once per crossing. Until 2026-12 both ran in
 *  the dashboard's draw (and the beep a second time in the window's own tick). */
public final class CarEngineTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static long t;private static int beeps;
    private static void step(Telemetry m,float kmh,float rpm,int screen){
        t+=50;m.tm(7,kmh,true,t);m.tm(0,rpm,true,t);m.tm(8,3,true,t);m.tm(12,kmh>0?.35f:0,true,t);
        CarEngine.step(m,t,0,0,screen,new int[]{-1,-1,-1});if(CarEngine.beep)beeps++;
    }
    public static void main(String[] args)throws Exception{
        final java.util.HashMap<String,String> saved=new java.util.HashMap<String,String>();
        Records.store(new Records.Store(){public String get(String k){return saved.get(k);}public void put(String k,String l){saved.put(k,l);}public void clear(){saved.clear();}});
        Telemetry m=new Telemetry();t=10000;
        int[] screens={ClusterPicker.CAR3D,ClusterPicker.OVERVIEW};   // 내 차 3D, then the window's screen: the tick does not care
        for(int run=0;run<2;run++){
            int top=ShiftGuide.target(0,m.profile());
            for(int i=0;i<30;i++)step(m,0,800,screens[run]);
            float v=0;int crossings=0;boolean high=false;
            while(v<130){v+=.625f;boolean h=((int)v/40)%2==1;if(h&&!high)crossings++;high=h;step(m,v,h?top+200:3000,screens[run]);}   // +12.5 km/h a second; the rpm crosses the shift point
            for(int i=0;i<40;i++)step(m,Math.max(0,130-i*4),1500,screens[run]);
            check(Math.abs(CarEngine.stats.last[0]-8f)<.1f,"0-100 in 8 s without a screen: "+CarEngine.stats.last[0]);
            check(Records.entries(Records.runKey(0)).length==run+1,"기록실 keeps the run: "+saved);
            check(beeps==crossings*(run+1)&&crossings>0,"one beep per crossing: "+beeps+" / "+crossings);
            for(int i=0;i<100;i++)step(m,0,800,screens[run]);   // stop for a while before the next run
        }
        // one path: the dashboard's draw and the floating window no longer judge or play on their own
        String vd=read("shared/src/com/veloster/vehicle/VehicleDash.java"),pr=read("shared/src/com/veloster/vehicle/PitRenderer.java"),
            fs=read("apps/dashboard/src/com/veloster/dashboard/FloatService.java"),dc=read("apps/dashboard/src/com/veloster/dashboard/VehicleDataClient.java");
        check(!vd.contains("shiftTick")&&!vd.contains("chimeTick")&&!vd.contains("FLOAT_EDGE")&&!vd.contains("FLOAT_DOWNS")&&!vd.contains("floatBeepSound")&&!vd.contains("beepEdge"),"no second judging path in VehicleDash");
        check(vd.contains("CarEngine.tick(DATA,now,shiftTarget)")&&vd.indexOf("CarEngine.tick(")==vd.lastIndexOf("CarEngine.tick("),"VehicleDash runs the one tick");
        check(!pr.contains("stats.update(")&&!pr.contains("ShiftGuide.evaluate("),"PitRenderer draws what the tick judged");
        check(!fs.contains("Tick(this)")&&!fs.contains("maintTick"),"FloatService only draws (and shows the 정비 reminder)");
        check(dc.contains("VehicleDash.engine(context,true)")&&dc.contains("VehicleDash.engine(context,false)"),"the tick runs with the car data client");
        // 4단계: the screens and the window share the tick's snapshot while it is fresh, their own read otherwise (boot rush, previews)
        check(CarEngine.fresh(t)&&CarEngine.fresh(t+900)&&!CarEngine.fresh(t+1100)&&!CarEngine.fresh(t-1),"the last tick is drawn for 1 s (a stall does not move the reads to main)");
        check(CarEngine.afterFrame(50,40)==50&&CarEngine.afterFrame(50,300)==50&&CarEngine.afterFrame(50,1878)==1878&&CarEngine.afterFrame(1000,400)==1000,"a stalled frame (over 300 ms) delays the next by as long");
        check(vd.contains("postDelayed(this,CarEngine.afterFrame(delay,lastFrameMs))")&&vd.contains("lastFrameMs=took/1e6f;"),"the dashboard's loop waits out a stalled frame");
        check(vd.contains("if(CarEngine.fresh(now))return CarEngine.state.samples;")&&read("shared/src/com/veloster/vehicle/GaugeRenderer.java").contains("st!=null?st.samples.clone():data.snapshot(now)"),"one snapshot a tick for the window and the gauges");
        check(!vd.contains("DATA.snapshot("),"no snapshot of its own in VehicleDash");
        System.out.println("PASS: CarEngineTest");
    }
    private static String read(String p)throws Exception{return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(p)),"UTF-8");}
}
