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
 * RPM 바에 파워 밴드 (설정 → 주행 모드): every screen that draws the marks, option off and on, side by side in one sheet.
 * The telemetry is the 10-minute drive log at a position (rpm on the bars); the learned curve is made up (plateau 2500-4500
 * N·m, 203 PS near 5600), as if a few hard pulls had been driven.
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
        PowerCurve pc=PowerCurve.shared();for(int r=1500;r<6800;r+=25){float nm=synNm(r);pc.learn(r,nm,nm*r/7022f,95,85);}
        float[] z=pc.zones();System.out.println("torque band "+z[0]+"-"+z[1]+", power band "+z[2]+"-"+z[3]+", rpm now "+model.snapshot(now)[0].value);
        int[] screens={ClusterPicker.F1,4,7,ClusterPicker.CLASSIC,10,17,22,ClusterPicker.NEON,ClusterPicker.TACHO};
        String[] names={"F1","퍼포먼스","쇼","클래식","랠리","야간","서킷","신스웨이브","RPM (타코)"};
        BufferedImage[][] shot=new BufferedImage[screens.length][2];
        for(int i=0;i<screens.length;i++)for(int on=0;on<2;on++){
            PowerBand.onBars=on==1;PitRenderer p=new PitRenderer();boolean f1=screens[i]==ClusterPicker.F1;
            if(!f1){p.setSymmetric(true);p.setPage(ClusterPicker.page(screens[i]));}
            BufferedImage img=null;for(int f=0;f<2;f++){img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);p.draw(new android.graphics.Canvas(img.createGraphics()),800,480,f1,model,now+f*600,0,false,null);}
            shot[i][on]=img;ImageIO.write(img,"png",new File(out,"bars_"+i+"_"+(on==1?"on":"off")+".png"));}
        PowerBand.onBars=false;
        int W=1640,rowH=500,H=60+screens.length*rowH;
        BufferedImage sheet=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);Graphics2D g=sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setColor(new Color(0x101417));g.fillRect(0,0,W,H);
        g.setFont(new Font("Malgun Gothic",Font.BOLD,20));g.setColor(new Color(0x5fe3e0));
        g.drawString("RPM 바에 파워 밴드 — 왼쪽 끔(기존) / 오른쪽 켬 · 파랑 = 최대 토크 95 %↑ "+(int)z[0]+"-"+(int)z[1]+" · 주황 = 최대 출력 95 %↑ "+(int)z[2]+"-"+(int)z[3]+" rpm",20,34);
        for(int i=0;i<screens.length;i++){int y=60+i*rowH;g.setColor(new Color(0xe9eef1));g.drawString(names[i],20,y+12);
            g.drawImage(shot[i][0],20,y+18,null);g.drawImage(shot[i][1],830,y+18,null);}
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
