import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.Telemetry;

/** CarOutlet over Bluetooth (CarBtOut): the flag file's address/channel line, and the stream loop that ends with btOpen
 *  without touching the local outlet's switch. */
public final class CarBtOutTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        String[] t=CarOutlet.btTarget("b8:27:eb:80:30:90 7\n");
        check(t!=null&&t[0].equals("B8:27:EB:80:30:90")&&t[1].equals("7"),"address upper-cased, channel kept");
        t=CarOutlet.btTarget(" B8:27:EB:80:30:90");check(t!=null&&t[1].equals("22"),"default channel 22");
        check(CarOutlet.btTarget("B8:27:EB:80:30:90 99")[1].equals("22")&&CarOutlet.btTarget("B8:27:EB:80:30:90 x")[1].equals("22"),"bad channel -> 22");
        check(CarOutlet.btTarget("b8:27:eb:80:30:90 SDP")[1].equals("0"),"sdp -> 0 (by UUID)");
        check(CarOutlet.btTarget("")==null&&CarOutlet.btTarget(null)==null&&CarOutlet.btTarget("pi")==null,"no address, off");
        final Telemetry m=new Telemetry();m.tm(0,3000,true,1000);CarEngine.tick(m,1000,0);
        final java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
        CarOutlet.open=false;CarOutlet.btOpen=true;
        Thread c=new Thread(){public void run(){try{CarOutlet.stream(out,true);}catch(java.io.IOException e){throw new RuntimeException(e);}}};c.start();
        Thread.sleep(250);check(c.isAlive(),"runs on btOpen alone");CarOutlet.btOpen=false;c.join(2000);
        check(!c.isAlive(),"ends when btOpen goes false");
        String[] lines=out.toString("UTF-8").split("\n");
        check(lines.length==2&&lines[0].startsWith("{\"labels\":[")&&lines[1].startsWith("{\"seq\":"),"labels then the state: "+lines.length);
        String mf=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("apps/dashboard/AndroidManifest.xml")),"UTF-8");
        check(mf.contains("android.permission.BLUETOOTH\"")&&!mf.contains("BLUETOOTH_ADMIN")&&!mf.contains("android.permission.INTERNET"),"BLUETOOTH only");
        System.out.println("PASS: CarBtOutTest");
    }
}
