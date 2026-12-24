package com.i30pd.seconddisplay;

/** 지연 재기's sound and how it is found in the microphone's recording: a 60 ms sweep, 1 to 4 kHz. No Android: host-tested. */
final class LagProbe {
    private LagProbe(){}
    static final int RATE=44100,LEN=RATE*60/1000,TIMES=5;
    static final float[] SWEEP=new float[LEN];
    static{double T=LEN/(double)RATE;for(int i=0;i<LEN;i++){double t=i/(double)RATE;SWEEP[i]=(float)(Math.sin(2*Math.PI*(1000*t+1500*t*t/T))*Math.sin(Math.PI*i/LEN));}}
    /** Where the sweep starts in rec[from..from+span), in samples after from; -1: not there. The best match of any loudness
     *  (the correlation squared over the energy), at least .1: noise in the sweep's band stays under .06. */
    static int find(short[] rec,int from,int span){
        int end=Math.min(rec.length-LEN,from+span),best=-1;if(from<0||end<=from)return -1;
        double top=.1,own=0,e=1e4;for(int i=0;i<LEN;i++){own+=SWEEP[i]*SWEEP[i];e+=(double)rec[from+i]*rec[from+i];}
        for(int at=from;at<end;at++){float d=0;for(int i=0;i<LEN;i++)d+=SWEEP[i]*rec[at+i];
            double q=d*(double)d/(e*own);if(q>top){top=q;best=at-from;}
            e+=(double)rec[at+LEN]*rec[at+LEN]-(double)rec[at]*rec[at];}
        return best;
    }
    /** The middle one, when three at least agree within 40 ms of it; -1: measured nothing. */
    static int middle(int[] ms){
        int n=0;for(int m:ms)if(m>=0)n++;if(n<3)return -1;int[] s=new int[n];n=0;for(int m:ms)if(m>=0)s[n++]=m;java.util.Arrays.sort(s);
        int mid=s[(n-1)/2],near=0;for(int m:s)if(Math.abs(m-mid)<=40)near++;return near>=3?mid:-1;
    }
}
