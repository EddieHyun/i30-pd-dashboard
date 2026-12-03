import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.ClusterPicker;
import com.veloster.vehicle.InputLog;
import com.veloster.vehicle.Records;
import com.veloster.vehicle.Telemetry;

/** 데이터 엔진 5단계: the engine's inputs written as they come (InputLog) play back into a new Telemetry and CarEngine's tick
 *  with the same judging: a 0-100 run recorded live and from the log comes out the same to the millisecond. Off: nothing written. */
public final class InputLogTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        final java.util.HashMap<String,String> saved=new java.util.HashMap<String,String>();
        Records.store(new Records.Store(){public String get(String k){return saved.get(k);}public void put(String k,String l){saved.put(k,l);}public void clear(){saved.clear();}});
        InputLog.put(1,InputLog.TM,7,1,new float[]{5},null);check(!InputLog.on(),"off by default: nothing written");
        java.io.ByteArrayOutputStream bin=new java.io.ByteArrayOutputStream();InputLog.open(bin);
        Telemetry live=new Telemetry();int[] downs={-1,-1,-1};long t=500000,next=t;float v=0;
        InputLog.put(t,InputLog.CLEAR,0,0,null,null);live.clear();
        for(int i=0;i<500;i++){t+=37;   // inputs at their own pace, the tick at 50 ms
            while(t>=next){CarEngine.step(live,next,0,0,ClusterPicker.CAR3D,downs);next+=CarEngine.TICK_MS;}
            if(i>40)v=Math.min(130,v+.5f);
            float[][] in={{7,v},{0,v>0?3500:800},{8,3},{12,v>0&&v<130?.3f:0}};
            for(float[] x:in){InputLog.put(t,InputLog.TM,(int)x[0],1,new float[]{x[1]},null);live.tm((int)x[0],x[1],true,t);}
        }
        InputLog.close();float a=CarEngine.stats.last[0];
        check(!Float.isNaN(a)&&a>5,"a live 0-100: "+a);
        int n=InputLog.replay(new java.io.ByteArrayInputStream(bin.toByteArray()),new Telemetry(),ClusterPicker.CAR3D);
        check(n==1+500*4,"every record read back: "+n);
        check(CarEngine.stats.last[0]==a,"the same 0-100 from the log: "+CarEngine.stats.last[0]+" vs "+a);
        check(Records.entries(Records.runKey(0)).length==2,"both runs in 기록실");
        // a byte payload (an hscan frame) survives the trip, and a cut-off last record ends the log
        java.io.ByteArrayOutputStream b2=new java.io.ByteArrayOutputStream();InputLog.open(b2);
        InputLog.put(9,InputLog.PD,0xc7,0x0e,null,new byte[]{1,2,3,(byte)250});InputLog.put(10,InputLog.OBD,0x0b,0,null,new byte[]{0x41,0x0b,100});InputLog.close();
        byte[] raw=b2.toByteArray();java.io.DataInputStream d=new java.io.DataInputStream(new java.io.ByteArrayInputStream(java.util.Arrays.copyOf(raw,raw.length-2)));
        InputLog.Rec r=InputLog.read(d);
        check(r.kind==InputLog.PD&&r.a==0xc7&&r.b==0x0e&&r.d.length==4&&(r.d[3]&255)==250,"hscan frame round trip");
        check(InputLog.read(d)==null,"a cut-off record ends the log");
        String vd=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/VehicleDash.java")),"UTF-8");
        for(String k:new String[]{"RPM","GFORCE","PD","OBD","TM","SPEED","CLEAR"})check(vd.contains("InputLog."+k),"VehicleDash logs "+k);
        System.out.println("PASS: InputLogTest");
    }
}
