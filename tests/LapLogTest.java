package com.veloster.vehicle;

import java.util.*;

/** 랩 기록: kept over a restart, the best sectors added up, and any damage to the store loses laps at most, never throws. */
public final class LapLogTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final HashMap<String,String> saved=new HashMap<String,String>();
    static CircuitTrack on(int c){GpsFix.at=0;CircuitTrack s=new CircuitTrack();s.choose(c,true);return s;}
    /** laps[i] = each lap's three sector paces (ms a fix), from just before the line; 120 fixes a lap. */
    static long drive(CircuitTrack s,boolean back,long t,int[]... laps){
        double step=s.trackPath.length/120*(back?-1:1);
        CircuitTrackTest.fix(s,-step/2,t);CircuitTrackTest.fix(s,step/2,t+=1000);
        for(int[] l:laps)for(int i=1;i<=120;i++){s.speed(150);CircuitTrackTest.fix(s,(i+.5)*step,t+=l[Math.min(2,(i-1)/40)]);}
        return t;
    }
    public static void main(String[] a){
        Records.store(new Records.Store(){public String get(String k){return saved.get(k);}public void put(String k,String l){saved.put(k,l);}public void clear(){saved.clear();}});
        int c=0;while(!Circuits.directionKnown(c))c++;String key=LapLog.key(Circuits.id(c));
        CircuitTrack s=on(c);drive(s,false,10000,new int[]{900,1000,1000},new int[]{1000,900,1000},new int[]{1000,1000,980});
        check(s.lap.laps==3&&s.log.size()==3,"three laps kept: "+saved);
        long best=s.lap.best,sum=LapLog.sum(s.sectorBest);
        check(sum>0&&sum<best-3000,"best sectors "+sum+" under the best lap "+best);
        check(sum==s.sectorBest[0]+s.sectorBest[1]+s.sectorBest[2]&&s.log.get(2).s[0]==s.sectorBest[0]&&s.log.get(1).s[1]==s.sectorBest[1],"each from its lap");
        check(s.log.get(0).top==150,"top speed kept");
        // the app starts again
        CircuitTrack n=on(c);
        check(n.lap.best==best&&LapLog.sum(n.sectorBest)==sum&&n.log.size()==3&&n.lap.laps==0&&n.lap.last==-1,"back after a restart");
        drive(n,false,10000,new int[]{990,990,990});
        check(n.lap.laps==1&&n.lap.best==best&&n.lap.gap!=Long.MIN_VALUE&&n.log.size()==4,"slower lap: the best stays, the live gap runs");
        CircuitTrack g=on(c);double st=g.trackPath.length/120;CircuitTrackTest.fix(g,-st/2,10000);for(int i=0;i<40;i++)CircuitTrackTest.fix(g,(i+.5)*st,11000+i*1050);
        check(g.lap.gap>1500&&g.lap.gap<2500,"gap to the saved best on the first lap: "+g.lap.gap);
        g.choose(g.chosen,true);check(g.lap.best==best&&g.lap.laps==0,"초기화: this session only");
        // the other way round has bests of its own
        int u=0;while(u<Circuits.count()&&Circuits.directionKnown(u))u++;
        if(u<Circuits.count()){saved.clear();CircuitTrack f=on(u);drive(f,false,10000,new int[]{800,800,800});long fb=f.lap.best;
            CircuitTrack b=on(u);drive(b,true,10000,new int[]{1000,1000,1000});
            check(b.lap.reverse()&&b.lap.best>fb+10000&&b.sectorBest[0]>f.sectorBest[0],"backwards: not against the forward best "+fb+" "+b.lap.best);
            CircuitTrack r=on(u);check(r.lap.best==b.lap.best,"shows the last way driven");
            drive(r,false,10000,new int[]{900,900,900});check(r.lap.best==fb&&r.sectorBest[0]==f.sectorBest[0],"forward again: its best back");}
        // damage: cut anywhere, a flipped character anywhere, junk; only whole laps survive and nothing throws
        saved.clear();s=on(c);drive(s,false,10000,new int[]{900,1000,1000},new int[]{1000,900,1000});
        String whole=saved.get(key),ck=LapLog.courseKey(Circuits.id(c),false),course=saved.get(ck);best=s.lap.best;Random rnd=new Random(7);
        for(int cut=0;cut<=whole.length();cut++){saved.put(key,whole.substring(0,cut));ok(on(c),2,s);}
        for(int i=0;i<3000;i++){StringBuilder b=new StringBuilder(whole);b.setCharAt(rnd.nextInt(b.length()),(char)rnd.nextInt(128));saved.put(key,b.toString());ok(on(c),40,null);}
        for(String j:new String[]{"",";",";;;,,,","null","<?xml","-1,-1,-1,-1,-1,-1,-1","1,60000,20000,20000,20001,100,0","1,5,1,2,2,100,0","99999999999999999999,60000,20000,20000,20000,1,0","1,60000,20000,20000,20000,100,2"}){
            saved.put(key,j);check(on(c).lap.best==-1&&on(c).log.isEmpty(),"junk is no lap: "+j);}
        saved.put(key,whole);
        for(int cut=0;cut<course.length();cut+=7){saved.put(ck,course.substring(0,cut));CircuitTrack x=on(c);check(x.lap.best==best&&x.lap.bestS()==null,"half a course: the time, no gap ("+cut+")");}
        saved.put(ck,"0:0,x:1");drive(on(c),false,10000,new int[]{1000,1000,1000});
        saved.put(ck,course);check(on(c).lap.bestS()!=null,"whole: raced against");
        // no more than KEEP, the best lap and the best sectors of each way kept
        ArrayList<LapLog.Lap> l=new ArrayList<LapLog.Lap>();
        LapLog.add(l,new LapLog.Lap(1,60000,new long[]{20000,20000,20000},100,false));LapLog.add(l,new LapLog.Lap(2,65000,new long[]{15000,25000,25000},100,false));LapLog.add(l,new LapLog.Lap(3,99000,new long[]{-1,-1,-1},Float.NaN,true));
        for(int i=0;i<100;i++)LapLog.add(l,new LapLog.Lap(10+i,70000,new long[]{23000,23000,24000},100,false));
        l=LapLog.parse(LapLog.text(l));
        check(l.size()==LapLog.KEEP&&LapLog.best(l,false).ms==60000&&LapLog.sector(l,false,0).s[0]==15000&&LapLog.best(l,true).ms==99000&&l.get(0).at==109,"kept "+l.size());
        check(LapLog.text(l).length()<2000,"small: "+LapLog.text(l).length());
        // 기록 지우기
        s=on(c);check(s.lap.best==best,"there");Records.clear();s.forget();check(s.lap.best==-1&&s.log.isEmpty()&&LapLog.sum(s.sectorBest)==-1,"forgotten");
        Records.store(null);s=on(c);drive(s,false,10000,new int[]{1000,1000,1000});check(s.lap.laps==1&&s.lap.best>0,"no store: timing goes on");
        System.out.println("PASS lap log: restart, best sectors, ways round, damaged store");
    }
    /** At most max laps, each whole; the best is one of them. like: every lap must be one of its. */
    static void ok(CircuitTrack t,int max,CircuitTrack like){
        check(t.log.size()<=max,"laps "+t.log.size());check(t.log.isEmpty()==(t.lap.best==-1),"best from the laps");
        if(like!=null)for(LapLog.Lap x:t.log){boolean f=false;for(LapLog.Lap y:like.log)f|=x.ms==y.ms&&x.s[0]==y.s[0];
            check(f,"a cut lap taken: "+x.ms);}
    }
}
