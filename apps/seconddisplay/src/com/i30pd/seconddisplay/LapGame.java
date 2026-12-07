package com.i30pd.seconddisplay;

import com.veloster.vehicle.Circuits;

/** 서킷 한 바퀴: one lap, seen from above, of a real Korean circuit (the dashboard's OSM lines, Circuits). The car speeds up
 *  by itself; holding left or right turns it (and eases off). Off the tarmac it slows, past the barrier it bounces back and
 *  loses a heart: three and the run is over. A lap is done when the distance along the line passes the track length from
 *  the start line. The track is scaled so its longer side is 1000 units; a lap takes 40 to 90 s. Fixed 1/60 s steps, so a
 *  run plays the same on any phone. Plain Java: host-tested. */
public final class LapGame {
    public static final int READY=0,COUNT=1,PLAY=2,DONE=3,OVER=4;
    public static final double SIZE=1000,HALF=15,WALL=28,VMAX=72,VOFF=26,TURN=2.3,STEER_SLOW=0.35,STEP=1/60.0;
    public static final int HEARTS=3;
    public static final long COUNT_MS=2000,GHOST_MS=100;

    public int state=READY,track,walls;
    /** Steering held: -1 left, 0 none, 1 right. */
    public int steer;
    public double x,y,hd,v,progress;
    /** Lap time so far (ms, game time), and the countdown left. */
    public long ms,count;
    public boolean off;
    /** The track (x, y pairs, closed) and its box. */
    public float[] xy;public double minX,minY,maxX,maxY,length;
    /** Best lap's positions every 100 ms (null: none yet), and this run's. */
    public float[] ghost;
    private float[] rec=new float[4096];private int recN;
    private double[] at;private double acc,s,hitT;

    public LapGame(){select(0);}
    public static int tracks(){return Circuits.count();}
    public String id(){return Circuits.id(track);}
    public String name(){return Circuits.name(track);}

    public void select(int i){
        track=((i%tracks())+tracks())%tracks();
        double[] st=Circuits.start(track);float[] o=Circuits.outline(track,st[0],st[1]);
        double x0=1e9,y0=1e9,x1=-1e9,y1=-1e9;for(int k=0;k<o.length;k+=2){x0=Math.min(x0,o[k]);x1=Math.max(x1,o[k]);y0=Math.min(y0,o[k+1]);y1=Math.max(y1,o[k+1]);}
        double k=SIZE/Math.max(x1-x0,y1-y0);xy=new float[o.length];
        for(int j=0;j<o.length;j+=2){xy[j]=(float)((o[j]-x0)*k);xy[j+1]=(float)((o[j+1]-y0)*k);}
        minX=0;minY=0;maxX=(x1-x0)*k;maxY=(y1-y0)*k;
        int n=xy.length/2;at=new double[n+1];
        for(int j=0;j<n;j++){int m=(j+1)%n;at[j+1]=at[j]+Math.hypot(xy[m*2]-xy[j*2],xy[m*2+1]-xy[j*2+1]);}
        length=at[n];ghost=null;reset();
    }
    /** Back to the start line, waiting. */
    public void reset(){
        state=READY;walls=0;steer=0;v=0;ms=0;progress=0;recN=0;acc=0;s=0;hitT=0;off=false;
        x=xy[0];y=xy[1];hd=Math.atan2(xy[3]-xy[1],xy[2]-xy[0]);
    }
    public void start(){reset();state=COUNT;count=COUNT_MS;}
    /** Thrown away (the car moved): no record. */
    public void abort(){reset();}

    /** Real time passed (s); at most 0.1 s a call, so a stalled phone slows the game instead of jumping. */
    public void advance(double dt){
        acc+=Math.min(0.1,Math.max(0,dt));
        while(acc>=STEP){acc-=STEP;step();}
    }
    void step(){
        if(state==COUNT){count-=Math.round(STEP*1000);if(count<=0){count=0;state=PLAY;}return;}
        if(state!=PLAY)return;
        double turn=steer*TURN*Math.max(0.35,Math.min(1,v/VMAX));hd-=turn*STEP;   // right turns clockwise (y is north)
        double target=off?VOFF:VMAX*(steer!=0?1-STEER_SLOW:1);
        v+=(target-v)*Math.min(1,STEP*(target>v?0.9:2.5));
        x+=Math.cos(hd)*v*STEP;y+=Math.sin(hd)*v*STEP;
        ms+=Math.round(STEP*1000);hitT=Math.max(0,hitT-STEP);
        double[] q=near(x,y);double ns=q[0],d=q[1];
        off=d>HALF;
        if(d>WALL){   // the barrier: back inside, slowed, facing along the track
            double[] c=point(ns),a=point(ns+5);double nx=(x-c[0])/d,ny=(y-c[1])/d;
            x=c[0]+nx*(WALL-3);y=c[1]+ny*(WALL-3);hd=Math.atan2(a[1]-c[1],a[0]-c[0]);v*=0.35;
            if(hitT<=0){walls++;hitT=0.8;}
            if(walls>=HEARTS){state=OVER;return;}
        }
        progress+=delta(s,ns);s=ns;
        if(ms/GHOST_MS>=recN/2&&recN+2<=rec.length){rec[recN++]=(float)x;rec[recN++]=(float)y;}
        if(progress>=length){state=DONE;}
    }
    /** This run's path (100 ms apart), to keep as the ghost when it was the best. */
    public float[] run(){return java.util.Arrays.copyOf(rec,recN);}
    /** The ghost's place at the current lap time, or null. */
    public float[] ghostAt(){
        if(ghost==null||ghost.length<2)return null;int i=(int)Math.min(ghost.length/2-1,ms/GHOST_MS);return new float[]{ghost[i*2],ghost[i*2+1]};
    }
    /** Distance along the line and from it, of the nearest point. */
    public double[] near(double px,double py){
        int n=xy.length/2;double best=Double.MAX_VALUE,bs=0;
        for(int i=0;i<n;i++){int j=(i+1)%n;double ax=xy[i*2],ay=xy[i*2+1],dx=xy[j*2]-ax,dy=xy[j*2+1]-ay,l=dx*dx+dy*dy;
            double f=l==0?0:Math.max(0,Math.min(1,((px-ax)*dx+(py-ay)*dy)/l)),d=Math.hypot(ax+f*dx-px,ay+f*dy-py);
            if(d<best){best=d;bs=at[i]+f*(at[i+1]-at[i]);}}
        return new double[]{bs,best};
    }
    public double[] point(double d){
        int n=xy.length/2;d%=length;if(d<0)d+=length;int i=0;while(i<n-1&&at[i+1]<d)i++;
        int j=(i+1)%n;double seg=at[i+1]-at[i],f=seg==0?0:(d-at[i])/seg;
        return new double[]{xy[i*2]+f*(xy[j*2]-xy[i*2]),xy[i*2+1]+f*(xy[j*2+1]-xy[i*2+1])};
    }
    private double delta(double a,double b){double d=(b-a)%length;if(d>length/2)d-=length;else if(d<-length/2)d+=length;return d;}
}
