import com.veloster.vehicle.EngineSamplePack;
import com.veloster.vehicle.EngineSynth;
import com.veloster.vehicle.LoopEngine;
import java.io.File;

/** 4기통 터보 · 물리 모델: the built-in pack opens (every file by its hash), the loops follow the rpm without seams or
 *  gaps, the idle sits 7..11 dB under full load (owner 12-20), the pops and whistle stay on top, and the synth with no
 *  loops is untouched. Host only: nothing is played. */
public final class LoopEngineTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static LoopEngine pack()throws Exception{return LoopEngine.open(EngineSamplePack.in(new File("apps/dashboard/assets/engineloops")));}
    static float[] run(EngineSynth s,double rpm,double pedal,double boost,double seconds){
        int n=(int)(seconds*EngineSynth.RATE),tail=EngineSynth.RATE/2;float[] all=new float[n];
        for(int i=0;i<n;i+=512){s.set(rpm,pedal,boost);s.render(all,i,Math.min(512,n-i),.7);}
        float[] last=new float[tail];System.arraycopy(all,n-tail,last,0,tail);return last;
    }
    static double rms(float[] x){double a=0;for(float v:x)a+=v*v;return Math.sqrt(a/x.length);}
    static double db(double a,double b){return 20*Math.log10(a/b);}
    static EngineSynth loops()throws Exception{EngineSynth s=new EngineSynth();s.loops=pack();return s;}
    /** Goertzel power at hz. */
    static double power(float[] x,double hz){
        double w=2*Math.PI*hz/EngineSynth.RATE,c=2*Math.cos(w),s1=0,s2=0;
        for(float v:x){double s0=v+c*s1-s2;s2=s1;s1=s0;}
        return s1*s1+s2*s2-c*s1*s2;
    }
    public static void main(String[] a)throws Exception{
        // Raw loops at a steady rpm: every window of a firing about as loud as the rest (no gap at a loop's seam).
        for(double rpm:new double[]{800,1300,3000,6100,7000}){
            LoopEngine l=pack();int n=EngineSynth.RATE*2;double[] x=new double[n];
            for(int i=0;i<n;i++)x[i]=l.next(rpm,i<n/2?1:.3);
            double tot=0;for(double v:x)tot+=v*v;tot=Math.sqrt(tot/n);
            int win=(int)(1.2*30/rpm*EngineSynth.RATE);   // a little over one firing: quieter between firings is the engine, not a gap
            for(int w=0;w+win<=n;w+=win/2){double e=0;for(int i=w;i<w+win;i++)e+=x[i]*x[i];check(Math.sqrt(e/win)>tot*.25,rpm+" rpm: no gap at "+w);}
            check(tot>.05&&tot<.5,rpm+" rpm level "+tot);
        }
        // The pitch follows the rpm: the firing harmonics (rpm / 30 Hz apart; below 150 Hz cut since 12-21) sit on 400 Hz at
        // 3000 rpm (4th) and on 450 Hz at 4500 (3rd), each away from the other's.
        float[] at3=run(loops(),3000,1,0,2),at45=run(loops(),4500,1,0,2);
        check(power(at3,400)>4*power(at3,450)&&power(at45,450)>4*power(at45,400),"the firing harmonics follow the rpm");
        {LoopEngine l=pack();float[] raw=new float[EngineSynth.RATE*2];for(int i=0;i<raw.length;i++)raw[i]=(float)l.next(3000,1);
            check(power(raw,100)<power(raw,400)/10,"the pack: below 150 Hz cut "+power(raw,100)/power(raw,400));}
        // Idle 7..11 dB under full load at 6000 rpm, louder with load.
        double idle=rms(run(loops(),800,0,-.6,3)),full=rms(run(loops(),6000,1,1.2,3)),coast=rms(run(loops(),3000,0,-.6,3));
        check(db(full,idle)>=7&&db(full,idle)<=11,"idle "+db(full,idle)+" dB under full load");
        check(coast<rms(run(loops(),3000,1,0,3)),"louder with load");
        // As loud as the synth at full load (within 3 dB), bounded, silent when the engine stops.
        double synthFull=rms(run(new EngineSynth(),6000,1,1.2,3));
        check(Math.abs(db(full,synthFull))<3,"full load "+db(full,synthFull)+" dB against the synth");
        EngineSynth s=loops();float[] x=new float[512];double pk=0;
        for(int i=0;i<200;i++){s.set(800+i*30,1,1.2);s.render(x,0,512,2);for(float v:x)pk=Math.max(pk,Math.abs(v));}
        check(pk<=1,"bounded at 200 %");
        for(int i=0;i<60;i++){s.set(Double.NaN,0,0);s.render(x,0,512,1);}
        check(rms(x)<1e-4,"engine off: silent");
        // The turbo whistle stays on top (no whistle without boost).
        check(power(run(loops(),4000,1,1.2,2),4600)>10*power(run(loops(),4000,1,0,2),4600),"whistle with boost");
        // The overrun pops stay: a lift from 4500 rpm with pops against the same with pops off.
        EngineSynth p=loops(),q=loops();q.popRate=0;double e=0;
        for(int i=0;i<60;i++){p.set(4500,1,1);q.set(4500,1,1);p.render(x,0,512,1);float[] y=new float[512];q.render(y,0,512,1);}
        float[] y=new float[512];
        for(int i=0;i<60;i++){p.set(4500-i*20,0,-.5);q.set(4500-i*20,0,-.5);p.render(x,0,512,1);q.render(y,0,512,1);for(int k=0;k<512;k++){double d=x[k]-y[k];e+=d*d;}}
        check(e>1,"overrun pops on top of the loops: "+e);
        // A changed pack file is refused (its hash).
        File tmp=new File(System.getProperty("java.io.tmpdir"),"loopengine-test");tmp.mkdirs();
        for(File f:new File("apps/dashboard/assets/engineloops").listFiles())java.nio.file.Files.copy(f.toPath(),new File(tmp,f.getName()).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        java.io.RandomAccessFile r=new java.io.RandomAccessFile(new File(tmp,"i4t_800_on.pcm"),"rw");r.seek(100);r.write(7);r.close();
        boolean refused=false;try{LoopEngine.open(EngineSamplePack.in(tmp));}catch(java.io.IOException bad){refused=true;}
        check(refused,"a changed loop is refused");
        System.out.println("LoopEngineTest: "+checks+" checks passed");
    }
}
