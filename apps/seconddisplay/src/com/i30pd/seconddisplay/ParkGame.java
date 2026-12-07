package com.i30pd.seconddisplay;

/** 주차 맞추기: the car from above in a parking lot, driven by a drag (sideways: the wheel, up and down: forward and back)
 *  into the empty bay between two parked cars, nose in or tail in. Stopped wholly inside the bay for a second ends it:
 *  score = 100 less the angle off square and the distance off the bay's centre line (numbers, never grades). Touching a
 *  car, the kerb or the wall ends it too, and so does the time limit. A kinematic bicycle model at walking pace, fixed
 *  60 Hz steps. World: metres, x right, y up the screen; the bay's back (the kerb) at y 0, its centre at x 0; heading 0 =
 *  nose along +x, counter-clockwise. Plain Java: host-tested. */
public final class ParkGame {
    public static final int READY=0,PLAY=1,DONE=2,OVER=3;
    /** The i30 PD hatch (4340 x 1795, wheelbase 2650) and a Korean 확장형 bay (2.6 x 5.2 m, the 2019 rule). */
    public static final double LEN=4.34,WID=1.80,WB=2.65,BAY_W=2.6,BAY_D=5.2,AISLE=7.0;
    public static final double LIMIT=60,MAX_STEER=Math.toRadians(35),VMAX=2.2,ACC=2.5,STEP=1/60.0,HOLD=1.0;
    /** The lot's edges (the wall across the aisle, the ends) and the parked cars' centres (x; their y is the bay's middle). */
    public static final double X0=-10,X1=10,Y1=BAY_D+AISLE;
    public static final double[] PARKED={-BAY_W,BAY_W};
    public static final double[] START={-6.5,BAY_D+AISLE/2,0};   // x, y, heading: in the aisle, nose along it

    public int state=READY;
    public double x=START[0],y=START[1],hd=START[2],v,t,still;   // READY shows the car where it starts
    /** The inputs (-1..1): wheel (+ right) and pedal (+ forward). */
    public double steer,pedal;
    /** The result: score, degrees off square, metres off the centre line, nose in. */
    public int score;public double angle,offset;public boolean noseIn;
    /** What ended a run that is OVER: 0 time, 1 a hit. */
    public int why;
    private double acc;

    public void start(){x=START[0];y=START[1];hd=START[2];v=0;t=0;still=0;steer=0;pedal=0;acc=0;state=PLAY;}
    /** The front wheels' angle (rad, + left like the heading). */
    public double wheel(){return -steer*MAX_STEER;}
    public void advance(double dt){
        if(state!=PLAY)return;acc+=Math.min(dt,0.1);
        while(acc>=STEP&&state==PLAY){acc-=STEP;step();}
    }
    private void step(){
        t+=STEP;if(t>=LIMIT){t=LIMIT;state=OVER;why=0;return;}
        double want=Math.max(-1,Math.min(1,pedal))*VMAX,dv=want-v;v+=Math.max(-ACC*STEP,Math.min(ACC*STEP,dv));
        // rear-axle bicycle model, the body centre ahead of the rear axle by WB / 2
        double rx=x-Math.cos(hd)*WB/2,ry=y-Math.sin(hd)*WB/2;
        rx+=v*Math.cos(hd)*STEP;ry+=v*Math.sin(hd)*STEP;hd+=v/WB*Math.tan(wheel())*STEP;
        x=rx+Math.cos(hd)*WB/2;y=ry+Math.sin(hd)*WB/2;
        if(hit()){v=0;state=OVER;why=1;return;}
        if(Math.abs(v)<0.05&&Math.abs(pedal)<0.05&&inBay()){still+=STEP;if(still>=HOLD)finish();}else still=0;
    }
    /** The car's four corners (x0,y0 .. x3,y3): front left, front right, rear right, rear left. */
    public double[] corners(){
        double c=Math.cos(hd),s=Math.sin(hd),l=LEN/2,w=WID/2;double[] r=new double[8];
        double[][] k={{l,w},{l,-w},{-l,-w},{-l,w}};
        for(int i=0;i<4;i++){r[i*2]=x+k[i][0]*c-k[i][1]*s;r[i*2+1]=y+k[i][0]*s+k[i][1]*c;}
        return r;
    }
    public boolean inBay(){double[] q=corners();for(int i=0;i<4;i++)if(Math.abs(q[i*2])>BAY_W/2||q[i*2+1]<0||q[i*2+1]>BAY_D)return false;return true;}
    /** Touching a parked car, the kerb (y 0 outside the bay is the other bays' backs too), the wall or the ends. */
    public boolean hit(){
        double[] q=corners();
        for(int i=0;i<4;i++){double px=q[i*2],py=q[i*2+1];if(py<0||py>Y1||px<X0||px>X1)return true;
            for(double cx:PARKED)if(Math.abs(px-cx)<WID/2&&Math.abs(py-BAY_D/2)<LEN/2)return true;}
        // the parked cars' corners inside this car
        double c=Math.cos(hd),s=Math.sin(hd);
        for(double cx:PARKED)for(int k=0;k<4;k++){double px=cx+(k%3==0?-1:1)*WID/2-x,py=BAY_D/2+(k<2?-1:1)*LEN/2-y;
            if(Math.abs(px*c+py*s)<LEN/2&&Math.abs(-px*s+py*c)<WID/2)return true;}
        return false;
    }
    private void finish(){
        double d=Math.toDegrees(hd)%360;if(d<0)d+=360;
        noseIn=Math.abs(d-270)<90;angle=Math.abs(d-(noseIn?270:90));offset=Math.abs(x);
        score=(int)Math.max(0,Math.min(100,Math.round(100-4*angle-60*offset)));
        state=DONE;v=0;
    }
}
