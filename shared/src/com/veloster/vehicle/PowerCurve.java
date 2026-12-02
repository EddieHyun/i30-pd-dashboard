package com.veloster.vehicle;

/**
 * 출력·토크 screen data (no Android, host-tested): the engine's torque and power per rpm as this car makes them, learned while
 * driving, and the full-throttle runs.
 *
 * Learned curve: bins of 100 rpm (LO..LO+N*STEP); each keeps the highest torque / power seen while the engine was asked for
 * (nearly) all it has (pedal at least PEDAL_MIN % and TQI at least LOAD_MIN %: not a shift's torque cut). A bin is only as good as the best pull through it, so the curve climbs
 * to the true one the more hard pulls the car gets and never falls (a reset button clears it, see reset()). Raw units (N·m, PS).
 *
 * Runs: start when the pedal has been over RUN_ON % for ON_MS, end when it is under RUN_OFF % for OFF_MS (a DCT shift lifts for less) or after GAP_MS without a
 * sample; keeps the last run and the best one (highest power). 0-100 needs a start under 5 km/h, 60-120 a crossing of both.
 * ponytail: a run keeps at most MAXPTS samples (the last ones past that are dropped: 600 is 20 s at 30 Hz).
 */
public final class PowerCurve {
    public static final int LO=1000,STEP=100,N=70;                 // 1000 .. 8000 rpm
    public static final float PEDAL_MIN=80,LOAD_MIN=65,RUN_ON=80,RUN_OFF=40;   // pedal %, TQI %: TQI tops out at 89 % in our 12-01 pulls (18 frames at 85+, none at 90), so the pedal is the demand
    public static final long ON_MS=300,GAP_MS=1500,OFF_MS=1200;
    static final int MAXPTS=600;

    /** The one curve of the app: the dashboard's screen, the race page's line and the floating window all read it, and either learns into it. */
    private static final PowerCurve SHARED=new PowerCurve();
    public static PowerCurve shared(){return SHARED;}
    public final float[] tq=new float[N],ps=new float[N];          // best per bin, 0 = never seen
    public int version,bestVersion;   // bestVersion: the best run changed (what PowerStore saves)                                            // counts changes of the curve (the drawn copy is rebuilt on it)

    /** One hard-pull sample: rpm, torque N·m, power PS (NaN allowed), TQI % (engine load). */
    public void learn(float rpm,float nm,float psv,float pedal,float load){
        if(!(rpm>=LO&&rpm<LO+N*STEP)||Float.isNaN(nm)||Float.isNaN(pedal)||pedal<PEDAL_MIN||Float.isNaN(load)||load<LOAD_MIN)return;   // pedal down, engine delivering (a shift cut reads low)
        int i=(int)((rpm-LO)/STEP);boolean ch=false;
        if(nm>tq[i]){tq[i]=nm;ch=true;}
        if(!Float.isNaN(psv)&&psv>ps[i]){ps[i]=psv;ch=true;}
        if(ch)version++;
    }
    /** 곡선·기록 지우기: the curve and every run. */
    public void reset(){java.util.Arrays.fill(tq,0);java.util.Arrays.fill(ps,0);cur=last=best=null;onSince=lowSince=-1;version++;bestVersion++;}
    public int bins(){int n=0;for(int i=0;i<N;i++)if(tq[i]>0)n++;return n;}
    public static float rpmOf(int i){return LO+i*STEP+STEP/2f;}
    /** Smoothed copy (3 bins, empty bins skipped) of a curve; 0 where nothing is known within a bin of data. */
    public static float[] smooth(float[] a){
        float[] o=new float[N];
        for(int i=0;i<N;i++){if(a[i]<=0)continue;float s=0;int n=0;for(int k=i-1;k<=i+1;k++)if(k>=0&&k<N&&a[k]>0){s+=a[k];n++;}o[i]=s/n;}
        return o;
    }
    /** Highest value of a curve and the rpm of its bin (rpm NaN when empty). */
    public static float[] peak(float[] a){float b=0;int at=-1;for(int i=0;i<N;i++)if(a[i]>b){b=a[i];at=i;}return new float[]{b,at<0?Float.NaN:rpmOf(at)};}
    /** Value of a curve at an rpm, interpolated between the two bin centres; NaN outside what is known (no bin within one step). */
    public static float at(float[] a,float rpm){
        float f=(rpm-LO)/STEP-.5f;int i=(int)Math.floor(f);float u=f-i;
        float x=i>=0&&i<N?a[i]:0,y=i+1>=0&&i+1<N?a[i+1]:0;
        if(x>0&&y>0)return x+(y-x)*u;
        if(x>0&&u<.5f)return x;if(y>0&&u>=.5f)return y;
        return Float.NaN;
    }
    /** The rpm span where a curve is at least frac of its peak, around the peak; {NaN,NaN} when empty. */
    public static float[] band(float[] a,float frac){
        float[] pk=peak(a);if(Float.isNaN(pk[1]))return new float[]{Float.NaN,Float.NaN};
        int c=(int)((pk[1]-LO)/STEP),l=c,h=c;float lim=pk[0]*frac;
        while(l>0&&a[l-1]>=lim)l--;while(h<N-1&&a[h+1]>=lim)h++;
        return new float[]{LO+l*STEP,LO+(h+1)*STEP};
    }

    private int zVer=Integer.MIN_VALUE;private float[] zone;
    /** RPM 바에 파워 밴드: {torque lo, hi, power lo, hi} rpm where the smoothed curve is at least 95 % of its peak, NaN when
     *  nothing is learned. Worked out again only when the curve changed (version); a frame just reads it. */
    public float[] zones(){
        int v=version;float[] z=zone;
        if(z==null||v!=zVer){float[] t=band(smooth(tq),.95f),w=band(smooth(ps),.95f);z=new float[]{t[0],t[1],w[0],w[1]};zone=z;zVer=v;}
        return z;
    }

    // ---- full-throttle runs ----
    public static final class Run {
        public final float[] rpm=new float[MAXPTS],nm=new float[MAXPTS],ps=new float[MAXPTS],kmh=new float[MAXPTS];final long[] ms=new long[MAXPTS];
        public int n;public float peakPs,peakPsRpm,peakNm,peakNmRpm;
        public float t0100=Float.NaN,t60120=Float.NaN,startKmh=Float.NaN;
        private long t60=-1;private float prev=Float.NaN;
        public void add(long t,float r,float tqv,float psv,float v){
            if(n==0)startKmh=v;
            if(n<MAXPTS){rpm[n]=r;nm[n]=tqv;ps[n]=psv;kmh[n]=v;ms[n]=t;n++;}
            if(psv>peakPs){peakPs=psv;peakPsRpm=r;}
            if(tqv>peakNm){peakNm=tqv;peakNmRpm=r;}
            if(Float.isNaN(v))return;
            if(startKmh<=5&&Float.isNaN(t0100)&&v>=100)t0100=(t-ms[0])/1000f;
            if(prev<60&&v>=60&&t60<0)t60=t;   // crossed 60 going up within the run
            if(t60>=0&&Float.isNaN(t60120)&&v>=120)t60120=(t-t60)/1000f;
            prev=v;
        }
        public float seconds(){return n<2?0:(ms[Math.min(n,MAXPTS)-1]-ms[0])/1000f;}
    }
    public Run cur,last,best;private long onSince=-1,lastAt,lowSince=-1;
    public boolean recording(){return cur!=null;}

    /** Every frame. pedal = accelerator % (the demand), nm/psv raw (N·m, PS), kmh may be NaN. A pedal lift shorter than OFF_MS
     *  (a DCT shift) keeps the run going; those samples are not added. */
    public void frame(long now,float rpm,float nm,float psv,float pedal,float kmh){
        if(cur!=null&&now-lastAt>GAP_MS)finish();
        if(Float.isNaN(pedal)||Float.isNaN(rpm)||Float.isNaN(nm))return;
        lastAt=now;
        if(cur==null){
            if(pedal>=RUN_ON){if(onSince<0)onSince=now;if(now-onSince>=ON_MS){cur=new Run();lowSince=-1;}}else onSince=-1;
            if(cur==null)return;
        }
        if(pedal<RUN_OFF){if(lowSince<0)lowSince=now;if(now-lowSince>=OFF_MS)finish();return;}
        lowSince=-1;
        cur.add(now,rpm,nm,Float.isNaN(psv)?0:psv,kmh);
    }
    private void finish(){
        Run r=cur;cur=null;onSince=-1;lowSince=-1;
        if(r==null||r.n<10||r.seconds()<1.0f)return;   // a blip, not a pull
        last=r;if(best==null||r.peakPs>best.peakPs){best=r;bestVersion++;}
    }

    // ---- taps on the screen (here so the host tests reach them) ----
    public static final int TABS=4;
    static final float HEADER=52,STRIP_Y=4,STRIP_B=40,TAB_W=194,BODY_H=428;
    /** The tab a tap at x, y (screen coordinates, 800 wide, the 52 px header above the body) lands on, or -1 for none: the strip picks
     *  its own tab; anywhere else on the body the right half is the next tab and the left half the previous one, round the ends. */
    public static int tabAt(int view,float x,float y){
        float ty=y-HEADER;
        if(ty>=STRIP_Y&&ty<=STRIP_B){int i=(int)((x-16)/TAB_W);return x<16||i>=TABS?-1:i;}
        if(ty<0||ty>BODY_H)return -1;
        return (view+(x<400?TABS-1:1))%TABS;
    }
    /** Under the strip: where a long press asks to clear the curve (the strip and the header stay plain taps). */
    public static boolean onBody(float y){return y-HEADER>STRIP_B&&y-HEADER<=BODY_H;}

    // ---- saved form: one string for one preference key ----
    /** "1|tq|ps|best": tq and ps in tenths, comma separated; the best run keeps at most KEEP samples (rpm, N·m x10, PS x10, km/h x10, ms from the start). */
    public static final int KEEP=120;
    public synchronized String encode(){
        StringBuilder b=new StringBuilder("1|");
        for(int i=0;i<N;i++){if(i>0)b.append(',');b.append(Math.round(tq[i]*10));}
        b.append('|');for(int i=0;i<N;i++){if(i>0)b.append(',');b.append(Math.round(ps[i]*10));}
        b.append('|');Run r=best;
        if(r!=null){int n=Math.min(r.n,MAXPTS),step=(n+KEEP-1)/KEEP;
            b.append(Math.round(r.peakPs*10)).append(',').append(Math.round(r.peakPsRpm)).append(',').append(Math.round(r.peakNm*10)).append(',').append(Math.round(r.peakNmRpm)).append(',')
             .append(Float.isNaN(r.t0100)?-1:Math.round(r.t0100*100)).append(',').append(Float.isNaN(r.t60120)?-1:Math.round(r.t60120*100)).append(',').append(Float.isNaN(r.startKmh)?-1:Math.round(r.startKmh*10));
            for(int i=0;i<n;i+=step)b.append(';').append(Math.round(r.rpm[i])).append(',').append(Math.round(r.nm[i]*10)).append(',').append(Math.round(r.ps[i]*10)).append(',').append(Float.isNaN(r.kmh[i])?-1:Math.round(r.kmh[i]*10)).append(',').append(r.ms[i]-r.ms[0]);}
        return b.toString();
    }
    /** Reads encode()'s string; false (and nothing changed) when it is not one. */
    public synchronized boolean decode(String s){
        try{
            String[] p=s.split("\\|",-1);if(p.length!=4||!p[0].equals("1"))return false;
            String[] a=p[1].split(","),c=p[2].split(",");if(a.length!=N||c.length!=N)return false;
            float[] t=new float[N],w=new float[N];for(int i=0;i<N;i++){t[i]=Integer.parseInt(a[i])/10f;w[i]=Integer.parseInt(c[i])/10f;if(t[i]<0||t[i]>2000||w[i]<0||w[i]>1000)return false;}
            Run r=null;
            if(p[3].length()>0){String[] q=p[3].split(";");String[] h=q[0].split(",");if(h.length!=7||q.length<2||q.length-1>MAXPTS)return false;
                r=new Run();r.peakPs=Integer.parseInt(h[0])/10f;r.peakPsRpm=Integer.parseInt(h[1]);r.peakNm=Integer.parseInt(h[2])/10f;r.peakNmRpm=Integer.parseInt(h[3]);
                int t1=Integer.parseInt(h[4]),t2=Integer.parseInt(h[5]),sk=Integer.parseInt(h[6]);r.t0100=t1<0?Float.NaN:t1/100f;r.t60120=t2<0?Float.NaN:t2/100f;r.startKmh=sk<0?Float.NaN:sk/10f;
                for(int i=1;i<q.length;i++){String[] f=q[i].split(",");if(f.length!=5)return false;int k=i-1;
                    r.rpm[k]=Integer.parseInt(f[0]);r.nm[k]=Integer.parseInt(f[1])/10f;r.ps[k]=Integer.parseInt(f[2])/10f;int kk=Integer.parseInt(f[3]);r.kmh[k]=kk<0?Float.NaN:kk/10f;r.ms[k]=Long.parseLong(f[4]);}
                r.n=q.length-1;}
            System.arraycopy(t,0,tq,0,N);System.arraycopy(w,0,ps,0,N);best=r;version++;bestVersion++;return true;
        }catch(RuntimeException e){return false;}
    }
}
