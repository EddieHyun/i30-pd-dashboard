package com.i30pd.seconddisplay;

/** 차 켜지면 자동 실행: when the car's link opens the display (AutoStart), the drive by 10 min gaps, the user's close. */
public final class AutoStartTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        long m=60000L;AutoStart.State s=new AutoStart.State(0,0,0);
        check(AutoStart.car(s,100*m,true,false),"first link: open");
        check(!AutoStart.car(s,100*m+5000,true,true),"already up: no");
        check(!AutoStart.car(s,100*m+9000,false,false),"a link going: no");
        AutoStart.closed(s,130*m,true);
        check(!AutoStart.car(s,130*m+10000,true,false),"closed in this drive, the car tries again: no");
        check(!AutoStart.car(s,139*m,true,false),"still this drive (each try under 10 min apart): no");
        check(AutoStart.car(s,150*m,true,false),"11 min without the car: the next drive opens");
        AutoStart.State h=new AutoStart.State(150*m,150*m,0);AutoStart.closed(h,24*60*m,false);   // closed at home the next day, no car
        check(AutoStart.car(h,24*60*m+5*m,true,false),"closed at home, the car 5 min later: open");
        AutoStart.State c=new AutoStart.State(200*m,200*m,0);   // connected for an hour (no link events), then closed
        AutoStart.closed(c,260*m,true);
        check(!AutoStart.car(c,260*m+5000,true,false),"closed after an hour connected: the car's retry does not reopen it");
        AutoStart.State k=new AutoStart.State(300*m,300*m,0);
        check(AutoStart.car(k,301*m,true,false),"killed by the system (not closed): the car's next try opens it");
        AutoStart.State r=new AutoStart.State(600*m,600*m,0);AutoStart.closed(r,605*m,false);   // the car tried 5 min ago (BTCM dropped it), closed
        check(!AutoStart.car(r,606*m,true,false),"closed 5 min after the car's last try: this drive");
        AutoStart.State b=new AutoStart.State(500*m,500*m,400*m);
        check(AutoStart.car(b,100*m,true,false),"the clock went back: a new drive");
        System.out.println("PASS AutoStartTest");
    }
}
