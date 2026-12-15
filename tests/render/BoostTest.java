package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 부스트 (12-15, owner: B1 큰 바늘, a tap to B2 부스트·RPM): two looks kept as boost_look, a tap anywhere swaps them, both draw
 *  without data; DriveStats keeps the peak's rpm and the highest boost per rpm bin. */
public final class BoostTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        final int B=ClusterPicker.BOOST;
        check(B==38&&ClusterPicker.has(B)&&!ClusterPicker.own(B)&&"boost_look".equals(PitRenderer.lookKey(B)),"부스트: 38, a dashboard, kept as boost_look");
        check(java.util.Arrays.asList(CarOutlet.SYNC).contains("boost_look"),"the look goes to the phone");
        PitRenderer.look(B,1);check(PitRenderer.look(B)==1,"부스트·RPM kept");
        PitRenderer.look(B,5);check(PitRenderer.look(B)==0,"out of range: 큰 바늘");
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(B));
        draw(r,1000);   // now set, parked: one tap steps
        check(r.clusterTap(200,300)&&PitRenderer.look(B)==1,"a tap: 큰 바늘 → 부스트·RPM");
        check(r.clusterTap(600,300)&&PitRenderer.look(B)==0,"another: back to 큰 바늘");
        check(r.lookStep(1)&&PitRenderer.look(B)==1&&r.lookStep(-1)&&PitRenderer.look(B)==0,"the phone's steps swap the looks");
        for(int v=0;v<2;v++){PitRenderer.look(B,v);draw(r,2000+v*50);}
        r.trim();draw(r,3000);
        DriveStats d=new DriveStats();
        d.update(10,50,10,3000,0.9f,0,0,10,90,100);d.update(20,55,20,4610,1.29f,0,0,20,90,100);d.update(30,60,30,5200,1.1f,0,0,30,90,100);
        check(d.maxBoost==1.29f&&d.maxBoostRpm==4610,"the peak and its rpm");
        check(d.boostByRpm[(int)(4610/DriveStats.RPM_BIN)]==1.29f&&d.boostByRpm[(int)(3000/DriveStats.RPM_BIN)]==0.9f&&Float.isNaN(d.boostByRpm[4]),"highest boost per 250 rpm, none where never seen");
        PitRenderer.look(B,0);
        System.out.println("BoostTest PASS");
    }
    static void draw(PitRenderer r,long now){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new Canvas(img.createGraphics()),800,480,false,new Telemetry(),now,0,false,null);
    }
}
