import com.veloster.vehicle.BtUpdate;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.EnginePackIn;
import java.io.File;

/** 녹음 엔진음 음원팩 over the phone link: only the pinned size and sha, parts in order (a resume goes back to what the car
 *  has), the whole checked again at end; bytes that are not the pack are refused and not kept. */
public final class EnginePackInTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String r(String a){int i=a.indexOf("\"r\":\"");return a.substring(i+5,a.indexOf('"',i+5));}
    static long got(String a){int i=a.indexOf("\"got\":");if(i<0)return -1;int e=i+6;while(e<a.length()&&Character.isDigit(a.charAt(e)))e++;return Long.parseLong(a.substring(i+6,e));}
    public static void main(String[] args){com.veloster.vehicle.SettingsLayout.TRIAL_SOUNDS=true;
        File dir=new File(System.getProperty("java.io.tmpdir"),"vn-packin-"+System.nanoTime());check(dir.mkdirs(),"folder");
        try{
            check(r(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"ask\"}")).equals("busy"),"no folder yet: busy");
            EnginePackIn.use(dir);
            String a=CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"ask\"}");
            check(r(a).equals("idle")&&a.contains("\"have\":0")&&got(a)==0&&!EnginePackIn.ready,"nothing yet: "+a);
            check(r(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"begin\",\"sha\":\""+EnginePackIn.SHA.replace('1','2')+"\",\"size\":"+EnginePackIn.SIZE+"}")).equals("bad"),"another sha: bad");
            check(r(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"begin\",\"sha\":\""+EnginePackIn.SHA+"\",\"size\":5}")).equals("bad"),"another size: bad");
            String begin="{\"cmd\":\"pack\",\"a\":\"begin\",\"sha\":\""+EnginePackIn.SHA+"\",\"size\":"+EnginePackIn.SIZE+"}";
            check(got(CarOutlet.command(begin))==0,"from 0");
            byte[] b=new byte[6144];String d=BtUpdate.b64(b,0,b.length);
            check(got(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"part\",\"o\":0,\"d\":\""+d+"\"}"))==6144,"first part");
            check(got(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"part\",\"o\":0,\"d\":\""+d+"\"}"))==6144,"the same part again: not twice");
            check(got(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"part\",\"o\":20000,\"d\":\""+d+"\"}"))==6144,"a gap: back to what it has");
            check(got(CarOutlet.command(begin))==6144,"a new begin resumes");
            check(r(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"part\",\"o\":6144,\"d\":\"@@@@\"}")).equals("bad"),"not base64: bad");
            check(got(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"end\"}"))==6144,"end before all: what it has");
            long o=6144;while(o<EnginePackIn.SIZE){int n=(int)Math.min(b.length,EnginePackIn.SIZE-o);
                String x=CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"part\",\"o\":"+o+",\"d\":\""+BtUpdate.b64(b,0,n)+"\"}");o+=n;check(got(x)==o,"part at "+o+": "+x);}
            String e=CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"end\"}");
            check(r(e).equals("fail")&&e.contains("sha256")&&!new File(dir,EnginePackIn.PART).exists()&&!EnginePackIn.ready,"not the pack: refused, not kept: "+e);
            check(got(CarOutlet.command("{\"cmd\":\"pack\",\"a\":\"ask\"}"))==0,"starts again from 0");
        }finally{for(File f:dir.listFiles())f.delete();dir.delete();}
        System.out.println("PASS: EnginePackInTest");
    }
}
