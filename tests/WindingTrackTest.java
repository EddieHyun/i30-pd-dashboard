package com.veloster.vehicle;

/** 와인딩: every road's data, then made-up drives along the roads themselves (map points, no recorded drive). */
public final class WindingTrackTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    /** A fix off metres to the side of the road at distance s. */
    static void fix(WindingTrack w,WindingTrack.Road r,double s,double off,long t){
        double[] a=r.path.at(s-2),b=r.path.at(s+2),p=r.path.at(s);double dx=b[0]-a[0],dy=b[1]-a[1],n=Math.max(1e-6,Math.hypot(dx,dy));
        double x=p[0]-dy/n*off,y=p[1]+dx/n*off;w.fix(r.lat0+y/110540,r.lon0+x/r.kx,5,t);
    }
    static void drive(int i,boolean back){
        WindingTrack w=new WindingTrack();WindingTrack.Road r=WindingTrack.road(i);double len=r.path.length;long t=10000;int last=0;
        for(double d=5;d<len;d+=14,t+=1000){double s=back?len-d:d;
            fix(w,r,s,Math.sin(d/40)*6,t);   // 50 km/h, up to 6 m of GPS wander
            check(w.road==i&&w.on,r.id+" at "+s+": on "+w.road);
            check(Math.abs(w.s-s)<25,r.id+" "+back+": "+w.s+" for "+s+" (a hairpin's other leg)");
            if(d>60){check(w.dir==(back?-1:1),r.id+": way at "+d);
                check(Math.abs(w.left(w.s)-(len-d))<25,"left");
                int k=w.sector(w.s);check(k>=last&&k<=w.sectors(),"sectors only go up: "+last+" "+k);last=k;
                check(w.sectorLeft(w.s)>=-1e-6&&w.sectorLeft(w.s)<=w.left(w.s)+1e-6,"sector end before the course's");}
        }
        check(last==w.sectors(),r.id+": ends in the last sector");
        double s=w.s;check(Math.abs(w.pos(t-1000+500)-s)<=14&&Math.abs(w.pos(t+60000)-s)<=17*1.3,"moved on for "+WindingTrack.LEAD_MS+" ms at most");
    }
    public static void main(String[] a){
        check(WindingTrack.count()==6,"six roads");
        for(int i=0;i<WindingTrack.count();i++){
            WindingTrack.Road r=WindingTrack.road(i);int said=Integer.parseInt(WindingData.ROADS[i][6]);
            check(Math.abs(r.path.length-said)<said*.01,r.id+": "+r.path.length+" / "+said);
            for(int k=1;k<r.gates.length;k++)check(r.gates[k]>r.gates[k-1]+100,r.id+" sector "+k);
            drive(i,false);drive(i,true);
        }
        // turning round on the road; then leaving it, a poor fix, a gap
        WindingTrack w=new WindingTrack();WindingTrack.Road r=WindingTrack.road(0);long t=10000;
        for(int s=1000;s<=1100;s+=20)fix(w,r,s,0,t+=1000);
        check(w.dir==1,"up");for(int s=1090;s>1040;s-=10)fix(w,r,s,0,t+=1000);
        check(w.dir==-1&&Math.abs(w.left(w.s)-w.s)<1e-9,"turned round");
        double was=w.s;w.fix(r.lat0,r.lon0,80,t+=1000);check(w.s==was,"a fix ±80 m is not placed");
        {WindingTrack.Road k=WindingTrack.road(3);for(int i=0;i<2;i++)w.fix(k.lat0+.01,k.lon0,5,t+=1000);}check(!w.on&&Double.isNaN(w.s)&&w.road==3,"off: the nearest road, "+w.road);
        fix(w,r,3000,0,t+=1000);check(w.on&&w.road==0&&Math.abs(w.s-3000)<5&&w.v==0,"back on, no speed over the gap");
        // the pick stays, however far; 자동 goes back to the road the car is on
        GpsFix.set(r.lat0,r.lon0,5,Float.NaN,t+1000);w.choose(4);
        check(w.road==4&&!w.on&&w.dist[4]>10000,"picked: "+w.dist[4]);w.choose(-1);check(w.road==0&&w.on,"자동");
        // open paths: no wrap, no closing leg
        TrackPath p=new TrackPath(new float[]{0,0,100,0,100,50},true);
        check(p.length==150&&p.at(999)[1]==50&&p.at(-5)[0]==0&&p.delta(140,10)==-130&&Math.abs(p.along(50,30)-100-30)>1e-6,"open path");
        System.out.println("PASS winding: 6 roads both ways, sectors, turn round, off the road, pick");
    }
}
