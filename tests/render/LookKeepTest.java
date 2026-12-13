package com.veloster.vehicle;

/** 모습 dropped (owner 12-13): 클래식 스포츠 (2) and 신스웨이브 새벽 (2) kept from before, by the car or sent by an older car,
 *  read as the first look; the other looks keep their numbers; the taps go round what is left; 택시 keeps no look. */
public final class LookKeepTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        final int C=ClusterPicker.CLASSIC,N=ClusterPicker.NEON;
        PitRenderer.look(C,2);check(PitRenderer.look(C)==0,"클래식: a kept 2 (스포츠) is 기본");
        PitRenderer.look(C,3);check(PitRenderer.look(C)==3,"클래식: 디지털 stays 3");
        PitRenderer.look(C,1);check(PitRenderer.look(C)==1,"클래식: 순정 stays 1");
        PitRenderer.look(N,2);check(PitRenderer.look(N)==0,"신스웨이브: a kept 2 (새벽) is 선셋");
        PitRenderer.look(N,1);check(PitRenderer.look(N)==1,"신스웨이브: 미드나잇 stays 1");
        check(PitRenderer.lookKey(ClusterPicker.TAXI)==null,"택시: no look kept or synced");
        PitRenderer r=new PitRenderer();r.setSymmetric(true);
        r.setPage(ClusterPicker.page(C));PitRenderer.look(C,0);
        int[] want={1,3,0};for(int w:want){check(r.lookStep(1),"클래식 steps");check(PitRenderer.look(C)==w,"클래식 right: 기본 → 순정 → 디지털 → 기본, at "+w);}
        check(r.lookStep(-1)&&PitRenderer.look(C)==3,"클래식 left from 기본: 디지털");
        r.setPage(ClusterPicker.page(N));PitRenderer.look(N,1);
        check(r.lookStep(1)&&PitRenderer.look(N)==0&&r.lookStep(1)&&PitRenderer.look(N)==1,"신스웨이브: 선셋 ↔ 미드나잇");
        r.setPage(ClusterPicker.page(ClusterPicker.TAXI));check(!r.lookStep(1),"택시: a tap beside its button steps nothing");
        PitRenderer.look(C,0);PitRenderer.look(N,0);
        System.out.println("LookKeepTest PASS");
    }
}
