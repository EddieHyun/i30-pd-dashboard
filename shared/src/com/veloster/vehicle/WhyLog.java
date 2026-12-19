package com.veloster.vehicle;

/**
 * '—' 이유의 최근 기록 (owner 12-19: 상단 바 칩 대신 설정 안에서): CarEngine.why가 바뀔 때마다 한 줄(시각 · 이유 · 길이).
 * 차는 engineMain(메인)이 상태마다 note, 폰은 상태 줄 "why"와 연결 끊김으로 note. 차 설정 → 진단 → 연결 상태, 폰 설정 → 연결 · 주행 기록.
 * ponytail: memory only (the app's run), MAX lines; a file if the owner wants them across restarts.
 * No Android imports: host-tested (WhyLogTest).
 */
public final class WhyLog {
    public static final int MAX=5;
    /** The car's (engineMain) and the phone's (MainActivity.handle): one each, whichever app this is. */
    public static final WhyLog SHARED=new WhyLog();
    private final long[] from=new long[MAX],to=new long[MAX];private final int[] why=new int[MAX];
    private int n,cur;

    /** The reason now (0 none) at wall ms; a change opens or closes a line. Returns the closed line's length in ms (-1: none closed). */
    public synchronized long note(int w,long wall){
        if(w==cur)return -1;long closed=-1;
        if(cur!=0&&n>0&&to[0]==0){to[0]=Math.max(wall,from[0]);closed=to[0]-from[0];}
        if(w!=0){System.arraycopy(from,0,from,1,MAX-1);System.arraycopy(to,0,to,1,MAX-1);System.arraycopy(why,0,why,1,MAX-1);
            from[0]=wall;to[0]=0;why[0]=w;n=Math.min(MAX,n+1);}
        cur=w;return closed;
    }
    public synchronized int now(){return cur;}
    public synchronized int size(){return n;}
    /** Line i (0 newest): its reason (CarEngine.WHY index). */
    public synchronized int why(int i){return i<n?why[i]:0;}
    /** Line i's start "HH:mm" (local time). */
    public synchronized String at(int i){java.util.Calendar c=java.util.Calendar.getInstance();c.setTimeInMillis(i<n?from[i]:0);
        int h=c.get(java.util.Calendar.HOUR_OF_DAY),m=c.get(java.util.Calendar.MINUTE);return (h<10?"0":"")+h+":"+(m<10?"0":"")+m;}
    /** Line i's length: "8초" / "3분" / "1시간 5분" (en "8 s" / "3 min" / "1 h 5 min"), or "" while it lasts (the caller says 지금). */
    public synchronized String length(int i,boolean en){if(i>=n||to[i]==0)return "";return span(to[i]-from[i],en);}
    public synchronized boolean open(int i){return i<n&&to[i]==0;}
    static String span(long ms,boolean en){long s=Math.max(0,ms)/1000;
        if(s<60)return s+(en?" s":"초");long m=s/60;if(m<60)return m+(en?" min":"분");
        return m/60+(en?" h":"시간")+(m%60==0?"":" "+m%60+(en?" min":"분"));}
}
