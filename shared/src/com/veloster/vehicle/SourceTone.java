package com.veloster.vehicle;

/**
 * 자동 (소스 세션, EngineSound.SRC): the engine on the music's own output, mixed at unity with music that already fills the
 * scale. Measured on the PC (owner 12-21 evening "소리가 작아", engine 5 at 200 %): the synth was already at full scale
 * (2000 rpm: rms -3.4 dBFS, peak 0), but 99 % of it below 300 Hz, where road noise and the ear hide it, and that bass is what
 * overflows the mixer's 16-bit sum with the music. So more gain cannot help; instead: drive into the soft clip (harmonics in
 * the 300 Hz..3 kHz band the ear hears), cut below CUT_HZ (4th-order Butterworth), make up, and hold the peak under CEIL with
 * a peak limiter (instant attack, RELEASE_S release) instead of clipping. 300 Hz..3 kHz against the x2 clip: 800 rpm +13 dB,
 * 2000 +10, 3500 +0.5, 5500 -5.5 (that one was a full-scale square); total rms 4..9 dB lower (SourceToneTest). Only this route: 앞 (route 0) and the rest stay as they were. One per output, the
 * audio thread's alone.
 */
final class SourceTone {
    static final double DRIVE=6,CUT_HZ=150,MAKEUP=4,CEIL=.9,RELEASE_S=.05;
    /** 저음 더 (EngineSound.bass > 0, owner 12-22): the cut moved down so the boosted 2nd..6th orders (idle 27..80 Hz, 3000 rpm
     *  100..300 Hz) reach the door speakers, which still play about 60 Hz; below that the clip's harmonics carry it. */
    static final double BASS_CUT_HZ=60,SHELF_HZ=160,SHELF_DB=10;   // after the clip, which would squash a bass raised before it
    final double cut;final boolean shelf;
    private double s0,s1,s2,sa1,sa2,sz1,sz2;   // the low shelf (RBJ), 저음 더 only
    private final double[] b0=new double[2],b1=new double[2],b2=new double[2],a1=new double[2],a2=new double[2],z1=new double[2],z2=new double[2];
    private final double release;
    private double env;
    SourceTone(double rate){this(rate,CUT_HZ,false);}
    /** cutHz 0 = no cut (owner 12-22 "그 필터를 없애 볼 수 있어", engine_sound_hpf 0); shelf = 저음 더's low shelf. */
    SourceTone(double rate,double cutHz,boolean shelf){
        cut=cutHz;this.shelf=shelf;
        double[] q={.5412,1.3066};   // the two Butterworth stages
        for(int k=0;k<2;k++){
            double w=2*Math.PI*cutHz/rate,c=Math.cos(w),al=Math.sin(w)/(2*q[k]),a0=1+al;
            b0[k]=(1+c)/2/a0;b1[k]=-(1+c)/a0;b2[k]=b0[k];a1[k]=-2*c/a0;a2[k]=(1-al)/a0;
        }
        release=Math.exp(-1/(rate*RELEASE_S));
        if(shelf){double A=Math.pow(10,SHELF_DB/40),w=2*Math.PI*SHELF_HZ/rate,c=Math.cos(w),al=Math.sin(w)/2*Math.sqrt(2),r=2*Math.sqrt(A)*al,
            a0=(A+1)+(A-1)*c+r;s0=A*((A+1)-(A-1)*c+r)/a0;s1=2*A*((A-1)-(A+1)*c)/a0;s2=A*((A+1)-(A-1)*c-r)/a0;sa1=-2*((A-1)+(A+1)*c)/a0;sa2=((A+1)+(A-1)*c-r)/a0;}
    }
    /** In place, n samples from off: -1..1 in, -CEIL..CEIL out. */
    void process(float[] f,int off,int n){
        for(int i=off;i<off+n;i++){
            double x=EngineSynth.softclip(f[i]*DRIVE);
            if(cut>0)for(int k=0;k<2;k++){double y=b0[k]*x+z1[k];z1[k]=b1[k]*x-a1[k]*y+z2[k];z2[k]=b2[k]*x-a2[k]*y;x=y;}
            if(s0!=0){double y=s0*x+sz1;sz1=s1*x-sa1*y+sz2;sz2=s2*x-sa2*y;x=y;}
            x*=MAKEUP;
            env=Math.max(Math.abs(x),env*release);
            if(env>CEIL){x*=CEIL/env;limited++;}
            f[i]=(float)x;sum+=x;seen++;
        }
    }
    long limited,seen;double sum;
    /** The share of samples the limiter turned down and the mean (DC) since the last call, for the 30 s log. */
    String stats(){String r="limiter "+(seen>0?100*limited/seen:0)+" % dc "+(seen>0?Math.round(sum/seen*1000):0)+"/1000";limited=0;seen=0;sum=0;return r;}
}
