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
        // saved form: the curve and the best run survive encode -> decode; junk is refused and changes nothing
        String enc=p.encode();PowerCurve q2=new PowerCurve();
        check(q2.decode(enc)&&q2.best!=null&&Math.abs(q2.best.peakPs-p.best.peakPs)<0.1f&&Math.abs(q2.best.t0100-p.best.t0100)<0.01f&&q2.best.n<=PowerCurve.KEEP+1,"a saved best run reads back: "+q2.best.n+" points");
        check(q2.bins()==p.bins()&&q2.bestVersion>0,"the curve reads back");
        check(enc.length()<12000,"one preference stays small: "+enc.length());
        PowerCurve q3=new PowerCurve();q3.learn(3000,250,100,90,80);int v0=q3.version;
        check(!q3.decode("junk")&&!q3.decode("1|1,2|3|")&&!q3.decode("2|"+enc.substring(2))&&q3.version==v0&&q3.bins()==1,"junk is refused, nothing changed");
        q3.reset();check(q3.bins()==0&&q3.best==null&&q3.last==null&&q3.version>v0&&q3.bestVersion>0,"곡선·기록 지우기 clears the curve and the runs");
        PowerCurve e0=new PowerCurve();check(new PowerCurve().decode(e0.encode())&&!new PowerCurve().encode().contains(";"),"an empty curve round-trips");
        // taps: the strip picks its tab, the halves step round the four tabs, the header and below the body are none
        check(PowerCurve.tabAt(0,16+194*2+50,52+20)==2&&PowerCurve.tabAt(3,30,52+20)==0&&PowerCurve.tabAt(1,5,52+20)==-1&&PowerCurve.tabAt(1,16+194*4+4,52+20)==-1,"a tap on the strip picks its tab");
        check(PowerCurve.tabAt(0,600,300)==1&&PowerCurve.tabAt(3,600,300)==0&&PowerCurve.tabAt(0,100,300)==3&&PowerCurve.tabAt(2,100,300)==1&&PowerCurve.tabAt(1,399,300)==0&&PowerCurve.tabAt(1,400,300)==2,"right half = next tab, left half = previous, round the ends (400 is right)");
        check(PowerCurve.tabAt(0,600,30)==-1&&PowerCurve.tabAt(0,600,52+430)==-1,"the header and what is below the body are no tab taps");
        check(!PowerCurve.onBody(52+20)&&PowerCurve.onBody(52+60)&&!PowerCurve.onBody(20)&&PowerCurve.onBody(300),"a long press clears only from under the strip (never from the strip: a tab tap is no hold)");
        // RPM 바에 파워 밴드: nothing learned = nothing drawn; the zones follow the curve and are the same array until it changes
        PowerCurve zb=new PowerCurve();float[] z0=zb.zones();
        check(Float.isNaN(z0[0])&&Float.isNaN(z0[2])&&zb.zones()==z0,"no curve: no bands, and a second frame reuses the result");
        for(int k=1500;k<6500;k+=100){float nm=k<4500?270:270-(k-4500)*0.06f;zb.learn(k+50,nm,nm*(k+50)/7022f,95,85);}
        float[] z1=zb.zones();
        check(z1!=z0&&z1[0]<=1800&&z1[1]>=4500&&z1[1]<=4800,"torque band round the plateau: "+z1[0]+"-"+z1[1]);
        check(z1[2]>z1[0]+1500&&z1[3]>z1[1]&&z1[2]<z1[3]&&zb.zones()==z1,"power band higher up: "+z1[2]+"-"+z1[3]);
        System.out.println("PowerCurveTest ok, "+checks+" checks");
    }
}
