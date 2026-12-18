package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 부스트 (12-15, owner: B1 큰 바늘, B2 부스트·RPM, then gauges to try): boost_look = graph + 2 x gauge; the sides
 *  step the gauge (G2 보조 게이지 dropped: its slot reads as 큰 바늘), the middle swaps gauge and graph; every look draws without data;
 *  DriveStats keeps the peak's rpm and the highest boost per rpm bin. Release: one tap steps, parked or driving. */
public final class BoostTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        final int B=ClusterPicker.BOOST;
        check(B==38&&ClusterPicker.has(B)&&!ClusterPicker.own(B)&&ClusterPicker.hole(ClusterPicker.TEST_APEX),"부스트: 38, a dashboard; 37 a hole");
        check(java.util.Arrays.asList(CarOutlet.SYNC).contains("boost_look"),"the look goes to the phone");
        check(BoostCluster.validStyle(1)==1&&BoostCluster.validStyle(11)==11,"부스트·RPM, 디지털's graph kept");
        check(BoostCluster.validStyle(12)==0&&BoostCluster.validStyle(-1)==0,"out of range: 큰 바늘");
        check(BoostCluster.validStyle(4)==0&&BoostCluster.validStyle(5)==0,"보조 게이지 (dropped 12-15) and its graph: 큰 바늘");
        check(BoostCluster.validStyle(6)==6,"큰 반원 keeps its number");
        BoostCluster.style=0;
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(B));
        draw(r,1000);
        check(r.clusterTap(400,300)&&BoostCluster.style==1,"the middle: 큰 바늘 → 부스트·RPM");
        check(r.clusterTap(400,300)&&BoostCluster.style==0,"again: back to 큰 바늘");
        check(r.clusterTap(700,300)&&BoostCluster.style==2,"the right: the next gauge (레이싱 링)");
        check(r.clusterTap(400,300)&&BoostCluster.style==3&&r.clusterTap(400,300)&&BoostCluster.style==2,"the middle keeps the gauge behind the graph");
        check(r.clusterTap(100,300)&&BoostCluster.style==0&&r.clusterTap(100,300)&&BoostCluster.style==10,"the left: back, round to 디지털");
        BoostCluster.style=1;check(r.clusterTap(700,300)&&BoostCluster.style==2,"a side from the graph shows the next gauge");
        int seen=0;for(int i=0;i<5;i++){r.clusterTap(700,300);seen|=1<<(BoostCluster.style>>1);}check(seen==(1|2|8|16|32)&&BoostCluster.style==2,"five gauges round, 보조 게이지 skipped");
        for(int v=0;v<12;v++){BoostCluster.style=BoostCluster.validStyle(v);draw(r,2000+v*50);}
        r.trim();draw(r,3000);
        DriveStats d=new DriveStats();
        d.update(10,50,10,3000,0.9f,0,0,10,90,100);d.update(20,55,20,4610,1.29f,0,0,20,90,100);d.update(30,60,30,5200,1.1f,0,0,30,90,100);
        check(d.maxBoost==1.29f&&d.maxBoostRpm==4610,"the peak and its rpm");
        check(d.boostByRpm[(int)(4610/DriveStats.RPM_BIN)]==1.29f&&d.boostByRpm[(int)(3000/DriveStats.RPM_BIN)]==0.9f&&Float.isNaN(d.boostByRpm[4]),"highest boost per 250 rpm, none where never seen");
        BoostCluster.style=0;
        System.out.println("BoostTest PASS");
    }
    static void draw(PitRenderer r,long now){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new Canvas(img.createGraphics()),800,480,false,new Telemetry(),now,0,false,null);
    }
}
