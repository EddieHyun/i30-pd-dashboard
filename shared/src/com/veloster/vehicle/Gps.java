package com.veloster.vehicle;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

/**
 * The head unit's GPS into GpsFix through LocationManager "gps" (the firmware's gps.tcc893x.so HAL over /dev/ttyGPS0, a Trimble
 * receiver with dead reckoning), for the taxi meter's fare area and the circuit laps (CircuitTrack, timed here, not in a
 * frame). Runs while the dashboard is attached or the floating window is up (hold). Once a minute it
 * logs how many fixes came, their accuracy and the fare table they fall in (시·도 level, never the position), so a
 * [진단 기록] shows whether the GPS reaches the app at all on a given car.
 */
final class Gps implements LocationListener {
    private static Gps running;
    private LocationManager lm;
    // The listener runs on its own thread: after each fix LocationManager reports back to the system over binder
    // (locationCallbackFinished), 2-3 ms and once 38 ms on the UI thread in the 2026-11-26 car traces, a stalled frame.
    // The fix itself is still handed to the UI thread, so GpsFix's readers never see a half-written position.
    private HandlerThread thread;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private int fixes;
    private long logAt,startAt;private boolean extrasLogged;

    /** Who needs fixes (the dashboard's view, the floating window): started with the first, stopped with the last. UI thread. */
    private static final java.util.Set<Object> users=new java.util.HashSet<Object>();
    static void hold(Context c,Object who,boolean on){
        if(on){users.add(who);start(c);}
        else if(users.remove(who)&&users.isEmpty())stop();
    }
    private static void start(Context c){
        if(running!=null)return;
        // The taxi areas (23,000 points) and circuits decode on first use, a few hundred ms on the head unit: do it now, off
        // the UI thread, rather than at the first fix inside a frame. Their decode is synchronized, so a frame that needs
        // them sooner waits for this one instead of decoding twice.
        new Thread("gps-areas"){public void run(){TaxiZones.at(0,0);Circuits.start(0);WindingTrack.decode();}}.start();
        Gps g=new Gps();g.startAt=g.logAt=SystemClock.elapsedRealtime();
        try{
            g.lm=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE);
            g.thread=new HandlerThread("gps");g.thread.start();
            g.lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,g,g.thread.getLooper());
            running=g;
            android.util.Log.i("VehicleDash","GPS requested (gps provider enabled="+g.lm.isProviderEnabled(LocationManager.GPS_PROVIDER)+")");
        }catch(RuntimeException e){android.util.Log.w("VehicleDash","GPS unavailable: "+e);if(g.thread!=null)g.thread.quit();}   // no permission in a host app, no provider
    }
    private static void stop(){
        Gps g=running;running=null;
        if(g!=null){try{g.lm.removeUpdates(g);}catch(RuntimeException e){/* already gone */}g.thread.quit();}
    }
    @Override public void onLocationChanged(final Location l){final long at=System.nanoTime()/1000000;ui.post(new Runnable(){public void run(){fix(l,at);}});}   // stamped as it arrives: the main thread's wait went into the lap time
    /** A fix to everyone who uses it (the receiver's, or "TEST gps"'s made-up one). UI thread. */
    static void take(double lat,double lon,float acc,float kmh,long at){
        GpsFix.set(lat,lon,acc,kmh,at);
        CircuitTrack.NOW.speed(GpsFix.speedKmh);CircuitTrack.NOW.fix(GpsFix.lat,GpsFix.lon,GpsFix.at);   // laps and 기록실 with or without a screen drawing
        WindingTrack.NOW.fix(GpsFix.lat,GpsFix.lon,GpsFix.accuracy,GpsFix.at);
    }
    private void fix(Location l,long at){
        long now=SystemClock.elapsedRealtime();
        if(!GpsFix.any())android.util.Log.i("VehicleDash","GPS first fix after "+(now-startAt)/1000+" s");
        take(l.getLatitude(),l.getLongitude(),l.hasAccuracy()?l.getAccuracy():Float.NaN,l.hasSpeed()?l.getSpeed()*3.6f:Float.NaN,at);fixes++;
        if(!extrasLogged){extrasLogged=true;logExtras(l);}
        if(now-logAt>=60000){
            int z=TaxiZones.ready()?TaxiZones.at(GpsFix.lat,GpsFix.lon):-1;   // not decoded again just for this line while the dashboard is away
            android.util.Log.i("VehicleDash","GPS "+fixes+" fixes in "+(now-logAt)/1000+" s, accuracy "+Math.round(GpsFix.accuracy)+" m, speed "+(Float.isNaN(GpsFix.speedKmh)?"none":Math.round(GpsFix.speedKmh)+" km/h")+", fare table "+(z<0?"none":TaxiZones.tariff(z)));
            fixes=0;logAt=now;
        }
    }
    /** Once: the firmware's own Location getters (Hyundai adds GNSS / dead-reckoning fields), so a [진단 기록] shows whether a
     *  pure satellite speed exists beside getSpeed (the Trimble receiver may blend in the wheel speed). Values only, no position. */
    private static void logExtras(Location l){
        StringBuilder b=new StringBuilder();
        for(java.lang.reflect.Method m:l.getClass().getMethods()){String n=m.getName().toLowerCase(java.util.Locale.US);
            if(m.getParameterTypes().length!=0||!(n.contains("gnss")||n.contains("dr")||n.contains("gpsstatus")))continue;
            try{b.append(m.getName()).append('=').append(m.invoke(l)).append(' ');}catch(Exception e){b.append(m.getName()).append("=? ");}}
        android.util.Log.i("VehicleDash","GPS fields: speed "+(l.hasSpeed()?l.getSpeed()*3.6f:-1)+" km/h, "+b.toString().trim());
    }
    @Override public void onStatusChanged(String provider,int status,Bundle extras){}
    @Override public void onProviderEnabled(String provider){android.util.Log.i("VehicleDash","GPS provider enabled");}
    @Override public void onProviderDisabled(String provider){android.util.Log.i("VehicleDash","GPS provider disabled");}
}
