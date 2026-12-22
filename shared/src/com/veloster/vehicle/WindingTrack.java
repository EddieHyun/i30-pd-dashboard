package com.veloster.vehicle;

/**
 * 와인딩 (idea from upstream reikop/veloster-n-dashboard DriveRoad, 2026-12): the known mountain roads (WindingData, from
 * OpenStreetMap) and where the car is on one: metres along it, which way it goes, how far to the end of the sector and of
 * the course. Fed by the same GPS fixes as the circuit laps (Gps.fix), nothing else is asked of the car. No timing.
 * UI thread only, no Android: host-tested.
 */
final class WindingTrack {
    private static final Road[] ROADS=new Road[WindingData.ROADS.length];
    static final WindingTrack NOW=new WindingTrack();
    /** On the road within this many metres; the last position's neighbourhood is searched first, so the next leg of a
     *  hairpin (often 20-30 m away) does not take the car. */
    static final double ON_M=50,STAY_M=35,WINDOW_M=150;
    /** The way driven shows after this much progress; a fix less exact than ACC_M is not placed. */
    static final double TURN_M=25,ACC_M=50;
    static final long LEAD_MS=1200;

    /** A road in metres east / north of its first point, A to B. */
    static final class Road{
        final String id,name,a,b;final TrackPath path;final float[] xy;
        /** Distances of the sector lines from A, 0 and the length included. */
        final double[] gates;
        final double lat0,lon0,kx;
        private double x0=Double.MAX_VALUE,x1=-Double.MAX_VALUE,y0=x0,y1=x1;
        Road(String[] d){
            id=d[0];name=d[1];a=d[3];b=d[4];int[] q=TaxiZones.polyline(d[7]);int n=q.length/2;
            lat0=q[0]/1e5;lon0=q[1]/1e5;kx=111320*Math.cos(Math.toRadians(lat0));xy=new float[n*2];
            for(int i=0;i<n;i++){xy[i*2]=(float)((q[i*2+1]/1e5-lon0)*kx);xy[i*2+1]=(float)((q[i*2]/1e5-lat0)*110540);
                x0=Math.min(x0,xy[i*2]);x1=Math.max(x1,xy[i*2]);y0=Math.min(y0,xy[i*2+1]);y1=Math.max(y1,xy[i*2+1]);}
            path=new TrackPath(xy,true);
            String[] g=d[8].split(",");gates=new double[g.length+2];gates[g.length+1]=path.length;
            for(int i=0;i<g.length;i++)gates[i+1]=path.atPoint(Integer.parseInt(g[i]));
        }
        double x(double lon){return (lon-lon0)*kx;}
        double y(double lat){return (lat-lat0)*110540;}
        /** Metres to the road's box: never more than to the road itself. */
        double box(double x,double y){return Math.hypot(Math.max(0,Math.max(x0-x,x-x1)),Math.max(0,Math.max(y0-y,y-y1)));}
    }
    static int count(){return ROADS.length;}
    static String name(int i){return WindingData.ROADS[i][1];}
    static synchronized Road road(int i){if(ROADS[i]==null)ROADS[i]=new Road(WindingData.ROADS[i]);return ROADS[i];}
    static void decode(){for(int i=0;i<ROADS.length;i++)road(i);}

    /** The road in use (-1: none yet), the driver's pick (-1: 자동). */
    int road=-1,chosen=-1;
    /** The car is on it; metres from A at the last fix, and along the road per ms since the one before (signed). */
    boolean on;double s=Double.NaN,v;
    /** +1 driving A to B, -1 B to A; off the road: from the nearer end. */
    int dir=1;
    /** Metres from the car to each road (roads over 2 km away: to their box). */
    final double[] dist=new double[ROADS.length];
    private double anchor;private long fixT;private final double[] o=new double[1];

    void fix(double lat,double lon,float acc,long t){
        if(acc>ACC_M)return;
        for(int i=0;i<dist.length;i++){Road r=road(i);double x=r.x(lon),y=r.y(lat),d=r.box(x,y);dist[i]=d>2000?d:r.path.near(x,y,0,r.path.length,o);}
        int pick=chosen>=0?chosen:road;
        if(chosen<0&&(road<0||!on))for(int i=0;i<dist.length;i++)if(pick<0||dist[i]<dist[pick])pick=i;
        if(pick!=road){road=pick;on=false;}
        Road r=road(road);double x=r.x(lon),y=r.y(lat);
        boolean kept=on&&t>fixT&&t-fixT<GpsFix.STALE_MS&&r.path.near(x,y,s-WINDOW_M,s+WINDOW_M,o)<=STAY_M;
        if(!kept&&r.path.near(x,y,0,r.path.length,o)>ON_M){   // off it
            on=false;s=Double.NaN;v=0;fixT=t;
            double[] a=r.path.at(0),b=r.path.at(r.path.length);dir=Math.hypot(a[0]-x,a[1]-y)<=Math.hypot(b[0]-x,b[1]-y)?1:-1;
            return;
        }
        v=kept?(o[0]-s)/(t-fixT):0;if(Math.abs(v)>.1)v=0;   // over 360 km/h: a jump, not driving
        if(!on||!kept)anchor=o[0];
        on=true;s=o[0];fixT=t;
        if((s-anchor)*dir>0)anchor=s;else if((anchor-s)*dir>TURN_M){dir=-dir;anchor=s;}
    }
    /** The list's pick (-1: 자동): the last fix is taken again. */
    void choose(int pick){chosen=pick;if(pick>=0)road=pick;on=false;s=Double.NaN;if(GpsFix.any())fix(GpsFix.lat,GpsFix.lon,Float.NaN,GpsFix.at);}
    /** Metres from A now: moved on from the last fix, for up to LEAD_MS (now: the fix clock). */
    double pos(long now){return Math.max(0,Math.min(road(road).path.length,s+v*Math.max(0,Math.min(LEAD_MS,now-fixT))));}
    /** Metres to the end of the course the way the car goes. */
    double left(double s){return dir>0?road(road).path.length-s:s;}
    /** The sector at s, 1.. in the driving direction, and the metres to its end. */
    int sector(double s){return dir>0?index(s)+1:sectors()-index(s);}
    double sectorLeft(double s){double[] g=road(road).gates;int i=index(s);return dir>0?g[i+1]-s:s-g[i];}
    int sectors(){return road(road).gates.length-1;}
    private int index(double s){double[] g=road(road).gates;int i=0;while(i<g.length-2&&(dir>0?s>=g[i+1]:s>g[i+1]))i++;return i;}
}
