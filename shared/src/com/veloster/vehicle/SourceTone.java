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
    private final double[] b0=new double[2],b1=new double[2],b2=new double[2],a1=new double[2],a2=new double[2],z1=new double[2],z2=new double[2];
    private final double release;
    private double env;
    SourceTone(double rate){
        double[] q={.5412,1.3066};   // the two Butterworth stages
        for(int k=0;k<2;k++){
            double w=2*Math.PI*CUT_HZ/rate,c=Math.cos(w),al=Math.sin(w)/(2*q[k]),a0=1+al;
            b0[k]=(1+c)/2/a0;b1[k]=-(1+c)/a0;b2[k]=b0[k];a1[k]=-2*c/a0;a2[k]=(1-al)/a0;
        }
        release=Math.exp(-1/(rate*RELEASE_S));
    }
    /** In place, n samples from off: -1..1 in, -CEIL..CEIL out. */
    void process(float[] f,int off,int n){
        for(int i=off;i<off+n;i++){
            double x=EngineSynth.softclip(f[i]*DRIVE);
            for(int k=0;k<2;k++){double y=b0[k]*x+z1[k];z1[k]=b1[k]*x-a1[k]*y+z2[k];z2[k]=b2[k]*x-a2[k]*y;x=y;}
            x*=MAKEUP;
            env=Math.max(Math.abs(x),env*release);
            if(env>CEIL)x*=CEIL/env;
            f[i]=(float)x;
        }
    }
}
