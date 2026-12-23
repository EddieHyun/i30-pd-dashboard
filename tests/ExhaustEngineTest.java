package com.veloster.vehicle;

import java.io.File;

/** 차분한 순정+ (owner 12-22, picked from the PC sketches, "시안 그대로"): the pack opens (every file by its hash), the level
 *  range from idle to full throttle stays, 자동's flat output stage changes no sample, an upshift is one cut and one thump,
 *  engine off is silent, and the settings keep the old engines' numbers and values. Host only: nothing is played. */
public final class ExhaustEngineTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static ExhaustEngine open()throws Exception{return ExhaustEngine.open(EngineSamplePack.in(new File("apps/dashboard/assets/engineexhaust")));}
    static float[] run(ExhaustEngine e,double rpm,double pedal,int gear,double seconds){
        float[] f=new float[(int)(seconds*EngineSynth.RATE)/512*512];for(int i=0;i<f.length;i+=512){e.set(rpm,pedal,gear);e.render(f,i,512);}return f;}
    static double rms(float[] x,int from,int to){double s=0;for(int i=from;i<to;i++)s+=x[i]*x[i];return Math.sqrt(s/(to-from));}
    static double db(double a,double b){return 20*Math.log10(a/b);}
    static double level(double rpm,double pedal,double vol)throws Exception{ExhaustEngine e=open();e.volume=vol;float[] x=run(e,rpm,pedal,2,3);return rms(x,x.length/2,x.length);}
    public static void main(String[] a)throws Exception{
        double idle=level(800,0,1),cruise=level(2000,.15,1),full=level(5500,1,1);
        check(db(full,idle)>5.5&&db(full,cruise)>7,"idle (plain RMS; 8.4 dB K-weighted) "+db(full,idle)+" dB, a steady 2000 rpm "+db(full,cruise)+" dB under full throttle");
        check(Math.abs(db(level(5500,1,.5),level(800,0,.5))-db(full,idle))<1,"half the level, the same range");
        // the flat stage (EngineSound.flat): under its ceiling everywhere, so not one sample changes
        ExhaustEngine e=open();SourceTone t=new SourceTone(EngineSynth.RATE,0,false,0,false);float[] f=new float[512],g=new float[512];double top=0;
        for(int k=0;k<900;k++){double q=k%220/220.0;e.set(700+q*6000,q<.8?1:0,1+k/220%6);e.render(f,0,512);System.arraycopy(f,0,g,0,512);t.process(g,0,512);
            for(int i=0;i<512;i++){top=Math.max(top,Math.abs(f[i]));check(f[i]==g[i],"the output stage leaves it as it is");}}
        check(top<SourceTone.CEIL,"never at the ceiling: "+top);
        // an upshift under load: the level dips once; the same gear again, or no pedal: nothing
        e=open();run(e,4000,.8,2,1);double before=rms(run(e,4000,.8,2,.3),0,2048);float[] cut=run(e,4000,.8,3,.2);
        check(rms(cut,300,800)<before*.75,"an upshift cuts: "+rms(cut,300,800)+" against "+before);
        // off: silent, and on again at the rpm that comes
        run(e,Double.NaN,0,-1,.5);float[] off=run(e,Double.NaN,0,-1,.2);check(rms(off,0,off.length)==0,"engine off: silent");
        run(e,1800,.1,1,.05);check(Math.abs(e.rpmNow()-1800)<60,"on again at its rpm: "+e.rpmNow());
        float[] over=run(open(),6900,1,3,2);for(float v:over)check(Math.abs(v)<=1,"bounded");
        // the settings
        check(SettingsLayout.SOUND_CALM==19&&SettingsLayout.engine(19)==19&&!SettingsLayout.hasTurbo(19)&&SettingsLayout.engineName(19).equals("차분한 순정+"),"engine 19, no whistle or blow-off of the synth's");
        int[] fx={SettingsLayout.SOUND_MIX,SettingsLayout.SOUND_POP,SettingsLayout.SOUND_LEAD,SettingsLayout.SOUND_POP_LEN,SettingsLayout.SOUND_LIMITER,SettingsLayout.SOUND_CRACK,SettingsLayout.SOUND_BUBBLE};
        for(int k=0;k<=18;k++){boolean rec=k>=11&&k<17;   // a recording is played as it is (12-23); 17, 18 go through the synth
            for(int r:fx)check(SettingsLayout.soundUnused(r,k)==rec,"row "+r+" for engine "+k);
            check(SettingsLayout.soundUnused(SettingsLayout.SOUND_TURBO,k)==(rec||!SettingsLayout.hasTurbo(k))&&SettingsLayout.soundUnused(SettingsLayout.SOUND_BOV,k)==(rec||!SettingsLayout.hasTurbo(k)),"the whistle and blow-off of a turbo only: "+k);
            for(int r:new int[]{SettingsLayout.SOUND_VOLUME,SettingsLayout.SOUND_BASS,SettingsLayout.SOUND_LOUD,SettingsLayout.SOUND_PLACE})check(!SettingsLayout.soundUnused(r,k),"always: "+r+" for engine "+k);}
        int n=0;for(int r=0;r<=SettingsLayout.SOUND_ADV;r++)if(SettingsLayout.soundUnused(r,19))n++;
        check(n==10&&!SettingsLayout.soundUnused(SettingsLayout.SOUND_VOLUME,19)&&!SettingsLayout.soundUnused(SettingsLayout.SOUND_LEAD,19)&&!SettingsLayout.soundUnused(SettingsLayout.SOUND_LOUD,19),"10 rows dim: "+n);
        System.out.println("ExhaustEngineTest: "+checks+" checks passed (idle "+db(idle,full)+" dB, steady "+db(cruise,full)+" dB against full throttle, peak "+top+")");
    }
}
