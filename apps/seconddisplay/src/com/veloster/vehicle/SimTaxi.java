package com.veloster.vehicle;

/** The fake car's (SimCar, debug builds) 택시 meter: its own TaxiCluster counting as the head unit's does (VehicleDash.taxiOut),
 *  so the phone's meter shows the car's numbers, never ClusterRenderer.TAXI (the phone's own, restored from the line). */
public final class SimTaxi {
    private final TaxiCluster meter=new TaxiCluster();private final Telemetry tel=new Telemetry();
    private int status=-1;private long at;
    /** One state: the speed; returns the taxi line to send now (status changed, or a second went), else null. */
    public synchronized String feed(double kmh,long now){
        tel.tm(7,(float)kmh,true,now);meter.background(tel.snapshot(now),now);
        int s=meter.status();if(s==status&&now-at<1000&&now>=at)return null;
        status=s;at=now;return meter.line();
    }
    /** The phone's presses (CarOutlet.command put them in CarOutlet.taxiCmds), as VehicleDash.taxiOut does. */
    public synchronized void presses(){for(String a;(a=CarOutlet.taxiCmds.poll())!=null;)meter.press(a);}
}
