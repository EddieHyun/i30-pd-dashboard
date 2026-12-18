import com.i30pd.seconddisplay.DynoScan;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.VirtualDyno;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.List;

/** 휠 다이노 from a phone recording: the car's state lines (labels by name, "at" each) give the pull the car would have kept. */
public final class DynoScanTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    /** One recorded pull; ss: the car's 실제 속도로 표시 factor (1: off, no "ss" on the line, as the car sends it). */
    static File pull(double ss)throws Exception{
        File f=File.createTempFile("drive_",".jsonl");f.deleteOnExit();
        Writer w=new OutputStreamWriter(new FileOutputStream(f),"UTF-8");long wall=1_765_000_000_000L;
        w.write(wall+" "+CarOutlet.labels()+"\n");
        double v=80/3.6,m=1480,ratio=55;long at=wall;int seq=0;
        double iTot=ratio*3.6*2*Math.PI*VirtualDyno.TYRE_R/60,delta=1.03+.0012*iTot*iTot;
        for(int k=0;k<400;k++){
            double rpm=v*3.6*ratio;boolean on=rpm<6400;
            double p=on?VirtualDynoTest.wheelW(rpm):0,acc=(p/v-.5*VirtualDyno.RHO*VirtualDyno.CDA*v*v-VirtualDyno.CRR*m*9.81)/(delta*m);
            Double[] x=new Double[Telemetry.LABELS.length];
            x[0]=rpm;x[7]=v*3.6*ss;x[8]=3.0;x[9]=on?99.0:0.0;x[12]=acc/9.81;x[Telemetry.POWER]=p/735.5*1.1;x[14]=5.0;x[29]=20.0;x[Telemetry.BRAKE_SWITCH]=0.0;
            StringBuilder b=new StringBuilder("{\"seq\":").append(seq++).append(",\"at\":").append(at).append(",\"fuel\":\"PETROL\",\"trans\":\"DCT\",\"shift\":0,\"leds\":0,\"downs\":0"+(ss!=1?",\"ss\":"+(float)ss:"")+",\"v\":[");
            for(int i=0;i<x.length;i++){if(i>0)b.append(',');b.append(x[i]==null?"null":String.valueOf(x[i]));}
            w.write((at+30)+" "+b.append("]}")+"\n");
            if(!on&&k>0)break;
            v+=acc*.08;at+=80;
        }
        w.close();return f;
    }
    public static void main(String[] a)throws Exception{
        long wall=1_765_000_000_000L;
        List<VirtualDyno.Result> l=DynoScan.scan(pull(1));
        check(l.size()==1,"one pull: "+l.size());
        float[] pk=l.get(0).peakPs(1480,100);
        check(Math.abs(pk[0]-202)/202<.05,"peak "+pk[0]);
        check(l.get(0).wall>wall,"wall from the car's at");
        VirtualDyno.Result car=new VirtualDyno.Result();car.wall=l.get(0).wall+20000;
        check(DynoScan.dup(l.get(0),java.util.Collections.singletonList(car)),"the car's own result is not counted twice");
        // 실제 속도로 표시 on (all_dup 11A): the line's speed is scaled, its "ss" undoes it: the same PS as the car's (raw speed)
        List<VirtualDyno.Result> s=DynoScan.scan(pull(0.968));float[] ps=s.size()==1?s.get(0).peakPs(1480,100):new float[]{Float.NaN};
        check(Math.abs(ps[0]-pk[0])<0.5f,"the scaled speed gives the same peak: "+ps[0]+" vs "+pk[0]);
        System.out.println("PASS DynoScanTest: "+Math.round(pk[0])+" PS @"+Math.round(pk[1]));
    }
}
