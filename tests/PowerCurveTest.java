import com.veloster.vehicle.PowerCurve;

/** The 출력·토크 screen's data: the learned curve (hard pulls only, best per 100 rpm), peak and band, and the full-throttle run recorder. */
public final class PowerCurveTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static float tq(float rpm){return 300-Math.abs(rpm-3900)*0.06f;}   // a made-up curve peaking at 3900
    public static void main(String[] args){
        PowerCurve c=new PowerCurve();
        c.learn(3950,250,200,30,90);check(c.bins()==0,"pedal at 30 % is not a hard pull");
        c.learn(3950,250,200,90,40);check(c.bins()==0,"a torque cut (TQI 40) is not a hard pull");
        for(int r=1500;r<=6500;r+=50)c.learn(r,tq(r),tq(r)*r/7025f,90,80);
        check(c.bins()==51,"bins 1500..6500: "+c.bins());
        c.learn(3950,tq(3950)-20,0,90,80);check(c.tq[29]==tq(3900),"a bin keeps its best, a weaker pull does not lower it");
        float[] pk=PowerCurve.peak(PowerCurve.smooth(c.tq));check(Math.abs(pk[1]-3950)<=100&&pk[0]>295,"torque peak near 3900: "+pk[0]+" @"+pk[1]);
        check(Float.isNaN(PowerCurve.at(c.tq,1000)),"no value where nothing was learned");
        check(Math.abs(PowerCurve.at(c.tq,3950)-tq(3950))<4,"value between bins");
        float[] b=PowerCurve.band(PowerCurve.smooth(c.tq),0.95f);check(b[0]<3950&&b[1]>3950&&b[1]-b[0]>=400&&b[1]-b[0]<=1400,"95 % band around the peak: "+b[0]+"-"+b[1]);
        // runs: a pull from a standstill: 0-100 and 60-120, a DCT shift lift (0.5 s) in the middle
        PowerCurve p=new PowerCurve();long t=0;float v=0;
        for(int i=0;i<30;i++){p.frame(t,2000,200,100,10,0);t+=40;}
        check(!p.recording()&&p.last==null,"a light pedal records nothing");
        for(int i=0;i<400;i++){
            boolean lift=i>=150&&i<162;   // 0.48 s
            p.frame(t,3000+i*10,250,150,lift?0:95,v);
            if(i==9)check(p.recording(),"recording after 0.3 s of pedal");
            v+=lift?0.1f:0.45f;t+=40;
        }
        check(p.recording()&&p.cur.t0100>5&&p.cur.t0100<10,"a short lift keeps the run: 0-100 "+p.cur.t0100);
        check(p.cur.t60120>2&&p.cur.t60120<7,"60-120 "+p.cur.t60120);
        for(int i=0;i<50;i++){p.frame(t,3000,0,0,0,v);t+=40;}
        check(!p.recording()&&p.last!=null&&p.best==p.last,"a lift of 1.2 s+ ends the run");
        float ps=p.last.peakPs;
        PowerCurve.Run r=p.last;check(r.peakPs==150&&r.n>300,"run keeps its peak and samples: "+r.n);
        for(int i=0;i<10;i++){p.frame(t,3000,250,100,95,50);t+=40;}for(int i=0;i<60;i++){p.frame(t,3000,0,0,0,50);t+=40;}
        check(p.last==r,"a 0.4 s blip is not a run, the last one is kept: "+p.last.peakPs+" vs "+ps);
        System.out.println("PowerCurveTest ok, "+checks+" checks");
    }
}
