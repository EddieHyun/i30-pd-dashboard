package com.veloster.vehicle;

/**
 * 파워트레인 screen's numbers (owner 2026-12-11): the rpm each gear would turn at this speed and what that is for the engine,
 * and the gear a 7DCT has waiting on its other shaft. rpm per km/h of a gear: learned while driving (this car's tyres)
 * first, else the petrol tables (6MT: Telemetry's; 7DCT: the overall ratios our TCU reports in 22 01A4), else none (a
 * diesel before the gear has been driven). No Android: host-tested.
 */
public final class GearRpm {
    private GearRpm(){}
    /** Petrol 7DCT overall ratios (gearbox x final drive), 1st to 7th: 22 01A4 data 13..14 / 1000 on our car (2026-12-11). */
    static final float[] DCT_OVERALL={16.913f,10.093f,6.594f,4.756f,3.754f,3.083f,2.591f};
    /** rpm per km/h for an overall ratio of 1: 225/40 R18 (2.058 m round), the same tyre as Telemetry's 6MT table. */
    static final float K=8.1f;
    /** What gear g's rpm is: under LOW_RPM, fine, in the power band, past the cold limit, at or past the redline. */
    public static final int LOW=0,OK=1,POWER=2,COLD=3,OVER=4;

    /** rpm per km/h of gear g (1..topGear), NaN when not known. */
    public static float perKmh(VehicleProfile p,GearRatios learned,int g){
        if(g<1||g>p.topGear)return Float.NaN;
        float l=learned==null?Float.NaN:learned.perKmh(g);if(!Float.isNaN(l))return l;
        if(p.fuel!=VehicleProfile.Fuel.PETROL)return Float.NaN;
        return p.trans==VehicleProfile.Trans.MT?Telemetry.mtPerKmh(g):g<=DCT_OVERALL.length?K*DCT_OVERALL[g-1]:Float.NaN;
    }
    /** Fills pk[1..topGear] (pk[0] unused) and returns it. */
    public static float[] fill(VehicleProfile p,GearRatios learned,float[] pk){
        for(int g=0;g<pk.length;g++)pk[g]=g==0?Float.NaN:perKmh(p,learned,g);return pk;
    }
    /** Where the power band starts: the learned power curve's 95 % band, else 70 % of the redline (to 100 rpm).
     *  ponytail: 70 % is a guess for a car with no full-load pulls yet (1.6 T-GDi peak power near 5500 of a 6500 redline). */
    public static float bandFrom(float learnedLo,float redline){
        return !Float.isNaN(learnedLo)&&learnedLo<redline?learnedLo:Math.round(redline*0.7f/100)*100f;
    }
    /** The state of rpm: cold (the cold limit now, 0 = none) before the power band, the redline before all. */
    public static int state(float rpm,float redline,float bandLo,int cold){
        if(rpm>=redline)return OVER;
        if(cold>0&&rpm>=cold)return COLD;
        if(rpm>=bandLo)return POWER;
        return rpm<RevMatch.LOW_RPM?LOW:OK;
    }
    /** The gear waiting on the 7DCT's other shaft: the gear of the other parity that turns that shaft at the speed the
     *  driving shaft gives, within 4 %; 0 when none matches (no gear there yet, a shift under way, a shaft under 300 rpm).
     *  cur: the gear driving (1..7), odd / even: the input shafts' rpm (01A4), pk: perKmh by gear (fill). */
    public static int ready(int cur,float odd,float even,float[] pk){
        if(cur<1||cur>=pk.length||Float.isNaN(pk[cur]))return 0;
        boolean onOdd=cur%2==1;float drive=onOdd?odd:even,idle=onOdd?even:odd;
        if(!(drive>300)||!(idle>300))return 0;
        float kmh=drive/pk[cur],err=0.04f;int best=0;
        for(int g=onOdd?2:1;g<pk.length;g+=2){if(Float.isNaN(pk[g]))continue;
            float e=Math.abs((float)Math.log(idle/(kmh*pk[g])));if(e<err){err=e;best=g;}}
        return best;
    }
}
