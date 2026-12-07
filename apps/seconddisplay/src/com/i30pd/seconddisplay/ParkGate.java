package com.i30pd.seconddisplay;

/** When a parked-only game may run: the car's values are fresh (a line within 1.5 s), its OBD speed is 0 and it is in P
 *  (a 6MT has no P: its park brake on). A gap in the values counts as moving (fails closed). The phone's GPS is never asked.
 *  Plain Java: host-tested. */
public final class ParkGate {
    private ParkGate(){}
    public static final long FRESH_MS=1500;
    /** Speed under this is 0 km/h (what the dashboard shows as 0). */
    public static final double STILL_KMH=0.5;

    public static boolean fresh(long lastAt,long now){return lastAt>0&&now-lastAt<=FRESH_MS;}
    /** Stopped: fresh and 0 km/h (the 매끄러움 page takes touches then). */
    public static boolean still(long lastAt,long now,double kmh){return fresh(lastAt,now)&&!Double.isNaN(kmh)&&kmh<STILL_KMH;}
    /** sel: 변속 레버 (0 P), gear: EMS 기어 (1..7 while driving), park: 주차 브레이크 (1 on). */
    public static boolean open(long lastAt,long now,double kmh,double sel,double gear,double park,boolean manual){
        if(!still(lastAt,now,kmh))return false;
        if(manual)return !Double.isNaN(park)&&park>0;
        return !Double.isNaN(sel)&&Math.round(sel)==0&&!(gear>=1&&gear<=7);   // the DCT also reads 0 next to a gear while driving
    }
}
