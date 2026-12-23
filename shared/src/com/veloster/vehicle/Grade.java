package com.veloster.vehicle;

/**
 * 경사 (owner 12-23): the road's slope along the car, %, nose up +, from what hscan already sends: ESP12's longitudinal accelerometer
 * feels the car's own acceleration and gravity along the slope (ax = a + g x slope, the same two parts VirtualDyno uses), so
 * the slope is what the speed's change does not explain.
 *
 * An observer, not a difference: the speed is followed by integrating (ax - g x slope), and what it then misses by corrects
 * the slope. That is ax - dv/dt through a second-order low-pass (W rad/s, no overshoot) without ever differentiating the
 * speed, whose 0.125 - 0.5 km/h steps and bursts would jump by several %. A change of slope is 90 % in after about 2 s.
 *  - K: a road speed change shows as K x as much in ax (drive logs of two cars: 0.90 - 1.0, 0.96 typical): the speedometer
 *    reads high, the body's pitch (squat, dive) adds a little back. Left out, 0.3 g of acceleration would read 1 % of slope.
 *  - LAG: the speed comes about 0.24 s after ax; ax waits as long.
 *  - A shift, or more than HARD g of the car's own: the slope moves at SOFT of its pace. Under LOW km/h, the first SETTLE s of
 *    a stop (the body rocks) and the pedal down at 0 km/h (moving off, before the speed says so): it holds.
 *  - Reverse: the speed counts negative; the figure stays the car's nose, up +.
 * Shown in whole % with a dead band (STEP_AT), so it does not flicker between two figures.
 * 영점 (zero): the sensor's own offset, from the driver's button on level ground only: a stop on a slope and an offset look the
 * same, so nothing is learned by itself. Refused over ZERO_MAX: pressed on a hill it changes nothing.
 * Left / right lean is not worked out. No objects, no Android. One thread feeds it (Telemetry's lock).
 */
public final class Grade {
    static final float G=VirtualDyno.G,W=2,K=.96f,LAG=.24f,HARD=.2f,SOFT=.35f,SHIFT_S=.7f,LOW=3,SETTLE=.8f,WARM_S=2,STEP_AT=.7f,MOST=40;
    /** A gap this long: the speed starts over from what it is; over GAP_RESET the slope too. */
    static final long GAP_MS=500,GAP_RESET_MS=Telemetry.FAST_STALE_MS;
    /** 영점: the largest offset taken (%), how long the car must have stood still and how little ax may have moved (%). */
    public static final float ZERO_MAX=2;static final float STILL_S=3,STILL_PCT=.5f;
    /** Set from the saved setting (grade_zero, 0.01 %) and the button. */
    public static volatile float zero;
    public static final int MOVING=0,SETTLING=1,TILTED=2,READY=3;
    /** Whether the button may take the zero now, and the figure it would take (%, without the zero). */
    public static volatile int zeroState=MOVING;public static volatile float zeroRaw;

    private boolean on;private long at;private float slope,speed,ax,own,warm,sinceShift,still,lo,hi,shown=Float.NaN;private int gear;

    public void reset(){on=false;slope=warm=still=0;shown=Float.NaN;zeroState=MOVING;}
    /** One new block (ms on the hscan clock). kmh and axG must be valid; the slope to show (whole %), NaN while it starts. */
    public float feed(long ms,float kmh,float axG,int g,float pedal,boolean reverse){
        long gap=ms-at;at=ms;float v=K*kmh/3.6f*(reverse?-1:1),x=axG*G;
        if(!on||gap<=0||gap>GAP_RESET_MS){reset();on=true;speed=v;ax=x;own=0;gear=g;sinceShift=SHIFT_S;return shown;}
        if(gap>GAP_MS){speed=v;ax=x;still=0;return shown;}
        float dt=gap/1000f;
        ax+=(x-ax)*Math.min(1,dt/LAG);
        if(g!=gear){gear=g;sinceShift=0;}else sinceShift+=dt;
        own+=(ax-G*slope-own)*Math.min(1,dt/.3f);
        still(kmh,dt);
        float w=kmh<=0?(still<SETTLE||pedal>2?0:1):kmh<LOW?0:sinceShift<SHIFT_S||Math.abs(own)>HARD*G?SOFT:1;
        if(w==0){speed=v;return shown;}
        float miss=v-speed;
        speed+=dt*(ax-G*slope+2*W*miss);slope-=dt*w*W*W*miss/G;
        slope=Math.max(-MOST/100,Math.min(MOST/100,slope));
        warm+=dt;if(warm<WARM_S)return shown;
        float p=slope*100-zero;
        if(Float.isNaN(shown)||Math.abs(p-shown)>STEP_AT){shown=Math.round(p);if(shown==0)shown=0;}
        return shown;
    }
    /** How long the car has stood with ax quiet, for the button. */
    private void still(float kmh,float dt){
        if(kmh>0){still=0;zeroState=MOVING;return;}
        still+=dt;float p=ax/G*100;
        if(still<=SETTLE){lo=hi=p;zeroState=SETTLING;return;}
        lo=Math.min(lo,p);hi=Math.max(hi,p);
        if(hi-lo>STILL_PCT){still=SETTLE;lo=hi=p;}
        zeroRaw=(lo+hi)/2;
        zeroState=still<STILL_S+SETTLE?SETTLING:Math.abs(zeroRaw)>ZERO_MAX?TILTED:READY;
    }
    /** The one button: 영점 지우기 while there is a zero, else 평지에서 영점. */
    public static boolean canPress(){return zero!=0||zeroState==READY;}
    public static boolean press(){if(zero!=0){zero(0);return true;}return takeZero();}
    /** The button: the figure now becomes 0. False (nothing changed) unless READY. */
    public static boolean takeZero(){if(zeroState!=READY)return false;zero(zeroRaw);return true;}
    /** A saved or taken zero, held to ±ZERO_MAX; 0 = none. */
    public static void zero(float p){zero=Float.isNaN(p)?0:Math.max(-ZERO_MAX,Math.min(ZERO_MAX,p));}
    /** The saved form: 0.01 %. */
    public static int saved(){return Math.round(zero*100);}
    public static void load(int hundredths){zero(hundredths/100f);}
}
