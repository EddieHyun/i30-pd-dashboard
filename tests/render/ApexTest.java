package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** N 에이펙스 (12-14, upstream af19dfe3): the tabs and the tyre view are one kept look, taps and the phone's steps move it,
 *  and every tab draws without data. */
public final class ApexTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        final int A=ClusterPicker.APEX;
        check(A==37&&ClusterPicker.has(A)&&ClusterPicker.own(A)&&"apex_look".equals(PitRenderer.lookKey(A)),"N 에이펙스: 37, the own row, kept as apex_look");
        PitRenderer.look(A,5);check(PitRenderer.look(A)==5&&ApexCluster.panel==2&&ApexCluster.view==1,"타이어 · 숫자 kept");
        PitRenderer.look(A,9);check(PitRenderer.look(A)==0,"out of range: 코너 · 그림");
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(A));
        check(r.clusterTap(415+124+60,90)&&ApexCluster.panel==1,"the 엔진 tab");
        check(!r.clusterTap(ApexCluster.VIEW_X+100,140)&&ApexCluster.view==0,"the views only on 타이어");
        check(r.clusterTap(415+2*124+60,90)&&r.clusterTap(ApexCluster.VIEW_X+ApexCluster.VIEW_W+10,140)&&PitRenderer.look(A)==5,"타이어, then 숫자");
        check(r.lookControl(500,90)&&!r.lookControl(200,300),"tabs are controls, the dial is not");
        check(r.lookStep(1)&&ApexCluster.panel==0&&r.lookStep(-1)&&ApexCluster.panel==2,"the phone's steps go round the tabs");
        for(int v=0;v<6;v++){PitRenderer.look(A,v);draw(r,1000+v*50);}
        r.trim();draw(r,2000);
        PitRenderer.look(A,0);
        System.out.println("ApexTest PASS");
    }
    static void draw(PitRenderer r,long now){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new Canvas(img.createGraphics()),800,480,false,new Telemetry(),now,0,false,null);
    }
}
