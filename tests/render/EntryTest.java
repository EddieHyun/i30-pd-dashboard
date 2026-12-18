package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 진입 연출 (owner 12-14): only when VehicleDash starts it (a screen change), about a second, none for 내 차 / 네온 드라이브;
 *  every screen draws through it, and the face is back in place when it ends. */
public final class EntryTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        check(!PitRenderer.screenFx,"화면 전환 효과: off by default (owner 12-18)");PitRenderer.screenFx=true;   // the entrance itself, switched on
        Telemetry m=new Telemetry();
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.TACHO));
        draw(r,m,1000,false);check(!r.entering(),"setPage alone (the phone, a resume) starts nothing");
        r.enter(ClusterPicker.TACHO);check(r.entering(),"started");
        draw(r,m,2000,false);draw(r,m,2500,false);check(r.entering(),"half a second in: still on");
        draw(r,m,2000+DashMotion.ENTRY_MS,false);check(!r.entering(),"over after ENTRY_MS");
        r.enter(ClusterPicker.CAR3D);check(!r.entering(),"내 차: none (a view of its own)");
        r.cancelEntry();
        PitRenderer.screenFx=false;r.enter(ClusterPicker.TACHO);check(!r.entering(),"화면 전환 효과 끔 (owner 12-18): no entrance, the screen at once");
        draw(r,m,3000,false);check(!r.entering(),"and none on the next frame");PitRenderer.screenFx=true;
        {PitRenderer q=new PitRenderer();q.setSymmetric(true);q.setPage(PitRenderer.PAGE_RACE);   // the still layer's bake: left out of drawCost
         draw(q,m,4000,false);check(q.baked,"a new screen's first frame bakes its still layer");draw(q,m,4100,false);check(!q.baked,"the next frames do not");}
        long t=10000;
        for(int s=0;s<ClusterPicker.COUNT;s++){
            if(!ClusterPicker.has(s)||s==ClusterPicker.CAR3D||s==ClusterPicker.NEON_DRIVE)continue;
            PitRenderer q=new PitRenderer();
            if(s==ClusterPicker.GAUGES)q.setGaugeLayout(new GaugeLayout());else if(s==ClusterPicker.GRAPHS)q.setGraphLayout(new GraphLayout());
            else if(s>ClusterPicker.F1){q.setSymmetric(true);q.setPage(ClusterPicker.page(s));}
            q.enter(s);
            for(int k=0;k<=12;k++)draw(q,m,t+k*120,s==ClusterPicker.F1);
            check(!q.entering(),"screen "+s+": over");
            t+=5000;
        }
        System.out.println("EntryTest PASS");
    }
    static void draw(PitRenderer r,Telemetry m,long now,boolean cluster){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new Canvas(img.createGraphics()),800,480,cluster,m,now,0,false,null);
    }
}
