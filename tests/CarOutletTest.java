import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.Telemetry;

/** 데이터 엔진 6단계: the outlet's lines — hello, labels, then each new published state once, values in label order (null when
 *  not valid); the client loop ends when the outlet closes. Off by default, on a local socket (no INTERNET permission). */
public final class CarOutletTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        check(!CarOutlet.open,"off by default");
        final Telemetry m=new Telemetry();m.tm(7,88.5f,true,1000);m.tm(0,3200,true,1000);
        CarEngine.tick(m,1000,0);
        final java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
        CarOutlet.open=true;
        Thread c=new Thread(){public void run(){try{CarOutlet.stream(out);}catch(java.io.IOException e){throw new RuntimeException(e);}}};c.start();
        Thread.sleep(250);CarEngine.tick(m,1050,0);Thread.sleep(250);CarOutlet.open=false;c.join(2000);
        check(!c.isAlive(),"the client loop ends when the outlet closes");
        String[] all=out.toString("UTF-8").split("\n");
        check(all.length==5&&all[0].startsWith("{\"hello\":"+CarOutlet.PROTO+",")&&all[2].startsWith("{\"cfg\":1,\"full\":true,"),"hello, labels, the settings, two states, each once: "+all.length);
        String[] lines={all[1],all[3],all[4]};
        check(lines[0].startsWith("{\"labels\":[")&&lines[0].contains("\""+Telemetry.LABELS[7].replace("\"","\\\"")+"\""),"labels first");
        check(lines[1].contains("\"seq\":1,")&&lines[2].contains("\"seq\":2,"),"the states in order");
        String v=lines[2].substring(lines[2].indexOf("\"v\":[")+5,lines[2].length()-2);String[] f=v.split(",");
        check(f.length==Telemetry.LABELS.length&&f[0].equals("3200.0")&&f[7].equals("88.5")&&f[1].equals("null"),"values in label order: "+f[0]+" "+f[7]+" "+f[1]);
        String vd=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("shared/src/com/veloster/vehicle/VehicleDash.java")),"UTF-8"),
            mf=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("apps/dashboard/AndroidManifest.xml")),"UTF-8");
        check(vd.contains("\"i30pd_engine_out\")")&&vd.contains("new android.net.LocalServerSocket(CarOutlet.NAME)")&&!mf.contains("android.permission.INTERNET"),"a local socket behind a file switch, no network permission");
        System.out.println("PASS: CarOutletTest");
    }
}
