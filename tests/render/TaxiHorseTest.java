package com.veloster.vehicle;

/** 택시 말 (TaxiHorse, from upstream 09c83c9c): 100~400 ms a pose by speed, five poses in order, stopped = the last pose held. */
public final class TaxiHorseTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        check(TaxiHorse.stepMs(0)==0&&TaxiHorse.stepMs(Float.NaN)==0,"stopped");
        check(TaxiHorse.stepMs(5)==400&&TaxiHorse.stepMs(20)==300&&TaxiHorse.stepMs(50)==200&&TaxiHorse.stepMs(100)==100,"steps by speed");
        TaxiHorse h=new TaxiHorse();
        check(h.frame(true,50,1000)==0,"first pose");
        check(h.frame(true,50,1150)==0,"held under 200 ms");
        check(h.frame(true,50,1210)==1,"next at 200 ms");
        for(int i=2;i<5;i++)check(h.frame(true,50,1000+200*i+5)==i,"pose "+i);
        check(h.frame(true,50,2005)==0,"wraps after five");
        check(h.frame(true,0,2100)==-1,"stopped: rest pose");
        check(h.frame(false,50,2200)==-1,"vacant: rest pose");
        System.out.println("PASS TaxiHorseTest");
    }
}
