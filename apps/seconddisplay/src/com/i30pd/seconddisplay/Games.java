package com.i30pd.seconddisplay;

import java.io.File;
import java.util.Map;

/** The phone's games and what the app touches of them: feed() with every state line (on any page, so a drive keeps
 *  scoring while another page shows), the lap page's frame and the taps. Speed, lever and park brake come from the car's
 *  own values only. Locked: the screen and the line thread both go through this object. Plain Java: host-tested. */
public final class Games {
    public static final int SMOOTH=0,LAP=1,CONES=2,PIT=3,PARK=4;
    public static final String[] NAMES={"매끄러움 콤보","서킷 한 바퀴","콘 피하기","핏스톱","주차 맞추기"};
    /** A drive ends after this long with the engine off or nothing coming. */
    public static final long END_MS=60000,NOTICE_MS=3000;
    /** Touch actions (MotionEvent's numbers). */
    public static final int DOWN=0,UP=1,MOVE=2,CANCEL=3;
    /** Tap areas the view lays out each frame (screen px under the bar): left, centre, right. */
    public static final int B_LEFT=0,B_CENTER=1,B_RIGHT=2;
    public final float[][] btn=new float[3][];

    public final GameStore store;
    public final LapGame lap=new LapGame();
    /** 핏스톱, the four pressures last sent (FL FR RL RR), and the stop that just ended: a best or not. */
    public final PitGame pit=new PitGame();public final double[] psi={Double.NaN,Double.NaN,Double.NaN,Double.NaN};public boolean pitBest;
    /** 주차 맞추기: the game, the 3D car's state from the car's values (lamps, doors) with the game's wheel and speed on top,
     *  the mesh (loaded by the app off the screen thread; null until then), the drag (its start and where it is), a best. */
    public final ParkGame parking=new ParkGame();public final CarFeed car=new CarFeed();public volatile com.veloster.car3d.CarModel model;
    public float dragX=Float.NaN,dragY,dragNowX,dragNowY;public boolean parkBest;
    /** The last values (the lamps and doors the 3D car shows). */
    public Map<String,Double> values;
    static final String[] PSI={"앞 왼쪽 공기압","앞 오른쪽 공기압","뒤 왼쪽 공기압","뒤 오른쪽 공기압"};
    /** The drive being scored (null between drives), and the one that ended in this run (its breaks in detail). */
    public SmoothCombo drive,last;
    /** 차 아끼기 from the engine's start (null while it is off), and the result of the drive that ended in this run. */
    public CarCare care;public int[] lastCare;
    public boolean lastBest;
    /** The lap that just ended: its place in the top 5 (-1 none). */
    public int place=-1;
    public long lastAt;public double kmh=Double.NaN,sel=Double.NaN,gear=Double.NaN,park=Double.NaN,rpm=Double.NaN;public boolean manual;
    public String notice;public long noticeAt;
    /** 콘 피하기 (the dashboard's ArcadeGame, drawn by GameView): the wheel by touch (-1, 0, 1), the start asked, the view's
     *  report that a run is under way, and the last run's distance and whether it was a best. */
    public int coneSteer;public boolean coneWant,conesPlaying,coneBest;public double coneLast=Double.NaN;
    private long quiet;private boolean saved;private int downBtn=-1;

    public Games(File dir){this(dir,System.currentTimeMillis(),0);}
    /** A drive kept less than a minute ago (the app was killed or restarted mid-drive) goes on; an older one is finished. */
    public Games(File dir,long wall,long now){
        store=new GameStore(dir);lap.ghost=store.ghost(lap.id());
        SmoothCombo k=store.kept(now);
        if(k!=null){if(wall-k.wall<END_MS&&wall>=k.wall){drive=k;keptCells=k.cells;}else{lastBest=store.add(k,k.wall);last=k;store.drop();}}
    }
    private int keptCells;

    private static double val(Map<String,Double> m,String k){Double d=m.get(k);return d==null?Double.NaN:d;}
    /** Manual or not, as the car says ("trans":"MT"/"DCT"); the phone's own guess only when the line has none (Telemetry.profile
     *  took a DCT for MT after 2000 rpm in P, and the gate then opened on the hand brake in D). */
    public static boolean manual(String trans,boolean guess){return trans==null?guess:"MT".equals(trans);}
    /** One state line (the outlet's values by label). */
    public synchronized void feed(Map<String,Double> v,boolean manual,long now,long wall){
        lastAt=now;this.manual=manual;values=v;
        kmh=val(v,"차량 속도");sel=val(v,"변속 레버");gear=val(v,"EMS 기어");park=val(v,"주차 브레이크");rpm=val(v,"엔진 회전수");
        for(int i=0;i<4;i++){double p=val(v,PSI[i]);if(!Double.isNaN(p))psi[i]=p;}
        if(care==null&&rpm>0)care=new CarCare();
        if(care!=null)care.feed(now,rpm,kmh,oil(v),val(v,"엔진 부하"),val(v,"DCT 홀수단 클러치 온도"),val(v,"DCT 짝수단 클러치 온도"),val(v,"DPF 재생"));
        if(drive==null&&!(rpm>0))care=null;   // the engine stopped before the car moved: nothing to judge
        if(drive==null&&kmh>=SmoothCombo.MIN_KMH){drive=new SmoothCombo(now);keptCells=0;}
        if(drive==null)return;
        drive.feed(now,kmh,val(v,"횡가속"),val(v,"종가속"),val(v,"브레이크 압력"),val(v,"가속 페달"));
        if(drive.cells!=keptCells){keptCells=drive.cells;store.keep(drive,wall);}   // only when a cell ends
        if(rpm>0)quiet=0;else if(quiet==0)quiet=now;
        if(quiet>0&&now-quiet>=END_MS)finish(wall);
    }
    /** Nothing came for a minute: the drive ends (call now and then; the screen does). */
    public synchronized void tick(long now,long wall){if(drive!=null&&lastAt>0&&now-lastAt>=END_MS)finish(wall);}
    /** The ECU's oil temperature where the car sends it, else the sensor's (a 1.4 / 1.6 without one: none). */
    static double oil(Map<String,Double> v){double o=val(v,"유온 (ECU 후보)");return Double.isNaN(o)?val(v,"유온"):o;}
    private void finish(long wall){lastCare=care==null?null:care.result();care=null;lastBest=store.add(drive,wall,lastCare);store.drop();last=drive;drive=null;quiet=0;keptCells=0;}

    public boolean fresh(long now){return ParkGate.fresh(lastAt,now);}
    /** 0 km/h with fresh values: the 매끄러움 page takes touches. */
    public boolean still(long now){return ParkGate.still(lastAt,now,kmh);}
    /** P (6MT: park brake) and 0 km/h with fresh values: the lap game may run. */
    public boolean parked(long now){return ParkGate.open(lastAt,now,kmh,sel,gear,park,manual);}
    public boolean playing(){return lap.state==LapGame.COUNT||lap.state==LapGame.PLAY;}

    /** The lap page, each frame: plays dt seconds on, keeps a finished lap. True: the gate is shut, leave the page (a run in
     *  progress is thrown away, unrecorded). */
    public synchronized boolean lapFrame(long now,double dt){
        if(!parked(now)){
            if(playing()){lap.abort();say("움직임 · 기록 안 함",now);}else say("P · 정차 시만",now);
            return true;}
        lap.advance(dt);
        if(lap.state==LapGame.DONE&&!saved){saved=true;place=store.lap(lap.id(),lap.ms,lap.run());if(place==0)lap.ghost=lap.run();}
        return false;
    }
    /** A parked game's page each frame (dt seconds since the last): true when its gate is shut, leave the page. */
    public synchronized boolean frame(int game,long now,double dt){
        return game==LAP?lapFrame(now,dt):game==CONES?conesFrame(now):game==PIT?pitFrame(now,dt):game==PARK&&parkFrame(now,dt);
    }
    /** The 핏스톱 page each frame: as lapFrame. */
    public synchronized boolean pitFrame(long now,double dt){
        if(!parked(now)){if(pit.state==PitGame.PLAY){pit.state=PitGame.READY;say("움직임 · 기록 안 함",now);}else say("P · 정차 시만",now);return true;}
        pit.advance(dt);
        return false;
    }
    /** The 주차 page each frame: as lapFrame; the 3D car's lamps and doors follow the car, its wheel and speed the game. */
    public synchronized boolean parkFrame(long now,double dt){
        if(!parked(now)){if(parking.state==ParkGame.PLAY){parking.state=ParkGame.READY;say("움직임 · 기록 안 함",now);}else say("P · 정차 시만",now);dragX=Float.NaN;return true;}
        int was=parking.state;parking.advance(dt);
        if(was==ParkGame.PLAY&&parking.state==ParkGame.DONE)parkBest=store.score("park",parking.score,false);
        if(parking.state!=ParkGame.PLAY)dragX=Float.NaN;
        car.drive(values,fresh(now),parking.wheel(),parking.state==ParkGame.PLAY?parking.v:0,parking.state==ParkGame.PLAY&&Math.abs(parking.pedal)<.05,now);
        return false;
    }
    /** The 콘 피하기 page each frame: true when the gate is shut (the view drops the run; nothing recorded). */
    public synchronized boolean conesFrame(long now){
        if(parked(now))return false;
        say(conesPlaying?"움직임 · 기록 안 함":"P · 정차 시만",now);conesPlaying=false;coneWant=false;coneSteer=0;return true;
    }
    /** A run ended (the view saw GAME OVER): km driven. */
    public synchronized void conesOver(double km){coneLast=km;coneBest=store.score("cones",km,false);conesPlaying=false;}
    void say(String s,long now){notice=s;noticeAt=now;}
    /** The notice line while it lasts, else null. */
    public synchronized String notice(long now){return notice!=null&&now-noticeAt<NOTICE_MS?notice:null;}

    /** A touch on a game page (x, y under the bar; w its width). True: used or dropped (locked); false: the page's swipe. */
    public synchronized boolean touch(int game,int action,float x,float y,float w,long now){
        if(y<0)return false;   // the top bar (y is under it): its menu stays reachable, moving or mid-game (other pages' menus are too); a 콘 피하기 run took every touch as steering
        if(game==SMOOTH)return fresh(now)&&!still(now);   // nothing to press, locked only while the car's values say it moves: with none (at home, a replay, the engine off) it took every touch and the page could not be left (review 2 중대 1)
        if(!parked(now))return true;
        if(game==CONES){
            if(conesPlaying){coneSteer=action==UP||action==CANCEL?0:x<w/2?-1:1;return true;}
            int b=hit(x,y);if(action==DOWN){downBtn=b;return false;}
            if(action==UP&&b==B_CENTER&&downBtn==B_CENTER){downBtn=-1;coneWant=true;return true;}
            return false;}
        if(game==PARK){
            if(parking.state==ParkGame.PLAY){   // a drag from where the finger went down: sideways the wheel, up forward, down back
                if(action==DOWN){dragX=x;dragY=y;}
                if(action==UP||action==CANCEL||Float.isNaN(dragX)){dragX=Float.NaN;parking.steer=0;parking.pedal=0;return true;}
                float r=w*.18f;dragNowX=x;dragNowY=y;parking.steer=Math.max(-1,Math.min(1,(x-dragX)/r));parking.pedal=Math.max(-1,Math.min(1,(dragY-y)/r));return true;}
            int b=hit(x,y);if(action==DOWN){downBtn=b;return false;}
            if(action==UP&&b==B_CENTER&&downBtn==B_CENTER){downBtn=-1;parking.start();parkBest=false;return true;}
            return false;}
        if(game==PIT){
            if(pit.state==PitGame.PLAY){if(action==DOWN&&pit.tap()&&pit.state==PitGame.DONE)pitBest=store.score("pit",pit.t,true);return true;}
            int b=hit(x,y);if(action==DOWN){downBtn=b;return false;}
            if(action==UP&&b==B_CENTER&&downBtn==B_CENTER){downBtn=-1;pit.start(psi);pitBest=false;return true;}
            return false;}
        if(playing()){lap.steer=action==UP||action==CANCEL?0:x<w/2?-1:1;return true;}
        int b=hit(x,y);
        if(action==DOWN){downBtn=b;return false;}
        if(action!=UP||b<0||b!=downBtn)return false;
        downBtn=-1;
        if(b==B_CENTER){lap.start();saved=false;place=-1;}
        else{lap.select(lap.track+(b==B_LEFT?-1:1));lap.ghost=store.ghost(lap.id());place=-1;}
        return true;
    }
    private int hit(float x,float y){for(int i=0;i<btn.length;i++){float[] r=btn[i];if(r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3])return i;}return -1;}
}
