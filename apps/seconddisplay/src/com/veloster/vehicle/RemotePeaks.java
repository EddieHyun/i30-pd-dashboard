package com.veloster.vehicle;

import java.util.Map;

/** 최고값 on the phone (owner 12-23): Peaks as the car has it. A car that sends its own ({"peaks"} lines, test-1223g on) is
 *  shown as it is, whenever the phone joined and whatever the link missed; the readings since the last line only add to it (the
 *  car saw them too). An older car: the highest this phone heard, over again once nothing came for IDLE_MS. A replay or the demo
 *  has its own, from where it plays: the car's are put aside at its start and back at its end. All on the thread that reads the
 *  lines (MainActivity.handle); clear() may come from the screen. Plain Java: host-tested (RemotePeaksTest). */
public final class RemotePeaks {
    private final Telemetry model;
    /** This link's car sends its own peaks. */
    private boolean car;
    /** The recording the peaks here are of, null: the car. aside: the car's meanwhile (Peaks.line). */
    private Object of;private String aside;
    private Telemetry.Sample[] last;private long lastAt=Long.MIN_VALUE;
    public RemotePeaks(Telemetry model){this.model=model;}

    /** A new link: a car's own peaks only once it sends them. What is here stays till then (the same drive, mostly). */
    public synchronized void link(){source(null,lastAt);car=false;last=null;}
    /** Before a state line goes into the model: whose it is (a recording, or null for the car). */
    public synchronized void source(Object recording,long now){
        if(recording!=of){
            if(of==null)aside=Peaks.line();
            Peaks.clear();
            if(recording==null&&aside!=null){Peaks.take(SettingsBackup.parseJson(aside).get("p"),now);aside=null;}
            of=recording;last=null;}
        if(of==null){
            if(!car&&lastAt!=Long.MIN_VALUE&&now-lastAt>Peaks.IDLE_MS)Peaks.clear();   // an older car, off meanwhile: a new drive
            lastAt=now;}
        model.keepsPeak=of!=null||!car;   // power and torque: the car's 0.3 s plateaus, not the phone's
    }
    /** The state line's readings, after the model took them. */
    public synchronized void feed(Telemetry.Sample[] q,long now){last=q;Peaks.feed(q,now);}
    /** The car's {"peaks"} line (its "p"). */
    public synchronized void line(Object p,long now){
        source(null,now);if(!Peaks.take(p,now))return;
        car=true;model.keepsPeak=false;
        if(last!=null)Peaks.feed(last,now);   // the newest reading can be ahead of the line
    }
    /** A replay jumped to another moment, or started its file again: from there on. */
    public synchronized void jump(){if(of!=null)Peaks.clear();}
    /** The figures here are the car's own. */
    public synchronized boolean fromCar(){return of==null&&car;}
    /** 최고값 지우기. True when the car has to do it too (its next line then says so). */
    public synchronized boolean clear(){Peaks.clear();last=null;return fromCar();}
}
