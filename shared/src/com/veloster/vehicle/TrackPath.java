package com.veloster.vehicle;

/**
 * A track or a road as a path: distance along it (metres from its first point) for a position, and the position at a
 * distance. CircuitCluster moves the car's dot along it between 1 Hz fixes. A circuit is closed (its last point joins
 * the first, distances wrap); a 와인딩 road (WindingTrack) is open (distances stop at its ends). No Android: host-tested.
 */
public final class TrackPath {
    private final float[] p;
    private final double[] at;
    private final boolean open;
    public final double length;

    /** Closed track, x then y in metres (the last point joins the first). */
    public TrackPath(float[] xy){this(xy,false);}
    public TrackPath(float[] xy,boolean open){
        p=xy;this.open=open;int n=xy.length/2,m=open?n-1:n;at=new double[m+1];
        for(int i=0;i<m;i++){int j=(i+1)%n;at[i+1]=at[i]+Math.hypot(xy[j*2]-xy[i*2],xy[j*2+1]-xy[i*2+1]);}
        length=at[m];
    }
    /** Distance along the track of the point on it nearest (x, y). */
    public double along(double x,double y){double[] o=new double[1];near(x,y,0,length,o);return o[0];}
    /** Metres from (x, y) to the path between from and to; s[0]: the nearest point's distance along it. */
    double near(double x,double y,double from,double to,double[] s){
        int n=p.length/2;double best=Double.MAX_VALUE;
        for(int i=0;i<at.length-1;i++){
            if(at[i+1]<from||at[i]>to)continue;
            int j=(i+1)%n;
            double ax=p[i*2],ay=p[i*2+1],dx=p[j*2]-ax,dy=p[j*2+1]-ay,l=dx*dx+dy*dy;
            double t=l==0?0:Math.max(0,Math.min(1,((x-ax)*dx+(y-ay)*dy)/l)),ex=ax+t*dx-x,ey=ay+t*dy-y,d=ex*ex+ey*ey;
            if(d<best){best=d;s[0]=at[i]+t*(at[i+1]-at[i]);}
        }
        return Math.sqrt(best);
    }
    /** Distance of point i along the path. */
    double atPoint(int i){return at[i];}
    /** Signed distance from s0 to s1, on a closed track the short way round (the car never covers half a lap between two fixes). */
    public double delta(double s0,double s1){if(open)return s1-s0;double d=(s1-s0)%length;if(d>length/2)d-=length;else if(d<-length/2)d+=length;return d;}
    /** The point at distance s (any value: a closed track wraps, an open one stops at its ends), x then y. */
    public double[] at(double s){double[] o=new double[2];at(s,o);return o;}
    void at(double s,double[] o){
        int n=p.length/2;if(open)s=Math.max(0,Math.min(length,s));else{s%=length;if(s<0)s+=length;}
        int i=0;while(i<at.length-2&&at[i+1]<s)i++;
        int j=(i+1)%n;double seg=at[i+1]-at[i],f=seg==0?0:(s-at[i])/seg;
        o[0]=p[i*2]+f*(p[j*2]-p[i*2]);o[1]=p[i*2+1]+f*(p[j*2+1]-p[i*2+1]);
    }
}
