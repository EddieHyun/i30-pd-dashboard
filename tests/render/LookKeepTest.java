package com.veloster.vehicle;

/** 모습 dropped (owner 12-13): 클래식 스포츠 (2) and 신스웨이브 새벽 (2) kept from before, by the car or sent by an older car,
 *  read as the first look; the other looks keep their numbers; the taps go round what is left; 택시: 점 말 · Pro-1 (12-14). */
public final class LookKeepTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        final int C=ClusterPicker.CLASSIC,N=ClusterPicker.NEON;
        PitRenderer.look(C,2);check(PitRenderer.look(C)==0,"클래식: a kept 2 (스포츠) is 기본");
        PitRenderer.look(C,3);check(PitRenderer.look(C)==3,"클래식: 디지털 stays 3");
        PitRenderer.look(C,1);check(PitRenderer.look(C)==1,"클래식: 순정 stays 1");
        PitRenderer.look(C,4);check(PitRenderer.look(C)==4,"클래식: 입체 is 4 (12-23)");
        PitRenderer.look(N,2);check(PitRenderer.look(N)==0,"신스웨이브: a kept 2 (새벽) is 선셋");
        PitRenderer.look(N,1);check(PitRenderer.look(N)==1,"신스웨이브: 미드나잇 stays 1");
        check("taxi_look".equals(PitRenderer.lookKey(ClusterPicker.TAXI))&&CarOutlet.synced("taxi_look"),"택시: 점 말 · Pro-1 kept and synced (12-14)");
        PitRenderer.look(ClusterPicker.TAXI,3);check(PitRenderer.look(ClusterPicker.TAXI)==0,"택시: a kept 3 (카드형) is 기본");
        PitRenderer r=new PitRenderer();r.setSymmetric(true);
        r.setPage(ClusterPicker.page(C));PitRenderer.look(C,0);
        int[] want={1,4,3,0};for(int w:want){check(r.lookStep(1),"클래식 steps");check(PitRenderer.look(C)==w,"클래식 right: 기본 → 순정 → 입체 → 디지털 → 기본, at "+w);}
        check(r.lookStep(-1)&&PitRenderer.look(C)==3,"클래식 left from 기본: 디지털");
        r.setPage(ClusterPicker.page(N));PitRenderer.look(N,1);
        check(r.lookStep(1)&&PitRenderer.look(N)==0&&r.lookStep(1)&&PitRenderer.look(N)==1,"신스웨이브: 선셋 ↔ 미드나잇");
        r.setPage(ClusterPicker.page(ClusterPicker.TAXI));PitRenderer.look(ClusterPicker.TAXI,0);
        check(r.lookStep(1)&&PitRenderer.look(ClusterPicker.TAXI)==1&&r.lookStep(1)&&PitRenderer.look(ClusterPicker.TAXI)==0,"택시: 기본 ↔ Pro-1");
        check(r.lookControl(150,420),"택시: the button is the meter's, not a look step");
        // M2 (owner 12-14): moving, the first tap names the look, a second within 1.8 s steps; parked, one tap
        ClusterKit.driving=true;r.setPage(ClusterPicker.page(N));PitRenderer.look(N,0);
        check(r.lookStep(1)&&PitRenderer.look(N)==0,"driving: the first tap only shows the name");
        check(r.lookStep(1)&&PitRenderer.look(N)==1,"driving: the second tap steps");
        ClusterKit.driving=false;check(r.lookStep(1)&&PitRenderer.look(N)==0,"parked: one tap");
        // H2: 람다 기본's switch is the gear column, the rest of the left half is 이전 모습
        r.setPage(ClusterPicker.page(ClusterPicker.MANUAL));PitRenderer.look(ClusterPicker.MANUAL,0);
        check(r.lookControl(172,300)&&!r.lookControl(80,300)&&!r.lookControl(260,200),"람다: the switch only on the gear column");
        PitRenderer.look(ClusterPicker.MANUAL,1);check(r.lookControl(400,290)&&!r.lookControl(250,150),"람다 원형: the hub");
        PitRenderer.look(ClusterPicker.MANUAL,0);PitRenderer.look(ClusterPicker.TAXI,0);
        PitRenderer.look(C,0);PitRenderer.look(N,0);
        System.out.println("LookKeepTest PASS");
    }
}
