package com.veloster.vehicle;

import java.util.ArrayList;
import java.util.List;

/**
 * 랩 기록 (idea from upstream reikop/veloster-n-dashboard LapLog, 2026-12): a circuit's laps kept across drives, as text in
 * 기록실's store (Records.raw: the app's SharedPreferences, which writes a new file beside the old one, so a power cut
 * leaves one of the two whole). One lap an entry, newest first: "time,ms,S1,S2,S3,km/h,way;...", a sector -1 when it was not
 * measured. Whatever does not read as a lap is skipped, so a damaged store loses laps, never the screen. The best
 * lap's own course (metres, ms at each fix) is kept beside it, for the live gap after a restart. No Android: host-tested.
 */
final class LapLog {
    static final int KEEP=30;
    static final long MAX_MS=3600000;
    static final class Lap{
        final long at;final int ms,top;final int[] s;final boolean reverse;
        Lap(long at,long ms,long[] s,float top,boolean reverse){this.at=at;this.ms=(int)ms;this.s=new int[]{(int)s[0],(int)s[1],(int)s[2]};
            this.top=Float.isNaN(top)?-1:Math.round(top);this.reverse=reverse;}
    }
    private LapLog(){}
    /** ponytail: S1 · S2 mean the lines CircuitTrack has today; if a circuit's lines move, give it a new key. */
    static String key(String circuit){return "laps_"+circuit;}
    static String courseKey(String circuit,boolean reverse){return "lapbest_"+circuit+(reverse?"_r":"");}

    static ArrayList<Lap> parse(String list){
        ArrayList<Lap> r=new ArrayList<Lap>();
        if(list!=null)for(String e:list.split(";")){Lap l=lap(e);if(l!=null&&r.size()<KEEP*2)r.add(l);}
        return r;
    }
    private static Lap lap(String e){
        String[] f=e.split(",");if(f.length!=7)return null;
        try{
            long at=Long.parseLong(f[0]),ms=Long.parseLong(f[1]);long[] s={Long.parseLong(f[2]),Long.parseLong(f[3]),Long.parseLong(f[4])};
            int top=Integer.parseInt(f[5]);
            if(at<0||ms<CircuitLap.MIN_LAP_MS||ms>MAX_MS||top<-1||top>500||!f[6].equals("0")&&!f[6].equals("1"))return null;
            for(long x:s)if(x!=-1&&(x<=0||x>=ms))return null;
            if(s[0]>0&&s[1]>0&&s[2]>0&&s[0]+s[1]+s[2]!=ms)return null;
            return new Lap(at,ms,s,top<0?Float.NaN:top,f[6].equals("1"));
        }catch(NumberFormatException x){return null;}
    }
    static String text(List<Lap> laps){
        StringBuilder b=new StringBuilder();
        for(Lap l:laps)b.append(b.length()==0?"":";").append(l.at).append(',').append(l.ms).append(',').append(l.s[0]).append(',').append(l.s[1]).append(',').append(l.s[2])
            .append(',').append(l.top).append(',').append(l.reverse?1:0);
        return b.toString();
    }
    /** The lap in front; past KEEP the oldest goes that holds neither a best lap nor a best sector of its way round. */
    static void add(List<Lap> laps,Lap l){
        laps.add(0,l);
        for(int i=laps.size()-1;i>0&&laps.size()>KEEP;i--)if(!holds(laps,laps.get(i)))laps.remove(i);
    }
    private static boolean holds(List<Lap> laps,Lap l){
        if(best(laps,l.reverse)==l)return true;
        for(int k=0;k<3;k++)if(sector(laps,l.reverse,k)==l)return true;
        return false;
    }
    /** The best lap driven that way round, null for none; the older of two equal ones. */
    static Lap best(List<Lap> laps,boolean reverse){Lap b=null;for(Lap l:laps)if(l.reverse==reverse&&(b==null||l.ms<=b.ms))b=l;return b;}
    /** The lap with the best sector k (0-2). */
    static Lap sector(List<Lap> laps,boolean reverse,int k){Lap b=null;for(Lap l:laps)if(l.reverse==reverse&&l.s[k]>0&&(b==null||l.s[k]<=b.s[k]))b=l;return b;}
    /** The lap time of the best sectors added up, -1 until each has been measured. */
    static long sum(long[] best){return best[0]>0&&best[1]>0&&best[2]>0?best[0]+best[1]+best[2]:-1;}

    /** The best lap's course: "dm:ms,..." from 0:0 to the lap's end. */
    static String course(double[] s,long[] t){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length;i++)b.append(i==0?"":",").append(Math.round(s[i]*10)).append(':').append(t[i]);
        return b.toString();
    }
    /** The course back into s and t (each made here: {double[],long[]}), null unless it is whole: from 0 to the track's length and the lap's time, never back. */
    static Object[] course(String c,double length,long ms){
        if(c==null||c.length()==0)return null;
        String[] e=c.split(",");double[] s=new double[e.length];long[] t=new long[e.length];
        try{for(int i=0;i<e.length;i++){int k=e[i].indexOf(':');if(k<0)return null;
            s[i]=Long.parseLong(e[i].substring(0,k))/10.0;t[i]=Long.parseLong(e[i].substring(k+1));
            if(i>0&&(s[i]<s[i-1]||t[i]<t[i-1]))return null;}
        }catch(NumberFormatException x){return null;}
        int n=e.length-1;
        return n<2||s[0]!=0||t[0]!=0||t[n]!=ms||Math.abs(s[n]-length)>1?null:new Object[]{s,t};
    }
}
