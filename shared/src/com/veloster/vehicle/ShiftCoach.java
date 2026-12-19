package com.veloster.vehicle;

/**
 * 6MT shift measurements for the 수동 screen (numbers only, no scoring: the owner found grades childish). A shift is
 * the clutch pressed and released while rolling (10 km/h up). At the release it keeps the rpm and speed; GRADE_MS later
 * the gear has settled (Telemetry holds a new 6MT gear 300 ms), and the shift is recorded with how far the release rpm
 * was from what the new gear turns at that speed (the rev match, for an upshift as for a downshift), how long the clutch
 * was in, and the jolt: how far the longitudinal G swung in that window beyond a plain change of level
 * (max - min - |end - start|, from the G just before the release), so taking up drive smoothly reads 0. A downshift
 * with the brake and the throttle both pressed while the clutch was in is a heel-and-toe. No Android: host-tested.
 */
public final class ShiftCoach {
    public static final long GRADE_MS=600;
    public static final float MIN_KMH=10,HEEL_BRAKE_BAR=5,HEEL_PEDAL=10;

    /** One shift. revErr = release rpm minus the new gear's rpm at that speed. */
    public static final class Shift {
        public final int from,to;public final boolean down,heelToe;public final float revErr,timeS,jolt;
        Shift(int from,int to,boolean heelToe,float revErr,float timeS,float jolt){
            this.from=from;this.to=to;down=to<from;this.heelToe=heelToe&&down;this.revErr=revErr;this.timeS=timeS;this.jolt=jolt;}
    }

    public Shift last;
    public int count;
    /** 다운시프트 맞춤 기록 (owner 12-19 C3): this drive's downshifts with a known REV (LAST SHIFT's), those within
     *  RevMatch.MATCH_RPM (the blip's 맞음), and their |REV| summed; 기록실 keeps a drive's average at its end (VehicleDash.tripEnd,
     *  MIN_DOWNS or more), then newDrive(). 6MT and 7DCT alike, no new signal. */
    public int downs,downsMatched;public float downErrSum;
    public static final int MIN_DOWNS=3;
    public float downAvg(){return downs>0?downErrSum/downs:Float.NaN;}
    public void newDrive(){downs=downsMatched=0;downErrSum=0;}
    private void tally(Shift s){if(!s.down||Float.isNaN(s.revErr))return;downs++;float e=Math.abs(s.revErr);if(e<=RevMatch.MATCH_RPM)downsMatched++;downErrSum+=e;}
    private boolean in,pending,heel;private long inAt,outAt;private int from;private float outRpm,outKmh,baseG,lastG,minG,maxG,timeS,inG=Float.NaN;
    private boolean clutchSeen;private boolean lastClutch;
    private int autoGear,autoTo;private float prevG=Float.NaN,near=Float.NaN;

    /** 7DCT (no clutch pedal): a shift is the gear value changing while rolling (10 km/h up). The gear value changes
     *  first and the rpm reaches the new gear 0.5 ~ 1.2 s later (12-19 real cuts), so the rpm at the change is only the
     *  gap between the gears (it read -340 ~ -680 on every downshift: 기록실 0 %). revErr = the rpm's closest approach to
     *  the new gear's learned rpm at the speed of the moment (NaN until learned), within SYNC_MS; timeS = when it first came
     *  within RevMatch.MATCH_RPM (NaN if not). Recorded GRADE_MS / 2 after that (GRADE_MS at least, for the jolt) or at
     *  SYNC_MS; a change again before that restarts from the gear left. Jolt as for the 6MT, from the G just before the
     *  change. Every frame, instead of update(). */
    public static final long SYNC_MS=1500;
    public void updateAuto(long now,float rpm,float kmh,float gear,float lonG,GearRatios r){
        int g=Float.isNaN(gear)?0:(int)gear;
        if(g>=1&&autoGear>=1&&g!=autoGear&&kmh>=MIN_KMH&&!Float.isNaN(rpm)){   // a change (again, mid-window: restarts from the gear left)
            pending=true;outAt=now;from=autoGear;autoTo=g;near=Float.NaN;timeS=Float.NaN;
            baseG=Float.isNaN(prevG)?lonG:prevG;lastG=minG=maxG=baseG;}
        if(g>=1)autoGear=g;prevG=lonG;
        if(!pending)return;
        if(!Float.isNaN(lonG)){if(Float.isNaN(baseG))baseG=minG=maxG=lonG;lastG=lonG;minG=Math.min(minG,lonG);maxG=Math.max(maxG,lonG);}
        float target=r==null?Float.NaN:r.rpmIn(kmh,autoTo);long el=now-outAt;
        if(!Float.isNaN(rpm)&&!Float.isNaN(target)){float e=rpm-target;if(Float.isNaN(near)||Math.abs(e)<Math.abs(near))near=e;
            if(Float.isNaN(timeS)&&Math.abs(e)<=RevMatch.MATCH_RPM)timeS=el/1000f;}
        if(el>=SYNC_MS||!Float.isNaN(timeS)&&el>=GRADE_MS&&el>=timeS*1000+GRADE_MS/2){pending=false;
            float jolt=Float.isNaN(baseG)?Float.NaN:Math.max(0,maxG-minG-Math.abs(lastG-baseG));
            last=new Shift(from,autoTo,false,near,timeS,jolt);count++;tally(last);}
    }

    /** Every frame. gear: the shown 6MT gear (held while the clutch is in); lonG in G; NaN where not received. */
    public void update(long now,float rpm,float kmh,float gear,boolean clutch,float brakeBar,float pedal,float lonG){update(now,rpm,kmh,gear,clutch,brakeBar,pedal,lonG,null);}
    /** learned: the engine's learned ratios, so the rev match is measured against the same target the screens show (RevMatch.rpmIn). */
    public void update(long now,float rpm,float kmh,float gear,boolean clutch,float brakeBar,float pedal,float lonG,GearRatios learned){
        boolean rise=clutchSeen&&clutch&&!lastClutch,fall=clutchSeen&&!clutch&&lastClutch;clutchSeen=true;lastClutch=clutch;
        if(rise&&kmh>=MIN_KMH&&gear>=1&&gear<=6){in=true;pending=false;inAt=now;from=(int)gear;heel=false;inG=Float.NaN;}
        if(in&&clutch&&brakeBar>HEEL_BRAKE_BAR&&pedal>HEEL_PEDAL)heel=true;
        if(in&&clutch&&!Float.isNaN(lonG))inG=lonG;   // the G just before the release is the baseline
        if(fall&&in){in=false;if(kmh>=MIN_KMH&&!Float.isNaN(rpm)){pending=true;outAt=now;outRpm=rpm;outKmh=kmh;timeS=(now-inAt)/1000f;baseG=Float.isNaN(inG)?lonG:inG;lastG=minG=maxG=baseG;}}
        if(pending){
            if(!Float.isNaN(lonG)){if(Float.isNaN(baseG))baseG=minG=maxG=lonG;lastG=lonG;minG=Math.min(minG,lonG);maxG=Math.max(maxG,lonG);}
            if(clutch){pending=false;return;}   // pressed again before it settled: not a shift
            if(now-outAt>=GRADE_MS){pending=false;
                int to=Float.isNaN(gear)?0:(int)gear;
                if(to>=1&&to<=6&&to!=from){
                    float target=RevMatch.rpmIn(VehicleProfile.PETROL_MT,learned,outKmh,to);
                    float jolt=Float.isNaN(baseG)?Float.NaN:Math.max(0,maxG-minG-Math.abs(lastG-baseG));
                    last=new Shift(from,to,heel,outRpm-target,timeS,jolt);count++;tally(last);
                    }
            }
        }
    }
}
