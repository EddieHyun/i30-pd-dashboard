package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.awt.image.BufferedImage;

/** 커스텀 화면 (35, 2026-12-11): the heaviest layout the checks let in (32 tiles, weight 32) draws no more than 클래식 a frame
 *  (draw calls, still layer on, values changing as when driving), and measures no text in a frame that keeps its digits. */
public final class CustomCostTest {
    static float[] run(int screen,int frames){
        Telemetry m=new Telemetry();PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(screen));
        Canvas c=new Canvas(new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB).createGraphics());long t=3_000_000,o0=0,m0=0;
        for(int f=0;f<frames+20;f++){t+=66;double x=f*0.066;
            m.tm(0,(float)(2500+1500*Math.sin(x)),true,t);m.tm(7,(float)(60+20*Math.sin(x*0.3)),true,t);m.tm(Telemetry.BOOST,(float)(0.4+0.6*Math.sin(x)),true,t);
            m.tm(9,(float)(40+30*Math.sin(x*1.3)),true,t);m.tm(10,(float)(5+5*Math.sin(x*0.7)),true,t);m.tm(2,88,true,t);m.tm(Telemetry.INTAKE,35,true,t);m.tm(8,3,true,t);
            if(f==20){o0=Canvas.ops;m0=Paint.measures;}
            r.draw(c,800,480,false,m,t,0,false,null);}
        return new float[]{(Canvas.ops-o0)/(float)frames,(Paint.measures-m0)/(float)frames};
    }
    public static void main(String[] a){
        String[] s={"rpm","speed","coolant","oil","intake","boost","accel","brake","throttle","spark","load","battery","fuel_level","range","avg_fuel","ambient"};
        StringBuilder b=new StringBuilder("{\"format\":\"i30pd-layout\",\"v\":1,\"tiles\":[");
        for(int i=0;i<CustomLayout.MAX_WEIGHT;i++){if(i>0)b.append(',');b.append("{\"kind\":\"").append(i%3==1?"bar":"num").append("\",\"sig\":\"").append(s[i%s.length]).append("\",\"x\":").append(i%12).append(",\"y\":").append(i/12).append(",\"w\":1,\"h\":1}");}
        Theme.select("n");
        float[] classic=run(ClusterPicker.CLASSIC,200);
        CustomCluster.layout=CustomLayout.parse(b.append("]}").toString());float[] heavy=run(ClusterPicker.CUSTOM,200);
        CustomCluster.layout=CustomLayout.DEFAULT;float[] def=run(ClusterPicker.CUSTOM,200);
        // 2단계 shapes: 32 gauges and vertical bars, the heaviest the shapes can be (an arc or a bar and the number each)
        StringBuilder g=new StringBuilder("{\"format\":\"i30pd-layout\",\"v\":1,\"tiles\":[");String[] st={"ring","arc","vbar"};
        for(int i=0;i<CustomLayout.MAX_WEIGHT;i++){if(i>0)g.append(',');g.append("{\"kind\":\"bar\",\"style\":\"").append(st[i%3]).append("\",\"sig\":\"").append(s[i%s.length]).append("\",\"x\":").append(i%12).append(",\"y\":").append(i/12*2).append(",\"w\":1,\"h\":2}");}
        CustomCluster.layout=CustomLayout.parse(g.append("]}").toString());float[] gauges=run(ClusterPicker.CUSTOM,200);CustomCluster.layout=CustomLayout.DEFAULT;
        System.out.printf(java.util.Locale.US,"  32 gauges / vertical bars %.1f / %.2f%n",gauges[0],gauges[1]);
        if(gauges[0]>classic[0])throw new AssertionError("32 gauges draw more than 클래식: "+gauges[0]+" > "+classic[0]);
        if(gauges[1]>0.5f)throw new AssertionError("gauges measure text in frames: "+gauges[1]);
        System.out.printf(java.util.Locale.US,"draw calls / measureText a frame: 클래식 %.1f / %.2f, 커스텀 화면 32칸 %.1f / %.2f, 기본 %.1f / %.2f%n",classic[0],classic[1],heavy[0],heavy[1],def[0],def[1]);
        if(heavy[0]>classic[0])throw new AssertionError("32 tiles draw more than 클래식: "+heavy[0]+" > "+classic[0]);
        if(heavy[1]>0.5f||def[1]>0.5f)throw new AssertionError("커스텀 화면 measures text in frames: "+heavy[1]+" / "+def[1]);
        System.out.println("PASS CustomCostTest");
    }
}
