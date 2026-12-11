import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.ColdRpm;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.VehicleProfile;

/** 냉간 RPM 한계: the limit per temperature, oil before coolant, the steadiness hold, and that the shift cue does not move. */
public final class ColdRpmTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    private static Telemetry.Sample[] car(float rpm,float oil,float coolant){
        Telemetry.Sample[] s=new Telemetry.Sample[Telemetry.LABELS.length];
        for(int i=0;i<s.length;i++)s[i]=new Telemetry.Sample(0,false,false,false,false,Long.MAX_VALUE);
        s[0]=new Telemetry.Sample(rpm,true,false,true,false,0);
        if(!Float.isNaN(oil))s[1]=new Telemetry.Sample(oil,true,false,true,false,0);
        if(!Float.isNaN(coolant))s[2]=new Telemetry.Sample(coolant,true,false,true,false,0);
        s[7]=new Telemetry.Sample(60,true,false,true,false,0);s[8]=new Telemetry.Sample(3,true,false,true,false,0);
        return s;
    }
    public static void main(String[] a){
        // the line per temperature (petrol redline 6500, cold limit 3500)
        check(ColdRpm.limit(20,6500,3500)==3500,"cold: the limit");
        check(ColdRpm.limit(60,6500,3500)==3500,"60 °C: still the limit");
        check(ColdRpm.limit(70,6500,3500)==5000,"70 °C: half way to the redline");
        check(ColdRpm.limit(79.9f,6500,3500)==0,"just under 80 °C: rounds to the redline, nothing shown");
        check(ColdRpm.limit(78,6500,3500)==6200,"78 °C: 6200");
        check(ColdRpm.limit(80,6500,3500)==0,"80 °C: warm, none");
        check(ColdRpm.limit(95,6500,3500)==0,"hot: none");
        check(ColdRpm.limit(Float.NaN,6500,3500)==0,"no temperature: none");
        check(ColdRpm.limit(40,4600,3500)==3500,"diesel: under its 4600 redline");
        check(ColdRpm.limit(40,4600,4600)==0,"a limit at the redline: none");
        int last=-1;for(float t=60;t<80;t+=.25f){int k=ColdRpm.limit(t,6500,3500);check(k==0||k>=last,"rises with the temperature ("+t+")");if(k>0)last=k;check(k%100==0,"100 rpm steps");}
        // the setting
        VehicleProfile p=VehicleProfile.of(VehicleProfile.Fuel.PETROL,VehicleProfile.Trans.DCT),d=VehicleProfile.of(VehicleProfile.Fuel.DIESEL,VehicleProfile.Trans.DCT);
        ColdRpm.on=true;ColdRpm.rpm=3500;check(ColdRpm.limit(30,p)==3500,"default 3500");
        ColdRpm.rpm=4000;check(ColdRpm.limit(30,p)==4000,"set 4000");
        ColdRpm.rpm=5000;check(ColdRpm.limit(30,d)==(int)d.redline-ColdRpm.STEP,"diesel: kept under its redline ("+ColdRpm.limit(30,d)+")");
        ColdRpm.on=false;check(ColdRpm.limit(30,p)==0,"off: none");
        ColdRpm.on=true;ColdRpm.rpm=ColdRpm.DEFAULT;
        check(ColdRpm.clamp(100)==ColdRpm.MIN&&ColdRpm.clamp(9000)==ColdRpm.MAX,"− / + stay in range");
        // which temperature: oil first, else coolant
        check(ColdRpm.temp(car(900,45,70))==45,"oil first");
        check(ColdRpm.temp(car(900,Float.NaN,70))==70,"no oil: coolant");
        check(Float.isNaN(ColdRpm.temp(car(900,Float.NaN,Float.NaN))),"neither: none");
        // steadiness: a coolant flickering between two codes (0.75 °C apart) leaves the line where it is
        ColdRpm.Hold h=new ColdRpm.Hold();java.util.Set<Integer> seen=new java.util.HashSet<Integer>();
        for(int i=0;i<40;i++)seen.add(ColdRpm.limit(h.temp(i%2==0?69.75f:70.5f),p));
        check(seen.size()==1,"flicker: one line "+seen);
        check(h.temp(71.2f)==71.2f,"a real rise of 1 °C moves it");
        check(h.temp(70.5f)==71.2f,"back 0.7 °C: kept");
        check(Float.isNaN(h.temp(Float.NaN))&&h.temp(50)==50,"lost and back: follows at once");
        // the car state carries it, and the shift cue is the same cold or warm (display only)
        CarEngine.CarState cold=CarEngine.judge(car(6000,30,30),p,0,1000),warm=CarEngine.judge(car(6000,90,90),p,0,1000);
        check(cold.cold==3500&&warm.cold==0,"state: "+cold.cold+" / "+warm.cold);
        check(cold.shiftTarget==warm.shiftTarget&&cold.cue.shift==warm.cue.shift&&cold.cue.leds==warm.cue.leds,"shift cue untouched");
        // drawing: a number turns amber only at or past the shown limit
        ColdRpm.shown=3500;check(ColdRpm.over(3500)&&!ColdRpm.over(3400)&&!ColdRpm.over(Float.NaN),"over");
        ColdRpm.shown=0;check(!ColdRpm.over(7000),"nothing shown: never");
        // the place on a screen's own scale (80년대 bars, 레트로 8종 segments, 엔진 N1, 쇼): 0..1, capped, NaN when none or no scale
        ColdRpm.shown=3500;check(ColdRpm.at(7000)==0.5f&&ColdRpm.at(3000)==1&&Float.isNaN(ColdRpm.at(0)),"at");
        ColdRpm.shown=0;check(Float.isNaN(ColdRpm.at(8000)),"at: nothing shown");
        System.out.println("PASS "+checks+" cold rpm checks");
    }
}
