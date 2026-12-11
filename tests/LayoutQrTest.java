import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.i30pd.seconddisplay.Pages;
import com.veloster.vehicle.CustomLayout;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 커스텀 화면 QR (owner 12-11): web → phone, end to end. The editor's own code (docs/layout/codec.js with qrcodegen.js, run
 *  by node: tests/layout_qr.cjs) makes the file, the link and the QR code of each layout; the phone's side reads the code
 *  with the ZXing part the app carries (QrScan's reader), unpacks the link (CustomLayout.unpack), checks it as the car does
 *  and turns it into a 칸 배치 page (Pages.fromLayout) that sends back the same file. Sizes: a usual layout (10 to 16 tiles)
 *  fits QR version 25 (owner: past 25 the page warns, past 40 it saves a file instead); the 32-tile worst case is printed.
 *  Needs node 18+ (CompressionStream); without it the test says so and passes, except on CI. */
public final class LayoutQrTest {
    static int checks;
    static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}

    /** A layout as the editor keeps it: n tiles in reading order, w x h each, values in turn, every third with a name, a scale and a warning. */
    static String layout(String name,int n,int w,int h,boolean dressed){
        String[] sig={"rpm","speed","boost","coolant","oil","intake","accel","brake","throttle","battery","avg_fuel","range","ambient","lat_g","lon_g","fuel_level","tpms","clutch_dct"};
        String[] style={null,"ring","arc","vbar"};
        StringBuilder b=new StringBuilder("{\"name\":\""+name+"\",\"tiles\":[");
        for(int i=0;i<n;i++){int x=i*w%12,y=i*w/12*h;if(i>0)b.append(',');
            String kind=i==1?"gear":i%3==0?"num":"bar";
            b.append("{\"kind\":\"").append(kind).append('"');
            if(kind.equals("bar")&&style[i%4]!=null)b.append(",\"style\":\"").append(style[i%4]).append('"');
            if(!kind.equals("gear"))b.append(",\"sig\":\"").append(sig[i%sig.length]).append('"');
            b.append(",\"x\":").append(x).append(",\"y\":").append(y).append(",\"w\":").append(w).append(",\"h\":").append(h);
            if(dressed||i%3==2)b.append(",\"label\":\"").append(dressed?"긴 이름 칸 번호 "+i+" 끝":"칸 "+i).append('"');
            if(dressed||i%3==2)b.append(",\"range\":[-1,").append(100+i).append("],\"warn\":{\"hi\":").append(90+i).append(",\"lo\":").append(i).append('}');
            b.append('}');}
        return b.append("]}").toString();
    }
    /** The QR code's modules as a grey picture, 4 px a module and the quiet zone around: what a camera frame of it reads. */
    static final class Modules extends LuminanceSource {
        final byte[] px;
        Modules(String[] rows,int k){super((rows.length+8)*k,(rows.length+8)*k);int s=getWidth();px=new byte[s*s];java.util.Arrays.fill(px,(byte)255);
            for(int y=0;y<rows.length;y++)for(int x=0;x<rows.length;x++)if(rows[y].charAt(x)=='1')for(int a=0;a<k;a++)for(int c=0;c<k;c++)px[((y+4)*k+a)*s+(x+4)*k+c]=0;}
        @Override public byte[] getRow(int y,byte[] row){int w=getWidth();if(row==null||row.length<w)row=new byte[w];System.arraycopy(px,y*w,row,0,w);return row;}
        @Override public byte[] getMatrix(){return px;}
    }

    public static void main(String[] a)throws Exception{
        String[] lays={layout("기본 10칸",10,3,2,false),layout("12칸",12,3,1,false),layout("16칸 이름",16,3,1,false),layout("16칸 다 채움",16,3,1,true),
            layout("32칸",32,1,1,false),layout("32칸 다 채움",32,1,1,true)};
        Process pr;
        try{pr=new ProcessBuilder("node","tests/layout_qr.cjs").redirectErrorStream(true).start();}
        catch(java.io.IOException e){if(System.getenv("CI")!=null)throw new AssertionError("node is needed on CI");System.out.println("LayoutQrTest SKIP (no node)");return;}
        try(OutputStream o=pr.getOutputStream()){for(String l:lays)o.write((l+"\n").getBytes(StandardCharsets.UTF_8));}
        List<String> out=new ArrayList<String>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(pr.getInputStream(),StandardCharsets.UTF_8))){for(String l;(l=r.readLine())!=null;)out.add(l);}
        check(pr.waitFor()==0&&out.size()==lays.length*3,"node ran the editor's code: "+out);
        java.util.Map<DecodeHintType,Object> hints=new java.util.EnumMap<DecodeHintType,Object>(DecodeHintType.class);hints.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
        for(int i=0;i<lays.length;i++){
            String file=out.get(3*i).substring(5),link=out.get(3*i+1).substring(5),qr=out.get(3*i+2);
            CustomLayout want=CustomLayout.parse(file);
            check(link.startsWith(CustomLayout.LINK)&&CustomLayout.unpack(link).equals(file),"the link carries the file: "+i);
            String[] q=qr.split(" ");check(!q[1].equals("none"),"layout "+i+" fits a QR code");
            int version=Integer.parseInt(q[1]);String[] rows=q[3].split("/");
            String read=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new Modules(rows,4))),hints).getText();
            check(read.equals(link),"the phone's reader reads the link back: "+i);
            CustomLayout got=CustomLayout.parse(CustomLayout.unpack(read));
            check(got.n==want.n&&got.hash==want.hash&&got.dropped==0&&got.unknown==0,"the same layout on the phone: "+i);
            Pages.Page p=Pages.fromLayout(got);
            check(p.tiles.size()==got.n&&CustomLayout.parse(Pages.carLayout(p)).hash==got.hash,"as a 칸 배치 page it sends the same layout back to the car: "+i);
            System.out.printf(java.util.Locale.US,"  %-12s %2d tiles: file %5d B, link %4d B, QR version %2d (%d modules)%n",got.name,got.n,file.getBytes(StandardCharsets.UTF_8).length,link.length(),version,rows.length);
            if(i<4)check(version<=25,"a usual layout (10 to 16 tiles) fits version 25: "+got.name+" "+version);
        }
        System.out.println("PASS LayoutQrTest ("+checks+" checks)");
    }
}
