import com.veloster.vehicle.PowerCurve;
import com.veloster.vehicle.VirtualDyno;

/** 휠 다이노: a simulated pull with known wheel power on a slope, the time stamps in bursts as hscan delivers them, comes back
 *  within a few % at the set mass; the reasons a pull does not count; sheet, k match, the kept list round trip. */
public final class VirtualDynoTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    /** A 3rd-gear pull: wheel power P(rpm) W, mass m, grade (sin), rpm per km/h ratio (slip: ratio grows by slip over the pull). */
    static VirtualDyno.Result pull(VirtualDyno d,double m,double grade,double slip,boolean ax,float pedal,double toRpm){
        double v=80/3.6,t=0,ratio0=55;long last=0;VirtualDyno.Result out=null;java.util.Random rnd=new java.util.Random(7);
        double iTot=ratio0*3.6*2*Math.PI*VirtualDyno.TYRE_R/60,delta=1.03+.0012*iTot*iTot;
        for(int k=0;k<2000;k++){
            double ratio=ratio0*(1+slip*k/60.0),rpm=v*3.6*ratio;if(rpm>toRpm)break;
            double p=wheelW(rpm),f=p/v,res=.5*VirtualDyno.RHO*VirtualDyno.CDA*v*v+VirtualDyno.CRR*m*9.81+m*9.81*grade;
            double a=(f-res)/(delta*m);
            double dt=k%3==2?0.162:0.04;   // bursts: two quick, one late (81 ms on average)
            long ms=1000+Math.round(t*1000);
            float axG=(float)((a+9.81*grade)/9.81+(rnd.nextGaussian()*.02));
            VirtualDyno.Result r=d.feed(ms,(float)(Math.round(v*3.6*8)/8.0),(float)rpm,3,pedal,0,ax?axG:Float.NaN,(float)(p/735.5*1.1),5,20);
            if(r!=null)out=r;
            v+=a*dt;t+=dt;last=ms;
        }
        VirtualDyno.Result r=d.feed(last+100,(float)(v*3.6),3000,3,0,0,0,0,5,20);return r!=null?r:out;
    }
    static double wheelW(double rpm){double ps=rpm<5600?150+52*(rpm-4000)/1600:202-30*(rpm-5600)/1000;return ps*735.5;}
    public static void main(String[] a){
        check(VirtualDyno.matchK(new VirtualDyno.Result(),new float[0],1480)==-1&&PowerCurve.peak(new float[0])[0]==0,"no sheet: no match, no crash (phone 12-11)");
        VirtualDyno d=new VirtualDyno();
        // flat road, 1480 kg: the curve and its peak where the car's is (202 PS @ 5600)
        VirtualDyno.Result r=pull(d,1480,0,0,true,99,6400);
        check(r!=null&&r.ok,"a clean pull counts: "+(r==null?"none":r.why));
        float[] pk=r.peakPs(1480,100);
        check(Math.abs(pk[0]-202)/202<.04,"peak PS "+pk[0]);check(Math.abs(pk[1]-5600)<=300,"peak rpm "+pk[1]);
        float mid=r.ps(40,1480,100);   // bin of 5000-5100 rpm
        check(Math.abs(mid-wheelW(5050)/735.5)/(wheelW(5050)/735.5)<.05,"5050 rpm "+mid);
        // uphill 4 %: the accelerometer carries the slope, the result stays
        VirtualDyno.Result up=pull(d,1480,.04,0,true,99,6400);
        check(up.ok&&Math.abs(up.peakPs(1480,100)[0]-202)/202<.05,"uphill "+up.peakPs(1480,100)[0]+" "+up.why);
        check(Math.abs(up.grade-.04)<.015,"grade "+up.grade);
        // steep (8 %): not counted
        check("경사".equals(pull(d,1480,.08,0,true,99,6400).why),"steep");
        // mass and k scale it after the fact
        check(Math.abs(r.peakPs(1480,90)[0]-pk[0]*.9f)<1,"k");
        check(r.peakPs(1300,100)[0]<pk[0],"lighter car, less force for the same acceleration");
        // reasons
        check("구간 짧음".equals(pull(d,1480,0,0,true,99,5500).why),"short: "+pull(d,1480,0,0,true,99,5500).why);
        check("휠 스핀".equals(pull(d,1480,0,.25,true,99,6400).why),"slip");
        check(pull(d,1480,0,0,true,80,6400)==null,"pedal under 90: no pull at all");
        VirtualDyno.Result noAx=pull(d,1480,0,0,false,99,6400);
        check(noAx.ok&&Math.abs(noAx.peakPs(1480,100)[0]-202)/202<.08,"no accelerometer, flat: speed slope "+noAx.peakPs(1480,100)[0]);
        // sheet and k match
        float[] sh=VirtualDyno.parseSheet("2000:44, 4000:177 5600:202.6;6400:176");
        check(Math.abs(PowerCurve.peak(sh)[0]-202)<2,"sheet peak "+PowerCurve.peak(sh)[0]);
        check(VirtualDyno.parseSheet("x").length==0&&!VirtualDyno.sheetOk("")&&VirtualDyno.sheetOk("3000:100,4000:150"),"sheet parse");
        int k=VirtualDyno.matchK(r,sh,1480);check(Math.abs(k-100)<=4,"k to match "+k);
        // kept list
        VirtualDyno.Saved s=new VirtualDyno.Saved();
        for(int i=0;i<12;i++){VirtualDyno.Result x=pull(d,1480,0,0,true,99,6400);x.wall=1000+i;s.add(x);if(i==1)s.pinned=x.wall;}
        check(s.list.size()==10&&s.pinned()!=null&&s.latest().wall==1011,"keeps 10, the 기준 stays");
        VirtualDyno.Saved t=new VirtualDyno.Saved();check(t.decode(s.encode())&&t.list.size()==10&&t.pinned==1001,"round trip");
        check(Math.abs(t.latest().peakPs(1480,100)[0]-s.latest().peakPs(1480,100)[0])<1.5f,"round trip values");
        check(!t.decode("garbage"),"not ours");
        System.out.println("VirtualDynoTest ok, "+checks+" checks");
    }
}
