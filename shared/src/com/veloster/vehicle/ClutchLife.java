package com.veloster.vehicle;

/**
 * DCT 클러치 잔량 추이 (owner 12-10): the date, odometer and odd / even clutch life (Telemetry.DCT_LIFE_ODD / EVEN) kept as
 * one text value, a point a day at most and only when either side moved since the last point (one TCU step is 0.93 %); the
 * first value is the first point. "20261222 123456 77.8 86.1;" per point (km -1: no odometer then), the oldest dropped past MAX.
 * The car keeps it in 정비's store (KEY, out of the settings backup like the other 정비 records), the phone in its prefs
 * from the values the car sends. A rise of JUMP or more between two points reads as a clutch replaced. No Android.
 */
public final class ClutchLife {
    private ClutchLife(){}
    /** _2 since 12-22: the points under the first key are candidate E's (12-10), never read again, also when a backup brings them back. */
    public static final String KEY="maint_clutch_life_2";
    /** ponytail: 500 points is decades of 1 % steps; past it the oldest go. */
    static final int MAX=500;
    public static final int JUMP=10;
    /** Under one step of the TCU's figure (100 / 108 %), over the rounding. */
    static final float STEP=0.5f;

    /** A parsed log, oldest first. */
    public static final class Log {
        public final int n;public final int[] day,km;public final float[] odd,even;
        Log(int n){this.n=n;day=new int[n];km=new int[n];odd=new float[n];even=new float[n];}
        /** Point i is higher than the one before by JUMP or more on either side: the clutch (or the TCU) was replaced. */
        public boolean replaced(int i){return i>0&&i<n&&(odd[i]-odd[i-1]>=JUMP||even[i]-even[i-1]>=JUMP);}
    }
    public static final Log EMPTY=new Log(0);

    public static Log parse(String s){
        if(s==null||s.length()==0)return EMPTY;
        String[] pts=s.split(";");Log l=new Log(pts.length);int n=0;
        for(String p:pts){String[] f=p.trim().split(" ");if(f.length!=4)continue;
            try{l.day[n]=Integer.parseInt(f[0]);l.km[n]=Integer.parseInt(f[1]);l.odd[n]=Float.parseFloat(f[2]);l.even[n]=Float.parseFloat(f[3]);if(!ok(l.odd[n])||!ok(l.even[n]))continue;n++;}
            catch(NumberFormatException e){/* a broken point is skipped */}}
        if(n==l.n)return l;
        Log o=new Log(n);System.arraycopy(l.day,0,o.day,0,n);System.arraycopy(l.km,0,o.km,0,n);System.arraycopy(l.odd,0,o.odd,0,n);System.arraycopy(l.even,0,o.even,0,n);return o;
    }

    private static boolean ok(float v){return !Float.isNaN(v)&&v>=0&&v<=100;}

    /** Remembers the last point so a tick only compares numbers; the stored text is read once and on a new point. */
    public static final class Recorder {
        private boolean loaded;private int day=-1;private float odd,even;
        /** The log with today's point added, or null when none is due: both sides 0..100, and the first point, or a later
         *  day with a side STEP or more away from the last point. stored: the log as kept now. */
        public String feed(String stored,int today,float km,float o,float e){
            if(!ok(o)||!ok(e))return null;
            float oi=Math.round(o*10)/10f,ei=Math.round(e*10)/10f;   // as a scanner shows it
            if(!loaded){loaded=true;Log l=parse(stored);if(l.n>0){day=l.day[l.n-1];odd=l.odd[l.n-1];even=l.even[l.n-1];}}
            if(day>=0&&(today<=day||Math.abs(oi-odd)<STEP&&Math.abs(ei-even)<STEP))return null;
            String s=stored==null?"":stored;
            int cut=0,count=0;for(int i=0;i<s.length();i++)if(s.charAt(i)==';')count++;
            for(;count>=MAX;count--)cut=s.indexOf(';',cut)+1;
            day=today;odd=oi;even=ei;
            return s.substring(cut)+today+" "+(Float.isNaN(km)||km<=0?-1:Math.round(km))+" "+oi+" "+ei+";";
        }
    }
}
