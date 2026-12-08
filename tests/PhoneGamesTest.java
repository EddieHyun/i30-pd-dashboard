import com.i30pd.seconddisplay.Frame;
import com.i30pd.seconddisplay.GameStore;
import com.i30pd.seconddisplay.Games;
import com.i30pd.seconddisplay.LapGame;
import com.i30pd.seconddisplay.PitGame;
import com.i30pd.seconddisplay.ParkGame;
import com.i30pd.seconddisplay.CarFeed;
import com.i30pd.seconddisplay.ParkGate;
import com.i30pd.seconddisplay.Recorder;
import com.i30pd.seconddisplay.SmoothCombo;
import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.Telemetry;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 폰 게임: 매끄러움 콤보 (cells, rings, breaks, the 5..120 km/h window), the parked gate's table, 서킷 한 바퀴 (a bot laps
 *  every circuit; barrier, abort), the store, and a real drive (the 2026-10-29 10-minute hscan log) through the head
 *  unit's engine, the outlet line, a phone recording and back, as the phone would replay it. -Dgames.jsonl=<file> keeps
 *  that recording (for the phone's replay). */
public final class PhoneGamesTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a)throws Exception{
        smooth();gate();lap();store();games();resume();care();cones();pit();park();pages();replay();
        System.out.println("PASS: PhoneGamesTest");
    }

    /** 10 Hz lines at a steady speed for metres m. */
    static long run(SmoothCombo s,long t,double kmh,double m,double lat,double lon,double brake,double pedal){
        double dt=0.1,go=0;while(go<m){t+=100;s.feed(t,kmh,lat,lon,brake,pedal);go+=kmh/3.6*dt;}return t;
    }
    static void smooth(){
        SmoothCombo s=new SmoothCombo(0);long t=run(s,0,60,1005,.05,.02,0,20);
        check(s.cells==10&&s.rings==10&&s.combo==10&&s.best==10&&s.pct()==100,"1 km smooth: "+s.cells+"/"+s.rings);
        check(s.kmDone()==10&&s.km[9]==1,"the kilometre row is full");
        // a brake stab: pressure 0 -> 30 bar in 0.3 s = 100 bar/s breaks the combo at once
        t+=100;s.feed(t,60,0,-.1,10,0);t+=100;s.feed(t,60,0,-.15,20,0);t+=100;s.feed(t,60,0,-.2,30,0);
        check(s.combo==0&&s.breaks.size()==1&&s.breaks.get(0).kind==SmoothCombo.BRAKE&&s.breaks.get(0).combo==10,"brake breaks: "+s.breaks.size());
        t=run(s,t,60,300,.05,0,30,0);
        check(s.cells==13&&s.rings==12&&s.best==10,"the broken cell is missed, the next ones ring: "+s.cells+" "+s.rings);
        check(s.breaks.size()==1,"one break a cell");
        // over 120 km/h and under 5 count nothing
        int c=s.cells;t=run(s,t,130,2000,.05,0,0,30);check(s.cells==c,"130 km/h: no cells");
        t=run(s,t,3,300,0,0,0,5);check(s.cells==c,"3 km/h: no cells");
        // a sustained 0.3 G bend: the cell is missed with a G break, the combo ends at the cell's end
        SmoothCombo g=new SmoothCombo(0);long u=run(g,0,50,250,.05,0,0,15);int cb=g.combo;
        u=run(g,u,50,150,.3,0,0,15);
        check(g.breaks.size()>=1&&(g.breaks.get(0).kind==SmoothCombo.G||g.breaks.get(0).kind==SmoothCombo.TURN),"big G breaks: "+g.breaks.size());
        check(cb==2,"two smooth cells first: "+cb);
        // a launch (0.35 G forward) and a pedal stab (0 -> 60 % in 0.3 s)
        SmoothCombo l=new SmoothCombo(0);long v=run(l,0,30,150,0,0,0,10);v+=100;l.feed(v,30,0,.35,0,10);check(l.breaks.get(0).kind==SmoothCombo.LAUNCH,"launch");
        SmoothCombo pd=new SmoothCombo(0);long w=run(pd,0,30,150,0,0,0,0);w+=100;pd.feed(w,30,0,0,0,20);w+=100;pd.feed(w,30,0,0,0,40);w+=100;pd.feed(w,30,0,0,0,60);
        check(pd.breaks.get(0).kind==SmoothCombo.PEDAL,"pedal stab");
        // a gap in the values: no distance across it
        SmoothCombo gap=new SmoothCombo(0);gap.feed(100,60,0,0,0,0);gap.feed(5000,60,0,0,0,0);check(gap.counted==0,"no distance over a 4.9 s gap");
        // missing G (NaN): distance still counts
        SmoothCombo nan=new SmoothCombo(0);run(nan,0,40,250,Double.NaN,Double.NaN,Double.NaN,Double.NaN);check(nan.cells==2&&nan.rings==2,"no G known: rings");
    }

    static void gate(){
        long now=10000,fresh=now-200,old=now-2000;double N=Double.NaN;
        check(ParkGate.open(fresh,now,0,0,N,N,false),"P, 0 km/h, fresh: open");
        check(!ParkGate.open(old,now,0,0,N,N,false),"stale values: shut (a gap is not parked)");
        check(!ParkGate.open(0,now,0,0,N,N,false),"never had values: shut");
        check(!ParkGate.open(fresh,now,1,0,N,N,false),"1 km/h: shut");
        check(!ParkGate.open(fresh,now,N,0,N,N,false),"speed unknown: shut");
        check(!ParkGate.open(fresh,now,0,3,N,N,false),"D: shut");
        check(!ParkGate.open(fresh,now,0,2,N,1,false),"N with the park brake (DCT): shut, P only");
        check(!ParkGate.open(fresh,now,0,0,2,N,false),"P read next to gear 2 (DCT moving glitch): shut");
        check(!ParkGate.open(fresh,now,0,N,N,N,false),"lever unknown: shut");
        check(ParkGate.open(fresh,now,0,0,N,1,true),"6MT: park brake on");
        check(!ParkGate.open(fresh,now,0,0,N,0,true),"6MT: lever 0 means nothing, brake off: shut");
        check(ParkGate.still(fresh,now,0.3)&&!ParkGate.still(fresh,now,0.6),"0 km/h is under 0.5");
    }

    /** A bot holds left or right toward the line 40 units ahead. */
    static void drive(LapGame g,int maxSteps){
        for(int i=0;i<maxSteps&&(g.state==LapGame.PLAY||g.state==LapGame.COUNT);i++){
            double[] q=g.near(g.x,g.y),a=g.point(q[0]+45);double want=Math.atan2(a[1]-g.y,a[0]-g.x),d=want-g.hd;
            while(d>Math.PI)d-=2*Math.PI;while(d<-Math.PI)d+=2*Math.PI;
            g.steer=d>.06?-1:d<-.06?1:0;g.advance(1/60.0);}
    }
    static void lap(){
        LapGame g=new LapGame();
        for(int t=0;t<LapGame.tracks();t++){g.select(t);g.start();drive(g,60*200);
            check(g.state==LapGame.DONE,g.id()+": the bot finishes, state "+g.state+" walls "+g.walls);
            System.out.println("  lap "+g.id()+" "+g.ms/1000.0+" s, length "+Math.round(g.length)+", walls "+g.walls);
            check(g.ms>=30000&&g.ms<=100000,g.id()+": a lap of 30..100 s: "+g.ms);
            check(g.run().length>=g.ms/LapGame.GHOST_MS*2-4,"the ghost path is kept every 100 ms");}
        // into the barrier three times: over
        g.select(0);g.start();for(int i=0;i<21;i++)g.advance(.1);check(g.state==LapGame.PLAY,"the countdown ends");
        for(int i=0;i<60*60&&g.state==LapGame.PLAY;i++){g.steer=1;g.advance(1/60.0);}
        check(g.state==LapGame.OVER&&g.walls==3,"circling into the barrier: over at 3, state "+g.state+" walls "+g.walls);
        g.start();for(int i=0;i<30;i++)g.advance(.1);g.abort();check(g.state==LapGame.READY&&g.ms==0,"abort: back to the line");
    }

    static void store()throws Exception{
        File dir=Files.createTempDirectory("games").toFile();
        GameStore s=new GameStore(dir);SmoothCombo d=new SmoothCombo(0);run(d,0,60,1005,.05,0,0,20);
        check(s.add(d,123)&&s.bestCombo==10,"new best combo");
        check(!s.add(new SmoothCombo(0),124),"an empty drive is not kept");
        check(s.lap("inje",61000,new float[]{1,2,3,4})==0&&s.lap("inje",65000,null)==1&&s.lap("inje",59000,new float[]{5,6})==0,"top 5 order");
        for(int i=0;i<5;i++)s.lap("inje",70000+i,null);
        check(s.lap("inje",99000,null)==-1,"out of the top 5");
        GameStore r=new GameStore(dir);
        check(r.drives.size()==1&&r.drives.get(0).cells==10&&r.drives.get(0).pct()==100&&r.bestCombo==10,"drives read back");
        check(r.best("inje")==59000&&r.laps.get("inje").size()==5,"laps read back "+r.laps);
        float[] gh=r.ghost("inje");check(gh!=null&&gh.length==2&&gh[0]==5,"ghost read back");
        java.nio.file.Files.write(new File(dir,"smooth.json").toPath(),"{broken".getBytes(StandardCharsets.UTF_8));
        check(new GameStore(dir).drives.isEmpty(),"a broken file reads as empty");
    }

    /** Killed mid-drive: back within a minute, the same drive goes on; later, it is kept as finished. */
    static void resume()throws Exception{
        File dir=Files.createTempDirectory("games").toFile();Games g=new Games(dir,1000,0);long t=0;
        for(int i=0;i<600;i++){t+=100;g.feed(line(60,3,4,0,2000),false,t,100000+t);}
        int cells=g.drive.cells,rings=g.drive.rings,best=g.drive.best;check(cells>=9&&new File(dir,"cur.json").isFile(),"kept while driving");
        Games back=new Games(dir,100000+t+20000,5);
        check(back.drive!=null&&back.drive.cells==cells&&back.drive.rings==rings&&back.drive.best==best&&back.store.drives.isEmpty(),"20 s later: the same drive goes on");
        long u=0;for(int i=0;i<200;i++){u+=100;back.feed(line(60,3,4,0,2000),false,u,200000+u);}
        check(back.drive.cells>cells,"and keeps counting: "+back.drive.cells);
        Games late=new Games(dir,200000+u+3600000,0);
        check(late.drive==null&&late.last!=null&&late.store.drives.size()==1&&late.store.drives.get(0).cells==late.last.cells,"an hour later: kept as a finished drive");
        check(!new File(dir,"cur.json").exists(),"and the kept one is gone");
        java.nio.file.Files.write(new File(dir,"cur.json").toPath(),"{bad".getBytes(StandardCharsets.UTF_8));check(new Games(dir,0,0).drive==null,"a broken one is ignored");
    }
    /** 차 아끼기, each badge earned, missed and not shown. */
    static int[] careRun(double[][] rows){   // {seconds, rpm, kmh, oil, load, clutch, regen}
        com.i30pd.seconddisplay.CarCare k=new com.i30pd.seconddisplay.CarCare();long t=0;
        for(double[] r:rows)for(int i=0;i<r[0]*10;i++){t+=100;k.feed(t,r[1],r[2],r[3],r[4],r[5],r[5],r[6]);}
        return k.result();
    }
    static void care()throws Exception{
        double N=Double.NaN;int W=com.i30pd.seconddisplay.CarCare.WARM,C=com.i30pd.seconddisplay.CarCare.COOL,K=com.i30pd.seconddisplay.CarCare.CLUTCH,R=com.i30pd.seconddisplay.CarCare.REGEN,I=com.i30pd.seconddisplay.CarCare.IDLE;
        int[] r=careRun(new double[][]{{120,2200,40,45,40,120,N},{300,2500,60,80,50,150,N},{90,1500,30,85,20,140,N},{70,0,0,85,0,130,N}});
        check(r[W]==1&&r[C]==1&&r[K]==1&&r[R]==-1&&r[I]==1,"gentle: warm, cool, clutch, idle earned; no regen shown: "+java.util.Arrays.toString(r));
        r=careRun(new double[][]{{60,3600,50,45,70,200,1},{300,2500,60,80,50,150,1},{120,1500,0,85,50,140,1},{10,0,0,85,0,130,1}});
        check(r[W]==0&&r[C]==0&&r[K]==0&&r[R]==0&&r[I]==0,"hard: all missed: "+java.util.Arrays.toString(r));
        r=careRun(new double[][]{{400,2000,50,N,N,N,N}});
        check(r[W]==-1&&r[C]==-1&&r[K]==-1&&r[R]==-1&&r[I]==1,"no oil, load, clutch, regen sent: hidden; engine never stopped: no 식히고 끄기: "+java.util.Arrays.toString(r));
        r=careRun(new double[][]{{200,2000,50,90,30,N,1},{100,2000,50,90,30,N,0},{5,0,0,90,0,N,0}});
        check(r[W]==-1&&r[R]==1&&r[I]==-1,"warm start: no 예열; regen finished; under 5 minutes: no 공회전: "+java.util.Arrays.toString(r));
        check(com.i30pd.seconddisplay.CarCare.title(new int[]{12,3,15,0,9})==K&&com.i30pd.seconddisplay.CarCare.title(new int[]{9,0,0,0,0})==-1,"title: most earned at 10+");
        File dir=Files.createTempDirectory("games").toFile();Games g=new Games(dir,0,0);long t=0;
        for(int i=0;i<3000;i++){t+=100;Map<String,Double> m=line(i<200?0:50,3,4,0,1800);m.put("유온 (ECU 후보)",40+i*.02);m.put("엔진 부하",25.0);g.feed(m,false,t,t);}
        for(int i=0;i<700;i++){t+=100;Map<String,Double> m=line(0,0,0,0,0);m.put("유온 (ECU 후보)",95.0);m.put("엔진 부하",0.0);g.feed(m,false,t,t);}
        check(g.drive==null&&g.lastCare!=null&&g.lastCare[W]==1&&g.lastCare[C]==1&&g.store.earned[W]==1,"a drive keeps its badges: "+java.util.Arrays.toString(g.lastCare));
        GameStore back=new GameStore(dir);check(back.earned[W]==1&&back.earned[C]==1&&back.drives.get(0).care[W]==1&&back.drives.get(0).care[K]==-1,"badges read back");
    }
    /** 콘 피하기: start by a tap, steer by halves while a run is on, the gate drops it, the best kept in scores.json. */
    static void cones()throws Exception{
        java.io.File dir=java.nio.file.Files.createTempDirectory("cones").toFile();
        Games g=new Games(dir);g.feed(line(0,0,0,0,800),false,1000,0);
        g.btn[Games.B_CENTER]=new float[]{100,100,300,200};
        check(!g.conesFrame(1000),"parked: open");
        g.touch(Games.CONES,Games.DOWN,200,150,1000,1000);g.touch(Games.CONES,Games.UP,200,150,1000,1000);check(g.coneWant,"tap: start asked");
        g.conesPlaying=true;g.touch(Games.CONES,Games.DOWN,100,500,1000,1000);check(g.coneSteer==-1,"left half");
        g.touch(Games.CONES,Games.MOVE,900,500,1000,1000);check(g.coneSteer==1,"right half");
        g.touch(Games.CONES,Games.UP,900,500,1000,1000);check(g.coneSteer==0,"let go");
        g.touch(Games.CONES,Games.DOWN,100,500,1000,1000);
        check(!g.touch(Games.CONES,Games.DOWN,950,-20,1000,1000)&&!g.touch(Games.CONES,Games.UP,950,-20,1000,1000)&&g.coneSteer==-1,"mid-run, the top bar's menu is not steering");
        g.touch(Games.CONES,Games.UP,100,500,1000,1000);
        g.feed(line(3,3,1,0,1200),false,1100,0);
        check(g.conesFrame(1100)&&!g.conesPlaying&&!g.coneWant,"moving: shut");check("움직임 · 기록 안 함".equals(g.notice(1100)),g.notice(1100));
        check(g.touch(Games.CONES,Games.DOWN,200,150,1000,1100),"moving: touch eaten");
        g.conesOver(1.5);check(g.coneBest,"first run: best");g.conesOver(1.0);check(!g.coneBest,"shorter: not");
        check(new Games(dir).store.score("cones")==1.5,"kept");
        System.out.println("cones ok");
    }
    /** 핏스톱: lowest tyre first, a miss sends the needle back, four sets end it, the gate drops a stop, 30 s is over. */
    static void pit()throws Exception{
        PitGame P=new PitGame();P.start(new double[]{34,28,Double.NaN,33});
        check(P.wheel()==1&&P.needle==28,"lowest real first: "+P.wheel());check(P.order[1]==2&&P.order[2]==3&&P.order[3]==0,"then 30 (no TPMS), 33, 34");
        check(!P.tap()&&P.misses==1,"28 psi: a miss");
        for(int w=0;w<4;w++){int n=0;while(Math.abs(P.needle-PitGame.TARGET)>PitGame.BAND*.5&&n++<2000)P.advance(1/60.0);check(P.tap(),"in the band");}
        check(P.state==PitGame.DONE&&P.t<PitGame.LIMIT,"done in "+P.t);check(P.low()==1,"FR 28 psi: check it");
        PitGame Q=new PitGame();Q.start(new double[]{36,36,36,36});for(int i=0;i<40*60;i++)Q.advance(1/60.0);
        check(Q.state==PitGame.OVER&&Q.low()==-1,"time up, no low tyre");
        java.util.Map<String,Double> m=line(0,0,0,0,800);m.put("앞 왼쪽 공기압",31.0);
        Games g=new Games(java.nio.file.Files.createTempDirectory("pit").toFile());g.feed(m,false,1000,0);
        g.btn[Games.B_CENTER]=new float[]{0,0,100,100};g.touch(Games.PIT,Games.DOWN,50,50,500,1000);g.touch(Games.PIT,Games.UP,50,50,500,1000);
        check(g.pit.state==PitGame.PLAY&&g.pit.psi[0]==31,"start from the car's pressures");
        for(int w=0;w<4;w++){int n=0;while(Math.abs(g.pit.needle-PitGame.TARGET)>.5&&n++<2000){g.pit.advance(1/60.0);}g.touch(Games.PIT,Games.DOWN,400,400,500,1000);}
        check(!g.frame(Games.PIT,1000,0)&&g.pitBest&&g.store.score("pit")==g.pit.t,"kept as the best");
        g.pit.start(g.psi);g.feed(line(4,3,1,0,1200),false,1100,0);
        check(g.frame(Games.PIT,1100,.016)&&g.pit.state==PitGame.READY,"moving: dropped");
        System.out.println("pit ok");
    }
    /** 주차 맞추기: square in the bay scores 100, off by 2° and 10 cm 86; a wall or a parked car ends it; time up; a drive
     *  from the start into the bay exists (the game can be won); the drag; the gate; the 3D car's state from the values. */
    static void park()throws Exception{
        ParkGame P=new ParkGame();
        P.start();P.x=0;P.y=2.5;P.hd=Math.PI/2;for(int i=0;i<90;i++)P.advance(1/60.0);
        check(P.state==ParkGame.DONE&&P.score==100&&!P.noseIn,"square, tail in: "+P.score);
        P.start();P.x=.1;P.y=2.5;P.hd=Math.toRadians(272);for(int i=0;i<90;i++)P.advance(1/60.0);
        check(P.state==ParkGame.DONE&&P.score==86&&P.noseIn,"2° and 10 cm off, nose in: "+P.score+" "+P.angle+" "+P.offset);
        P.start();P.pedal=1;for(int i=0;i<60*20&&P.state==ParkGame.PLAY;i++)P.advance(1/60.0);check(P.state==ParkGame.OVER&&P.why==1,"the end wall");
        P.start();P.x=2.5;P.y=6.0;P.hd=Math.toRadians(270);P.pedal=1;for(int i=0;i<60*5&&P.state==ParkGame.PLAY;i++)P.advance(1/60.0);check(P.state==ParkGame.OVER&&P.why==1,"a parked car");
        P.start();for(int i=0;i<61*60;i++)P.advance(1/60.0);check(P.state==ParkGame.OVER&&P.why==0,"time up");
        int won=-1,best=0;
        for(double st=.6;st<=1.001;st+=.05)for(double turn=-6;turn<=0;turn+=.05){P.start();P.pedal=.6;int stage=0;   // one sweep right, nose in
            for(int i=0;i<60*60&&P.state==ParkGame.PLAY;i++){
                if(stage==0&&P.x>=turn){stage=1;P.steer=st;}
                if(stage==1&&Math.toDegrees(P.hd)<=-90+1){stage=2;P.steer=0;}
                if(stage==2&&P.y<=ParkGame.LEN/2+.6){stage=3;P.pedal=0;}
                P.advance(1/60.0);}
            if(P.state==ParkGame.DONE&&P.score>best){best=P.score;won=(int)Math.round(turn*10);}}
        check(best>=70,"a drive from the start into the bay: best "+best+" turning at x "+won/10.0);
        java.util.Map<String,Double> m=line(0,0,0,0,800);m.put("좌 방향지시등",1.0);m.put("운전석 문",1.0);m.put("미등",1.0);
        Games g=new Games(java.nio.file.Files.createTempDirectory("park").toFile());g.feed(m,false,1000,0);
        g.btn[Games.B_CENTER]=new float[]{0,0,100,100};g.touch(Games.PARK,Games.DOWN,50,50,1000,1000);g.touch(Games.PARK,Games.UP,50,50,1000,1000);
        check(g.parking.state==ParkGame.PLAY,"tap: start");
        g.touch(Games.PARK,Games.DOWN,500,500,1000,1000);g.touch(Games.PARK,Games.MOVE,590,410,1000,1000);check(g.parking.steer==.5&&g.parking.pedal==.5,"drag: "+g.parking.steer+" "+g.parking.pedal);
        g.touch(Games.PARK,Games.UP,590,410,1000,1000);check(g.parking.steer==0&&g.parking.pedal==0,"let go: stop");
        check(!g.frame(Games.PARK,1000,.016),"parked: open");
        CarFeed f=g.car;check(f.state.leftActive&&f.state.tail&&f.state.open[com.veloster.car3d.CarModel.DOOR_FL]==1,"the car's lamps and door on the 3D car");
        g.touch(Games.PARK,Games.DOWN,500,500,1000,1000);g.touch(Games.PARK,Games.MOVE,500,700,1000,1000);for(int i=0;i<60;i++)g.frame(Games.PARK,1000,1/60.0);
        check(g.parking.v<0&&f.state.reverse,"backing: reversing lamps");
        g.feed(line(4,3,1,0,1200),false,1100,0);check(g.frame(Games.PARK,1100,.016)&&g.parking.state==ParkGame.READY,"moving: dropped");
        m.put("변속 레버",1.0);CarFeed r=new CarFeed();r.update(m,true,0);check(r.state.reverse,"R on the lever: reversing lamps");
        System.out.println("park ok (bot best "+best+" turning at x "+won/10.0+")");
    }
    static void pages(){
        com.i30pd.seconddisplay.Pages p=com.i30pd.seconddisplay.Pages.defaults();int n=p.land.size();
        com.i30pd.seconddisplay.Pages.Page g=new com.i30pd.seconddisplay.Pages.Page();g.type=com.i30pd.seconddisplay.Pages.GAME;g.screen=Games.LAP;p.land.add(g);
        String j=p.toJson();check(j.contains("\"type\":\"game\""),"saved as game");
        com.i30pd.seconddisplay.Pages r=com.i30pd.seconddisplay.Pages.parse(j);
        check(r.land.size()==n+1&&r.land.get(n).type==com.i30pd.seconddisplay.Pages.GAME&&r.land.get(n).screen==Games.LAP,"a game page reads back");
    }
    static Map<String,Double> line(double kmh,double sel,double gear,double park,double rpm){
        Map<String,Double> m=new HashMap<String,Double>();m.put("차량 속도",kmh);m.put("변속 레버",sel);m.put("EMS 기어",gear);m.put("주차 브레이크",park);m.put("엔진 회전수",rpm);
        m.put("횡가속",0.02);m.put("종가속",0.01);m.put("브레이크 압력",0.0);m.put("가속 페달",10.0);return m;
    }
    static void games()throws Exception{
        Games g=new Games(Files.createTempDirectory("games").toFile());long now=1000;
        g.feed(line(0,0,0,0,800),false,now,0);
        check(g.parked(now)&&!g.lapFrame(now,0),"parked: the lap page stays");
        g.btn[Games.B_CENTER]=new float[]{0,0,100,100};
        check(!g.touch(Games.LAP,Games.DOWN,50,50,400,now)&&g.touch(Games.LAP,Games.UP,50,50,400,now)&&g.lap.state==LapGame.COUNT,"centre tap starts");
        for(int i=0;i<25;i++)g.lapFrame(now,.1);check(g.lap.state==LapGame.PLAY,"plays");
        check(g.touch(Games.LAP,Games.DOWN,10,300,400,now)&&g.lap.steer==-1,"left half steers left");
        check(g.touch(Games.LAP,Games.UP,10,300,400,now)&&g.lap.steer==0,"let go: straight");
        now+=100;g.feed(line(2,3,1,0,900),false,now,0);
        check(g.lapFrame(now,.1)&&g.lap.state==LapGame.READY&&"움직임 · 기록 안 함".equals(g.notice(now)),"moving: thrown away, leave the page");
        check(g.store.laps.isEmpty(),"nothing recorded");
        check(g.touch(Games.LAP,Games.UP,50,50,400,now)&&g.lap.state==LapGame.READY,"moving: taps dropped");
        check(g.touch(Games.SMOOTH,Games.DOWN,50,50,400,now),"매끄러움 while moving: touches dropped");
        check(!g.touch(Games.SMOOTH,Games.DOWN,50,-20,400,now),"매끄러움 while moving: the top bar's menu still opens");
        check(!g.touch(Games.SMOOTH,Games.DOWN,50,50,400,now+5000)&&!g.touch(Games.SMOOTH,Games.UP,50,50,400,now+5000),"매끄러움 with no car values (at home, a replay, engine off): swipes and the menu reach the page, it can be left");
        now+=100;g.feed(line(0,3,0,0,800),false,now,0);check(!g.touch(Games.SMOOTH,Games.DOWN,50,50,400,now)&&!g.parked(now),"0 km/h in D: 매끄러움 takes touches, the lap game stays shut");
        check(g.lapFrame(now+2000,0),"values stopped: shut");
        // a drive: starts moving, ends a minute after the engine stops
        Games d=new Games(Files.createTempDirectory("games").toFile());long t=0;
        for(int i=0;i<600;i++){t+=100;d.feed(line(60,3,4,0,2000),false,t,0);}
        check(d.drive!=null&&d.drive.cells>=9,"scoring: "+(d.drive==null?-1:d.drive.cells));
        for(int i=0;i<590;i++){t+=100;d.feed(line(0,0,0,0,0),false,t,0);}
        check(d.drive!=null,"59 s engine off: still the drive");
        for(int i=0;i<20;i++){t+=100;d.feed(line(0,0,0,0,0),false,t,0);}
        check(d.drive==null&&d.last!=null&&d.store.drives.size()==1,"a minute off: kept");
        Games e=new Games(Files.createTempDirectory("games").toFile());t=0;for(int i=0;i<300;i++){t+=100;e.feed(line(60,3,4,0,2000),false,t,0);}
        e.tick(t+59000,0);check(e.drive!=null,"59 s of nothing: still on");e.tick(t+60000,0);check(e.drive==null&&e.store.drives.size()==1,"a minute of nothing: kept");
    }

    /** The real drive: hscan -> Telemetry -> the head unit's engine tick -> the outlet's line, recorded the phone's way and
     *  read back through Frame into Games. */
    static void replay()throws Exception{
        File log=new File("i30pd_port/logs/act_one_drive_10min_20261029_183922.log");
        if(!log.isFile()){System.out.println("  (no drive log, replay skipped)");return;}
        List<String> raw=new ArrayList<String>();long secs=600000;
        for(String s:Files.readAllLines(log.toPath(),StandardCharsets.UTF_8)){if(s.startsWith("RAW "))raw.add(s.substring(4).replace(" ","").trim());
            else if(s.startsWith("# PC_START")&&s.contains("SECS="))secs=Long.parseLong(s.replaceAll(".*SECS=(\\d+).*","$1"))*1000;}
        long step=Math.max(1,secs/Math.max(1,raw.size()));
        Telemetry car=new Telemetry();StringBuilder rec=new StringBuilder();long wall0=1796636697380L,next=0;
        rec.append(wall0).append(' ').append(CarOutlet.labels()).append('\n');
        for(int n=0;n<raw.size();n++){long now=1_000_000+n*step;feed(car,raw.get(n),now);
            if(now>=next){next=now+100;rec.append(wall0+now-1_000_000).append(' ').append(CarOutlet.json(CarEngine.tick(car,now,0))).append('\n');}}
        CarEngine.state=null;
        String keep=System.getProperty("games.jsonl");if(keep!=null)Files.write(new File(keep).toPath(),rec.toString().getBytes(StandardCharsets.UTF_8));
        // back, as MainActivity.handle reads a recording
        Frame f=new Frame();Games g=new Games(Files.createTempDirectory("games").toFile());
        double dist=0,maxV=0,maxG=0,maxBr=0;long prev=-1;double pv=Double.NaN;int lines=0,parked=0;
        for(String l:rec.toString().split("\n")){long t=Recorder.time(l);String body=l.substring(l.indexOf(' ')+1);
            if(!f.feed(body))continue;lines++;
            long now=t-wall0;g.feed(f.values,false,now,t);if(g.parked(now))parked++;
            Double v=f.values.get("차량 속도"),la=f.values.get("횡가속"),lo=f.values.get("종가속");
            if(v!=null){if(prev>=0&&!Double.isNaN(pv)&&pv>=SmoothCombo.MIN_KMH&&pv<=SmoothCombo.MAX_KMH)dist+=pv/3.6*(now-prev)/1000.0;maxV=Math.max(maxV,v);pv=v;prev=now;}
            if(la!=null&&lo!=null)maxG=Math.max(maxG,Math.hypot(la,lo));
            Double br=f.values.get("브레이크 압력");if(br!=null)maxBr=Math.max(maxBr,br);}
        SmoothCombo d=g.drive!=null?g.drive:g.last;
        check(lines>1000,"lines read back: "+lines);
        check(d!=null,"the drive started");
        System.out.println(String.format(java.util.Locale.US,"  replay: %d lines, max %.0f km/h, max G %.2f, max brake %.0f bar, counted %.2f km, cells %d, rings %d (%d %%), best combo %d, breaks %s, parked lines %d",
            lines,maxV,maxG,maxBr,d.km(),d.cells,d.rings,d.pct(),d.best,java.util.Arrays.toString(d.counts()),parked));
        check(Math.abs(d.counted-dist)<CELL_TOL(dist),"counted distance follows the speed: "+d.counted+" vs "+dist);
        check(d.cells==(int)(d.counted/SmoothCombo.CELL_M),"cells = counted / 100 m: "+d.cells);
        check(d.rings<=d.cells&&d.best>=d.combo&&d.pct()>=0&&d.pct()<=100,"rings and combo in range");
        check(d.cells>=20,"a 10-minute drive has cells: "+d.cells);
        check(d.rings>0&&d.rings<d.cells,"some rings, some breaks: "+d.rings+"/"+d.cells);
    }
    static double CELL_TOL(double dist){return Math.max(50,dist*0.03);}
    static void feed(Telemetry model,String hex,long now){
        byte[] b=new byte[hex.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
        if(b.length<12)return;
        int n=b[9]&255,i=11;
        for(int k=0;k<n&&i+2<=b.length;k++){int f=b[i]&255,l=b[i+1]&255;if(i+2+l>b.length)break;
            byte[] p=new byte[l];System.arraycopy(b,i+2,p,0,l);model.hscanPd(0xc7,f,p,now);i+=2+l;}
    }
}
