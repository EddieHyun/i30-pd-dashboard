import com.veloster.vehicle.RevMatch;
import com.veloster.vehicle.Telemetry;

/** 6MT downshift targets: speed x the 1.6 T-GDi 6MT ratios, only gears the engine can take, the rev-match window. */
public final class RevMatchTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        int[] g=new int[3];float[] r=new float[3];
        // 4th at 80 km/h: 3rd 3750, 2nd 5700; 1st (9600) would over-rev and is left out
        int n=RevMatch.targets(80,4,6500,g,r);
        check(n==2&&g[0]==3&&r[0]==3750&&g[1]==2&&r[1]==5700,"4th 80 km/h: 3rd 3750, 2nd 5700, no 1st");
        // 6th at 96 km/h: 5th 2700, 4th 3400, 3rd 4500 (2nd 6800 is past the redline, a 4th gear down is not offered)
        n=RevMatch.targets(96,6,6500,g,r);
        check(n==3&&r[0]==2700&&r[1]==3400&&r[2]==4500,"6th 96 km/h: three gears down");
        // a raised redline lets 2nd in from 5th at 100 km/h (7100)
        check(RevMatch.targets(100,5,6500,g,r)==2&&RevMatch.targets(100,5,7200,g,r)==3,"the redline decides which gears show");
        // too slow, unknown gear, 1st gear, neutral: nothing
        check(RevMatch.targets(8,4,6500,g,r)==0&&RevMatch.targets(80,Float.NaN,6500,g,r)==0&&RevMatch.targets(30,1,6500,g,r)==0,"nothing below 10 km/h, without a gear, or in 1st");
        // below 1500 rpm is left out: 6th to 5th at 50 km/h is 1400
        n=RevMatch.targets(50,6,6500,g,r);check(n>0&&g[0]==4,"a gear that would lug (5th 1400) is left out");
        // the match window: within 100 rpm of the 3rd-gear target
        check(RevMatch.matched(3720,80,4,6500)==3&&RevMatch.matched(3860,80,4,6500)==0&&RevMatch.matched(5650,80,4,6500)==2,"rev match within 100 rpm");
        check(Float.isNaN(Telemetry.mtRpmIn(80,7))&&Telemetry.mtRpmIn(80,3)==3750,"mtRpmIn: 3rd at 80 km/h, no 7th");
        // learned ratios (7DCT): a gear counts after 1.5 s steady above 20 km/h with the clutch closed
        com.veloster.vehicle.GearRatios lr=new com.veloster.vehicle.GearRatios();
        lr.update(0,3,1800,60,false);lr.update(1000,3,1800,60,false);check(Float.isNaN(lr.rpmIn(80,3)),"not before 1.5 s");
        lr.update(1600,3,1800,60,false);check(lr.rpmIn(80,3)==2400,"3rd learned: 30 rpm per km/h, 2400 at 80");
        lr.update(1700,4,1500,60,false);lr.update(2000,4,9999,10,false);check(Float.isNaN(lr.rpmIn(80,4)),"a new gear starts its hold; under 20 km/h never counts");
        // 7DCT right after the start (owner 12-13): a gear not learned yet uses the 7DCT table, a learned one its own value; a diesel waits
        com.veloster.vehicle.VehicleProfile dct=com.veloster.vehicle.VehicleProfile.of(com.veloster.vehicle.VehicleProfile.Fuel.PETROL,com.veloster.vehicle.VehicleProfile.Trans.DCT);
        com.veloster.vehicle.VehicleProfile dsl=com.veloster.vehicle.VehicleProfile.of(com.veloster.vehicle.VehicleProfile.Fuel.DIESEL,com.veloster.vehicle.VehicleProfile.Trans.DCT);
        check(RevMatch.rpmIn(dct,null,80,3)==4250&&RevMatch.rpmIn(dct,lr,80,3)==2400&&RevMatch.rpmIn(dct,lr,80,2)==6550,"DCT: the table (3rd 6.594 x 8.1 at 80 = 4250) until learned");
        check(Float.isNaN(RevMatch.rpmIn(dsl,null,80,3))&&RevMatch.rpmIn(dsl,lr,80,3)==2400&&Float.isNaN(RevMatch.rpmIn(dct,null,Float.NaN,3)),"diesel: learned only");
        {int[] gg=new int[3];float[] rr=new float[3];Telemetry.Sample[] ss=new Telemetry.Sample[9];for(int i=0;i<ss.length;i++)ss[i]=new Telemetry.Sample(Float.NaN,false,false,false,false,0);
         ss[8]=new Telemetry.Sample(5,true,false,true,false,0);ss[7]=new Telemetry.Sample(80,true,false,true,false,0);check(RevMatch.targets(ss,dct,null,gg,rr)==1&&gg[0]==4&&rr[0]==3100,"DCT at start: 4th's target from the table (4.756 x 8.1 x 80 = 3082 -> 3100)");}
        // kept across starts: encode / restore, only for the same gearbox
        String saved=lr.encode("PETROL_DCT");com.veloster.vehicle.GearRatios back=new com.veloster.vehicle.GearRatios();
        back.restore(saved,"PETROL_DCT");check(back.rpmIn(80,3)==2400&&Float.isNaN(back.perKmh(4)),"restored: 3rd learned, 4th not");
        back.restore(saved,"DIESEL_DCT");check(Float.isNaN(back.perKmh(3)),"another gearbox: nothing restored");
        back.restore("PETROL_DCT:1,2,x",  "PETROL_DCT");check(Float.isNaN(back.perKmh(1)),"damaged: nothing");
        int ch=lr.changes();lr.reset();check(lr.changes()!=ch&&Float.isNaN(lr.perKmh(3)),"지우기: nothing learned, a save is due");
        // 람다 downshift sounds: once as the blip lands on a gear's target, a different gear at once, the same not within 800 ms
        RevMatch.Cue q=new RevMatch.Cue();
        check(q.fire(0,0)==0&&q.fire(1,100)==1&&q.fire(1,140)==0,"one sound per landing, not every frame in the window");
        check(q.fire(2,300)==2&&q.fire(0,400)==0&&q.fire(2,500)==0&&q.fire(0,600)==0&&q.fire(2,1200)==2,"another gear at once; the same gear again after 800 ms");
                System.out.println("PASS "+checks+" rev-match checks");
    }
}
