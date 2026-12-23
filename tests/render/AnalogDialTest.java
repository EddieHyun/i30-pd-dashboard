package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;
import java.util.*;

/** 아날로그 클래식 (owner 12-24): no needle touches a scale number, a unit, a gauge's name or value, the gear, the odometer or the
 *  lamp, over every scale's whole range and past its end, with the 8,000 and the diesel's scale, in both languages; no value: no
 *  needle; about as many draws a frame as before; the other four looks and the saved look's numbers as they were. */
public final class AnalogDialTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final long T=5_000_000;static final int A=ClusterPicker.ANALOG;static final List<float[]> box=new ArrayList<float[]>();static final List<String> name=new ArrayList<String>();
    /** f: how far along every scale, 0..1 (more: past its end); NaN: no value at all. */
    static Telemetry feed(VehicleProfile p,float f){
        Telemetry m=new Telemetry();boolean d=p.fuel==VehicleProfile.Fuel.DIESEL;
        if(d)try{java.lang.reflect.Field z=Telemetry.class.getDeclaredField("zeroSpark");z.setAccessible(true);z.setInt(m,5);}catch(Exception e){throw new AssertionError(e);}
        Telemetry.transPick=p.trans;m.tm(d?Telemetry.DPF_REGEN:Telemetry.SPARK,0,true,T);if(Float.isNaN(f))return m;
        float[][] v={{0,p.maxRpm*f},{7,260*f},{2,40+90*f},{Telemetry.BOOST,-.2f+2.4f*f},{Telemetry.OIL_ECU,118},{Telemetry.ODOMETER,123456},{8,3},{Telemetry.GEAR_SELECTOR,5}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,T);return m;}
    static PitRenderer page(int look){PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(A));PitRenderer.look(A,look);return r;}
    static BufferedImage draw(PitRenderer r,Telemetry m){BufferedImage i=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);r.draw(new Canvas(i.createGraphics()),800,480,false,m,T+40,0,false,null);return i;}
    /** The needles' orange or red: grey and white text, rims and windows have none. */
    static boolean paint(int c){int r=c>>16&255,b=c&255;return r-b>40;}
    static int needles(BufferedImage i,float[] q){int n=0;for(int y=(int)Math.floor(q[2]-q[3]*.72f);y<=q[2];y++)for(int x=(int)Math.floor(q[0]);x<Math.ceil(q[1]);x++)if(paint(i.getRGB(x,y)))n++;return n;}
    static int differ(BufferedImage a,BufferedImage b,float[] q){int n=0;for(int y=(int)Math.floor(q[2]-q[3]*.72f);y<=q[2];y++)for(int x=(int)Math.floor(q[0]);x<Math.ceil(q[1]);x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;return n;}
    static int clear(VehicleProfile p){
        String who=p.fuel+" "+p.trans+" "+com.veloster.i18n.UiText.language();box.clear();name.clear();BufferedImage none=draw(page(0),feed(p,Float.NaN));
        Map<String,float[]> face=new LinkedHashMap<String,float[]>();for(int k=0;k<box.size();k++)if(box.get(k)[2]>60&&!name.get(k).contains("—"))face.put(name.get(k)+" "+Arrays.toString(box.get(k)),box.get(k));   // numbers (digit by digit), units, names, C, H
        check(face.size()>=48,who+": the face's texts, "+face.keySet());int n=0;
        for(int s=0;s<=208;s++){float f=s/200f;box.clear();name.clear();BufferedImage i=draw(page(0),feed(p,f));
            for(Map.Entry<String,float[]> e:face.entrySet())if(!e.getKey().startsWith("H [313"))check(differ(none,i,e.getValue())==0,who+" at "+f+": "+e.getKey()+" under a needle");   // but the lamp, lit from 110
            int live=0;for(int k=0;k<box.size();k++)if(box.get(k)[2]>60&&!face.containsKey(name.get(k)+" "+Arrays.toString(box.get(k)))&&!name.get(k).equals("H")){
                live++;check(needles(i,box.get(k))==0,who+" at "+f+": the value "+name.get(k)+" under a needle");}
            check(live>=8,who+" at "+f+": gear, odometer, boost and oil, "+live);n++;}
        return n;}
    static long ops(int look){PitRenderer r=page(look);Telemetry m=feed(VehicleProfile.PETROL_DCT,.4f);draw(r,m);long o=Canvas.ops;draw(r,m);return Canvas.ops-o;}
    public static void main(String[] a){
        int was=PitRenderer.look(A);
        try{
            PitRenderer.lookOverlay(true);   // the face drawn on the page (as on the phone), its texts at the page's px
            Canvas.textHook=(s,b)->{box.add(b.clone());name.add(s);};int n=0;
            for(String lang:new String[]{"ko","en"}){com.veloster.i18n.UiText.configure(lang,lang);n+=clear(VehicleProfile.PETROL_DCT)+clear(VehicleProfile.DIESEL_DCT);}
            com.veloster.i18n.UiText.configure("ko","ko");n+=clear(VehicleProfile.PETROL_MT);Canvas.textHook=null;PitRenderer.lookOverlay(false);
            // the check itself sees a needle, and a missing value leaves none
            BufferedImage none=draw(page(0),feed(VehicleProfile.PETROL_DCT,Float.NaN)),at=draw(page(0),feed(VehicleProfile.PETROL_DCT,.5f));
            for(float[] q:new float[][]{{170,190,240,140},{610,630,240,140},{390,410,146,40},{390,410,366,40}}){check(needles(at,q)>30,"a needle to look for");check(needles(none,q)==0,"no value, no needle");}
            long o=ops(0);check(o<=33,"draws a frame "+o+", 32 before 12-24");
            check(Arrays.equals(AnalogCluster.STYLE_NAMES,new String[]{"클래식","디지털","미니멀","아크","레이스"})&&AnalogCluster.CLASSIC==0&&AnalogCluster.RACE==4,"the saved look's numbers");
            for(int k=0;k<5;k++){PitRenderer.look(A,k);check(AnalogCluster.style==k,"look "+k+" kept");}
            System.out.println("PASS AnalogDialTest: "+n+" values clear, draws "+o);
        }finally{Canvas.textHook=null;PitRenderer.lookOverlay(false);PitRenderer.look(A,was);com.veloster.i18n.UiText.configure("ko","ko");}
    }
}
