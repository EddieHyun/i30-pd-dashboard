package com.i30pd.seconddisplay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 칸 경고음 (owner 12-23): when the tiles' limits sound, apart from the sound itself (MainActivity.warnings starts the tone when
 *  step says so; TileAlarmTest runs it on a made-up clock). 끔 · 한 번 (once as it goes over) · 계속 (every GAP while over).
 *  <p>step runs on a state line and nowhere else, so no line (link gone, ignition off, a stopped replay) means no sound: there is
 *  no timer to leave running. Every page in use sounds, whatever is shown (owner 12-23: another page, ☷, another app, the screen
 *  off); a page off or removed does not, and nothing does while on is false (설정 or 칸 편집 in front, a replay, 경고음 off).
 *  What is over is followed by value and limits and not by tile, so the same tile on two pages or in both shapes is one, and a
 *  silenced one stays silent across a page turn or a turned phone. sounding names it where its tile is not in sight. */
final class TileAlarm {
    /** ms from one beep to the next: 계속's, and the least between two 한 번. */
    static final long GAP=1000,ONCE_GAP=2000;
    /** A value away this long is a new start (the next drive), shorter a hiccup of the same excess; no line this long: not ringing. */
    static final long KEEP=60000,STALE=2000;
    /** How long a 한 번 is named after its beep. */
    static final long TOLD=10000;
    private static final class S{int told,over;boolean muted,live;long seen,at=-1,toldAt=NEVER;Pages.Tile tile;}
    private static final long NEVER=Long.MIN_VALUE/2;
    private final Map<String,S> all=new java.util.TreeMap<String,S>();private final Set<String> ring=new HashSet<String>();
    private long last=Long.MIN_VALUE/2,stepAt=Long.MIN_VALUE/2,turn;private boolean started;

    private static boolean limits(Pages.Tile t){return !t.key.isEmpty()&&!(Double.isNaN(t.hi)&&Double.isNaN(t.lo));}
    private static String key(Pages.Tile t){return t.key+"|"+t.hi+"|"+t.lo;}
    /** Back to normal: past the limit by 2 % of the value's usual range (a coolant limit of 110: under 107), so a value on the
     *  edge does not start and stop it. */
    static boolean back(Pages.Tile t,double d,int over){
        double[] r=Pages.range(t.key);double m=(r[1]-r[0])*0.02;if(!Double.isNaN(t.hi)&&!Double.isNaN(t.lo))m=Math.min(m,Math.max(0,t.hi-t.lo)/4);
        return over>0?d<t.hi-m:d>t.lo+m;}
    /** One state line's values, the phone held port or not. True: beep now (one sound for every tile over). A value with limits
     *  in both shapes goes by the shape held: the other one's (they are edited apart) do not sound a second time. */
    synchronized boolean step(Pages pages,boolean port,boolean on,Map<String,Double> v,long now){
        boolean was=!ring.isEmpty()&&now-stepAt<STALE,once=false;turn++;stepAt=now;ring.clear();
        List<Pages.Tile> l=new ArrayList<Pages.Tile>();Set<String> here=new HashSet<String>();
        for(Pages.Page p:pages.of(port))if(p.type==Pages.FREE&&!p.off)for(Pages.Tile t:p.tiles){l.add(t);if(limits(t))here.add(t.key);}
        for(Pages.Page p:pages.of(!port))if(p.type==Pages.FREE&&!p.off)for(Pages.Tile t:p.tiles)if(!here.contains(t.key))l.add(t);
        follow(l,v,now);
        if(!on)for(S s:all.values())s.toldAt=NEVER;
        else for(Pages.Tile t:l)if(t.sound&&limits(t)){S s=all.get(key(t));int w=t.warn(v.get(t.key));
            if(t.loop){if(s.live&&s.over!=0&&!s.muted){ring.add(key(t));s.tile=t;}}
            else if(w!=0&&s.told!=w){s.told=w;s.toldAt=now;s.tile=t;once=true;}}
        started=!ring.isEmpty()&&!was;
        if(ring.isEmpty()?!once||now-last<=ONCE_GAP:now-last<GAP)return false;
        last=now;return true;
    }
    private void follow(List<Pages.Tile> l,Map<String,Double> v,long now){
        for(Pages.Tile t:l)if(limits(t)){String k=key(t);S s=all.get(k);if(s==null)all.put(k,s=new S());if(s.at==turn)continue;s.at=turn;
            Double d=v.get(t.key);int w=t.warn(d);if(w==0){s.told=0;s.toldAt=NEVER;}
            s.live=d!=null&&!d.isNaN();if(!s.live){s.toldAt=NEVER;continue;}   // "—": silent, still the same excess if it comes back soon
            if(now-s.seen>KEEP){s.over=0;s.muted=false;}s.seen=now;
            if(w!=0){if(w!=s.over){s.over=w;s.muted=false;}}
            else if(s.over!=0&&back(t,d,s.over)){s.over=0;s.muted=false;}}
    }
    /** The last step began a 계속: the hint shows. */
    synchronized boolean started(){return started;}
    /** A tap, 조용히: what rings is silent until it was back to normal, and nothing is named any more. */
    synchronized void mute(){for(S s:all.values())s.toldAt=NEVER;for(String k:ring)all.get(k).muted=true;ring.clear();}
    synchronized boolean rings(long now){return now-stepAt<STALE&&!ring.isEmpty();}
    /** A tile of this page is why it sounds: a tap on the page silences it. */
    synchronized boolean rings(Pages.Page p,long now){if(p.type==Pages.FREE)for(Pages.Tile t:p.tiles)if(ringing(t,now))return true;return false;}
    /** What to name: the tiles that ring, or beeped once within TOLD, apart from those on the page in sight (null: none is). */
    synchronized List<Pages.Tile> sounding(Pages.Page shown,long now){
        List<Pages.Tile> l=new ArrayList<Pages.Tile>();if(now-stepAt>=STALE)return l;Set<String> seen=new HashSet<String>();
        if(shown!=null&&shown.type==Pages.FREE)for(Pages.Tile t:shown.tiles)seen.add(key(t));
        for(Map.Entry<String,S> e:all.entrySet())if((ring.contains(e.getKey())||now-e.getValue().toldAt<TOLD)&&!seen.contains(e.getKey()))l.add(e.getValue().tile);
        return l;}
    /** This tile is why it sounds. */
    synchronized boolean ringing(Pages.Tile t,long now){return t.loop&&t.sound&&now-stepAt<STALE&&!ring.isEmpty()&&ring.contains(key(t));}
    /** A replay starts or ends, a tile was edited: all from the start. */
    synchronized void clear(){all.clear();ring.clear();started=false;}
}
