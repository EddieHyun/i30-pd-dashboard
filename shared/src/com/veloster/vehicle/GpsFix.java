package com.veloster.vehicle;

/** The last GPS position Gps received, for the taxi meter and the circuit laps. No Android, so the preview and host tests can set it. */
public final class GpsFix {
    private GpsFix(){}
    public static volatile double lat,lon;
    public static volatile float accuracy=Float.NaN;
    /** The receiver's own speed of the last fix in km/h, NaN when the fix had none (SpeedCal). */
    public static volatile float speedKmh=Float.NaN;
    /** System.nanoTime of the last fix in ms, 0 before the first. */
    public static volatile long at;
    /** Counts fixes, so a reader can take each one once (CircuitCluster). */
    public static volatile int seq;
    public static void set(double latitude,double longitude,float acc){set(latitude,longitude,acc,Float.NaN);}
    public static void set(double latitude,double longitude,float acc,float kmh){set(latitude,longitude,acc,kmh,System.nanoTime()/1000000);}
    /** atMs: System.nanoTime in ms when the fix arrived (Gps takes it on its own thread). */
    public static void set(double latitude,double longitude,float acc,float kmh,long atMs){lat=latitude;lon=longitude;accuracy=acc;speedKmh=kmh;at=Math.max(1,atMs);seq++;}
    public static boolean any(){return at>0&&!Example.on();}
    /** Fresh enough to place the car (the receiver sends about one a second). */
    static final long STALE_MS=5000;   // also a lap's GPS outage (CircuitTrack, from upstream 61c961de)
    public static boolean fresh(){long t=at;return t>0&&!Example.on()&&System.nanoTime()/1000000-t<STALE_MS;}
}
