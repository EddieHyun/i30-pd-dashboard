import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.Grade;
import com.veloster.vehicle.Telemetry;

/** 경사 (owner 12-23): the slope from ESP12's accelerometer and the speed, on made-up drives as hscan sends them: a block every
 *  81 ms or so, the speed in 0.5 km/h steps, a quarter second late and as the speedometer has it, the accelerometer noisy. */
public final class GradeTest {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    /** A made-up car: its real speed (m/s, along the nose), the road, and what its bus says about it. */
    static final class Car{
        final Grade g=new Grade();final java.util.Random r=new java.util.Random(3);
        double v,t,offset;long ms=1000;float shown=Float.NaN,least,most;int gear=4,changes;boolean reverse;float pedal;
        final java.util.ArrayDeque<Double> late=new java.util.ArrayDeque<Double>();
        /** A busy head unit: nothing for 1.4 s, what waited in one go with every third block lost, two in step, nothing for 0.45 s (as logged on the car). */
        boolean busy;private double nextStall=2,stallTo;private long came;private int nth,lost;
        /** The speedometer: ahead of the car, by the most at 25 km/h (Grade.road's other way round). */
        static double said(double v){double k=Math.abs(v)*3.6;return k<20?k/.8:25+(k-20)/1.03;}
        /** sec seconds at a own acceleration (g) on slope % (nose up +). least / most: the shown figure over the last half. */
        void run(double sec,double a,double slope){
            least=Float.MAX_VALUE;most=-Float.MAX_VALUE;changes=0;double end=t+sec,half=t+sec/2;
            while(t<end){int gap=70+r.nextInt(23);double dt=gap/1000.0;t+=dt;ms+=gap;
                double was=v;v+=a*9.80665*dt;if(!reverse&&v<0||reverse&&v>0)v=0;
                late.add(v);double said=late.size()>3?late.remove():late.peek();
                float kmh=(float)(Math.round(said(said)*2)/2.0);
                float ax=(float)((v-was)/dt/9.80665+slope/100+offset/100+(r.nextDouble()-.5)*(v==0?.004:.02));
                long at=ms;
                if(busy){if(t>nextStall){boolean first=nth++%2==0;stallTo=t+(first?1.4:.45);nextStall=t+(first?1.6:2.5);}
                    if(t<stallTo){if(++lost%3==0)continue;at=Math.max(came+1,ms+(long)((stallTo-t)*1000));}   // all of them come when it is over
                    at=came=Math.max(came+1,at);}
                float n=g.feed(at,kmh,ax,gear,pedal,reverse);if(n!=shown&&!Float.isNaN(shown))changes++;shown=n;
                if(t>half){least=Math.min(least,n);most=Math.max(most,n);}}}
        void is(double lo,double hi,String what){check(least>=lo&&most<=hi,what+": "+least+" .. "+most);}
    }
    static Car at(double kmh){Car c=new Car();c.v=kmh/3.6;return c;}
    /** hscan's wheel speed (0x02, 0 km/h) and ESP12 (0x13) blocks. */
    static void feed(Telemetry m,long at,float g,boolean broken){int lon=Math.round((g*9.80665f+10.23f)*100);
        m.hscanPd(0xc7,0x02,new byte[]{0,0,0,0},at);m.hscanPd(0xc7,0x13,new byte[]{0,(byte)((lon&7)<<5),(byte)(lon>>3),(byte)(broken?2:0),0,0,0,0},at);}
    public static void main(String[] x){
        Grade.zero(0);
        Car c=at(60);c.run(1,0,0);check(Float.isNaN(c.shown),"no figure while it starts");
        c.run(20,0,0);c.is(0,0,"flat, steady");check(c.changes==0,"no flicker on the flat: "+c.changes);
        c.run(20,0,6);c.is(5,7,"uphill 6 %, steady");
        c=at(60);c.run(20,0,0);c.run(2.5,0,8);check(c.shown>=6,"a hill shows within 2.5 s: "+c.shown);
        c.run(5,0,8);c.run(6,.15,8);c.is(6,10,"uphill 8 %, accelerating");
        c.run(6,-.15,8);c.is(6,10,"uphill 8 %, braking");
        c.run(8,-.25,8);check(c.v==0,"stopped");c.run(8,0,8);c.is(7,9,"uphill 8 %, stopped");
        // moving off: the pedal first, the speed late
        c.pedal=20;c.gear=1;c.run(1,.2,8);check(c.shown>=6&&c.shown<=10,"moving off on a hill: "+c.shown);c.run(4,.2,8);c.is(6,11,"off up the hill");
        // hard launch on the flat with its shifts: no hill made up
        c=at(0);c.gear=1;c.run(8,0,0);c.is(0,0,"flat, stopped");c.pedal=90;
        for(int k=1;k<4;k++){c.gear=k;c.run(2,.42,0);check(Math.abs(c.most)<=3&&Math.abs(c.least)<=3,"flat, hard launch, gear "+k+": "+c.least+" .. "+c.most);}
        c.pedal=0;c.run(3,-.75,0);check(Math.abs(c.most)<=3&&Math.abs(c.least)<=3,"flat, hard braking: "+c.least+" .. "+c.most);
        // off from a stop, at each pace: the standing figure stays (it went 2 - 4 % downhill of it: the speedometer runs ahead)
        for(double go:new double[]{.1,.15,.19,.3})for(int road=-6;road<=6;road+=6){c=at(0);c.gear=1;c.run(8,0,road);c.pedal=30;float lo=99,hi=-99;
            while(c.v<30/3.6){c.run(.3,go,road);lo=Math.min(lo,c.least);hi=Math.max(hi,c.most);}
            c.pedal=0;c.run(3,0,road);lo=Math.min(lo,c.least);hi=Math.max(hi,c.most);check(lo>=road-2&&hi<=road+2,"off at "+go+" g on "+road+" %: "+lo+" .. "+hi);}
        // blocks late, in bunches and lost, while the speed changes: no hill made up (it swung 5 - 10 %), a real one still shows
        for(int road=-6;road<=6;road+=6){c=at(20);c.run(6,0,road);c.busy=true;float lo=99,hi=-99;
            for(int k=0;k<60;k++){c.run(.3,k%20<10?.18:-.17,road);lo=Math.min(lo,c.least);hi=Math.max(hi,c.most);}
            check(lo>=road-2&&hi<=road+2,"late blocks on "+road+" %: "+lo+" .. "+hi);c.run(8,0,road+5);c.is(road+4,road+6,"late blocks, the road 5 % steeper");}
        c=at(60);c.run(20,0,-7);c.is(-8,-6,"downhill 7 %");c.run(5,-.1,-7);c.is(-9,-5,"downhill, braking");
        // reverse: the figure stays the nose's
        c=new Car();c.reverse=true;c.gear=14;c.run(6,0,5);c.is(4,6,"stopped in R, nose up 5 %");c.run(3,-.1,5);c.run(6,0,5);c.is(4,6,"backing down, nose up 5 %");
        // values missing: a short gap keeps the slope, a long one starts over
        c=at(60);c.run(20,0,6);c.ms+=1200;c.run(3,0,6);c.is(5,7,"a 1.2 s gap");c.ms+=Telemetry.FAST_STALE_MS+1000;c.run(.3,0,6);check(Float.isNaN(c.shown),"a long gap starts over");
        // on the line between two figures: no flicker
        c=at(60);c.run(20,0,3.5);c.run(60,0,3.5);check(c.changes<=6,"3.5 %: "+c.changes+" changes in a minute");
        // 영점
        c=at(40);c.offset=1.2;c.run(10,0,0);check(!Grade.takeZero()&&Grade.zeroState==Grade.MOVING,"no zero while moving");
        c.run(4,-.3,0);c.v=0;c.run(1.5,0,0);check(!Grade.takeZero(),"not at once after stopping");
        c.run(6,0,0);check(Grade.canPress()&&Grade.press()&&Math.abs(Grade.zero-1.2f)<.3f,"zero taken: "+Grade.zero);
        c.run(3,0,0);c.is(0,0,"0 after the zero");int kept=Grade.saved();Grade.zero(0);Grade.load(kept);check(Grade.saved()==kept&&kept>90,"kept over a restart");
        c.pedal=20;c.run(4,.15,0);c.pedal=10;c.run(15,0,6);c.is(5,7,"6 % with the zero");
        check(Grade.press()&&Grade.zero==0,"the same button clears it, moving or not");
        c=new Car();c.run(9,0,5);check(Grade.zeroState==Grade.TILTED&&!Grade.press()&&Grade.zero==0,"on a 5 % hill: refused");
        Grade.load(900);check(Grade.zero==Grade.ZERO_MAX,"a damaged saved value is held to the cap");Grade.load(0);
        // shown: sign, unit, the figure sent stays %
        check("+4".equals(com.veloster.vehicle.Tiles.text(Telemetry.GRADE,4))&&"0".equals(com.veloster.vehicle.Tiles.text(Telemetry.GRADE,0))&&"—".equals(com.veloster.vehicle.Tiles.text(Telemetry.GRADE,Float.NaN)),"signed, 0 plain, none —");
        Telemetry.setGradeUnit(1);check("°".equals(Telemetry.UNITS[Telemetry.GRADE])&&Telemetry.displayValue(Telemetry.GRADE,7)==4f&&"-1.5".equals(com.veloster.vehicle.Tiles.text(Telemetry.GRADE,Telemetry.displayValue(Telemetry.GRADE,-3))),"degrees by 0.5");
        Telemetry.setGradeUnit(0);
        // through hscan's own blocks and the engine's tick: one figure per ESP12 block, — when the sensor says it is broken
        Telemetry m=new Telemetry();long at=50_000;
        for(int i=0;i<120;i++){at+=81;feed(m,at,.06f,false);CarEngine.tick(m,at,0);}
        Telemetry.Sample q=CarEngine.state.samples[Telemetry.GRADE];check(q.valid&&q.value==6,"stopped on 6 %: "+q.value);
        for(int i=0;i<40;i++){at+=81;feed(m,at,.06f,true);CarEngine.tick(m,at,0);}
        check(!CarEngine.state.samples[Telemetry.GRADE].valid,"— once the accelerometer reports a fault");
        System.out.println("GradeTest ok");
    }
}
