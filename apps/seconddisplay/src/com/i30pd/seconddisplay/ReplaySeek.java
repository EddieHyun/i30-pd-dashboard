package com.i30pd.seconddisplay;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

/** 재생 바 (owner 12-10): a recording read once into a point a second (the line's time, its byte offset, the offset of the
 *  last labels line before it), so a drag to any moment opens the file right there, an hour's file too; and the bar's
 *  times written into a char buffer (no allocation while drawing). Plain Java: host-tested (ReplaySeekTest). */
public final class ReplaySeek {
    public static final long STEP_MS=1000;
    /** First and last time in the file (ms), points kept. */
    public long first,last;public int n;
    private long[] t=new long[512],off=new long[512],lab=new long[512];
    private static final String LABELS="{\"labels\":[";

    /** One pass over the file: the "<ms> " prefix of each line, whether it is a labels line. A block at a time as one char a
     *  byte, the lines found with String.indexOf (native): a Java loop over every byte took 14-26 s for 29 MB on the ARM
     *  emulator. A line longer than the block (none the car sends) is skipped. */
    @SuppressWarnings("deprecation")
    public static ReplaySeek of(File f)throws IOException{
        ReplaySeek x=new ReplaySeek();InputStream in=new FileInputStream(f);byte[] buf=new byte[1<<18];
        try{int len=0;long base=0;boolean skip=false;   // base: the file offset of buf[0]
            for(int got;(got=in.read(buf,len,buf.length-len))>0;){len+=got;
                String s=new String(buf,0,0,len);int at=0;
                for(int nl;(nl=s.indexOf('\n',at))>=0;at=nl+1){if(skip)skip=false;else x.line(s,at,nl,base+at);}
                if(at==0&&len==buf.length){skip=true;at=len;}
                System.arraycopy(buf,at,buf,0,len-at);base+=at;len-=at;}
            if(len>0&&!skip)x.line(new String(buf,0,0,len),0,len,base);}   // the last line without its newline
        finally{in.close();}
        return x;
    }
    private void line(String s,int a,int e,long off){
        long ms=0;int i=a;for(char c;i<e&&(c=s.charAt(i))>='0'&&c<='9';i++)ms=ms*10+(c-'0');
        if(i==a||i>=e||s.charAt(i)!=' '||ms<=0)return;
        if(s.startsWith(LABELS,i+1))labAt=off;
        add(ms,off,labAt);
    }
    private long labAt=-1;
    private void add(long ms,long at,long labAt){
        if(n==0)first=ms;last=Math.max(last,ms);
        if(n>0&&ms<t[n-1]+STEP_MS&&labAt!=at)return;   // a labels line always gets its point: a seek past it must feed it
        if(n==t.length){t=java.util.Arrays.copyOf(t,n*2);off=java.util.Arrays.copyOf(off,n*2);lab=java.util.Arrays.copyOf(lab,n*2);}
        t[n]=ms;off[n]=at;lab[n]=labAt;n++;
    }
    /** The last point at or before ms (0 before the first). ponytail: binary search assumes the times only go up; a clock
     *  set back mid-file lands near, not exactly. */
    public int find(long ms){int lo=0,hi=n-1,r=0;while(lo<=hi){int m=(lo+hi)>>>1;if(t[m]<=ms){r=m;lo=m+1;}else hi=m-1;}return r;}
    public long time(int i){return t[i];}
    public long offset(int i){return off[i];}
    /** The labels line in force at point i (its offset), -1: none before it. */
    public long labels(int i){return lab[i];}
    /** The moment at fraction f (0..1) of the file. */
    public long at(float f){return first+Math.round((last-first)*(double)Math.max(0,Math.min(1,f)));}
    public float fraction(long ms){return last>first?Math.max(0,Math.min(1,(ms-first)/(float)(last-first))):0;}

    /** The file from byte off, as lines. */
    public static BufferedReader open(File f,long off)throws IOException{
        FileInputStream in=new FileInputStream(f);
        try{in.getChannel().position(off);}catch(IOException e){in.close();throw e;}
        return new BufferedReader(new InputStreamReader(in,"UTF-8"));
    }

    // ---- the bar's text, into b from at; each returns the new end ----
    /** "m:ss", or "h:mm:ss" from an hour. */
    public static int dur(char[] b,int at,long ms){
        long s=Math.max(0,ms/1000),h=s/3600,m=s/60%60;s%=60;
        if(h>0){at=num(b,at,h);b[at++]=':';at=two(b,at,m);}else at=num(b,at,m);
        b[at++]=':';return two(b,at,s);
    }
    /** "12:34 / 1:05:20". */
    public static int pos(char[] b,int at,long ms,long total){at=dur(b,at,ms);b[at++]=' ';b[at++]='/';b[at++]=' ';return dur(b,at,total);}
    /** The wall time then: "오후 3:12:05" / "3:12:05 PM" (12-hour), else "15:12:05". tz: the zone's offset at that moment, ms. */
    public static int clock(char[] b,int at,long wall,int tz,boolean h12,boolean ko){
        long d=Math.floorMod((wall+tz)/1000,86400L);int h=(int)(d/3600),m=(int)(d/60%60),s=(int)(d%60);
        if(!h12){at=two(b,at,h);}
        else{String ap=ko?(h<12?"오전":"오후"):(h<12?"AM":"PM");if(ko){ap.getChars(0,2,b,at);at+=2;b[at++]=' ';}at=num(b,at,(h+11)%12+1);}
        b[at++]=':';at=two(b,at,m);b[at++]=':';at=two(b,at,s);
        if(h12&&!ko){b[at++]=' ';(h<12?"AM":"PM").getChars(0,2,b,at);at+=2;}
        return at;
    }
    private static int two(char[] b,int at,long v){b[at++]=(char)('0'+v/10%10);b[at++]=(char)('0'+v%10);return at;}
    private static int num(char[] b,int at,long v){if(v>=10)at=num(b,at,v/10);b[at++]=(char)('0'+v%10);return at;}
}
