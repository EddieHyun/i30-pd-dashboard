package com.veloster.vehicle;

/** 대기 단 on the phone (owner 12-11): a phone's "gears" command makes the car ask 22 01A5 every second, said once per change,
 *  and only for a phone that is connected (a dropped one is let go in CarOutlet.stream's finally, the same Client flag). */
public final class GearsCommandTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        CarOutlet.Client p1=new CarOutlet.Client(),p2=new CarOutlet.Client();int base=ObdSchedule.phonesShowing();
        check(CarOutlet.command("{\"cmd\":\"gears\",\"on\":true}",p1)==null&&ObdSchedule.phonesShowing()==base+1&&p1.gears,"a phone shows it: counted");
        CarOutlet.command("{\"cmd\":\"gears\",\"on\":true}",p1);check(ObdSchedule.phonesShowing()==base+1,"said twice: counted once");
        CarOutlet.command("{\"cmd\":\"gears\", \"on\": true}",p2);check(ObdSchedule.phonesShowing()==base+2,"two phones");
        CarOutlet.command("{\"cmd\":\"gears\",\"on\":false}",p1);check(ObdSchedule.phonesShowing()==base+1&&!p1.gears,"one leaves the page");
        CarOutlet.command("{\"cmd\":\"gears\",\"on\":true}");check(ObdSchedule.phonesShowing()==base+1,"no client (SimCar): nothing kept");
        CarOutlet.command("{\"cmd\":\"gears\",\"on\":false}",p2);check(ObdSchedule.phonesShowing()==base,"none left");
        System.out.println("PASS GearsCommandTest ("+checks+" checks)");
    }
}
