package com.i30pd.seconddisplay;

/** 8비트 핏스톱: set the four tyres to the right pressure against the clock. Each wheel's gauge needle starts at that tyre's
 *  real pressure (the car's TPMS), climbs and swings between LO and HI; a tap stops it. Inside TARGET ± BAND the wheel is
 *  done and the next one comes (the lowest real tyre first); outside, the needle falls back to the tyre's start and swings
 *  again. Score = the time for all four (lower is better); LIMIT seconds and the stop is over. Plain Java: host-tested. */
public final class PitGame {
    public static final int READY=0,PLAY=1,DONE=2,OVER=3;
    public static final String[] WHEELS={"FL","FR","RL","RR"};
    // ponytail: TARGET is the i30 PD's door placard (35 psi cold); LOW_REAL the "check it" line. Tune with the owner.
    public static final double TARGET=35,BAND=1,LO=20,HI=44,LIMIT=30,LOW_REAL=30,NO_TPMS=30;
    public int state=READY,at;
    /** Seconds into the stop. */
    public double t,needle;
    /** Each wheel's start (real psi, or NO_TPMS), its set value (NaN until done), the order (lowest real first), whether the
     *  start was real, and misses. */
    public final double[] start=new double[4],set=new double[4];public final int[] order=new int[4];public final boolean[] real=new boolean[4];public final double[] psi=new double[4];public int misses;
    private int dir=1;

    /** A new stop from the car's four pressures (FL FR RL RR, NaN when not sent). */
    public void start(double[] psi){
        for(int i=0;i<4;i++){real[i]=!Double.isNaN(psi[i])&&psi[i]>0;this.psi[i]=psi[i];start[i]=real[i]?Math.max(LO,Math.min(HI,psi[i])):NO_TPMS;set[i]=Double.NaN;
            int k=i;while(k>0&&start[order[k-1]]>start[i]){order[k]=order[k-1];k--;}order[k]=i;}   // lowest first, ties in FL FR RL RR order
        at=0;t=0;misses=0;state=PLAY;needle=start[order[0]];dir=1;
    }
    /** The wheel being set, or -1. */
    public int wheel(){return state==PLAY?order[at]:-1;}
    /** psi a second: faster each wheel. */
    public double rate(){return 9+3*at;}
    public void advance(double dt){
        if(state!=PLAY)return;dt=Math.min(dt,0.1);
        t+=dt;if(t>=LIMIT){t=LIMIT;state=OVER;return;}
        needle+=dir*rate()*dt;
        if(needle>=HI){needle=2*HI-needle;dir=-1;}else if(needle<=LO){needle=2*LO-needle;dir=1;}
    }
    /** A tap: true when the wheel was set. */
    public boolean tap(){
        if(state!=PLAY)return false;int w=order[at];
        if(Math.abs(needle-TARGET)>BAND){misses++;needle=start[w];dir=1;return false;}
        set[w]=needle;at++;
        if(at==4)state=DONE;else{needle=start[order[at]];dir=1;}
        return true;
    }
    /** The lowest real tyre under LOW_REAL (-1 none): the result's "check it" line. */
    public int low(){int b=-1;for(int i=0;i<4;i++)if(real[i]&&psi[i]<LOW_REAL&&(b<0||psi[i]<psi[b]))b=i;return b;}
}
