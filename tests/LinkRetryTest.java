import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.LinkRetry;

/** The outlet's waits with CarPlay coming and going (LinkRetry), the kept tries, and the nap that looks (CarOutlet.btNap). */
public final class LinkRetryTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    /** Tries in a span with nobody there: each try takes 1 s; carplay[t] = the state at second t. */
    static int tries(int secs,int[] carplay){
        LinkRetry r=new LinkRetry();int n=0;long t=0;
        while(t<secs){
            n++;t+=1;r.saw(at(carplay,t),t*1000);
            long end=t+r.wait/1000;
            for(t+=5;t<end;t+=5)if(r.saw(at(carplay,t),t*1000))end=Math.min(end,t+5);
            t=end;r.waited(false);}
        return n;}
    static int at(int[] c,long t){return c[(int)Math.min(t,c.length-1)];}
    public static void main(String[] args)throws Exception{
        check(LinkRetry.state(4)==LinkRetry.ON&&LinkRetry.state(0)==LinkRetry.OFF&&LinkRetry.state(3)==LinkRetry.OFF&&LinkRetry.state(5)==LinkRetry.OFF
            &&LinkRetry.state(-1)==LinkRetry.UNKNOWN&&LinkRetry.state(9)==LinkRetry.UNKNOWN,"the stock status");
        LinkRetry r=new LinkRetry();long[] w=new long[5];for(int i=0;i<5;i++){w[i]=r.wait;r.waited(false);}
        check(java.util.Arrays.equals(w,new long[]{5000,10000,20000,30000,30000}),"5 10 20 30 30: "+java.util.Arrays.toString(w));
        check(!r.saw(LinkRetry.OFF,0)&&r.wait==30000,"the first known state is no change");
        check(!r.saw(LinkRetry.UNKNOWN,1000)&&!r.saw(LinkRetry.OFF,2000),"unknown is passed over");
        check(r.saw(LinkRetry.ON,3000)&&r.wait==5000,"CarPlay on: 5 s");r.waited(false);check(r.wait==10000,"then the waits grow again");
        r.waited(false);check(!r.saw(LinkRetry.ON,4000)&&r.wait==20000,"still on: nothing");
        check(!r.saw(LinkRetry.OFF,30000)&&r.wait==20000,"on and off within a minute: one reset only");
        check(r.saw(LinkRetry.ON,64000)&&r.wait==5000,"a change a minute later: again");
        r.waited(true);check(r.wait==5000,"woken: from 5 s");r.waited(false);r.linked();check(r.wait==5000,"linked: from 5 s");
        // nobody there for 20 minutes: one change costs a few more tries, CarPlay going on and off every 10 s no storm
        int[] still={0},once=new int[1200],flap=new int[1200];for(int i=0;i<1200;i++){once[i]=i<600?0:1;flap[i]=i/10%2;}
        int a=tries(1200,still),b=tries(1200,once),c=tries(1200,flap);
        check(b>a&&b<=a+4,"one change: a few more tries: "+a+" -> "+b);check(c<=a*2,"flapping CarPlay: at most twice the tries: "+a+" -> "+c);
        // the nap: a change shortens it, a wake during a look's span still ends it, no look = as before
        long t0=System.nanoTime();
        check(!CarOutlet.btNap(5000,new CarOutlet.Look(){int n;public boolean sooner(){return ++n==2;}},50,100),"a change is not a wake");
        long ms=(System.nanoTime()-t0)/1000000;check(ms>=190&&ms<2500,"look at 50 and 100 ms, then 100 ms more: "+ms);
        final boolean[] woke={false};final CarOutlet.Look no=new CarOutlet.Look(){public boolean sooner(){return false;}};
        Thread n=new Thread(){public void run(){try{woke[0]=CarOutlet.btNap(8000,no,30,100);}catch(InterruptedException e){}}};
        n.start();Thread.sleep(400);CarOutlet.btWake(300);n.join(3000);check(woke[0],"an ACL 300 ms into the nap, not into the last look");
        // the kept tries: the same again counts up, no address, no Korean, eight at most
        LinkRetry.note("10:00:05","read failed, socket might closed, read ret: -1",LinkRetry.ON);LinkRetry.note("10:00:15","read failed, socket might closed, read ret: -1",LinkRetry.ON);
        LinkRetry.note("10:00:40","not paired (phone app 차에 연결)",LinkRetry.OFF);LinkRetry.note("10:01:00","lost AA:BB:CC:DD:EE:FF \"x\"",LinkRetry.UNKNOWN);
        LinkRetry.note("10:01:05","내 폰",LinkRetry.OFF);
        String s=LinkRetry.lines().toString();
        check(s.equals("[10:00:05-10:00:15 x2 read failed, socket might closed, read ret: -1, carplay on, 10:00:40 not paired, carplay off, 10:01:00 lost XX:XX:XX:XX:XX:XX \"x\", carplay unknown, 10:01:05 failed, carplay off]"),s);
        com.i30pd.seconddisplay.Frame f=new com.i30pd.seconddisplay.Frame();
        check(!f.feed(LinkRetry.outLine())&&f.kind==com.i30pd.seconddisplay.Frame.BTLOG&&f.btlog.equals(LinkRetry.lines()),"the phone reads the same lines: "+LinkRetry.outLine());
        check(!f.feed("{\"btlog\":1,\"l\":[")&&f.kind==com.i30pd.seconddisplay.Frame.NONE,"a cut line: skipped");
        String rec=com.veloster.diagnostics.CarCrash.text(0,com.veloster.diagnostics.CarCrash.CRASH,"v","main",new RuntimeException(),null,java.util.Arrays.asList("log line"),com.veloster.diagnostics.ErrorLog.link);
        check(rec.contains("-- phone link --\n10:00:05-10:00:15 x2 ")&&rec.indexOf("phone link")<rec.indexOf("-- log --"),"in the car's record too: "+rec);
        for(int i=0;i<20;i++)LinkRetry.note("11:00:"+(10+i),"try "+i,LinkRetry.OFF);
        check(LinkRetry.lines().size()==8&&LinkRetry.lines().get(7).contains("try 19"),"the last eight");
        System.out.println("PASS: LinkRetryTest");
    }
}
