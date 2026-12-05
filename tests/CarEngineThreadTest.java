package com.veloster.vehicle;


/** 데이터 엔진 4단계, the thread boundary: inputs written on their own thread (as hscan / OBD / micom callbacks), the tick on
 *  the engine thread, the main thread reading what it publishes and running its own half — all at once for a few seconds,
 *  without an exception, a state seen going back, or a published array changed after the fact. A tick that throws is caught:
 *  the last state stays and the next tick goes on. */
public final class CarEngineThreadTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static volatile Throwable failed;static volatile boolean stop;
    /** A tick posted with a delay: an arrived block's, or the fallback's next look. */
    static final class Due implements java.util.concurrent.Delayed{final long at;final boolean arrived;Due(long d,boolean a){at=System.currentTimeMillis()+d;arrived=a;}
        public long getDelay(java.util.concurrent.TimeUnit u){return u.convert(at-System.currentTimeMillis(),java.util.concurrent.TimeUnit.MILLISECONDS);}
        public int compareTo(java.util.concurrent.Delayed o){return Long.compare(at,((Due)o).at);}}
    public static void main(String[] args)throws Exception{
        final Telemetry m=new Telemetry();final long t0=1000000;
        final java.util.concurrent.atomic.AtomicLong clock=new java.util.concurrent.atomic.AtomicLong(t0);
        Thread.UncaughtExceptionHandler h=new Thread.UncaughtExceptionHandler(){public void uncaughtException(Thread t,Throwable e){failed=e;}};
        Thread feed=new Thread("feed"){public void run(){java.util.Random r=new java.util.Random(1);
            while(!stop){long t=clock.get();m.tm(7,r.nextFloat()*150,true,t);m.tm(0,800+r.nextFloat()*6000,true,t);m.tm(8,1+r.nextInt(6),true,t);m.tm(12,r.nextFloat()-.5f,true,t);
                m.tm(Telemetry.CLUTCH,r.nextInt(2),true,t);m.tm(10,r.nextFloat()*20,true,t);}}};
        final int[] ticks={0};
        Thread engine=new Thread("car-engine"){public void run(){
            while(!stop){CarEngine.tick(m,clock.addAndGet(CarEngine.TICK_MS),0);ticks[0]++;}}};
        feed.setUncaughtExceptionHandler(h);engine.setUncaughtExceptionHandler(h);feed.start();engine.start();
        long end=System.currentTimeMillis()+3000,lastSeq=0;int reads=0,mains=0;int[] downs={-1,-1,-1};
        while(System.currentTimeMillis()<end&&failed==null){   // the main thread
            CarEngine.CarState st=CarEngine.state;if(st==null)continue;reads++;
            check(st.seq>=lastSeq,"a state went back: "+st.seq+" after "+lastSeq);lastSeq=st.seq;
            Telemetry.Sample first=st.samples[0],speed=st.samples[7];
            Telemetry.Sample[] mine=st.samples.clone();Glide.rpm(mine,st.at,st.at);   // the screens' copy, changed
            if(CarEngine.onMain(st,1,ClusterPicker.OVERVIEW,downs))mains++;
            float g=CarEngine.stats.maxSpeed;check(!Float.isInfinite(g),"stats read");
            check(st.samples[0]==first&&st.samples[7]==speed&&st.cue!=null,"a published state is never changed");
            if(!CarEngine.fresh(st.at))CarEngine.judge(m.snapshot(st.at),m.profile(),0,st.at);   // the screens' own read meanwhile
        }
        stop=true;feed.join();engine.join();
        if(failed!=null)throw new AssertionError("a thread failed",failed);
        check(ticks[0]>1000&&reads>1000&&mains>100,"ran together: "+ticks[0]+" ticks, "+reads+" reads, "+mains+" main halves");
        check(CarEngine.errors==0,"no tick failed: "+CarEngine.lastError);
        // a tick that throws: caught, counted, the last state kept, the next one fine
        CarEngine.CarState before=CarEngine.state;
        check(CarEngine.tick(null,clock.get()+50,0)==before&&CarEngine.state==before&&CarEngine.errors==1&&CarEngine.lastError instanceof NullPointerException,"the error is caught and the state kept");
        check(CarEngine.tick(m,clock.get()+100,0).seq==before.seq+1,"the next tick goes on");
        // the engine thread's half touches nothing the main thread owns
        String vd=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/VehicleDash.java")),"UTF-8");
        String half=vd.substring(vd.indexOf("private static void engineTick()"),vd.indexOf("private static void engineMain()"));
        for(String x:new String[]{"stats","meters(","FloatPanel","beeper(","soundTick(","maintTick(","speedCal","CircuitTrack","current.get()","onMain("})
            check(!half.contains(x),"the engine thread does not touch "+x);
        check(vd.contains("new android.os.HandlerThread(\"car-engine\")")&&vd.contains("private static volatile int shiftTarget"),"its own thread; the setting it reads is volatile");
        // 2026-12-05, CarEngine.Pace across threads: a decoder thread asks for ticks as blocks arrive, the engine thread runs them
        // (a queue standing in for its Handler) and the fallback; then the blocks stop and the fallback alone keeps ticking
        {final CarEngine.Pace pace=new CarEngine.Pace();final java.util.concurrent.DelayQueue<Due> q=new java.util.concurrent.DelayQueue<Due>();
         final java.util.concurrent.atomic.AtomicInteger asked=new java.util.concurrent.atomic.AtomicInteger(),arrivedTicks=new java.util.concurrent.atomic.AtomicInteger(),fallbackTicks=new java.util.concurrent.atomic.AtomicInteger();
         final long[] minGap={Long.MAX_VALUE};final long[] lastTick={-1};stop=false;final long blocksEnd=System.currentTimeMillis()+1500;
         Thread dec=new Thread("n-hscan-decode"){public void run(){while(System.currentTimeMillis()<blocksEnd){long d=pace.arrive(System.currentTimeMillis());if(d>=0){asked.incrementAndGet();q.add(new Due(d,true));}
             try{Thread.sleep(3);}catch(InterruptedException e){return;}}}};   // a block every few ms: far faster than the car
         Thread eng=new Thread("car-engine"){public void run(){q.add(new Due(0,false));
             while(!stop){Due d;try{d=q.poll(50,java.util.concurrent.TimeUnit.MILLISECONDS);}catch(InterruptedException e){return;}if(d==null)continue;long now=System.currentTimeMillis();
                 boolean tick=d.arrived||pace.fallbackDue(now);
                 if(tick){pace.ticked(now);CarEngine.tick(m,now,0);if(lastTick[0]>=0)minGap[0]=Math.min(minGap[0],now-lastTick[0]);lastTick[0]=now;(d.arrived?arrivedTicks:fallbackTicks).incrementAndGet();}
                 if(!d.arrived)q.add(new Due(pace.fallbackDelay(System.currentTimeMillis()),false));}}};
         dec.setUncaughtExceptionHandler(h);eng.setUncaughtExceptionHandler(h);eng.start();dec.start();dec.join();
         int afterBlocks=fallbackTicks.get();Thread.sleep(2900);stop=true;eng.join();
         if(failed!=null)throw new AssertionError("a thread failed",failed);
         check(arrivedTicks.get()==asked.get()&&asked.get()>=20&&asked.get()<=1500/CarEngine.Pace.MIN_GAP_MS+2,"one tick per ask, asks capped by MIN_GAP_MS ("+asked.get()+")");
         check(minGap[0]>=CarEngine.Pace.MIN_GAP_MS-2||afterBlocks>0,"ticks never closer than MIN_GAP_MS ("+minGap[0]+" ms)");
         int fb=fallbackTicks.get()-afterBlocks;check(fb>=2&&fb<=4,"no blocks: the fallback ticks about every 0.9 s ("+fb+" in 2.9 s)");}
        System.out.println("PASS: CarEngineThreadTest ("+ticks[0]+" ticks, "+reads+" reads, "+mains+" main halves)");
    }
}
