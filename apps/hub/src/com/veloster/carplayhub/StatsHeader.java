package com.veloster.carplayhub;

/**
 * The stock /data/system/batterystats.bin, read the way the car's BatteryStatsImpl.readSummaryFromParcel reads it (framework.odex,
 * baksmali 2.5.2) as far as sNumSpeedSteps: version 62, the history (base time, size, bytes, no old history), start count, 4 longs,
 * 6 ints, 32 stopwatch timers (12 B each) and the input counter (4 B), the kernel wake locks (flag, name, sampling timer 28 B), then
 * sNumSpeedSteps. The stock code puts that value in a static and PowerProfile only fills it when it is 0, so a bad value comes back
 * every boot: the owner's car had 262,141 at offset 1456, one SamplingCounter[262141] (1 MB) per process, a 43 MB file. A fresh file
 * has 0 (written before PowerProfile's 1). No Android, so the host tests run it.
 */
public final class StatsHeader {
    private StatsHeader(){}
    public static final int OK=0,CORRUPT=1,SHORT=2,UNREADABLE=3,OTHER=4;
    /** Over this the per-process arrays cost something; real CPUs list a handful of speeds (the car: 1). */
    public static final int MAX_STEPS=64;
    /** Enough for the largest history the stock code accepts (0x6c000) and a few hundred wake locks. */
    public static final int READ_BYTES=512*1024;
    static final int VERSION=62,MAX_HISTORY=0x6c000,MAX_WAKELOCKS=10000;

    /** The steps value and its offset, or −1 when it is not reached. */
    public static final class Result {
        public final int state,steps,offset;
        Result(int state,int steps,int offset){this.state=state;this.steps=steps;this.offset=offset;}
        public String toString(){return NAMES[state]+(offset>=0?" sNumSpeedSteps "+steps+" @"+offset:"");}
    }
    static final String[] NAMES={"정상","손상","짧은 파일","읽기 실패","순정이 안 읽는 파일"};

    /** The file's first bytes (null: could not be read). */
    public static Result judge(byte[] d){
        if(d==null)return new Result(UNREADABLE,0,-1);
        int[] p={0};
        try{
            if(i(d,p)!=VERSION)return new Result(OTHER,0,-1);   // stock: "erasing old stats", the static stays 0
            p[0]+=8;int n=i(d,p),cur=p[0];
            if(n>=0&&n<MAX_HISTORY&&(n&3)==0)p[0]=cur+n;            // stock skips only a sane history; otherwise reads on from here
            p[0]+=4+4*8+6*4+32*12+4;
            int k=i(d,p);
            if(k>MAX_WAKELOCKS)return new Result(OTHER,0,-1);      // stock: "too many kernel wake locks", stops before the steps
            for(int w=0;w<k;w++)if(i(d,p)!=0){
                int len=i(d,p);
                if(len>=0)p[0]+=((len+1)*2+3)&~3;                   // Parcel string: UTF-16 with a 0, padded to 4
                p[0]+=12+8+4+4;
            }
            int at=p[0],steps=i(d,p);
            return new Result(steps<0||steps>MAX_STEPS?CORRUPT:OK,steps,at);
        }catch(IndexOutOfBoundsException e){return new Result(SHORT,0,-1);}
    }
    private static int i(byte[] d,int[] p){
        int o=p[0];if(o<0||o+4>d.length)throw new IndexOutOfBoundsException();
        p[0]=o+4;return (d[o]&0xff)|(d[o+1]&0xff)<<8|(d[o+2]&0xff)<<16|(d[o+3]&0xff)<<24;
    }
}
