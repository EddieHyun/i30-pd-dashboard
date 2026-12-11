package com.veloster.vehicle;

/** Time-synced lyrics (LRC: "[mm:ss.xx] line", several stamps on a line allowed, [ar:]-style tags and plain lines skipped),
 *  from the phone (LRCLIB's syncedLyrics). Lines sorted by time; an empty line is a gap (instrumental). Plain Java: host-tested. */
public final class Lrc {
    public static final int MAX_LINES=400,MAX_CHARS=200;
    public final long[] at;public final String[] line;
    private Lrc(long[] at,String[] line){this.at=at;this.line=line;}
    /** The phone looked it up and LRCLIB has none (cmd nolyr): kept like lyrics, shown as 가사 없음 (MediaState.Snapshot.noLyrics). */
    public static final Lrc NONE=new Lrc(new long[0],new String[0]);

    /** Null when the text has fewer than 3 timed lines (not synced lyrics). */
    public static Lrc parse(String text){
        if(text==null)return null;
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
    /** The line sung at ms: the last one started, -1 before the first. */
    public int index(long ms){
        int lo=0,hi=at.length-1,r=-1;
        while(lo<=hi){int m=(lo+hi)>>>1;if(at[m]<=ms){r=m;lo=m+1;}else hi=m-1;}
        return r;
    }
}
