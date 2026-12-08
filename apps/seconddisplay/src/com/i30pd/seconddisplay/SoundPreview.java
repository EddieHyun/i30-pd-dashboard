package com.i30pd.seconddisplay;

/**
 * 소리 미리듣기: the phone's pedal (0..100 %), brake and gear (0 = N, 1..6) made into what EngineSynth takes (rpm, pedal
 * 0..1, boost bar, gear), so the sound settings can be heard on the phone before they go to the car. A small car of our
 * own: in N the pedal revs it freely (flat out it sits on the redline, where the synth's limiter cuts); in gear the pedal
 * pushes the speed, the rpm follows the gear (i30 PD 6-speed steps, as RevPreview), the brake slows it; a gear change makes
 * the synth's shift sounds, a lift its pops and blow-off. No Android: host-tested. ponytail: a toy model, not a car's.
 */
public final class SoundPreview {
    public static final double IDLE=750;
    /** rpm per km/h in each gear (0: N), 225/45R17 with the 1.6T's ratios, about right. */
    static final double[] RPM_PER_KMH={0,118,70,45,35,28,23};
    public int pedal,gear;public boolean brake;   // the phone's controls
    public double rpm=IDLE,kmh,boost=-.55,redline=6500;
    /** One step of dt seconds. */
    public void step(double dt){
        double p=Math.max(0,Math.min(100,pedal))/100.0;int g=Math.max(0,Math.min(6,gear));
        double fall=brake?30:2+kmh*.02;   // km/h per s: the brake, or rolling and air
        if(g==0){
            double want=IDLE+p*(redline*1.01-IDLE);   // flat out: just over the redline (the limiter's cue)
            rpm+=(want-rpm)*(1-Math.exp(-dt/(want>rpm?.18:.4)));
            kmh=Math.max(0,kmh-fall*dt);
        }else{
            double r=RPM_PER_KMH[g],push=p*(4+26*r/RPM_PER_KMH[1]);   // a low gear pulls harder
            boolean cut=kmh*r>=redline*.995&&p>0;
            kmh=Math.max(0,kmh+((cut?0:push)-fall)*dt);
            double wheel=kmh*r,slip=IDLE+p*2200;   // below the gear's crawl the clutch slips: the pedal holds the revs up
            double want=Math.max(wheel,slip);
            rpm=Math.max(IDLE,Math.min(redline*1.01,want));
        }
        double spool=Math.max(0,Math.min(1,(rpm-1500)/1800))*p,want=p>.05?-.1+1.15*spool:-.55;
        boost+=(want-boost)*(1-Math.exp(-dt/(want>boost?.35:.12)));
    }
    /** The synth's gear: N is unknown (-1), so it plays no shift; in gear the gear, as a DCT's own signal (the crack's cue). */
    public int synthGear(){return gear<=0?-1:Math.min(6,gear);}
    public double synthPedal(){return Math.max(0,Math.min(100,pedal))/100.0;}
}
