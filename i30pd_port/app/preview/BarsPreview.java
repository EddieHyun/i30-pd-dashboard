package com.veloster.vehicle;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * RPM 바에 토크 농담 (설정 → 주행 모드): every screen that shades its bar, at 0 %, 50 % and 100 % learned, in one sheet.
 * The telemetry is the 10-minute drive log at a position (rpm on the bars); the learned curve is made up (plateau 2500-4500
 * N·m, 203 PS near 5600): one pull (0 %: not sure anywhere), then CONF_N pulls through the lower half (50 %) or everything (100 %).
 * Usage: BarsPreview <log> <out dir> [position 0..1]
 */
public final class BarsPreview {
    static float synNm(float rpm){float[] r={1000,1500,2000,2500,3000,3900,4500,5000,5600,6000,6500,7000},k={15,22.5f,28.5f,31.2f,31.9f,32f,30.4f,28.4f,25.9f,24f,21.6f,19f};
        for(int i=0;i<r.length-1;i++)if(rpm<=r[i+1]){float u=(rpm-r[i])/(r[i+1]-r[i]);return(k[i]+(k[i+1]-k[i])*u)*9.80665f*0.97f;}return k[k.length-1]*9.80665f;}
    public static void main(String[] a)throws Exception{
        List<String> raw=new ArrayList<>();
        for(String line:Files.readAllLines(new File(a[0]).toPath(),StandardCharsets.UTF_8))if(line.startsWith("RAW "))raw.add(line.substring(4).replace(" ","").trim());
        File out=new File(a[1]);out.mkdirs();
        Theme.select(System.getProperty("preview.theme","n"));
        {String r=System.getProperty("preview.root","");File m=new File(r,"apps/dashboard/res/raw/chakra_petch_medium.ttf");
         if(m.isFile()){LambdaCluster.FACE=android.graphics.Typeface.createFromFile(m);LambdaCluster.FACE_BOLD=android.graphics.Typeface.createFromFile(new File(r,"apps/dashboard/res/raw/chakra_petch_bold.ttf"));}}
        float at=a.length>2?Float.parseFloat(a[2]):0.5f;int last=(int)(at*(raw.size()-1));
        Telemetry model=new Telemetry();long now=1_000_000;
        for(int n=0;n<=last;n++){feed(model,raw.get(n),now);now+=50;}
        PowerCurve pc=PowerCurve.shared();VehicleProfile prof=VehicleProfile.PETROL_DCT;
        int[] screens={ClusterPicker.F1,4,7,ClusterPicker.CLASSIC,10,17,22,ClusterPicker.NEON,ClusterPicker.TACHO,5};
        String[] names={"F1","퍼포먼스","쇼","클래식","랠리","야간","서킷","신스웨이브","RPM (타코)","레이스 (파워 밴드 줄 켬)"};
        int[] stage={0,50,100};BufferedImage[][] shot=new BufferedImage[screens.length][3];
        PowerBand.onBars=true;RaceRenderer.powerLine=true;
        for(int st=0;st<3;st++){
            pc.reset();for(int r=1500;r<6800;r+=25){float nm=synNm(r);pc.learn(r,nm,nm*r/7022f,95,85);}   // one pull: the curve, not yet sure
            int top=st==0?0:st==1?Math.round((2000+(prof.redline-500-2000)/2f)/100)*100:7000;   // 50 %: the lower half of 2000..redline-500 driven hard 20 times
            for(int n=0;n<PowerCurve.CONF_N;n++)for(int r=2000;r<Math.min(top,prof.redline+300);r+=100){float nm=synNm(r+50);pc.learn(r+50,nm,nm*(r+50)/7022f,95,85);}
            PowerCurve.Shade sh=pc.shade(prof.redline);System.out.println("stage "+stage[st]+": learned "+sh.pct+" % shown "+sh.shown+", rpm now "+model.snapshot(now)[0].value);
            for(int i=0;i<screens.length;i++){PitRenderer p=new PitRenderer();boolean f1=screens[i]==ClusterPicker.F1;
                if(!f1){p.setSymmetric(true);p.setPage(ClusterPicker.page(screens[i]));}
                BufferedImage img=null;for(int f=0;f<2;f++){img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);p.draw(new android.graphics.Canvas(img.createGraphics()),800,480,f1,model,now+f*600,0,false,null);}
                shot[i][st]=img;}
        }
        PowerBand.onBars=false;RaceRenderer.powerLine=false;
        int W=20+3*810,rowH=500,H=60+screens.length*rowH;
        BufferedImage sheet=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);Graphics2D g=sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setColor(new Color(0x101417));g.fillRect(0,0,W,H);
        g.setFont(new Font("Malgun Gothic",Font.BOLD,20));g.setColor(new Color(0x5fe3e0));
        g.drawString("RPM 바에 토크 농담 (켬) — 왼쪽 학습 0 % (지금과 같음) / 가운데 50 % (2000~3900 rpm만 확실) / 오른쪽 100 % · 진할수록 그 rpm 토크가 큼",20,34);
        for(int i=0;i<screens.length;i++){int y=60+i*rowH;g.setColor(new Color(0xe9eef1));g.drawString(names[i],20,y+12);
            for(int st=0;st<3;st++)g.drawImage(shot[i][st],20+st*810,y+18,null);}
        g.dispose();ImageIO.write(sheet,"png",new File(out,"bars_sheet.png"));
    }
    private static void feed(Telemetry model,String hex,long now){
        byte[] b=new byte[hex.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
        if(b.length<12)return;
        int n=b[9]&255,i=11;
        for(int k=0;k<n&&i+2<=b.length;k++){int f=b[i]&255,l=b[i+1]&255;if(i+2+l>b.length)break;byte[] p=new byte[l];System.arraycopy(b,i+2,p,0,l);model.hscanPd(0xc7,f,p,now);i+=2+l;}
    }
}
