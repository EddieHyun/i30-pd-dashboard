package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 람다 · RPM's looks 1-4 · N 에이펙스 · 드래그's ready key in NORMAL, or with no mode value yet, wear the chosen theme's accent, N's
 *  too (owner 12-24, as 클래식: ClassicThemeTest); 모드 색 on, N 에이펙스 and 드래그 go to the drive mode's colour; what a colour means stays: the gears'
 *  inks, the matched blip's green, the redline. */
public final class NormalThemeTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static final long T=5_000_000;
    private static Telemetry feed(VehicleProfile p,float rpm,int mode){
        Telemetry m=new Telemetry();Telemetry.transPick=p.trans;m.tm(Telemetry.SPARK,0,true,T);boolean mt=p.trans==VehicleProfile.Trans.MT;
        float[][] v={{0,rpm},{7,68},{8,4},{9,45},{Telemetry.GEAR_SELECTOR,5},{Telemetry.CLUTCH,mt?1:0},{Telemetry.BOOST,.6f},{11,.3f},{12,-.2f}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,T);if(mode>=0)m.tm(Telemetry.DRIVE_MODE,mode,true,T);return m;}
    private static BufferedImage draw(int screen,int look,Telemetry m){
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(screen));PitRenderer.look(screen,look);
        BufferedImage i=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);r.draw(new Canvas(i.createGraphics()),800,480,false,m,T+40,0,false,null);return i;}
    /** Body px in exactly this colour. */
    private static int count(BufferedImage i,int rgb){int n=0;for(int y=56;y<480;y++)for(int x=0;x<800;x++)if((i.getRGB(x,y)&0xffffff)==(rgb&0xffffff))n++;return n;}
    /** The screens' own accents until 12-24. */
    private static final int[] GONE={0x5fe3e0,0x64d2ff,0x00aaff,0x00e5ff,0x7cf4ff,0x96e6ff,0x55caff,0x98daff};
    /** CIE76 distance of two colours. */
    private static double apart(int a,int b){double[] x=lab(a),y=lab(b);return Math.sqrt((x[0]-y[0])*(x[0]-y[0])+(x[1]-y[1])*(x[1]-y[1])+(x[2]-y[2])*(x[2]-y[2]));}
    private static double lin(int v){double s=(v&255)/255.0;return s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);}
    private static double f(double t){return t>.008856?Math.cbrt(t):7.787*t+16/116.0;}
    private static double[] lab(int c){double r=lin(c>>16),g=lin(c>>8),b=lin(c),x=f((.4124*r+.3576*g+.1805*b)/.9505),y=f(.2126*r+.7152*g+.0722*b),z=f((.0193*r+.1192*g+.9505*b)/1.089);return new double[]{116*y-16,500*(x-y),200*(y-z)};}
    private static final int M=ClusterPicker.MANUAL,R=ClusterPicker.TACHO,A=ClusterPicker.APEX,D=ClusterPicker.DRAG;
    private static final int[][] LOOKS={{M,0},{M,1},{M,2},{R,1},{R,2},{R,3},{R,4},{A,0},{A,1},{A,2},{D,0}};
    public static void main(String[] a){
        android.content.res.AssetManager was=ClusterKit.ASSETS;ClusterKit.ASSETS=new android.content.res.AssetManager();
        String themeWas=Theme.chosen().id;VehicleProfile.Trans transWas=Telemetry.transPick;int n=0;
        try{for(int[] l:LOOKS){int s=l[0];String name=ClusterPicker.NAMES[s]+" look "+l[1];
            for(String id:Theme.IDS){boolean plain="n".equals(id);
                Theme.select(id);int own=Theme.of(id).accent;
                for(int mode:plain?new int[]{-1,0}:new int[]{0}){
                    Theme.mode(mode);String at=name+" "+id+" mode "+mode;BufferedImage i=draw(s,l[1],feed(VehicleProfile.PETROL_DCT,3300,mode));
                    check(count(i,own)>150,at+": the accent, "+count(i,own)+" px");n++;
                    if(plain||s==D||s==A)for(int g:GONE)if(g!=(own&0xffffff))check(count(i,g)==0,at+": a fixed "+Integer.toHexString(g)+" left, "+count(i,g)+" px");
                }
                if(s==M||s==R){Theme.mode(0);BufferedImage i=draw(s,l[1],feed(VehicleProfile.PETROL_MT,3200,0));   // the blip on gear 3's rpm, gear 2 above
                    check(count(i,0x3ddc84)>100,name+" "+id+": the match's green, "+count(i,0x3ddc84));
                    check(count(i,0x9b5cff)>50,name+" "+id+": gear 2's ink, "+count(i,0x9b5cff));}
            }
            if(s==A||s==D)for(String id:new String[]{"n","amber"})for(int mode:new int[]{3,1}){   // 모드 색 on: the drive mode's colour over any theme, as 클래식
                Theme.select(id);Theme.mode(mode);BufferedImage i=draw(s,l[1],feed(VehicleProfile.PETROL_DCT,3300,mode));String at=name+" "+id+" mode "+mode;
                check(count(i,mode==3?0x6fe39a:0xff5a36)>150,at+": the mode's colour");for(int g:GONE)check(count(i,g)==0,at+": a fixed "+Integer.toHexString(g)+" left");}
            Theme.select("n");Theme.mode(3);BufferedImage eco=draw(s,l[1],feed(VehicleProfile.PETROL_DCT,3300,3));
            int keeps=s==R?0x64d2ff:0x6fe39a;   // RPM: the gear up stays blue beside the match's green (UP_HELD)
            check(count(eco,keeps)>20,name+": N in ECO, "+count(eco,keeps));
        }
        for(String id:Theme.IDS)for(int bg:new int[]{0xff000000,0xff101d2a})check(Theme.contrast(Theme.of(id).accent,bg)>=3,id+": the accent reads on these faces");
        // RPM's gear up wears the accent unless that is hard to tell from a gear down 2-5, the match or the redline
        java.util.List<Integer> accents=new java.util.ArrayList<Integer>(java.util.Arrays.asList(0xff6fe39a,0xffff5a36));for(String id:Theme.IDS)accents.add(Theme.of(id).accent);
        for(int k:accents){double near=999;for(int ink:new int[]{0x9b5cff,0xff6a4d,0xffe04a,0x2fe0c4,0x3ddc84,0xff453a})near=Math.min(near,apart(k,ink));
            boolean held=false;for(int h:TachoCluster.UP_HELD)held|=h==k;check(held==near<20,Integer.toHexString(k)+": "+near+" from the nearest meaning, held "+held);}
        }finally{Theme.mode(-1);Theme.select(themeWas);Telemetry.transPick=transWas;ClusterKit.ASSETS=was;for(int[] l:LOOKS)PitRenderer.look(l[0],0);}
        System.out.println("PASS NormalThemeTest: "+n+" pictures in the accent");
    }
}
