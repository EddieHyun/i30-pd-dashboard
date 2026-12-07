package com.i30pd.seconddisplay;

/** 차 아끼기: one drive's care for the car, from the engine's start to its end, each judged once a drive and only when the
 *  car sends the value (a car without an oil sensor never shows 예열 지킴이; a petrol car never 재생 끝까지).
 *  예열 지킴이: oil under 60 °C at some point and, while it was, never over 3000 rpm or 60 % load.
 *  식히고 끄기: the last minute before the engine stopped under 40 % load.
 *  클러치 배려: the DCT clutches never at 180 °C or over.
 *  재생 끝까지: a DPF regeneration seen and finished before the engine stopped.
 *  공회전 줄이기: idling (0 km/h, engine running) under 10 % of the running time, after at least 5 minutes running.
 *  All of them pay for doing less, never more. Plain Java: host-tested. */
public final class CarCare {
    public static final int WARM=0,COOL=1,CLUTCH=2,REGEN=3,IDLE=4,N=5;
    public static final String[] NAMES={"예열 지킴이","식히고 끄기","클러치 배려","재생 끝까지","공회전 줄이기"};
    // ponytail: first values from the design (phone_game_design.md D2); tune with the owner.
    public static final double COLD_C=60,WARM_RPM=3000,WARM_LOAD=60,COOL_LOAD=40,CLUTCH_C=180,IDLE_PCT=10;
    public static final long COOL_MS=60000,IDLE_MIN_MS=300000,GAP_MS=1500;
    /** Titles: a badge earned this many times names the driver. */
    public static final int TITLE_AT=10;

    private boolean oilSeen,cold,warmBad,loadSeen,clutchSeen,clutchBad,regenSeen,regenOn;
    private long prev,runMs,idleMs,highLoadAt=-1,offAt=-1,firstRunAt=-1;

    /** One state line; NaN: not sent. */
    public void feed(long now,double rpm,double kmh,double oil,double load,double clutch1,double clutch2,double regen){
        boolean run=rpm>0;
        if(run){if(firstRunAt<0)firstRunAt=now;offAt=-1;}else if(offAt<0&&firstRunAt>=0&&!Double.isNaN(rpm))offAt=now;
        long dt=prev>0&&now>prev&&now-prev<=GAP_MS?now-prev:0;prev=now;
        if(run){runMs+=dt;if(!Double.isNaN(kmh)&&kmh<0.5)idleMs+=dt;}
        if(!Double.isNaN(oil)){oilSeen=true;if(oil<COLD_C&&run){cold=true;if(rpm>WARM_RPM||load>WARM_LOAD)warmBad=true;}}
        if(!Double.isNaN(load)){loadSeen=true;if(run&&load>=COOL_LOAD)highLoadAt=now;}
        for(double c:new double[]{clutch1,clutch2})if(!Double.isNaN(c)){clutchSeen=true;if(c>=CLUTCH_C)clutchBad=true;}
        if(!Double.isNaN(regen)){if(regen>0){regenSeen=true;regenOn=true;}else regenOn=false;}
    }
    /** Each badge this drive: 1 earned, 0 missed, -1 not shown (no value, or nothing to judge). */
    public int[] result(){
        int[] r=new int[N];
        r[WARM]=!oilSeen||!cold?-1:warmBad?0:1;
        r[COOL]=!loadSeen||offAt<0?-1:offAt-Math.max(highLoadAt,firstRunAt)>=COOL_MS?1:0;
        r[CLUTCH]=!clutchSeen?-1:clutchBad?0:1;
        r[REGEN]=!regenSeen?-1:regenOn?0:1;
        r[IDLE]=runMs<IDLE_MIN_MS?-1:idleMs*100<IDLE_PCT*runMs?1:0;
        return r;
    }
    /** Idling share of the running time (%), -1 before any running. */
    public int idlePct(){return runMs==0?-1:(int)Math.round(idleMs*100.0/runMs);}
    /** The badge earned most, when at least TITLE_AT times; -1 none. */
    public static int title(int[] earned){int best=-1;for(int i=0;i<N;i++)if(earned[i]>=TITLE_AT&&(best<0||earned[i]>earned[best]))best=i;return best;}
}
