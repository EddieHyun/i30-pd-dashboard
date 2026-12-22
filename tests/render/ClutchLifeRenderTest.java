package com.veloster.vehicle;

import android.graphics.Canvas;
import com.i30pd.seconddisplay.LastCar;
import com.i30pd.seconddisplay.Pages;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** DCT 클러치 잔량 추이 (ClutchGraph): drawn inside its box for no point, one point, a made-up history and one with a
 *  replacement, in Korean and English; the car's bake time; the phone's 리포트 with the 차 상태 cell and the graph open on
 *  every audit phone shape, the cell inside the page. -Dsd.out=<dir> keeps the pictures (made-up data). */
public final class ClutchLifeRenderTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    /** A made-up history: 2024-03 to 2026-12, 61 000 to 123 000 km, odd 75 to 50, even 83 to 67; swap: a new clutch at 80 000 km. */
    static String history(boolean swap){
        StringBuilder b=new StringBuilder();float[][] p={{20240310,61000,75.0f,83.3f},{20240702,66200,73.1f,82.4f},{20241015,71800,70.4f,80.6f},{20250120,76400,67.6f,79.6f},{20250503,80900,65.7f,77.8f},{20250811,85300,63.0f,75.9f},{20251102,89700,60.2f,74.1f},{20260214,110000,55.6f,70.4f},{20260520,115000,53.7f,69.4f},{20260830,120000,51.9f,68.5f},{20261210,123456,50.0f,66.7f}};
        for(float[] q:p){float o=q[2],e=q[3];if(swap&&q[1]>=80000){o=100-(q[1]-80000)/2600;e=100-(q[1]-80000)/3000;}
            b.append((int)q[0]).append(' ').append((int)q[1]).append(' ').append(o).append(' ').append(e).append(';');}
        return b.toString();
    }
    /** The 클러치 잔량 card's value on 정비 → 상태, null when it is not there. */
    static String lifeRow(Telemetry m,VehicleProfile p,long now){
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MAINT));if(p.trans==VehicleProfile.Trans.MT)try{java.lang.reflect.Field f=Telemetry.class.getDeclaredField("emsGearSeen");f.setAccessible(true);f.setBoolean(m,true);}catch(Exception e){throw new AssertionError(e);}CarEngine.state=null;
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);r.draw(new Canvas(img.createGraphics()),800,480,false,m,now,0,false,null);
        Taps t=new Taps();r.taps(t);for(Taps.El e:t.list)if(e.label.equals("클러치 잔량"))return e.state;return null;
    }
    public static void main(String[] a)throws Exception{
        String out=System.getProperty("sd.out");if(out!=null)new File(out).mkdirs();
        String[] logs={"","20261222 123456 77.8 86.1;",history(false),history(true)},names={"none","one","history","replaced"};
        int W=520,H=362,X=264,Y=106;long bake=0;int bakes=0;
        for(String lang:new String[]{"ko","en"}){com.veloster.i18n.UiText.configure(lang,lang);
            for(int i=0;i<logs.length;i++){ClutchLife.Log l=ClutchLife.parse(logs[i]);
                BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
                long t0=System.nanoTime();ClutchGraph.draw(new Canvas(img.createGraphics()),X,Y,X+W,Y+H,l,true);bake+=System.nanoTime()-t0;bakes++;
                for(int y=0;y<480;y++)for(int x=0;x<800;x++)if((x<X||x>=X+W||y<Y||y>=Y+H)&&(img.getRGB(x,y)&0xffffff)!=0)throw new AssertionError(names[i]+" "+lang+": drawn outside at "+x+","+y);
                if(out!=null)ImageIO.write(img,"png",new File(out,"car_graph_"+names[i]+"_"+lang+".png"));}}
        com.veloster.i18n.UiText.configure("ko","ko");
        {ClutchLife.Log l=ClutchLife.parse(history(false));long best=Long.MAX_VALUE;   // warm: the car bakes once per open
         for(int i=0;i<20;i++){BufferedImage img=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);long t0=System.nanoTime();ClutchGraph.draw(new Canvas(img.createGraphics()),0,0,W,H,l,true);best=Math.min(best,System.nanoTime()-t0);}
         System.out.println("ClutchGraph warm bake "+String.format(java.util.Locale.US,"%.2f",best/1e6)+" ms, bitmap "+W*H*4+" B while open");}
        // phone 리포트: the 차 상태 cell, then the graph in the report's place
        float[][] shapes=PhoneCardsRenderTest.SHAPES;
        for(float[] s:shapes)for(int turn=0;turn<2;turn++)for(int open=0;open<2;open++){
            float d=s[2];int w=(int)(turn==0?s[0]:s[1]),full=(int)(turn==0?s[1]:s[0]);int h=full-Math.round(Pages.barDp(Math.min(w,full)/d)*d);
            ReportPage.In in=new ReportPage.In();in.trips=new java.util.ArrayList<com.i30pd.seconddisplay.DriveLog.Trip>();in.wall=System.currentTimeMillis();
            LastCar lc=new LastCar();java.util.Map<String,Double> v=new java.util.HashMap<String,Double>();
            v.put("주행거리",123456.0);v.put("연료 잔량",62.0);v.put("주행가능거리",410.0);v.put("배터리 전압",12.6);
            for(int k=3;k<7;k++)v.put(LastCar.KEYS[k],34.0);v.put(LastCar.KEYS[LastCar.LIFE_ODD],50.0);v.put(LastCar.KEYS[LastCar.LIFE_EVEN],66.6667);
            lc.feed(v,in.wall);in.car=lc;in.live=true;in.clutch=ClutchLife.parse(history(false));in.clutchOpen=open==1;
            BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);ReportPage.draw(new Canvas(img.createGraphics()),w,h,in);
            float[] b=in.clutchBox;String what=(turn==0?"port":"land")+"_"+w+"x"+h+(open==1?"_open":"");
            check(b[2]>b[0]&&b[3]>b[1]&&b[0]>=0&&b[1]>=0&&b[2]<=w&&b[3]<=h,what+": the clutch cell inside the page "+java.util.Arrays.toString(b));
            check((b[3]-b[1])/d>=36,what+": the clutch cell tall enough to press: "+(b[3]-b[1])/d+" dp");
            if(out!=null&&(s==shapes[0]))ImageIO.write(img,"png",new File(out,"phone_report_"+what+".png"));}
        // an older car's clutch life (candidate E, 12-10) under the old key, and the one an older phone saved: neither shows
        {com.i30pd.seconddisplay.Frame f=new com.i30pd.seconddisplay.Frame();f.feed("{\"labels\":[\"주행거리\",\"DCT 클러치 잔량 홀\",\"DCT 클러치 잔량 짝\"]}");
         check(f.feed("{\"seq\":1,\"at\":1,\"v\":[12345,43,48]}")&&f.values.size()==1,"the old key is dropped: "+f.values);
         RemoteState rs=new RemoteState();rs.labels(f.labels());check(rs.unknown.isEmpty(),"nor is it under 기타 값");
         check(Double.isNaN(LastCar.load("{\"at\":1,\"v0\":12345,\"v8\":43,\"v9\":48}").v[LastCar.LIFE_ODD]),"an old saved one stays out");
         LastCar n=new LastCar();java.util.Map<String,Double> v=new java.util.HashMap<String,Double>();v.put(LastCar.KEYS[LastCar.LIFE_ODD],50.0);n.feed(v,1);check(LastCar.load(n.save()).v[LastCar.LIFE_ODD]==50,"the new one is kept");
         for(int s=Telemetry.DCT_LIFE_ODD;s<=Telemetry.DCT_LIFE_LOW;s++)check(!Telemetry.key(s).startsWith(Telemetry.LIFE_KEY_V1),"the new keys are not the old ones");}
        // an update from an older version: the saved overview (order, sizes, hidden cards), floating cells and tiles stay as they were
        {String saved="74,7:3,0,8!,9,10,2:2,1,29,14,13,17,11,12,18,22,26,27,66,15";OverviewLayout o=new OverviewLayout();o.load(saved);
         check(o.save().equals(saved)&&o.signalAt(0)==Telemetry.DCT_LIFE_ODD&&"DCT 클러치 잔량".equals(PitRenderer.overviewName(o,74)),"the saved overview kept: "+o.save());
         OverviewLayout h=new OverviewLayout();h.on(Telemetry.DCT_LIFE_ODD,false);OverviewLayout h2=new OverviewLayout();h2.load(h.save());check(!h2.on(Telemetry.DCT_LIFE_ODD),"hidden stays hidden");
         check(new OverviewLayout().save().isEmpty(),"the default overview is still the default");
         int[] was=FloatPanel.cells.clone();int[] set={0,Telemetry.BOOST,FloatPanel.DCT2,Telemetry.DCT_LIFE_LOW};System.arraycopy(set,0,FloatPanel.cells,0,4);
         for(int k=0;k<4;k++)check(FloatPanel.signal(k,VehicleProfile.PETROL_DCT)==set[k],"floating cell "+k+" kept");   // 74..76 picked on 12-10: back
         java.util.Arrays.fill(FloatPanel.cells,-1);for(int k=0;k<FloatPanel.MAX_CELLS;k++){int s=FloatPanel.signal(k,VehicleProfile.PETROL_DCT);check(s<Telemetry.DCT_LIFE_ODD||s>Telemetry.DCT_LIFE_LOW,"not among the automatic cells");}
         System.arraycopy(was,0,FloatPanel.cells,0,was.length);
         for(int l=0;l<4;l++)for(int s:Tiles.defaults(l,VehicleProfile.PETROL_DCT))check(s<Telemetry.DCT_LIFE_ODD||s>Telemetry.DCT_LIFE_LOW,"not among the default tiles");}
        // 정비 → 상태 with candidate E's old trend in the store (an update, or a restored backup): not read; no value and no trend, no row
        {final java.util.Map<String,String> kv=new java.util.HashMap<String,String>();kv.put("maint_clutch_life","20261210 12345 43 48;");
         MaintItems.Store st=new MaintItems.Store(){public String get(String k){String v=kv.get(k);return v==null?"":v;}public void put(String k,String v){kv.put(k,v);}};
         MaintItems.Store was=MaintenanceCluster.store;int tab=MaintenanceCluster.tab;MaintenanceCluster.store=st;MaintenanceCluster.tab=2;long now=5_000_000;
         check(lifeRow(new Telemetry(),VehicleProfile.PETROL_DCT,now)==null,"no answer, only the old trend: no row");
         Telemetry m=new Telemetry();m.obd(Telemetry.DID_TCU_F,new byte[]{24,15},now+2000);String row=lifeRow(m,VehicleProfile.PETROL_DCT,now+2000);
         check(row!=null&&row.startsWith("77.8 · 86.1 %"),"the scanner's figures: "+row);
         check(lifeRow(m,VehicleProfile.PETROL_MT,now+4000)==null,"a 6MT: no row");
         String log=new ClutchLife.Recorder().feed(st.get(ClutchLife.KEY),20261222,12345,77.778f,86.111f);check("20261222 12345 77.8 86.1;".equals(log),"the new trend starts empty: "+log);
         st.put(ClutchLife.KEY,log);row=lifeRow(new Telemetry(),VehicleProfile.PETROL_DCT,now+6000);check(row!=null&&row.startsWith("77.8 · 86.1 %"),"no answer now: the last one kept "+row);
         check(kv.get("maint_clutch_life").equals("20261210 12345 43 48;"),"the old trend left alone");
         MaintenanceCluster.store=was;MaintenanceCluster.tab=tab;}
        System.out.println("PASS ClutchLifeRenderTest: graph bake "+String.format(java.util.Locale.US,"%.1f",bake/1e6/bakes)+" ms on this PC (Java2D), the phone cell on "+shapes.length*2+" shapes");
    }
}
