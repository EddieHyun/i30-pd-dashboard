package com.veloster.vehicle;

/** 텔레메트리's last seconds (PhonePage.TELEMETRY): the pedals, the steering and the G of each state line, on the car's own
 *  clock (the line's "at"), so a replay's graph is the moment the 재생 바 shows: a paused replay feeds its line again (the
 *  same at: skipped), a seek or a new link goes back in time (cleared), any 배속 keeps the seconds the car's. Written by the
 *  line thread, read by the screen into its own Copy under the lock: nothing allocated per line or frame. Plain Java. */
public final class Trail {
    /** 30 s at the outlet's ~20 lines a second; the screen shows WINDOW_MS of it. */
    public static final int N=600;
    public static final long WINDOW_MS=10000,GAP_MS=1000;   // GAP_MS: two points further apart are not joined (a link drop, a seek ahead)
    /** Brake pressure drawn as 100 % (the phone's 브레이크 압력 scale, Pages.range). */
    public static final float BRAKE_FULL=80;
    private final long[] t=new long[N];private final float[] acc=new float[N],brk=new float[N],steer=new float[N],lat=new float[N],lon=new float[N];
    private int head,size;private long fedAt;

    /** One state line: at (the car's ms), seen (the phone's clock), the 가속 페달 %, the 브레이크 압력 bar and 스위치
     *  (NaN: none; no pressure: the switch as 0 or 100 %), the 조향각 as shown (right +), the 횡 · 종 G. */
    public synchronized void add(long at,long seen,float pedal,float bar,float sw,float steering,float g1,float g2){
        if(size>0){long last=t[(head-1+N)%N];if(at==last)return;if(at<last)size=0;}
        float b=!Float.isNaN(bar)?Math.max(0,Math.min(100,bar*100/BRAKE_FULL)):Float.isNaN(sw)?Float.NaN:sw>0?100:0;
        t[head]=at;acc[head]=pedal;brk[head]=b;steer[head]=steering;lat[head]=g1;lon[head]=g2;
        head=(head+1)%N;if(size<N)size++;fedAt=seen;
    }
    public synchronized void clear(){size=0;}
    /** What the screen draws, its own arrays. n points oldest first; end: the car's ms the graph's right edge stands for. */
    public static final class Copy {
        public final long[] t=new long[N];public final float[] acc=new float[N],brk=new float[N],steer=new float[N],lat=new float[N],lon=new float[N];
        public int n;long last,step,fedAt;
        /** The right edge at the phone's now: the last line's time, run on up to one line's step while the next is due
         *  (the graph scrolls smoothly between lines, and stops on a pause). */
        public long end(long now){return n==0?0:last+Math.max(0,Math.min(step,now-fedAt));}
    }
    public synchronized void copy(Copy c){
        c.n=size;
        for(int i=0;i<size;i++){int k=(head-size+i+N)%N;c.t[i]=t[k];c.acc[i]=acc[k];c.brk[i]=brk[k];c.steer[i]=steer[k];c.lat[i]=lat[k];c.lon[i]=lon[k];}
        c.last=size>0?c.t[size-1]:0;c.step=size>1?Math.max(30,Math.min(300,c.t[size-1]-c.t[size-2])):0;c.fedAt=fedAt;
    }
}
