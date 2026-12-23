package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 클래식 입체 (look 4, owner 12-23): the needle covers no number and no value at any rpm, on the 8,000 and the 5,500 scale; no more
 *  draws a frame than 순정; without its pictures the needle and the gauges still tell; the phone's cut page has no lamp in halves. */
public final class ClassicDialTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final long T=5_000_000;static final int C=ClusterPicker.CLASSIC;
    static Telemetry feed(VehicleProfile p,float rpm){
        Telemetry m=new Telemetry();if(p.fuel==VehicleProfile.Fuel.DIESEL)try{java.lang.reflect.Field z=Telemetry.class.getDeclaredField("zeroSpark");z.setAccessible(true);z.setInt(m,5);}catch(Exception e){throw new AssertionError(e);}   // told a diesel at every rpm
        Telemetry.transPick=p.trans;m.tm(p.fuel==VehicleProfile.Fuel.DIESEL?Telemetry.DPF_REGEN:Telemetry.SPARK,0,true,T);
        float[][] v={{2,91},{7,188},{8,3},{Telemetry.GEAR_SELECTOR,5},{Telemetry.FUEL_LEVEL,63},{Telemetry.PARK_BRAKE,0},{Telemetry.ESC,0},{Telemetry.ABS,0},{Telemetry.TCS,0},{Telemetry.MIL,0}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,T);if(!Float.isNaN(rpm))m.tm(0,rpm,true,T);return m;}
    static PitRenderer page(int look){PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(C));PitRenderer.look(C,look);return r;}
    static BufferedImage draw(PitRenderer r,Telemetry m){BufferedImage i=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);r.draw(new Canvas(i.createGraphics()),800,480,false,m,T+40,0,false,null);return i;}
    static int differ(BufferedImage a,BufferedImage b,float l,float t,float r,float bt){int n=0;for(int y=(int)Math.floor(t);y<=bt;y++)for(int x=(int)Math.floor(l);x<=r;x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;return n;}
    /** The px of a box that are ink (light; a number's box: past the ticks, 102 px out) in a, changed in b by more than the needle's soft shadow may (16 of 255). */
    static int covered(BufferedImage a,BufferedImage b,float[] q){int n=0;for(int y=(int)q[1];y<=q[3];y++)for(int x=(int)q[0];x<=q[2];x++){int c=a.getRGB(x,y);if(((c>>16)&255)>110&&(q[1]>300&&q[0]>360&&q[2]<440||Math.hypot(x+.5-400,y+.5-262)>102)&&Math.abs(((c>>16)&255)-((b.getRGB(x,y)>>16)&255))>16)n++;}return n;}
    /** Every number of the scale and the speed, at each 100 rpm from 0 to the scale's end. */
    static int clear(VehicleProfile p)throws Exception{
        int n=0;
        PitRenderer r=page(4);BufferedImage none=draw(r,feed(p,Float.NaN));check(feed(p,Float.NaN).profile().maxRpm==p.maxRpm&&feed(p,900).profile().maxRpm==p.maxRpm,p.fuel+": its own scale");java.util.List<float[]> box=new java.util.ArrayList<float[]>();
        for(int k=0;k<=p.maxRpm;k+=1000){double a=Math.toRadians(135+270*k/p.maxRpm);float x=400+(float)Math.cos(a)*ClusterRenderer.NR,y=262+(float)Math.sin(a)*ClusterRenderer.NR;box.add(new float[]{x-7,y-8,x+7,y+8});}
        box.add(new float[]{364,303,436,336});   // the speed, three figures
        for(float rpm=0;rpm<=p.maxRpm;rpm+=100){BufferedImage i=draw(r,feed(p,rpm));
            if(rpm==p.maxRpm)check(differ(none,i,300,162,500,362)>150,p.fuel+" "+rpm+": a needle to look for");
            for(int k=0;k<box.size();k++){int d=covered(none,i,box.get(k));check(d==0,p.fuel+" at "+rpm+": box "+k+" has "+d+" px of the needle");}n++;}
        return n;}
    static long ops(int look){PitRenderer r=page(look);Telemetry m=feed(VehicleProfile.PETROL_DCT,3300);draw(r,m);long o=Canvas.ops;draw(r,m);return Canvas.ops-o;}
    public static void main(String[] a)throws Exception{
        android.content.res.AssetManager was=ClusterKit.ASSETS;ClusterKit.ASSETS=new android.content.res.AssetManager();
        try{
            int n=clear(VehicleProfile.PETROL_DCT)+clear(VehicleProfile.DIESEL_DCT);
            for(float[] b:new float[][]{{393,143,407,160}})check(covered(draw(page(4),feed(VehicleProfile.PETROL_DCT,Float.NaN)),new BufferedImage(800,480,1),b)>20,"ink to look for");
            check(Dial3d.TIP<ClusterRenderer.NR-5.3f,"the tip ends before the numbers");
            long solid=ops(4),stock=ops(1);check(solid<=stock,"draws a frame "+solid+", 순정 "+stock);
            // no pictures: the scale's numbers, a needle, the gauges
            ClusterKit.ASSETS=null;BufferedImage bare=draw(page(4),feed(VehicleProfile.PETROL_DCT,Float.NaN)),with=draw(page(4),feed(VehicleProfile.PETROL_DCT,3300));
            check(differ(bare,with,300,162,500,362)>150,"without pictures a needle still");
            ClusterKit.ASSETS=new android.content.res.AssetManager();
            // the phone's page cut at x 400: a diesel's seven lamps lit or not, nothing changes across the cut
            ClusterRenderer.split=true;PitRenderer r=page(4);Telemetry on=feed(VehicleProfile.DIESEL_DCT,900);BufferedImage off=draw(r,on);
            for(int s:new int[]{Telemetry.PARK_BRAKE,Telemetry.ESC,Telemetry.ABS,Telemetry.TCS,Telemetry.DPF_REGEN,Telemetry.MIL})on.tm(s,1,true,T);
            BufferedImage lit=draw(r,on);check(differ(off,lit,12,437,788,472)>8000&&differ(off,lit,397,437,403,472)==0,"a lamp across the cut: "+differ(off,lit,397,437,403,472)+" px");
            System.out.println("PASS ClassicDialTest: the needle clear at "+n+" rpm, draws "+solid+" (순정 "+stock+")");
        }finally{ClusterRenderer.split=false;ClusterKit.ASSETS=was;PitRenderer.look(C,0);}
    }
}
