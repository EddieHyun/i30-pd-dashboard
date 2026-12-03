package com.veloster.vehicle;

/** 데이터 엔진 1단계 (docs ARCH_SPLIT): the one tick that takes the snapshot and judges from it — the shift cue, the downshift
 *  blips, 제로백·구간·기록실 (DriveStats), the 과속 차임 edge and the GPS speed calibration — whatever is on screen: the
 *  dashboard, 내 차 3D or only the floating window. Until 2026-12 this ran inside the dashboard's draw (nothing was recorded
 *  under 내 차 3D or with only the window up) and again in the window's own tick with its own edges and setting copies.
 *  Pure Java: VehicleDash runs it every TICK_MS on the main thread while the car data client runs, and plays what it decides.
 *  The screens read the results (PitRenderer.draw); main thread only. */
public final class CarEngine {
    private CarEngine(){}
    public static final long TICK_MS=50;   // the car sends every 40-80 ms; the race screen and the floating window draw at 50 ms
    /** The session's runs and records (the screens show them, 기록실 keeps them). */
    public static final DriveStats stats=new DriveStats();
    public static final SpeedChime chime=new SpeedChime();
    public static final SpeedCal speedCal=new SpeedCal();public static boolean speedCalOn;
    /** The last tick's snapshot and what was judged from it (the screens copy the array: Glide changes its rpm). */
    public static Telemetry.Sample[] samples;public static VehicleProfile profile=VehicleProfile.PETROL_DCT;
    public static ShiftGuide.Cue cue;public static int downs,shiftTarget;public static boolean clutchIn;
    /** The sounds the last tick decided: the shift beep's edge, the downshift sound (-1 none), the speed chime due. */
    public static boolean beep,chimeDue;public static int downSound=-1;
    private static long at;private static boolean ticked;
    private static final ShiftGuide.Beep BEEP=new ShiftGuide.Beep();private static final RevMatch.Cue DOWN=new RevMatch.Cue();

    /** The judging without recording or sound edges: the tick's first half, and the screens' own when no tick is fresh
     *  (host previews, a frame before the first tick). */
    public static void judge(Telemetry.Sample[] s,VehicleProfile p,int target){
        samples=s;profile=p;shiftTarget=ShiftGuide.target(target,p);
        cue=ShiftGuide.evaluate(s,shiftTarget,p);downs=RevMatch.downs(s,p);
        clutchIn=p.trans==VehicleProfile.Trans.MT&&s[Telemetry.CLUTCH].valid&&s[Telemetry.CLUTCH].value>0;
    }
    /** One tick. target: 설정 → RPM's shift point (0 = the profile's); downScope / screen: the 맞춤 소리 화면 scope against the
     *  screen shown; downSounds: the sound per gear (-1 off). */
    public static void tick(Telemetry data,long now,int target,int downScope,int screen,int[] downSounds){
        judge(data.snapshot(now),data.profile(),target);at=now;ticked=true;
        Telemetry.Sample sp=samples[7];
        Telemetry.Sample yw=samples[Telemetry.YAW],bs=samples[Telemetry.BRAKE_SWITCH],bp=samples[10];
        speedCal.update(now,sp.valid&&sp.ageMs<=500?sp.value:Float.NaN,yw.valid?yw.value:Float.NaN,Telemetry.braking(bs.valid?bs.value:Float.NaN,bp.valid?bp.value:Float.NaN),
            GpsFix.seq,GpsFix.fresh()?GpsFix.speedKmh:Float.NaN,GpsFix.accuracy);
        float r=speedCal.ratio();Telemetry.speedScale=speedCalOn&&!Float.isNaN(r)?r:1;
        stats.dct=profile.trans==VehicleProfile.Trans.DCT&&profile.fuel==VehicleProfile.Fuel.PETROL;stats.update(samples,now);
        // the downshift-sound screens keep the shift beep for the clutch out: a downshift blip often crosses the upshift target
        boolean scoped=SettingsLayout.downScreen(downScope,screen);
        beep=BEEP.fire(cue.shift&&!(scoped&&clutchIn),now);
        int dn=DOWN.fire(scoped?downs:0,now);downSound=dn>0?downSounds[dn-1]:-1;   // the blip landed on a gear's target
        CircuitTrack.NOW.speed(sp.valid?Telemetry.displayValue(7,sp.value):Float.NaN);   // a lap's top speed between fixes (the laps are timed in Gps.fix)
        chimeDue=chime.due(sp.valid?Telemetry.displayValue(7,sp.value):Float.NaN,now);   // rang() once it played
    }
    /** A tick ran in the last 200 ms: its snapshot and cue are what the screen draws. */
    public static boolean fresh(long now){return ticked&&now>=at&&now-at<=200;}
}
