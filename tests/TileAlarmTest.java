package com.i30pd.seconddisplay;

import java.util.HashMap;
import java.util.Map;

/** 칸 경고음 (owner 12-23): when it beeps, on a made-up clock and with no sound: 끔 · 한 번 · 계속, the way back, the tap, everything
 *  that has to stop it, one beep for many tiles, and saved pages as they were. */
public final class TileAlarmTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final String C="냉각수 온도",O="유온";
    static Pages pages;static Pages.Page one,two;static Pages.Tile cool,oil;static TileAlarm al;static long now;static Map<String,Double> v=new HashMap<String,Double>();
    static Pages.Tile tile(Pages.Page p,String key,double hi,boolean sound,boolean loop,int x){Pages.Tile t=new Pages.Tile();t.key=key;t.hi=hi;t.sound=sound;t.loop=loop;t.x=x;p.tiles.add(t);return t;}
    static void set(boolean sound,boolean loop){
        pages=Pages.defaults();one=new Pages.Page();one.type=Pages.FREE;two=new Pages.Page();two.type=Pages.FREE;
        cool=tile(one,C,110,sound,loop,0);oil=tile(one,O,130,sound,loop,3);tile(two,O,130,true,false,0);
        pages.of(false).add(one);pages.of(false).add(two);al=new TileAlarm();v.clear();v.put(C,90.0);v.put(O,90.0);now=1000000;}
    static boolean on=true,port;
    /** ms of state lines (12 a second): the beeps. */
    static int run(long ms){int n=0;for(long end=now+ms;now<end;now+=80)if(al.step(pages,port,on,v,now))n++;return n;}
    static boolean mute(){boolean b=al.rings(now);al.mute();return b;}
    static String named(Pages.Page shown){StringBuilder b=new StringBuilder();for(Pages.Tile t:al.sounding(shown,now))b.append(t.key).append(' ');return b.toString().trim();}
    public static void main(String[] a){
        // 한 번: as before
        set(true,false);check(run(5000)==0,"normal: silent");v.put(C,111.0);check(run(10000)==1,"한 번: one beep");check(!al.ringing(cool,now)&&!mute(),"한 번: nothing to silence");
        v.put(C,109.0);run(3000);v.put(C,110.0);check(run(3000)==1,"한 번: again after normal, as before");
        set(false,false);v.put(C,120.0);check(run(9000)==0,"끔: silent");
        // 계속
        set(true,true);v.put(C,111.0);int n=run(10000);check(n>=9&&n<=10,"계속: every second "+n);check(al.ringing(cool,now)&&!al.ringing(oil,now),"the tile it is for");
        v.put(C,109.0);n=run(3000);check(n>=2,"just under the limit: still over "+n);
        v.put(C,106.9);check(run(5000)==0&&!al.ringing(cool,now),"back to normal: stops at once");
        v.put(C,109.0);check(run(3000)==0,"not up to the limit: silent");
        int starts=0;for(int i=0;i<40;i++){v.put(C,i%2==0?110.2:109.6);boolean was=al.ringing(cool,now);run(240);if(!was&&al.ringing(cool,now))starts++;}check(starts==1,"around the limit: one start "+starts);
        // several at once: one sound
        v.put(O,140.0);n=run(10000);check(n>=9&&n<=10,"two tiles, one sound "+n);
        // the tap: this excess only; another tile sounds
        v.put(O,90.0);run(500);check(mute()&&!al.ringing(cool,now)&&!mute(),"a tap silences, the next one is the page's");v.put(C,115.0);check(run(9000)==0,"silent while still over");
        v.put(C,109.0);run(1000);v.put(C,112.0);check(run(3000)==0,"not back to normal: the same excess");
        check(named(two).isEmpty()&&run(5000)==0,"silent on every page, and not named");
        v.put(O,131.0);check(run(3000)>=2&&al.ringing(oil,now)&&!al.ringing(cool,now),"another tile over: it sounds");v.put(O,90.0);
        v.put(C,90.0);run(500);v.put(C,111.0);check(run(3000)>=2,"normal, then over again: sounds again");
        // 항상 (owner 12-23): the page shown does not matter; its tile not in sight, it is named
        check(al.rings(one,now)&&!al.rings(two,now)&&named(one).isEmpty()&&named(two).equals(C)&&named(null).equals(C),"named where its tile is not: "+named(two));
        // what has to stop it: 설정 · 칸 편집 in front, a replay, 경고음 끔 (all: on false)
        on=false;check(run(5000)==0&&!al.ringing(cool,now)&&named(null).isEmpty(),"off: silent, not named");on=true;check(run(2000)>=1,"on again: sounds");
        // a page off or removed is silent; on again it sounds
        one.off=true;check(run(3000)==0&&named(null).isEmpty(),"a page off");one.off=false;check(run(2000)>=1,"on again");
        pages.of(false).remove(one);check(run(3000)==0,"a page removed");pages.of(false).add(one);
        // both shapes: one sound, silenced in both; the held shape's own limit goes; a tile of the other shape alone sounds too
        Pages.Page up=Pages.twin(one,true);pages.of(true).add(up);n=run(10000);check(n>=9&&n<=10&&named(null).equals(C),"in both shapes: one sound "+n);
        mute();port=true;check(run(3000)==0,"turned: still silent");v.put(C,90.0);run(500);
        up.tiles.get(0).hi=100;v.put(C,105.0);check(run(3000)>=2,"held upright: its own limit");port=false;run(500);check(run(3000)==0,"held flat: the other limit does not sound");
        up.tiles.get(0).sound=false;up.tiles.get(0).hi=110;v.put(C,111.0);port=true;check(run(3000)==0,"끔 in the shape held");
        up.tiles.remove(0);check(run(3000)>=2,"only in the other shape: sounds");port=false;pages.of(true).remove(up);
        // "—", then back within a minute (muted stays), and after a long while (a new drive)
        run(1000);mute();v.remove(C);check(run(5000)==0,"—: silent");v.put(C,Double.NaN);check(run(1000)==0,"no number: silent");v.put(C,111.0);check(run(2000)==0,"back soon: the same excess, still silent");
        v.remove(C);run(61000);v.put(C,111.0);check(run(2000)>=1,"after a minute away: a new start");
        // the link gone: no line, no step, so no beep; the tile does not say it rings either, and a tap is the page's
        long t=now;check(al.ringing(cool,t)&&!al.ringing(cool,t+TileAlarm.STALE)&&!al.rings(t+TileAlarm.STALE)&&!al.rings(one,t+TileAlarm.STALE)&&al.sounding(null,t+TileAlarm.STALE).isEmpty(),"no line for 2 s: not ringing, nothing named");
        // a replay starts or ends, an edit
        al.clear();check(!al.ringing(cool,now),"cleared");v.put(C,90.0);check(run(3000)==0,"after a replay: the car's normal value");
        // 한 번: once wherever, named for TOLD or until normal; held back while on is false
        set(true,false);v.put(C,111.0);check(run(5000)==1&&named(two).equals(C)&&!al.rings(now),"한 번: once, named "+named(two));check(run(6000)==0&&named(two).isEmpty(),"한 번: the name goes");
        set(true,false);v.put(C,111.0);run(500);v.put(C,90.0);run(500);check(named(null).isEmpty(),"한 번: normal, not named");
        set(true,false);on=false;v.put(C,111.0);check(run(3000)==0,"한 번: while editing");on=true;check(run(3000)==1,"한 번: after it");al.mute();check(named(null).isEmpty(),"한 번: closed");
        // two values at once: both named
        set(true,true);v.put(C,111.0);v.put(O,131.0);run(3000);check(named(null).contains(C)&&named(null).contains(O),named(null));
        // under a low limit
        set(true,true);cool.hi=Double.NaN;cool.lo=60;v.put(C,59.0);check(run(3000)>=2,"under the low mark");v.put(C,61.0);check(run(2000)>=1,"just above: still");v.put(C,63.1);check(run(2000)==0,"well above: stops");
        // saved pages: an old one stays 한 번, 끔 stays 끔, 계속 is kept (its twin for the other shape too)
        set(true,true);cool.w=oil.w=2;cool.h=oil.h=2;cool.loop=false;oil.name="기름";String s=pages.toJson();check(s.contains("\"loop\":true"),s);
        Pages back=Pages.parse(s.replace(",\"loop\":true","")) ;boolean any=false;for(Pages.Page p:back.of(false))for(Pages.Tile x:p.tiles){any=true;check(!x.loop&&x.sound,"a layout saved before: 한 번");}check(any,"the tiles are there");
        int loops=0;for(Pages.Page p:Pages.parse(s).of(false))for(Pages.Tile x:p.tiles)if(x.loop){loops++;check(x.key.equals(O)&&x.sound,"계속 on its tile");}check(loops==1,"계속 kept: "+loops);
        check(Pages.twin(one,true).tiles.get(1).loop,"the other shape's copy");
        System.out.println("TileAlarmTest OK");
    }
}
