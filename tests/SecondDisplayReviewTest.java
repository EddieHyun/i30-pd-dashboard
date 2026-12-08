import com.i30pd.seconddisplay.Frame;
import com.i30pd.seconddisplay.Games;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** The 2026-12-08 review's cases (i30pd_port/logs/2026-12-08/sd_review.md): a replay never reaches the games or what the car
 *  keeps, the games' manual/DCT is the car's word, a release build reads no test extras, and the car side's fixes that live in
 *  Android-only code (checked in the source, as nothing on the host runs it). */
public final class SecondDisplayReviewTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String src(String p)throws Exception{return new String(Files.readAllBytes(Paths.get(p)),StandardCharsets.UTF_8);}
    public static void main(String[] a)throws Exception{
        // 1·5: a replay's car lines are live only; its state lines show but never feed the games
        for(int k:new int[]{Frame.CFG,Frame.POWER,Frame.TAXI,Frame.MAINT,Frame.ACK})check(Frame.liveOnly(k),"live only: "+k);
        for(int k:new int[]{Frame.STATE,Frame.LABELS,Frame.HELLO,Frame.HEARTBEAT,Frame.PONG,Frame.NONE})check(!Frame.liveOnly(k),"a replay shows: "+k);
        String ma=src("apps/seconddisplay/src/com/i30pd/seconddisplay/MainActivity.java");
        check(ma.contains("if(!record&&Frame.liveOnly(frame.kind))")&&ma.contains("if(record)games.feed("),"handle(): the replay gates");
        check(ma.split("games\\.feed\\(",-1).length==2,"games fed in one place only");
        // 4·의심 4: the car's trans decides; the guess only when the line has none
        check(Games.manual("MT",false)&&!Games.manual("DCT",true)&&Games.manual(null,true)&&!Games.manual(null,false),"manual from trans");
        // 4: test extras only on a --test (debuggable) build, before any is read
        int gate=ma.indexOf("testPath(getIntent());"),first=ma.indexOf("Extra(\"");
        check(gate>0&&gate<first&&ma.contains("super.onNewIntent(in);testPath(in);")&&ma.contains("FLAG_DEBUGGABLE)==0)in.replaceExtras"),"extras dropped first");
        check(src("scripts/build.py").contains("\"--debug-mode\"] if args.test"),"build.py --test");
        // 의심 1·2: the car builds the phone's lines only while a phone streams; the records line's first send is not lost to
        // a wrapped Long.MIN_VALUE (now - MIN_VALUE < 0, so it was never sent)
        String vd=src("shared/src/com/veloster/vehicle/VehicleDash.java");
        check(!vd.contains("editsLineAt=Long.MIN_VALUE;")&&vd.contains("editsLineAt=Long.MIN_VALUE/2"),"no wrap");
        long now=5000;check(now-Long.MIN_VALUE/2>=2000&&now-Long.MIN_VALUE<2000,"why /2");
        check(vd.contains("if(CarOutlet.clients.get()==0){editsLineAt")&&vd.contains("if(CarOutlet.clients.get()==0)powerSent=0;")&&vd.contains("if(CarOutlet.clients.get()==0){taxiStatus"),"gated on clients");
        check(com.veloster.vehicle.CarOutlet.clients.get()==0,"no client, none counted");
        // 의심 5: an old Bluetooth thread that missed off's close stops before connecting
        String bt=src("shared/src/com/veloster/vehicle/CarBtOut.java");
        int set=bt.indexOf("sock=s;"),chk=bt.indexOf("Thread.currentThread()!=thread)throw"),con=bt.indexOf("s.connect();");
        check(set>0&&set<chk&&chk<con,"thread checked between sock=s and connect");
        System.out.println("PASS SecondDisplayReviewTest: replay kept from games and car values, trans from the car, test extras gated, car lines only for a phone");
    }
}
