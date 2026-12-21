package com.veloster.vehicle;

/** 자동 (소스 세션) 소리 다듬기: never past CEIL, more of the 300 Hz..3 kHz band the ear hears in the car and less total
 *  energy (the bass that overflows the mixer's sum with the music) than the x2 soft clip it replaced. Numbers only, no sound. */
public final class SourceToneTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    /** 12-21 evening's SRC chain: Beep.soft(x*2), knee .6 */
    private static float old(float x){x*=2;float a=Math.abs(x);if(a<=.6f)return x;float y=.6f+.4f*(float)Math.tanh((a-.6f)/.4f);return x<0?-y:y;}
    private static final class Bq{double b0,b1,b2,a1,a2,z1,z2;
        Bq(boolean high,double f0){double w=2*Math.PI*f0/EngineSynth.RATE,c=Math.cos(w),al=Math.sin(w)/Math.sqrt(2),a0=1+al;
            b0=(high?1+c:1-c)/2/a0;b1=(high?-(1+c):1-c)/a0;b2=b0;a1=-2*c/a0;a2=(1-al)/a0;}
        double f(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}}
    private static double db(double ms){return 10*Math.log10(ms+1e-12);}

    public static void main(String[] args){
        double[][] cases={{800,0,-.6},{2000,.2,-.3},{3500,.8,1.0},{5500,1,1.2}};
        StringBuilder log=new StringBuilder();
        for(double[] c:cases){
            int R=EngineSynth.RATE,n=3*R;float[] a=new float[n],b=new float[n];
            EngineSynth s=new EngineSynth(R,EngineSynth.voice(5,0));
            for(int i=0;i<n;i+=256){s.set(c[0],c[1],c[2],3,true);s.render(a,i,Math.min(256,n-i),2.0);}   // engine 5 at 200 %, the car's
            for(int i=0;i<n;i++)b[i]=old(a[i]);
            SourceTone t=new SourceTone(R);for(int i=0;i<n;i+=256)t.process(a,i,Math.min(256,n-i));   // in blocks like the audio thread
            double[] ms=new double[2],mid=new double[2],peak=new double[2];
            for(int k=0;k<2;k++){float[] x=k==0?b:a;Bq h1=new Bq(true,300),h2=new Bq(true,300),l1=new Bq(false,3000),l2=new Bq(false,3000);
                for(int i=0;i<n;i++){double m=l2.f(l1.f(h2.f(h1.f(x[i]))));if(i>=2*R){ms[k]+=x[i]*x[i];mid[k]+=m*m;peak[k]=Math.max(peak[k],Math.abs(x[i]));}}
                ms[k]/=R;mid[k]/=R;}
            check(peak[1]<=SourceTone.CEIL+1e-6,(int)c[0]+" rpm: never past the ceiling "+peak[1]);
            check(db(ms[1])<db(ms[0])-(c[0]<1000?1:3),(int)c[0]+" rpm: less total energy than before (less to overflow the sum with the music)");
            double want=c[0]<=2000?8:c[0]<=3500?-2:-7;   // low and mid rpm louder where it was buried; 5500 was a full-scale square
            check(db(mid[1])>db(mid[0])+want,(int)c[0]+" rpm: the heard band "+db(mid[0])+" -> "+db(mid[1]));
            log.append(String.format(" %d rpm 300-3k %.1f->%.1f rms %.1f->%.1f;",(int)c[0],db(mid[0]),db(mid[1]),db(ms[0]),db(ms[1])));
        }
        float[] z=new float[512];new SourceTone(EngineSynth.RATE).process(z,0,512);
        for(float v:z)check(v==0,"silence stays silence");
        System.out.println("PASS "+checks+" source tone checks;"+log);
    }
}
