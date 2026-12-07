package com.veloster.vehicle;

/** 택시 on the phone (protocol 4): the head unit's meter counts on its tick, goes out as one line (TaxiCluster.line), and a
 *  phone's meter put back from it (Frame, RemoteConfig.taxi path) shows the same numbers and never counts on its own;
 *  the phone's presses (CarOutlet command "taxi") do what a tap on the screen does. */
public final class TaxiRemoteTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static Object f(Object o,String name)throws Exception{java.lang.reflect.Field x=o.getClass().getDeclaredField(name);x.setAccessible(true);return x.get(o);}
    private static int fare(TaxiCluster t)throws Exception{return ((TaxiFare)f(t,"fare")).total();}
    public static void main(String[] args)throws Exception{
        Telemetry m=new Telemetry();long t=100000;TaxiCluster car=ClusterRenderer.TAXI;
        for(int i=0;i<=2400;i++){t+=50;m.tm(7,60,true,t);ClusterRenderer.meters(m.snapshot(t),VehicleProfile.PETROL_DCT,t);}   // 2 min at 60 km/h: the trip starts by itself
        check((Boolean)f(car,"hired")&&fare(car)>4800,"hired and counting: "+fare(car));
        com.i30pd.seconddisplay.Frame fr=new com.i30pd.seconddisplay.Frame();
        check(!fr.feed("12345 "+car.line())&&fr.kind==com.i30pd.seconddisplay.Frame.TAXI&&fr.taxi!=null,"a taxi line: "+car.line());
        TaxiCluster phone=new TaxiCluster();phone.restore(fr.taxi);
        check(fare(phone)==fare(car)&&f(phone,"km").equals(f(car,"km"))&&f(phone,"tripSec").equals(f(car,"tripSec"))&&phone.status()==car.status(),
            "the phone shows the head unit's numbers: "+fare(phone)+" / "+fare(car));
        check(((Number)fr.taxi.get("fare")).intValue()==fare(car),"fare for a plain reader");
        int before=fare(phone);
        for(int i=0;i<400;i++){t+=50;phone.background(m.snapshot(t),t);}
        check(fare(phone)==before&&f(phone,"km").equals(f(car,"km")),"the phone never counts");
        // the phone's 운행 종료 press, done by the head unit's main thread (VehicleDash.taxiOut)
        check(CarOutlet.command("{\"cmd\":\"taxi\",\"a\":\"button\"}").equals("{\"ack\":\"taxi\",\"a\":\"button\"}"),"ack");
        car.press(CarOutlet.taxiCmds.poll());
        check(!(Boolean)f(car,"hired")&&(Boolean)f(car,"ended")&&(Boolean)f(car,"waitStop"),"ended like the screen's button: receipt up, waits for a stop");
        int end=fare(car);
        fr.feed(car.line());phone.restore(fr.taxi);check(fare(phone)==end&&(Boolean)f(phone,"ended"),"the phone shows the receipt");
        check(!car.press("receipt")||!(Boolean)f(car,"ended"),"receipt press goes back to the radio");
        check(!car.press("what")&&!car.press(null),"other presses do nothing");
        System.out.println("PASS TaxiRemoteTest: fare "+end+" won counted on the head unit, the same on the phone");
    }
}
