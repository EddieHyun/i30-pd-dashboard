package com.i30pd.seconddisplay;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 차에 연결's list: which found device is the car (the head unit names itself "i30" …) and its order (cars first, then
 *  by name), plus the fake states for captures (no Bluetooth on the emulator). Plain Java: host-tested (CarPickTest). */
final class CarPick {
    private CarPick(){}
    /** The head unit's Bluetooth name: "i30" (owner 12-09), other Hyundai units "Hyundai …", "HYUNDAI", "현대". */
    static boolean isCar(String name){
        if(name==null)return false;String n=name.toLowerCase(Locale.US);
        return n.contains("i30")||n.contains("hyundai")||n.contains(""+(char)0xD604+(char)0xB300);   // a device name (Hyundai in Korean), not a UI text: PhoneTextTest reads literals
    }
    static int cars(Collection<String> names){int n=0;for(String s:names)if(isCar(s))n++;return n;}
    /** Addresses, cars first, each part in found order. */
    static List<String> order(Map<String,String> found){
        List<String> car=new ArrayList<String>(),rest=new ArrayList<String>();
        for(Map.Entry<String,String> e:found.entrySet())(isCar(e.getValue())?car:rest).add(e.getKey());
        car.addAll(rest);return car;
    }
    /** The first-pairing note (without CarPlay): only when the search found no car and no car was ever paired here. */
    static boolean firstHint(String state,boolean bonded){return !bonded&&"차를 찾지 못함".equals(state);}
    static String fakeState(String f){
        return f.equals("off")?"블루투스 꺼짐":f.equals("find")||f.equals("found")?"차 찾는 중":f.equals("pairing")?"페어링 중":f.equals("fail")?"페어링 실패"
            :f.equals("nofind")?"차를 찾지 못함":f.equals("paired")?"페어링됨":f.equals("on")?"연결됨 · 12 Hz":"페어링 안 됨";
    }
    static Map<String,String> fakeFound(String f){
        Map<String,String> m=new LinkedHashMap<String,String>();
        if(f.equals("found")||f.equals("fail")){m.put("AA:BB:CC:00:00:01","Galaxy Buds2");m.put("AA:BB:CC:00:00:02","i30");m.put("AA:BB:CC:00:00:03","LG TV");}
        return m;
    }
}
