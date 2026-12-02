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
 * 출력·토크 screen proposal (PowerCluster): replays the car's own hscan logs (12-01 evening pulls: 207 PS @5820, 29.4 kgf·m
 * @4555) through Telemetry.hscanPd and the screen's tick(), so the curve and the runs are what the app would have learned, then
 * renders the four views, the floating / race one-liners and the comparison sheets.
 * Usage: PowerPreview <repo root> <out dir> <log>...   (logs in drive order; the dump has no clock: 25 ms a frame is assumed)
 */
public final class PowerPreview {
    static final long STEP=25;static boolean LOGRUNS=true;
    static Telemetry feedTo(PowerCluster k,DriveStats st,List<String> raw,int upTo,long[] clock,Telemetry m){
        for(int n=0;n<=upTo&&n<raw.size();n++){
            String hex=raw.get(n);byte[] b=new byte[hex.length()/2];
            for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
            if(b.length<12)continue;int c=b[9]&255,i=11;
            for(int q=0;q<c&&i+2<=b.length;q++){int f=b[i]&255,l=b[i+1]&255;if(i+2+l>b.length)break;byte[] p=new byte[l];System.arraycopy(b,i+2,p,0,l);m.hscanPd(0xc7,f,p,clock[0]);i+=2+l;}
            Telemetry.Sample[] s=m.snapshot(clock[0]);st.update(s,clock[0]);PowerCurve.Run was=k.pc.last;k.background(s,clock[0]);
            if(k.pc.last!=was&&LOGRUNS)System.out.println("run "+n+": "+k.pc.last.peakPs+" PS @"+k.pc.last.peakPsRpm+" start "+k.pc.last.startKmh+" km/h, "+k.pc.last.seconds()+" s, 0-100 "+k.pc.last.t0100+", 60-120 "+k.pc.last.t60120);
            clock[0]+=STEP;
        }
        return m;
    }
    static List<String> read(String f)throws Exception{
        List<String> raw=new ArrayList<>();
        for(String line:Files.readAllLines(new File(f).toPath(),StandardCharsets.UTF_8))if(line.startsWith("RAW "))raw.add(line.substring(4).replace(" ","").trim());
        return raw;
    }
    static BufferedImage shot(PowerCluster k,Telemetry m,DriveStats st,long now,int view,VehicleProfile prof){
        k.view=view;BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();g.setColor(new Color(0x06080a));g.fillRect(0,0,800,480);
        g.setColor(new Color(0x0c1216));g.fillRect(0,0,800,52);g.setColor(new Color(0x8b979d));g.setFont(new Font("Malgun Gothic",Font.PLAIN,18));
        g.drawString("i30 계기판  ·  출력·토크  (시안, 헤더 생략)",16,32);g.dispose();
        android.graphics.Canvas c=new android.graphics.Canvas(img.createGraphics());
        k.frame(c,m.snapshot(now),m,st,prof,now,null);k.frame(c,m.snapshot(now),m,st,prof,now+500,null);   // second frame: the cached art settles after the 500 ms rebuild gate
        return img;
    }
    /** Counts what a frame hands the canvas (the cached pictures are drawn into other canvases and not counted). */
    static final class Count extends android.graphics.Canvas {
        int bmp,path,text,line,shape;
        Count(Graphics2D g){super(g);}
        @Override public void drawBitmap(android.graphics.Bitmap b,float x,float y,android.graphics.Paint p){bmp++;super.drawBitmap(b,x,y,p);}
        @Override public void drawPath(android.graphics.Path q,android.graphics.Paint p){path++;super.drawPath(q,p);}
        @Override public void drawText(String s,float x,float y,android.graphics.Paint p){text++;super.drawText(s,x,y,p);}
        @Override public void drawLine(float a,float b,float c,float d,android.graphics.Paint p){line++;super.drawLine(a,b,c,d,p);}
        @Override public void drawRect(float l,float tt,float r,float bb,android.graphics.Paint p){shape++;super.drawRect(l,tt,r,bb,p);}
        @Override public void drawRoundRect(android.graphics.RectF r,float rx,float ry,android.graphics.Paint p){shape++;super.drawRoundRect(r,rx,ry,p);}
        @Override public void drawCircle(float x,float y,float r,android.graphics.Paint p){shape++;super.drawCircle(x,y,r,p);}
        public String toString(){return "bitmap "+bmp+", text "+text+", line "+line+", shape "+shape+", path "+path;}
    }
    /** A made-up 1.6 T-GDi torque curve for the synthetic run (N·m): plateau 2500-4500, 203 PS at 5600. */
    static float synNm(float rpm){float[] r={1000,1500,2000,2500,3000,3900,4500,5000,5600,6000,6500,7000},k={15,22.5f,28.5f,31.2f,31.9f,32f,30.4f,28.4f,25.9f,24f,21.6f,19f};
        for(int i=0;i<r.length-1;i++)if(rpm<=r[i+1]){float u=(rpm-r[i])/(r[i+1]-r[i]);return(k[i]+(k[i+1]-k[i])*u)*9.80665f*0.97f;}return k[k.length-1]*9.80665f;}
    static void save(File out,String name,BufferedImage i)throws Exception{ImageIO.write(i,"png",new File(out,name+".png"));}
    static BufferedImage scale(BufferedImage s,double f){
        BufferedImage o=new BufferedImage((int)(s.getWidth()*f),(int)(s.getHeight()*f),BufferedImage.TYPE_INT_RGB);Graphics2D g=o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(s,0,0,o.getWidth(),o.getHeight(),null);g.dispose();return o;
    }
    static void caption(Graphics2D g,String s,int x,int y,int size,Color c){g.setColor(c);g.setFont(new Font("Malgun Gothic",Font.BOLD,size));g.drawString(s,x,y);}

    public static void main(String[] a)throws Exception{
        String root=a[0];File out=new File(a[1]);out.mkdirs();
        Theme.select(System.getProperty("preview.theme","n"));Telemetry.setTorqueUnit(Integer.getInteger("preview.torque",1));
        {File m=new File(root,"apps/dashboard/res/raw/chakra_petch_medium.ttf");if(m.isFile()){LambdaCluster.FACE=android.graphics.Typeface.createFromFile(m);LambdaCluster.FACE_BOLD=android.graphics.Typeface.createFromFile(new File(root,"apps/dashboard/res/raw/chakra_petch_bold.ttf"));}}
        VehicleProfile prof=VehicleProfile.PETROL_DCT;
        PowerCluster k=new PowerCluster();DriveStats st=new DriveStats();long[] clock={1_000_000};
        Telemetry m=null;
        for(int i=2;i<a.length;i++){Telemetry t=new Telemetry();feedTo(k,st,read(a[i]),Integer.MAX_VALUE,clock,t);m=t;}
        System.out.println("learned bins "+k.pc.bins()+", best run "+(k.pc.best==null?"none":k.pc.best.peakPs+" PS @"+k.pc.best.peakPsRpm+" 0-100 "+k.pc.best.t0100+" 60-120 "+k.pc.best.t60120+" n "+k.pc.best.n)+", last "+(k.pc.last==null?"none":k.pc.last.peakPs));
        // the logs hold one pull of 1 s or more (89-111 km/h): a 0-100 / 60-120 run is made up here (ref torque x 0.97, the learned gear ratios,
        // 1.5 t, drag, shifts at 6300 rpm with a 0.35 s lift) so the 풀가속 tab shows its times; it is the 마지막 런, the logged pull stays 최고 런
        PowerCurve.Run real=k.pc.best,syn=new PowerCurve.Run();
        {float kmh=0,tms=0;int g=1;double v=0;long t0=clock[0];float shiftUntil=-1;
         while(v<135/3.6&&tms<14000){float kk=st.ratios.rpmIn(100,g)/100f;float rpm=Math.max(1500,(float)(v*3.6)*kk);
            if(shiftUntil>tms){v-=0.04*0.6;rpm=(float)(v*3.6)*st.ratios.rpmIn(100,g+1)/100f;syn.add(t0+(long)tms,rpm,0,0,(float)(v*3.6));tms+=40;continue;}
            float nm=synNm(Math.min(rpm,6900));float ps=nm*rpm/PowerCluster.PS_DIV;
            double f=nm*kk*0.37699*0.9,drag=0.5*1.2*0.65*v*v+190,acc=Math.min((f-drag)/1500.0,7.0);
            if(rpm>=6300&&g<7){g++;shiftUntil=tms+350;}
            syn.add(t0+(long)tms,rpm,nm,ps,(float)(v*3.6));v+=acc*0.04;tms+=40;}
         k.pc.last=syn;System.out.println("synthetic run: "+syn.peakPs+" PS 0-100 "+syn.t0100+" 60-120 "+syn.t60120+" "+syn.seconds()+" s");}
        // the moment shown: mid-pull of the 12-01 evening run (frame 13282 of can_eve_pt: 3rd to 4th gear, 207 PS)
        List<String> eve=read(a[a.length-1]);Telemetry live=new Telemetry();long[] c2={clock[0]};
        feedTo(k,st,eve,13283,c2,live);long now=c2[0];k.pc.last=syn;
        BufferedImage[] v=new BufferedImage[4];
        for(int i=0;i<4;i++){if(i==3)k.pc.cur=null;v[i]=shot(k,live,st,now,i,prof);save(out,"view"+(i+1)+"_"+new String[]{"dyno","traction","powerband","run"}[i],v[i]);}
        for(int i=0;i<4;i++){k.view=i;BufferedImage tmp=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);Count cc=new Count(tmp.createGraphics());
            k.frame(cc,live.snapshot(now),live,st,prof,now,null);cc=new Count(tmp.createGraphics());k.frame(cc,live.snapshot(now),live,st,prof,now+10,null);   // second frame: the cache is good
            System.out.println("steady frame view "+(i+1)+": "+cc);}
        // run view with a run just finished: the sample after the pull, TQI back down, still a "last run"
        // one-liners: race page + band row, floating strip
        PitRenderer race=new PitRenderer();race.setSymmetric(true);race.setPage(PitRenderer.PAGE_RACE);
        BufferedImage rimg=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);race.draw(new android.graphics.Canvas(rimg.createGraphics()),800,480,false,live,now,0,false,null);
        BufferedImage rmix=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);{Graphics2D g=rmix.createGraphics();g.drawImage(rimg,0,0,null);g.dispose();}
        {k.frame(new android.graphics.Canvas(rimg.createGraphics()),live.snapshot(now),live,st,prof,now,null);}   // keeps k's s/now current for miniBand
        android.graphics.Canvas rc=new android.graphics.Canvas(rmix.createGraphics());
        k.s=live.snapshot(now);k.now=now;k.prof=prof;
        int bandY=Integer.getInteger("preview.bandY",432);
        {Graphics2D g=rmix.createGraphics();g.setColor(new Color(0x06080a));g.fillRect(0,bandY-26,800,480-bandY+26);g.dispose();}
        k.miniBand(rc,20,bandY,760,16);
        {Graphics2D g=rmix.createGraphics();caption(g,"PS "+Math.round(k.v(Telemetry.POWER))+"  ·  "+Telemetry.format("%.1f",k.v(Telemetry.TORQUE))+" kgf·m",24,bandY-6,15,new Color(0xe9eef1));g.dispose();}
        save(out,"mini_race",rmix);
        BufferedImage fl=new BufferedImage(420,150,BufferedImage.TYPE_INT_RGB);{Graphics2D g=fl.createGraphics();g.setColor(new Color(0x20262b));g.fillRect(0,0,420,150);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(new Color(0x06080a));g.fillRoundRect(10,10,400,130,22,22);g.dispose();}
        android.graphics.Canvas fc=new android.graphics.Canvas(fl.createGraphics());
        k.miniBand(fc,24,96,372,14);
        {Graphics2D g=fl.createGraphics();g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            caption(g,Math.round(k.v(Telemetry.POWER))+" PS",26,64,34,new Color(0xe9eef1));caption(g,Telemetry.format("%.1f",k.v(Telemetry.TORQUE))+" kgf·m",200,64,34,new Color(0xe9eef1));
            caption(g,"밴드 안  "+Math.round(100*k.v(Telemetry.POWER)/207.3)+"% of peak",26,134,16,new Color(0x8b979d));g.dispose();}
        save(out,"mini_float",fl);

        // ---- comparison sheet (4 proposals) ----
        String[] ti={"1 실시간 곡선","2 단수별 견인력 지도","3 파워 밴드 바","4 풀가속 기록"};
        BufferedImage sheet=new BufferedImage(1640,1070,BufferedImage.TYPE_INT_RGB);Graphics2D g=sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setColor(new Color(0x101417));g.fillRect(0,0,1640,1070);
        for(int i=0;i<4;i++){int x=20+(i%2)*810,y=80+(i/2)*500;caption(g,ti[i],x,y-10,22,new Color(0xe9eef1));g.drawImage(v[i],x,y,null);}
        caption(g,"i30 PD 출력·토크 화면 시안 — 실차 12-01 로그 재생(207 PS @5820), 이 차가 낸 값만 표시(다이노 기준선 없음)",20,30,20,new Color(0x5fe3e0));
        g.dispose();save(out,"sheet_4proposals",sheet);

        // ---- recommended combination sheet ----
        BufferedImage rec=new BufferedImage(1640,1050,BufferedImage.TYPE_INT_RGB);g=rec.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setColor(new Color(0x101417));g.fillRect(0,0,1640,1050);
        caption(g,"추천 조합: [출력·토크] 새 화면(탭 = 다이노 · 견인력 · 파워밴드 · 풀가속)  +  파워 밴드 한 줄을 레이스·플로팅에",20,28,20,new Color(0x5fe3e0));
        caption(g,"새 화면 첫 탭 = 다이노 (4안은 같은 화면 오른쪽 탭, 파워밴드 · 견인력도 탭)",20,70,18,new Color(0xe9eef1));g.drawImage(v[0],20,80,null);
        caption(g,"같은 화면 · 풀가속 탭",840,70,18,new Color(0xe9eef1));g.drawImage(v[3],830,80,null);
        caption(g,"레이스 화면 맨 아래 한 줄 (3안 축소판, 시안: THROTTLE·SPARK 줄 자리를 바꿔 넣음)",20,590,18,new Color(0xe9eef1));g.drawImage(scale(rmix,0.9),20,600,null);
        caption(g,"플로팅 창 한 줄 (3안 축소판)",760,590,18,new Color(0xe9eef1));g.drawImage(fl,760,600,null);
        caption(g,"견인력·파워밴드 탭도 같은 화면 안에",1200,590,18,new Color(0xe9eef1));g.drawImage(scale(v[1],0.45),1200,610,null);g.drawImage(scale(v[2],0.45),1200,820,null);
        g.dispose();save(out,"sheet_recommended",rec);
    }
}
