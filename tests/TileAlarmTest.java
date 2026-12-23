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
    /** ms of state lines (12 a second) with this page shown: the beeps. */
    static int run(Pages.Page shown,long ms){int n=0;for(long end=now+ms;now<end;now+=80)if(al.step(pages,shown,v,now))n++;return n;}
    public static void main(String[] a){
        // 한 번: as before
        set(true,false);check(run(one,5000)==0,"normal: silent");v.put(C,111.0);check(run(one,10000)==1,"한 번: one beep");check(!al.ringing(cool,now)&&!al.mute(now),"한 번: nothing to silence");
        v.put(C,109.0);run(one,3000);v.put(C,110.0);check(run(one,3000)==1,"한 번: again after normal, as before");
        set(false,false);v.put(C,120.0);check(run(one,9000)==0,"끔: silent");
        // 계속
        set(true,true);v.put(C,111.0);int n=run(one,10000);check(n>=9&&n<=10,"계속: every second "+n);check(al.ringing(cool,now)&&!al.ringing(oil,now),"the tile it is for");
        v.put(C,109.0);n=run(one,3000);check(n>=2,"just under the limit: still over "+n);
        v.put(C,106.9);check(run(one,5000)==0&&!al.ringing(cool,now),"back to normal: stops at once");
        v.put(C,109.0);check(run(one,3000)==0,"not up to the limit: silent");
        int starts=0;for(int i=0;i<40;i++){v.put(C,i%2==0?110.2:109.6);boolean was=al.ringing(cool,now);run(one,240);if(!was&&al.ringing(cool,now))starts++;}check(starts==1,"around the limit: one start "+starts);
        // several at once: one sound
        v.put(O,140.0);n=run(one,10000);check(n>=9&&n<=10,"two tiles, one sound "+n);
        // the tap: this excess only; another tile sounds
        v.put(O,90.0);run(one,500);check(al.mute(now)&&!al.ringing(cool,now)&&!al.mute(now),"a tap silences, the next one is the page's");v.put(C,115.0);check(run(one,9000)==0,"silent while still over");
        v.put(C,109.0);run(one,1000);v.put(C,112.0);check(run(one,3000)==0,"not back to normal: the same excess");
        check(run(two,2000)==0&&run(one,3000)==0,"turned away and back: still silent");
        v.put(O,131.0);check(run(one,3000)>=2&&al.ringing(oil,now)&&!al.ringing(cool,now),"another tile over: it sounds");v.put(O,90.0);
        v.put(C,90.0);run(one,500);v.put(C,111.0);check(run(one,3000)>=2,"normal, then over again: sounds again");
        // what has to stop it: another page, ☷ · 설정 · 칸 편집 · 뒤로 · 화면 꺼짐 · 경고음 끔 (all: no page shown)
        check(run(two,5000)==0,"another page: silent");check(run(one,2000)>=1,"back on it: sounds");check(run(null,5000)==0&&!al.ringing(cool,now),"nothing shown: silent");
        // "—", then back within a minute (muted stays), and after a long while (a new drive)
        run(one,1000);al.mute(now);v.remove(C);check(run(one,5000)==0,"—: silent");v.put(C,Double.NaN);check(run(one,1000)==0,"no number: silent");v.put(C,111.0);check(run(one,2000)==0,"back soon: the same excess, still silent");
        v.remove(C);run(one,61000);v.put(C,111.0);check(run(one,2000)>=1,"after a minute away: a new start");
        // the link gone: no line, no step, so no beep; the tile does not say it rings either, and a tap is the page's
        long t=now;check(al.ringing(cool,t)&&!al.ringing(cool,t+TileAlarm.STALE)&&!al.mute(t+TileAlarm.STALE),"no line for 2 s: not ringing");
        // a replay starts or ends, an edit
        al.clear();check(!al.ringing(cool,now),"cleared");v.put(C,90.0);check(run(one,3000)==0,"after a replay: the car's normal value");
        // 한 번 on another page: not heard there, heard once on turning to it (the same rule as 계속)
        set(true,false);v.put(C,111.0);check(run(two,5000)==0,"한 번: another page is silent");check(run(one,5000)==1,"한 번: told on its page");check(run(two,2000)==0&&run(one,3000)==0,"한 번: once");
        // under a low limit
        set(true,true);cool.hi=Double.NaN;cool.lo=60;v.put(C,59.0);check(run(one,3000)>=2,"under the low mark");v.put(C,61.0);check(run(one,2000)>=1,"just above: still");v.put(C,63.1);check(run(one,2000)==0,"well above: stops");
        // saved pages: an old one stays 한 번, 끔 stays 끔, 계속 is kept (its twin for the other shape too)
        set(true,true);cool.w=oil.w=2;cool.h=oil.h=2;cool.loop=false;oil.name="기름";String s=pages.toJson();check(s.contains("\"loop\":true"),s);
        Pages back=Pages.parse(s.replace(",\"loop\":true","")) ;boolean any=false;for(Pages.Page p:back.of(false))for(Pages.Tile x:p.tiles){any=true;check(!x.loop&&x.sound,"a layout saved before: 한 번");}check(any,"the tiles are there");
        int loops=0;for(Pages.Page p:Pages.parse(s).of(false))for(Pages.Tile x:p.tiles)if(x.loop){loops++;check(x.key.equals(O)&&x.sound,"계속 on its tile");}check(loops==1,"계속 kept: "+loops);
        check(Pages.twin(one,true).tiles.get(1).loop,"the other shape's copy");
        System.out.println("TileAlarmTest OK");
    }
}
