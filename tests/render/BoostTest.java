package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 부스트 (12-15, owner: B1 큰 바늘, B2 부스트·RPM, then G1-G5 as gauges to try): boost_look = graph + 2 x gauge; the sides
 *  step the gauge (G2 보조 게이지 dropped: its slot reads as 큰 바늘), the middle swaps gauge and graph; every look draws without data; DriveStats keeps the peak's rpm and the
 *  highest boost per rpm bin. */
public final class BoostTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        final int B=ClusterPicker.BOOST;
        check(B==38&&ClusterPicker.has(B)&&!ClusterPicker.own(B)&&"boost_look".equals(PitRenderer.lookKey(B)),"부스트: 38, a dashboard, kept as boost_look");
        check(java.util.Arrays.asList(CarOutlet.SYNC).contains("boost_look"),"the look goes to the phone");
        PitRenderer.look(B,1);check(PitRenderer.look(B)==1,"부스트·RPM kept");
        PitRenderer.look(B,11);check(PitRenderer.look(B)==11,"디지털's graph kept");
        PitRenderer.look(B,12);check(PitRenderer.look(B)==0,"out of range: 큰 바늘");
        PitRenderer.look(B,4);check(PitRenderer.look(B)==0,"보조 게이지 (dropped 12-15): 큰 바늘");
        PitRenderer.look(B,5);check(PitRenderer.look(B)==0,"보조 게이지's graph: 큰 바늘");
        PitRenderer.look(B,6);check(PitRenderer.look(B)==6,"큰 반원 keeps its number");PitRenderer.look(B,0);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(B));
        draw(r,1000);   // now set, parked: one tap steps
        check(r.clusterTap(400,300)&&PitRenderer.look(B)==1,"the middle: 큰 바늘 → 부스트·RPM");
        check(r.clusterTap(400,300)&&PitRenderer.look(B)==0,"again: back to 큰 바늘");
        check(r.clusterTap(700,300)&&PitRenderer.look(B)==2,"the right: the next gauge (레이싱 링)");
        check(r.clusterTap(400,300)&&PitRenderer.look(B)==3&&r.clusterTap(400,300)&&PitRenderer.look(B)==2,"the middle keeps the gauge behind the graph");
        check(r.clusterTap(100,300)&&PitRenderer.look(B)==0&&r.clusterTap(100,300)&&PitRenderer.look(B)==10,"the left: back, round to 디지털");
        PitRenderer.look(B,1);check(r.clusterTap(700,300)&&PitRenderer.look(B)==2,"a side from the graph shows the next gauge");
        check(r.lookControl(400,300)&&!r.lookControl(100,300)&&!r.lookControl(700,300),"the phone: the middle is the control, its halves step");
        check(r.lookStep(1)&&PitRenderer.look(B)==6&&r.lookStep(-1)&&PitRenderer.look(B)==2,"the phone's steps skip the dropped 보조 게이지");
        int seen=0;for(int i=0;i<5;i++){r.lookStep(1);seen|=1<<(PitRenderer.look(B)>>1);}check(seen==(1|2|8|16|32)&&PitRenderer.look(B)==2,"five gauges round");
        for(int v=0;v<12;v++){PitRenderer.look(B,v);draw(r,2000+v*50);}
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
