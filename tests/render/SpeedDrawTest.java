package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 그리기 빠르게 (speed_draw, 12-20): the same picture, made less often.
 *  파워트레인: a gear's ratio learning a little every sample no longer rebakes the still each frame (only past STILL_DRIFT),
 *  and a frame over the older still looks as one drawn whole. */
public final class SpeedDrawTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static BufferedImage img(){return new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);}
    static int diff(BufferedImage x,BufferedImage y){int n=0;for(int j=0;j<480;j++)for(int i=0;i<800;i++)if(x.getRGB(i,j)!=y.getRGB(i,j))n++;return n;}

    public static void main(String[] a){
        Telemetry m=new Telemetry();long t=3_000_000;DriveStats st=new DriveStats();
        TrainCluster tc=new TrainCluster();
        // 3rd gear at 60 km/h, rpm wobbling as a real reading does: the learned ratio moves a little every sample
        int frames=0;
        for(int i=0;i<300;i++){t+=81;float rpm=2400+(i%7-3)*8;
            m.tm(0,rpm,true,t);m.tm(7,60,true,t);m.tm(8,3,true,t);st.ratios.update(t,3,rpm,60,false);
            tc.frame(new Canvas(img().createGraphics()),m.snapshot(t),m,st,VehicleProfile.PETROL_DCT,t,null);frames++;}
        System.out.println("  파워트레인: "+tc.bakes+" bakes in "+frames+" frames of a learning gear");
        check(tc.bakes<=8,"파워트레인 rebaked "+tc.bakes+" times in "+frames+" frames");
        // a frame over that still = a frame drawn whole now
        BufferedImage x=img(),y=img();
        tc.frame(new Canvas(x.createGraphics()),m.snapshot(t),m,st,VehicleProfile.PETROL_DCT,t,null);
        TrainCluster fresh=new TrainCluster();fresh.frame(new Canvas(y.createGraphics()),m.snapshot(t),m,st,VehicleProfile.PETROL_DCT,t,null);
        int n=diff(x,y);System.out.println("  파워트레인 kept still vs fresh: "+n+" px differ");
        check(n<400,"파워트레인 over the kept still differs in "+n+" px");
        // 80년대 · 람다: their still layers (ClusterKit.still) made once while the values move, and a frame over the still looks as
        // one drawn whole (i30pd_nostill), but for soft edges of a lit segment over its unlit one
        for(int scr:new int[]{12,23}){
            PitRenderer a1=new PitRenderer(),b1=new PitRenderer();a1.setSymmetric(true);b1.setSymmetric(true);a1.setPage(ClusterPicker.page(scr));b1.setPage(ClusterPicker.page(scr));
            int worst=0,most=0;
            for(int i=0;i<40;i++){t+=81;float k=i/39f;
                m.tm(0,900+5400*k,true,t);m.tm(7,20+120*k,true,t);m.tm(8,1+(i/8),true,t);m.tm(Telemetry.BOOST,-.2f+1.3f*k,true,t);m.tm(2,60+30*k,true,t);m.tm(Telemetry.INTAKE,30+10*k,true,t);
                BufferedImage xa=img(),ya=img();
                PitRenderer.stillOn=true;a1.draw(new Canvas(xa.createGraphics()),800,480,false,m,t,0,false,null);
                PitRenderer.stillOn=false;b1.draw(new Canvas(ya.createGraphics()),800,480,false,m,t,0,false,null);PitRenderer.stillOn=true;
                int nd=0;for(int j=52;j<480;j++)for(int q=0;q<800;q++){int u=xa.getRGB(q,j),w=ya.getRGB(q,j);if(u==w)continue;nd++;
                    for(int sh=0;sh<24;sh+=8)worst=Math.max(worst,Math.abs(((u>>sh)&255)-((w>>sh)&255)));}
                most=Math.max(most,nd);}
            ClusterKit kit=scr==12?ClusterRenderer.VFD:null;
            System.out.println("  screen "+scr+": over the still vs whole, up to "+most+" px, "+worst+" levels"+(kit!=null?", "+kit.bakes+" bakes":""));
            check(most<3000&&worst<=64,"screen "+scr+" over its still differs in "+most+" px, up to "+worst);
            if(kit!=null)check(kit.bakes<=2,"80년대 baked its still "+kit.bakes+" times in 40 frames");
        }
        System.out.println("PASS SpeedDrawTest");
    }
}
