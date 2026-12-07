package com.i30pd.seconddisplay;

/** A graph tile's last minute of one value: a ring of (time, value), NaN where it was not valid. Written by the line
 *  thread, read by the screen: the screen copies under the lock. Plain Java: host-tested. */
public final class Trace {
    public static final long SPAN_MS=60000;public static final int N=1200;   // 20 a second for a minute: more than the outlet sends
    private final long[] t=new long[N];private final float[] v=new float[N];private int head,size;
    public synchronized void add(long now,double value){t[head]=now;v[head]=(float)value;head=(head+1)%N;if(size<N)size++;}
    /** Copies the points of the last SPAN_MS before now, oldest first, into ts / vs (each N long); returns how many. */
    public synchronized int copy(long now,long[] ts,float[] vs){
        int n=0;
        for(int i=0;i<size;i++){int k=(head-size+i+N)%N;if(now-t[k]>SPAN_MS)continue;ts[n]=t[k];vs[n]=v[k];n++;}
        return n;
    }
}
