package com.veloster.vehicle;

import java.util.Map;

/** 폰 엔진음 (owner 12-23): the car's engine sound made on the phone from the values the car sends: the synthesizer the car has
 *  chosen (SynthRig, the dashboard's own library, 44.1 kHz stereo), or the old sound (EngineSynth, 11.025 kHz mono) when that
 *  is chosen or the library does not open here. The sound as the synthesizer makes it: no cut, no tone. The audio thread's. */
public final class PhoneEngine {
    /** What the synthesizer runs ahead of the car's rpm. The whole delay is 0.23 to 0.41 s, but on the drives recorded so far
     *  looking further ahead than this was worse at a steady speed and at the shifts (12-23, docs/PHONE_ENGINE_SOUND_ko.md). */
    static final double LEAD=.15;
    /** Frames a block: 23 ms either way. */
    public final int rate,channels,block;
    private final SynthRig rig;private final EngineSynth old;private final float[] f;private int kind;
    private Map<String,Object> had;private int[] set;private double vol;
    private PhoneEngine(SynthRig r,int kind){rig=r;this.kind=kind;old=r==null?new EngineSynth():null;rate=r==null?EngineSynth.RATE:44100;channels=r==null?1:2;block=r==null?256:1024;f=r==null?new float[block]:null;}
    public static PhoneEngine open(Map<String,Object> car){int k=SynthSet.read(car)[SynthSet.KIND.at];return new PhoneEngine(SynthRig.open(k,44100,1024),k);}
    /** The car's choice needs another one (소리 종류 changed). */
    public boolean other(Map<String,Object> car){return SynthSet.read(car)[SynthSet.KIND.at]!=kind;}
    /** The library's sound, not the old one. */
    public boolean synth(){return rig!=null;}
    /** One block of pcm. rpm NaN: the engine off. pedal 0..1. car: its settings (the same map while nothing changed). */
    public boolean render(Map<String,Object> car,double rpm,double pedal,double boost,double kmh,int gear,double redline,boolean dct,short[] pcm){
        if(car!=had){had=car;if(rig!=null)set=SynthSet.read(car);else SoundSettings.voice(car,old);vol=SettingsLayout.SOUND_DEFAULT[0]/100.0;}   // its volume is the car speaker's: the default here, 폰 크기 does the rest
        if(rig==null){old.redline=redline;old.set(rpm,pedal,Double.isNaN(boost)?0:boost,gear,dct);old.render(f,0,block,vol);
            for(int i=0;i<block;i++)pcm[i]=(short)Math.round(Math.max(-1,Math.min(1,f[i]))*32767);return true;}
        double[] in=rig.in;in[SynthRig.RPM]=rpm;in[SynthRig.PEDAL]=pedal;in[SynthRig.BOOST]=boost;in[SynthRig.SPEED]=kmh;in[SynthRig.REDLINE]=redline;in[SynthRig.LEAD]=LEAD;
        in[SynthRig.GEAR]=gear;in[SynthRig.DCT]=dct?1:0;in[SynthRig.VOLUME]=vol;in[SynthRig.Y0]=in[SynthRig.Y1]=in[SynthRig.G0]=in[SynthRig.G1]=1;in[SynthRig.CUT]=in[SynthRig.TONE]=0;
        rig.set(set,android.os.SystemClock.uptimeMillis());return rig.render(null,0,pcm,block);
    }
    public void close(){if(rig!=null)rig.close();}
}
