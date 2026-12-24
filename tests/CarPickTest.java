package com.i30pd.seconddisplay;

import java.util.LinkedHashMap;
import java.util.Map;

/** 차에 연결's list: the car ("i30", Hyundai) on top whatever order the search found it in. */
public final class CarPickTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        check(CarPick.isCar("i30")&&CarPick.isCar("My I30 N")&&CarPick.isCar("HYUNDAI")&&CarPick.isCar("현대 내비"),"car names");
        check(!CarPick.isCar(null)&&!CarPick.isCar("Galaxy Buds2")&&!CarPick.isCar("AA:BB:CC:00:00:02"),"not cars");
        Map<String,String> m=new LinkedHashMap<String,String>();m.put("1","Buds");m.put("2","i30");m.put("3","TV");m.put("4","Hyundai");
        check(CarPick.order(m).toString().equals("[2, 4, 1, 3]"),"cars first, found order kept: "+CarPick.order(m));
        check(CarPick.cars(m.values())==2,"two cars");
        check(CarPick.order(CarPick.fakeFound("found")).get(0).equals("AA:BB:CC:00:00:02"),"the fake i30 on top");
        String none=CarPick.fakeState("nofind");
        check(CarPick.firstHint(none,false)&&!CarPick.firstHint(none,true),"the first-pairing note: never on a phone paired before");
        for(String s:new String[]{"off","find","pairing","fail","paired","on","none"})check(!CarPick.firstHint(CarPick.fakeState(s),false),"no note while "+s);
        System.out.println("PASS CarPickTest");
    }
}
