package com.i30pd.seconddisplay;

import com.veloster.car3d.CarState;
import com.veloster.neondrive.DriveSignals;
import java.util.Map;

/** The 3D car's state (CarState, shared with the dashboard's 내 차) from the phone's values (the outlet's labels) instead of
 *  the head unit's hscand records: turn lamps, hazard, head and tail lamps, brake, steering, speed, reverse; the doors,
 *  bonnet and tailgate the car sends go in as CarState's door bits. A game drives the car on top of it (its own wheel,
 *  speed, brake and reverse). Plain Java: host-tested. */
public final class CarFeed {
    public final CarState state=new CarState();
    private final DriveSignals.Snapshot snap=new DriveSignals.Snapshot();

    private static double val(Map<String,Double> m,String k){Double d=m==null?null:m.get(k);return d==null?Double.NaN:d;}
    private static boolean on(Map<String,Double> m,String k){return val(m,k)>0;}

    /** Fill the snapshot from the values (null: no car data); fresh: the values are current. */
    public DriveSignals.Snapshot snapshot(Map<String,Double> v,boolean fresh){
        DriveSignals.Snapshot s=snap;s.live=fresh&&v!=null;
        s.speedKmh=(float)val(v,"차량 속도");s.steerDeg=(float)val(v,"조향각");s.pedal=(float)val(v,"가속 페달");
        double b=val(v,"브레이크 스위치");s.brake=Double.isNaN(b)?-1:b>0?1:0;s.brakeBar=(float)val(v,"브레이크 압력");
        s.leftActive=s.leftLit=on(v,"좌 방향지시등");s.rightActive=s.rightLit=on(v,"우 방향지시등");s.lampPhaseLive=true;s.hazardSwitch=false;
        s.lowBeam=on(v,"전조등");s.lamps=on(v,"미등")||s.lowBeam;s.lampsKnown=!Double.isNaN(val(v,"미등"));s.lightSwitch=s.lowBeam?2:-1;
        double sel=val(v,"변속 레버");s.gear=sel==1?DriveSignals.GEAR_R:sel==0?DriveSignals.GEAR_P:DriveSignals.GEAR_UNKNOWN;   // Telemetry: 0 P, 1 R, 2 N, 3 D, 4 M
        s.parkBrake=on(v,"주차 브레이크");
        return s;
    }
    /** The car's doors, bonnet and tailgate as CarState test bits (what is open). */
    public static int doors(Map<String,Double> v){
        return (on(v,"운전석 문")?CarState.TEST_DOOR_FL:0)|(on(v,"조수석 문")?CarState.TEST_DOOR_FR:0)|(on(v,"후드")?CarState.TEST_BONNET:0)|(on(v,"트렁크")?CarState.TEST_HATCH:0);
    }
    /** The car itself, as the values say (no game on top). */
    public void update(Map<String,Double> v,boolean fresh,long now){state.update(snapshot(v,fresh),doors(v),now);}
    /** A game's car on the real car's lamps and doors: its own wheel (rad, + left), speed (m/s, - backing), brake. */
    public void drive(Map<String,Double> v,boolean fresh,double wheel,double speed,boolean brake,long now){
        DriveSignals.Snapshot s=snapshot(v,fresh);s.live=true;
        s.steerDeg=(float)(-Math.toDegrees(wheel)*CarState.STEER_RATIO);s.speedKmh=(float)(Math.abs(speed)*3.6);s.brake=brake?1:0;
        s.gear=speed<-0.01?DriveSignals.GEAR_R:DriveSignals.GEAR_UNKNOWN;
        state.update(s,doors(v),now);
    }
}
