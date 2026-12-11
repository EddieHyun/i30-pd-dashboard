import com.veloster.vehicle.GearRatios;
import com.veloster.vehicle.GearRpm;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.VehicleProfile;

/** 파워트레인 (2026-12-11): the 7DCT's shafts and slip from 22 01A4, the gear waiting on the other shaft, each gear's rpm. */
public final class GearRpmTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static byte[] hex(String h){String[] p=h.trim().split(" ");byte[] b=new byte[p.length];for(int i=0;i<p.length;i++)b[i]=(byte)Integer.parseInt(p[i],16);return b;}
    public static void main(String[] a){
        // our car 11-17 09:12:55, 5th at 1542 rpm (pi MicomD): data after 62 01 A4
        Telemetry k=new Telemetry();
        k.obd(Telemetry.DID_CLUTCH,hex("FF FF E0 00 18 1A 2F 40 2A 3C 4D 4C 6C 0E AA FF FB F9 88 C3 42 08 07 05 05 F0 FC C0 FF 00 5E 00 5C 00"),1000);
        check(Math.abs(k.sample(Telemetry.DCT_SHAFT_ODD,1000).value-1543.7f)<0.05f&&Math.abs(k.sample(Telemetry.DCT_SHAFT_EVEN,1000).value-1956.4f)<0.05f,"input shafts x10 rpm");
        check(k.sample(Telemetry.DCT_SLIP_ODD,1000).value==-1.25f&&k.sample(Telemetry.DCT_SLIP_EVEN,1000).value==-414,"clutch slip x4 rpm, signed");
        check(k.sample(Telemetry.CLUTCH_ODD,1000).value==94&&k.sample(Telemetry.CLUTCH_EVEN,1000).value==92,"the clutch temperatures as before");
        float[] pk=GearRpm.fill(VehicleProfile.PETROL_DCT,null,new float[9]);
        check(GearRpm.ready(5,1543.7f,1956.4f,pk)==4,"5th driving: 4th waits on the even shaft");
        check(GearRpm.ready(6,2040f,1679.7f,pk)==5,"6th driving (11-17 09:13:16): 5th waits on the odd shaft");
        check(GearRpm.ready(3,1038f,977f,pk)==0,"an even shaft in no gear (3rd, 11-17 09:02:48): none");
        check(GearRpm.ready(5,1543.7f,200f,pk)==0&&GearRpm.ready(0,1500,1500,pk)==0,"a shaft under 300 rpm, no gear: none");
        // each gear's rpm: 7th at 100 km/h ~2100, 1st at 40 km/h ~5500; learned ratios win, a diesel has only learned ones
        check(Math.abs(100*pk[7]-2099)<5&&Math.abs(40*pk[1]-5480)<10,"the petrol 7DCT table: "+100*pk[7]+" / "+40*pk[1]);
        check(Float.isNaN(pk[0])&&Float.isNaN(GearRpm.perKmh(VehicleProfile.PETROL_DCT,null,8)),"no gear 0 or 8");
        GearRatios l=new GearRatios();for(long t=0;t<=3000;t+=100)l.update(t,7,2000,100,false);
        check(Math.abs(GearRpm.perKmh(VehicleProfile.PETROL_DCT,l,7)-20)<0.01f&&Math.abs(GearRpm.perKmh(VehicleProfile.PETROL_DCT,l,6)-pk[6])<0.01f,"a learned gear wins, the rest from the table");
        check(Float.isNaN(GearRpm.perKmh(VehicleProfile.DIESEL_DCT,null,3))&&GearRpm.perKmh(VehicleProfile.DIESEL_DCT,l,7)==20,"a diesel: learned only");
        check(Math.abs(GearRpm.perKmh(VehicleProfile.PETROL_MT,null,6)-Telemetry.mtPerKmh(6))<1e-4f,"a 6MT: its table");
        // what an rpm is
        check(GearRpm.state(6600,6500,4500,0)==GearRpm.OVER&&GearRpm.state(5000,6500,4500,0)==GearRpm.POWER&&GearRpm.state(3000,6500,4500,0)==GearRpm.OK
            &&GearRpm.state(1200,6500,4500,0)==GearRpm.LOW&&GearRpm.state(3700,6500,4500,3500)==GearRpm.COLD&&GearRpm.state(6600,6500,4500,3500)==GearRpm.OVER,"low / ok / power / cold / over");
        check(GearRpm.bandFrom(Float.NaN,6500)==4600&&GearRpm.bandFrom(5200,6500)==5200&&GearRpm.bandFrom(6800,6500)==4600,"the power band: learned, else 70 % of the redline");
        System.out.println("PASS GearRpmTest ("+checks+" checks)");
    }
}
