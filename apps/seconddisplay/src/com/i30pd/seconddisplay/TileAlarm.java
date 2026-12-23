package com.i30pd.seconddisplay;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 칸 경고음 (owner 12-23): when the tiles' limits sound, apart from the sound itself (MainActivity.warnings starts the tone when
 *  step says so; TileAlarmTest runs it on a made-up clock). 끔 · 한 번 (once as it goes over) · 계속 (every GAP while over).
 *  <p>step runs on a state line and nowhere else, so no line (link gone, ignition off, a stopped replay) means no sound: there is
 *  no timer to leave running. Only the page shown sounds (null: none is — another page, ☷ or 설정 over it, the app behind, the
 *  screen off, 칸 편집, 경고음 off, a paused replay). What is over is followed on every page all the same, by value and limits
 *  and not by tile, so a silenced one stays silent across a page turn or a turned phone. */
final class TileAlarm {
    /** ms from one beep to the next: 계속's, and the least between two 한 번. */
    static final long GAP=1000,ONCE_GAP=2000;
    /** A value away this long is a new start (the next drive), shorter a hiccup of the same excess; no line this long: not ringing. */
    static final long KEEP=60000,STALE=2000;
    private static final class S{int told,over;boolean muted,live;long seen,at=-1;}
    private final Map<String,S> all=new HashMap<String,S>();private final Set<String> ring=new HashSet<String>();
    private long last=Long.MIN_VALUE/2,stepAt=Long.MIN_VALUE/2,turn;private boolean started;

    private static boolean limits(Pages.Tile t){return !t.key.isEmpty()&&!(Double.isNaN(t.hi)&&Double.isNaN(t.lo));}
    private static String key(Pages.Tile t){return t.key+"|"+t.hi+"|"+t.lo;}
    /** Back to normal: past the limit by 2 % of the value's usual range (a coolant limit of 110: under 107), so a value on the
     *  edge does not start and stop it. */
    static boolean back(Pages.Tile t,double d,int over){
        double[] r=Pages.range(t.key);double m=(r[1]-r[0])*0.02;if(!Double.isNaN(t.hi)&&!Double.isNaN(t.lo))m=Math.min(m,Math.max(0,t.hi-t.lo)/4);
        return over>0?d<t.hi-m:d>t.lo+m;}
    /** One state line's values. True: beep now (one sound for every tile over). */
    synchronized boolean step(Pages pages,Pages.Page shown,Map<String,Double> v,long now){
        boolean was=!ring.isEmpty()&&now-stepAt<STALE,once=false;turn++;stepAt=now;ring.clear();
        for(int set=0;set<2;set++)for(Pages.Page p:pages.of(set==1))if(p.type==Pages.FREE)follow(p.tiles,v,now);
        if(shown!=null&&shown.type==Pages.FREE){follow(shown.tiles,v,now);
            for(Pages.Tile t:shown.tiles)if(t.sound&&limits(t)){S s=all.get(key(t));int w=t.warn(v.get(t.key));
                if(t.loop){if(s.live&&s.over!=0&&!s.muted)ring.add(key(t));}
                else if(w!=0&&s.told!=w){s.told=w;once=true;}}}
        started=!ring.isEmpty()&&!was;
        if(ring.isEmpty()?!once||now-last<=ONCE_GAP:now-last<GAP)return false;
        last=now;return true;
    }
    private void follow(List<Pages.Tile> l,Map<String,Double> v,long now){
        for(Pages.Tile t:l)if(limits(t)){String k=key(t);S s=all.get(k);if(s==null)all.put(k,s=new S());if(s.at==turn)continue;s.at=turn;
            Double d=v.get(t.key);int w=t.warn(d);if(w==0)s.told=0;
            s.live=d!=null&&!d.isNaN();if(!s.live)continue;   // "—": silent, still the same excess if it comes back soon
            if(now-s.seen>KEEP){s.over=0;s.muted=false;}s.seen=now;
            if(w!=0){if(w!=s.over){s.over=w;s.muted=false;}}
            else if(s.over!=0&&back(t,d,s.over)){s.over=0;s.muted=false;}}
    }
    /** The last step began a 계속: the hint shows. */
    synchronized boolean started(){return started;}
    /** A tap: what rings is silent until it was back to normal. False when nothing rings (the tap is the page's). */
    synchronized boolean mute(long now){
        if(ring.isEmpty()||now-stepAt>=STALE)return false;
        for(String k:ring)all.get(k).muted=true;ring.clear();return true;}
    /** This tile is why it sounds. */
    synchronized boolean ringing(Pages.Tile t,long now){return t.loop&&t.sound&&now-stepAt<STALE&&!ring.isEmpty()&&ring.contains(key(t));}
    /** A replay starts or ends, a tile was edited: all from the start. */
    synchronized void clear(){all.clear();ring.clear();started=false;}
}
