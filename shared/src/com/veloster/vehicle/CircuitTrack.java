package com.veloster.vehicle;

/**
 * The circuit laps as data, apart from any screen: which circuit (자동 or the driver's pick), the lap clock (CircuitLap) and the
 * top speeds, fed by every GPS fix (Gps.fix) and saved to 기록실 there. Until 2026-12 this lived in CircuitCluster and was fed
 * from its tick, which runs only while the dashboard draws: a lap driven with the floating window alone, or while the
 * dashboard stood still, was not kept. CircuitCluster now only shows NOW. UI thread only (fixes are handed to it), no Android.
 */
final class CircuitTrack {
    static final CircuitTrack NOW=new CircuitTrack();
    final CircuitLap lap=new CircuitLap();
    /** The circuit the car is at (-1: none), the one the driver fixed (-1: 자동), and the track in the lap's metres. */
    int circuit=-1,chosen=-1;
    float[] track;
    TrackPath trackPath;
    /** Counts atCircuit (a new circuit or 초기화), so a screen knows its stamped track is out of date. */
    int gen;
    /** The last fix's time on the fix clock and when it was taken (ms, nanoTime), to run the lap clock between fixes. */
    long fixT,fixNano;
    /** Top speed this lap and the last one (km/h), and the laps seen, to roll them over. */
    float vmax=Float.NaN,lastVmax=Float.NaN;
    private int lapsSeen;
    /** Metres from the car to each track at the last fix. */
    final double[] dist=new double[Circuits.count()];

    void fix(double lat,double lon,long t){
        for(int i=0;i<dist.length;i++)dist[i]=Circuits.distanceFast(i,lat,lon);
        int c=chosen;
        if(c<0){c=Circuits.pick(lat,lon,circuit);if(c<0)c=nearest();}
        if(c!=circuit){circuit=c;atCircuit();}
        lap.fix(lat,lon,t);fixT=t;fixNano=System.nanoTime()/1000000;
        if(lap.laps!=lapsSeen){
            if(lap.laps>lapsSeen&&lap.last>0&&circuit>=0)Records.add(Records.lapKey(Circuits.name(circuit)),lap.last/1000f);   // 기록실
            lapsSeen=lap.laps;lastVmax=vmax;vmax=Float.NaN;}
    }
    /** A speed reading (km/h): the top speed of the lap being timed. */
    void speed(float v){if(lap.state()==CircuitLap.TIMING&&!Float.isNaN(v))vmax=Float.isNaN(vmax)?v:Math.max(vmax,v);}
    /** A new circuit (or none, or 초기화): the laps start over, on that circuit's line. */
    void atCircuit(){
        lap.reset();track=null;trackPath=null;gen++;vmax=lastVmax=Float.NaN;lapsSeen=0;
        if(circuit<0)return;
        double[] s=Circuits.start(circuit);
        track=Circuits.outline(circuit,s[0],s[1]);trackPath=new TrackPath(track);
        lap.track(s[0],s[1],trackPath,Circuits.directionKnown(circuit));
    }
    /** The list's pick (-1: 자동) or 초기화 (pick = chosen): start over and take the last fix again. */
    void choose(int pick,boolean reset){
        chosen=pick;
        int c=chosen>=0?chosen:circuit;
        if(chosen<0&&GpsFix.any()){c=Circuits.pick(GpsFix.lat,GpsFix.lon,-1);if(c<0)c=nearest();}
        if(reset||c!=circuit||chosen>=0){circuit=c;atCircuit();if(GpsFix.any())fix(GpsFix.lat,GpsFix.lon,GpsFix.at);}
    }
    int nearest(){int b=0;for(int i=1;i<dist.length;i++)if(dist[i]<dist[b])b=i;return b;}
    /** The lap clock now (ms), -1 when no lap is timed. */
    long current(){return lap.state()==CircuitLap.TIMING?fixT+(System.nanoTime()/1000000-fixNano)-lap.startAt:-1;}
}
