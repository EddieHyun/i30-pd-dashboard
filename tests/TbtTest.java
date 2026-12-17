import com.veloster.vehicle.Tbt;

/** The stock navigation's guidance from the ClusterService dump (the layout of a real 2026-11-12 dump, made-up values). */
public final class TbtTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static String dump(String type,String dir,String dist,String sub,String min,String dest){
        return "System Cluster:\n  Locale   = ko_KR\n\nNavigation Cluster:\n  TBT Trap Info:\n    Mobile  Speed = 0\n    OverspeedAlarm= 3\n\n"
            +"  TBT SubInfo:\n    distance      = "+sub+" METER\n    minutes       = "+min+"\n    time type     = 1\n\n"
            +"  TBT SubInfo2:\n    next 1        = 0.0 DISTANCE NONE\n\n"
            +"  TBT Info:\n    Display Type  = "+type+"\n    Side Street   = 0 1 2 3 \n    Direction     = "+dir+"\n    Distance      = "+dist+" METER\n    BarGraph Level= 0\n\n"
            +"  OperationStatus = 1\n  LineInfo = \n  DestName = "+dest+"\n  TurnList = \n  SLIF Navi Info:\n    Speed limit = 0\n";
    }
    public static void main(String[] a){
        String company="0xf4 0x00 0x8c 0xd6 0xac 0xc0 ";   // "회사" in UTF-16LE after the marker
        Tbt.State none=Tbt.parse(dump("NO ROUTE GUIDANCE(COMPASS)","262.5","0.0","0.0","0",""));
        check(!none.active&&!none.maneuver,"no route: nothing to show");
        Tbt.State toDest=Tbt.parse(dump("DIRECTION TO DESTINATION","270.0","0.0","15.5","39",company));
        check(toDest.active&&!toDest.maneuver&&toDest.dest.equals("회사")&&toDest.destKm==15.5f&&toDest.etaMin==39,"destination set, no turn yet: "+toDest.dest);
        Tbt.State left=Tbt.parse(dump("TURN","270.0","300.0","12.0","30",company));
        check(left.maneuver&&left.label.equals("좌회전")&&Tbt.distance(left.metres).equals("300 m")&&Tbt.arrow(left)==270,"turn left in 300 m");
        Tbt.State right=Tbt.parse(dump("PREPARE TURN","90.0","0.8","12.0","30",company));
        check(right.label.equals("우회전")&&Tbt.distance(right.metres).equals("800 m"),"a fraction below 100 reads as km: "+Tbt.distance(right.metres));
        Tbt.State exit=Tbt.parse(dump("EXIT RIGHT","0.0","1500.0","12.0","30",company));
        check(exit.label.equals("오른쪽 출구")&&Tbt.arrow(exit)==45&&Tbt.distance(exit.metres).equals("1.5 km"),"exit right");
        Tbt.State u=Tbt.parse(dump("U TURN","180.0","200.0","1.0","3",company));
        check(u.label.equals("유턴")&&Tbt.arrow(u)==180,"u-turn");
        Tbt.State iconR=Tbt.parse(dump("Unknown display type(0x43)","0.0","500.0","2.9","1",company));   // icon 67: right
        check(iconR.maneuver&&iconR.label.equals("우회전")&&Tbt.arrow(iconR)==90,"projection icon 67: a right turn");
        Tbt.State sl=Tbt.parse(dump("Unknown display type(0x47)","0.0","500.0","2.9","1",company));   // icon 71: slight left
        check(sl.label.equals("왼쪽 방향")&&Tbt.arrow(sl)==-45,"projection icon 71: slight left");
        check(Tbt.parse(dump("Unknown display type(0x51)","0.0","900.0","2.9","1",company)).label.equals("오른쪽 출구"),"icon 81: exit right");
        Tbt.State kr=Tbt.parse(dump("Unknown display type(0x5b)","0.0","600.0","2.9","1",company));   // icon 91, seen on the car 2026-11-27
        check(kr.active&&kr.maneuver&&kr.metres==600&&Tbt.arrow(kr)==0&&kr.label.equals("지하차도 진입")&&kr.mark==0,"icon 91: straight into an underpass (12-17), not a left exit");
        check(Float.isNaN(Tbt.parse(dump("ARRIVED","0.0","65535.15","1.0","1",company).replace("65535.15 METER","65535.15 unknown scale(0x0f)")).metres),"ARRIVED's unknown scale: no distance");
        Tbt.State r84=Tbt.parse(dump("Unknown display type(0x54)","0.0","400.0","2.9","1",company));
        check(r84.label.equals("오른쪽 진출")&&Tbt.arrow(r84)==45,"icon 84: a right-hand exit / ramp");
        Tbt.State unk=Tbt.parse(dump("Unknown display type(0x55)","0.0","400.0","2.9","1",company));
        check(unk.active&&unk.label.equals("다음 안내")&&Tbt.arrow(unk)==0,"an icon we can't name: guidance, straight arrow");
        check(!Tbt.parse(dump("Unknown display type(0x5b)","0.0","0.0","0.0","0","")).active,"domestic code without a distance: none");
        check(Tbt.parse(dump("TURN","270.0","300.0","12.0","",company)).etaMin<0,"no minutes sent: none shown, not 0");
        // TURN by Direction, the same steps as the icons 66 / 67 / 68 (12-17 car: 22.5 read 우회전)
        String[][] turns={{"22.5","오른쪽 방향"},{"45.0","오른쪽 방향"},{"90.0","우회전"},{"135.0","급우회전"},{"165.0","급우회전"},
            {"180.0","유턴"},{"200.0","급좌회전"},{"270.0","좌회전"},{"315.0","왼쪽 방향"},{"337.5","왼쪽 방향"},{"5.0","직진"},{"-22.5","왼쪽 방향"}};
        for(String[] t:turns){String l=Tbt.parse(dump("TURN",t[0],"300.0","12.0","30",company)).label;check(l.equals(t[1]),"TURN "+t[0]+": "+l);}
        // whole km (car 12-17): "1.0 KILO METER" read as 1 m showed 0 m at 1.0 / 4.0 km
        Tbt.State km1=Tbt.parse(dump("Unknown display type(0x54)","0.0","1.0","12.0","1",company).replace("= 1.0 METER","= 1.0 KILO METER"));
        check(km1.metres==1000&&Tbt.distance(km1.metres).equals("1.0 km"),"1.0 KILO METER: "+km1.metres);
        check(Tbt.parse(dump("Unknown display type(0x5b)","0.0","5.5","12.0","1",company).replace("= 5.5 METER","= 5.5 KILO METER")).metres==5500,"5.5 KILO METER");
        check(Tbt.parse(dump("TURN","90.0","200.0","900.0","40",company).replace("900.0 METER","900.0 DISTANCE NONE")).destKm==0.9f,"under 1 km to go: metres (12-17)");
        // a sudden 0 m from 900 m of the same exit: keep 900 until a real one comes; a countdown to 0 is arrival
        String ex84="EXIT RIGHT";
        Tbt.set(Tbt.parse(dump(ex84,"0.0","900.0","1.0","1",company)),100);
        check(Tbt.set(Tbt.parse(dump(ex84,"0.0","0.0","1.0","1",company)),1600)&&Tbt.current(1600).metres==900,"900 then 0: held at 900");
        check(Tbt.set(Tbt.parse(dump(ex84,"0.0","0.0","1.0","1",company)),3100)&&Tbt.current(3100).metres==900,"still 0: still 900");
        check(!Tbt.set(Tbt.parse(dump(ex84,"0.0","800.0","1.0","1",company)),4600)&&Tbt.current(4600).metres==800,"a real value again: 800");
        Tbt.set(Tbt.parse(dump("TURN","22.5","20.0","1.0","1",company)),10000);
        check(!Tbt.set(Tbt.parse(dump("TURN","22.5","0.0","1.0","1",company)),11500)&&Tbt.current(11500).metres==0,"20 then 0: arrival shows 0 m");
        Tbt.set(Tbt.parse(dump("TURN","22.5","300.0","1.0","1",company)),20000);
        check(!Tbt.set(Tbt.parse(dump("U TURN","180.0","0.0","1.0","1",company)),21500),"another maneuver's 0: not held");
        Tbt.set(Tbt.parse(dump("TURN","22.5","300.0","1.0","1",company)),30000);
        check(!Tbt.set(Tbt.parse(dump("TURN","22.5","0.0","1.0","1",company)),40000),"after a gap (stale): not held");
        // the arrival time (12-17): time type 1's minutes = its minute; the hour from now, the nearest such time ahead
        check(Tbt.eta(40,17,38).equals("17:40")&&Tbt.eta(5,17,50).equals("18:05")&&Tbt.eta(10,23,55).equals("0:10")&&Tbt.eta(38,17,38).equals("17:38"),"eta: nearest future time");
        check(Tbt.parse(dump("TURN","90.0","200.0","12.0","255",company).replace("time type     = 1","time type     = 3")).etaMin<0,"time type 3 (255, no route): none");
        check(Tbt.parse(dump("TURN","90.0","200.0","12.0","41",company).replace("time type     = 1","time type     = 2")).etaMin<0,"another time type, not seen: none, not a guess");
        long t1738=new java.util.GregorianCalendar(2026,11,17,17,38).getTimeInMillis();
        com.veloster.i18n.UiText.configure("ko","ko");check(Tbt.etaText(toDest,t1738).equals("도착 17:39"),"band text: "+Tbt.etaText(toDest,t1738));com.veloster.i18n.UiText.configure("auto","en");
        check(Tbt.parse("garbage").active==false&&Tbt.parse(null)==Tbt.NONE,"unreadable text");
        Tbt.set(left,1000);check(Tbt.current(2000)==left&&Tbt.current(1000+7000)==Tbt.NONE,"a stale reading drops");
        System.out.println("PASS "+checks+" guidance checks");
    }
}
