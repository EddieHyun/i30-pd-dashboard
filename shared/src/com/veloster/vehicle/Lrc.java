package com.veloster.vehicle;

/** Time-synced lyrics (LRC: "[mm:ss.xx] line", several stamps on a line allowed, [ar:]-style tags and plain lines skipped),
 *  from the phone (LRCLIB's syncedLyrics). Lines sorted by time; an empty line is a gap (instrumental). Plain Java: host-tested. */
public final class Lrc {
    public static final int MAX_LINES=400,MAX_CHARS=200;
    public final long[] at;public final String[] line;
    /** Lyrics without times (owner 12-11: LRCLIB's plainLyrics when no synced upload is this track's length): the lines spread
     *  evenly over the track, and a tap on the lyrics steps them by hand (shift, kept per track: a new track is a new Lrc). */
    public final boolean plain;private volatile int shift;
    private Lrc(long[] at,String[] line){this(at,line,false);}
    private Lrc(long[] at,String[] line,boolean plain){this.at=at;this.line=line;this.plain=plain;}
    /** The phone's plain lyrics: "#plain <track ms>", a line break, then the lines (ArtFind.plainLrc). */
    public static final String PLAIN="#plain ";
    public static String plainText(String lines,long trackMs){return PLAIN+trackMs+"\n"+lines;}
    private static Lrc parsePlain(String text){
        int nl=text.indexOf('\n');if(nl<0)return null;long ms;
        try{ms=Long.parseLong(text.substring(PLAIN.length(),nl).trim());}catch(NumberFormatException e){return null;}
        java.util.List<String> ls=new java.util.ArrayList<String>();
        for(String raw:text.substring(nl+1).split("\r?\n")){String x=raw.trim();if(x.isEmpty()||ls.size()>=MAX_LINES)continue;ls.add(x.length()>MAX_CHARS?x.substring(0,MAX_CHARS):x);}
        if(ls.size()<3)return null;
        long[] at=new long[ls.size()];for(int i=0;i<at.length;i++)at[i]=ms>0?ms*i/at.length:4000L*i;   // ponytail: even spread, no intro
        return new Lrc(at,ls.toArray(new String[0]),true);
    }
    /** The phone looked it up and LRCLIB has none (cmd nolyr): kept like lyrics, shown as 가사 없음 (MediaState.Snapshot.noLyrics). */
    public static final Lrc NONE=new Lrc(new long[0],new String[0]);

    /** Null when the text has fewer than 3 timed lines (not synced lyrics). */
    public static Lrc parse(String text){
        if(text==null)return null;
        if(text.startsWith(PLAIN))return parsePlain(text);
        java.util.List<long[]> times=new java.util.ArrayList<long[]>();java.util.List<String> lines=new java.util.ArrayList<String>();
        for(String raw:text.split("\r?\n")){
            String s=raw.trim();java.util.List<Long> stamps=new java.util.ArrayList<Long>();
            while(s.startsWith("[")){int e=s.indexOf(']');if(e<0)break;long t=stamp(s.substring(1,e));if(t<0)break;stamps.add(t);s=s.substring(e+1);}
            if(stamps.isEmpty())continue;
            s=s.trim();if(s.length()>MAX_CHARS)s=s.substring(0,MAX_CHARS);
            for(long t:stamps)if(times.size()<MAX_LINES){times.add(new long[]{t,times.size()});lines.add(s);}
        }
        if(times.size()<3)return null;
        java.util.Collections.sort(times,new java.util.Comparator<long[]>(){public int compare(long[] a,long[] b){return a[0]!=b[0]?Long.compare(a[0],b[0]):Long.compare(a[1],b[1]);}});
        long[] at=new long[times.size()];String[] ln=new String[at.length];
        for(int i=0;i<at.length;i++){at[i]=times.get(i)[0];ln[i]=lines.get((int)times.get(i)[1]);}
        return new Lrc(at,ln);
    }
    /** "mm:ss", "mm:ss.xx", "mm:ss:xx" in ms; -1 when not a time (a tag like "ar:Artist"). */
    static long stamp(String s){
        int c=s.indexOf(':');if(c<1)return -1;
        try{long m=Long.parseLong(s.substring(0,c));String r=s.substring(c+1).replace(':','.');
            if(r.isEmpty()||!Character.isDigit(r.charAt(0)))return -1;
            double sec=Double.parseDouble(r);if(m<0||sec<0||sec>=60)return -1;return m*60000+Math.round(sec*1000);}
        catch(NumberFormatException e){return -1;}
    }
    /** The line to show at ms: index, and for plain lyrics moved by the taps (never before the first or past the last). */
    public int shown(long ms){int i=index(ms);if(!plain)return i;return Math.max(0,Math.min(line.length-1,Math.max(0,i)+shift));}
    /** A tap on the 음악 screen's lyrics (MusicCluster's 800 x 480 places, the car's and the phone's): plain lyrics only, the
     *  upper half a line back, the lower half a line on. True when it stepped. */
    // ponytail: MusicCluster's BL, BR, TOP+64 and INFO_B written out (the host tests build Lrc without MusicCluster); move with them
    static final float TAP_L=298,TAP_R=782,TAP_T=124,TAP_B=356;
    public boolean tap(float x,float y,long ms){return tap(x,y,ms,TAP_L,TAP_T,TAP_R,TAP_B);}
    /** The same in another place (가사 전체 화면: the lines from edge to edge). */
    boolean tap(float x,float y,long ms,float l,float t,float r,float b){
        if(!plain||x<l||x>r||y<t||y>b)return false;
        int i=Math.max(0,index(ms)),now=shown(ms),to=Math.max(0,Math.min(line.length-1,now+(y<(t+b)/2?-1:1)));
        shift=to-i;return to!=now;
    }
    /** The line sung at ms: the last one started, -1 before the first. */
    public int index(long ms){
        int lo=0,hi=at.length-1,r=-1;
        while(lo<=hi){int m=(lo+hi)>>>1;if(at[m]<=ms){r=m;lo=m+1;}else hi=m-1;}
        return r;
    }
}
