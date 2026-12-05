import com.veloster.vehicle.Glide;

public final class GlideTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    private static boolean near(float a,float b){return Math.abs(a-b)<.01f;}
    public static void main(String[] args){
        Glide g=new Glide();
        check(near(g.value(1000,1000,1040),1000),"one sample: no trend yet");
        check(near(g.value(1100,1080,1080),1100),"at the sample: the sample");
        check(near(g.value(1100,1080,1120),1150),"half an interval on: half a step ahead");
        check(near(g.value(1100,1080,1160),1200),"one interval on: one step ahead");
        check(near(g.value(1100,1080,1240),1200),"no further than one step");
        check(near(g.value(1100,1080,1290),1100),"no new sample for 2.5 intervals: the value stopped changing");
        check(near(g.value(1090,1500,1540),1090),"after a long gap there is no trend");
        g.reset();g.value(6000,0,0);
        check(near(g.value(4000,80,120),4000),"a gear change (25000 rpm/s) is not a trend");
        check(near(g.value(3900,160,200),3850),"falling: ahead downwards");
        g.reset();
        check(near(g.value(2000,500,540),2000),"after a reset: one sample again");
        // the dashboard: one snapshot (taken by the engine's tick at 1000, the rpm then 20 ms old) drawn on two frames
        com.veloster.vehicle.Telemetry.Sample[] a={new com.veloster.vehicle.Telemetry.Sample(2000,true,false,true,false,20)},b={new com.veloster.vehicle.Telemetry.Sample(2100,true,false,true,false,20)},b2=b.clone();
        Glide.rpm(a,1000,1000);Glide.rpm(b,1080,1090);float first=b[0].value;Glide.rpm(b2,1080,1107);
        check(first>2100&&b2[0].value>first,"the same sample on the next frame keeps its trend ("+first+" then "+b2[0].value+")");
        // bars (2026-12-05): speed, pedal and boost bars glide, their numbers do not; another signal or another value as it is
        {com.veloster.vehicle.Telemetry.Sample[] s=new com.veloster.vehicle.Telemetry.Sample[20],t=new com.veloster.vehicle.Telemetry.Sample[20];
         for(int i=0;i<20;i++){s[i]=new com.veloster.vehicle.Telemetry.Sample(10,true,false,true,false,0);t[i]=new com.veloster.vehicle.Telemetry.Sample(i==9?0:20,true,false,true,false,0);}
         Glide.bars(s,1000,1000);Glide.bars(t,1080,1120);
         check(near(Glide.bar(7,20),25),"speed bar half an interval ahead ("+Glide.bar(7,20)+")");
         check(near(Glide.bar(7,21),21),"not this frame's speed: as it is");
         check(near(Glide.bar(2,20),20),"coolant has no bar glide");
         check(near(Glide.bar(9,0),0),"pedal falling to 0: never below 0 ("+Glide.bar(9,0)+")");
         check(near(Glide.bar(com.veloster.vehicle.Telemetry.BOOST,20),25),"boost bar glides too");
         check(Float.isNaN(Glide.bar(7,Float.NaN)),"no value: none");}
        System.out.println("PASS "+checks+" glide checks");
    }
}
