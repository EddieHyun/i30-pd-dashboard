import com.veloster.dashboard.BootQuiet;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Boot order (BOOT_TIME.md 4장 1·2): the dashboard's slot only posts (and stays behind the stock CarPlay), 내 앱 out of the queue
 *  (woken by the dashboard), OBD held back during the boot rush. */
public final class BootOrderTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static String read(String path)throws Exception{return new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception{
        check(BootQuiet.holdMs(75000)==15000,"floating window up at 75 s: OBD at 90 s");
        check(BootQuiet.holdMs(BootQuiet.UNTIL_MS)==0&&BootQuiet.holdMs(600000)==0,"after the rush (or opened later): at once");

        String dash=read("apps/dashboard/AndroidManifest.xml"),hub=read("apps/hub/AndroidManifest.xml");
        int r=dash.indexOf("dashboard.BootReceiver\"");check(r>0,"dashboard boot receiver");
        String filter=dash.substring(r,dash.indexOf("</receiver>",r));
        check(filter.contains("android.intent.action.BOOT_COMPLETED")&&!filter.contains("android:priority"),"no priority: the stock CarPlay receiver stays ahead of us");
        check(!hub.contains("BOOT_COMPLETED")&&!hub.contains("QUICKBOOT_POWERON"),"내 앱 holds no boot-queue slot");
        int s=hub.indexOf("carplayhub.BootRestore\"");check(s>0,"내 앱 boot service");
        String service=hub.substring(s,hub.indexOf("/>",s));
        check(service.contains("android:exported=\"true\"")&&service.contains("android:permission=\"android.permission.REBOOT\""),"only platform-signed apps start it");
        check(read("apps/hub/AndroidManifest.xml").contains("android.permission.REBOOT\" />"),"내 앱 holds REBOOT");
        check(dash.contains("<uses-permission android:name=\"android.permission.REBOOT\" />"),"the dashboard holds REBOOT");

        String rx=read("apps/dashboard/src/com/veloster/dashboard/BootReceiver.java");
        check(rx.contains("\".BootRestore\""),"the dashboard wakes 내 앱's BootRestore");
        String body=rx.substring(rx.indexOf("public void onReceive"),rx.indexOf("static void wakeHub"));
        int post=body.indexOf(".post(");check(post>0&&body.indexOf("startIfOn")>post&&body.indexOf("wakeHub(")>post&&body.indexOf("scheduleRestore")>post,"the work runs after the slot, not in it");
        check(Files.exists(Paths.get("apps/hub/src/com/veloster/carplayhub/BootRestore.java")),"BootRestore exists");
        String fs=read("apps/dashboard/src/com/veloster/dashboard/FloatService.java");int guard=fs.indexOf("if(rush)");
        check(guard>0&&fs.indexOf("hide(true)",guard)>guard&&fs.indexOf("hide(true)",guard)-guard<400,"no edge-button signal (it would start 내 앱 in the boot queue) during the rush");

        // owner 12-23: rpm, speed and coolant do not wait for the end of the rush, and only they (tests/test_obd_start.py runs it)
        {String create=fs.substring(fs.indexOf("public void onCreate()"),fs.indexOf("private boolean rush;"));int b=create.indexOf("else{rush=");
         check(b>0&&create.indexOf("if(bootHscan())VehicleDataClient.early(this)")>b&&create.indexOf("VehicleDataClient.",b)==create.indexOf("VehicleDataClient.early(this)"),"hscan first, while boot_hscan is on; the rest at settle");
         check(fs.contains("getBoolean(\"boot_hscan\",true)"),"on unless the car says otherwise");}

        // the floating window's beeps from boot, before the dashboard is ever opened (2026-11-30): no dashboard view needed
        String vd=read("shared/src/com/veloster/vehicle/VehicleDash.java");
        {int i=vd.indexOf("private static void engineTick(");check(i>0,"engineTick");String tick=vd.substring(i,vd.indexOf("soundTick(engineCtx);",i));   // 데이터 엔진 1단계: the one tick plays them
         check(tick.contains("beeper(engineCtx,d)")&&tick.contains("away=d==null||"),"the tick plays without the dashboard view");}
        String lf=vd.substring(vd.indexOf("public static void loadFloat("),vd.indexOf("private static void saveFloat("));
        check(lf.contains("\"float_beep\"")&&lf.contains("\"speed_chime_kmh\"")&&lf.contains("\"shift_beep_sound\""),"the window loads the beep settings itself");
        check(lf.contains("SpeedChime.clean(p.getInt(\"speed_chime_kmh\"")&&lf.contains("Math.min(ShiftGuide.Beep.MAX_VOL,p.getInt(\"shift_beep_vol\""),"the window keeps the same ranges as the settings (chime 50-250 km/h, beep 300 %)");
        // 엔진 사운드 = 항상 without the dashboard view: one shared synth, driven by the window only after the boot rush
        check(vd.contains("EngineSound.shared(")&&!vd.contains("new EngineSound("),"the view and the window share one synth (never two at once)");
        {int i=vd.indexOf("private static void soundTick(");check(i>0&&!vd.substring(i,vd.indexOf("floatEngine.play(",i)).contains("d==null||"),"soundTick plays without the dashboard view");}
        {String fsv=read("apps/dashboard/src/com/veloster/dashboard/FloatService.java"),dc=read("apps/dashboard/src/com/veloster/dashboard/VehicleDataClient.java");   // the tick (and the synth) start with the car data client:
         String settle=fsv.substring(fsv.indexOf("private final Runnable settle"),fsv.indexOf("public int onStartCommand"));   // the window starts it at the end of the rush
         check(settle.contains("VehicleDataClient.hold(FloatService.this,FloatService.class,true)")&&!fsv.contains("soundTick")&&!fsv.contains("VehicleDash.engine(")&&dc.contains("run();VehicleDash.engine(context,true);"),"the tick and the synth wait out the boot rush");}
        {String act=read("apps/dashboard/src/com/veloster/dashboard/DashboardActivity.java");String pause=act.substring(act.indexOf("protected void onPause()"));   // 데이터 엔진 2단계: the hand-over
         check(pause.indexOf("FloatService.startIfOn(this)")>=0&&pause.indexOf("FloatService.startIfOn(this)")<pause.indexOf("VehicleDataClient.hold(this,DashboardActivity.class,false)"),"the window takes its hold before the dashboard lets go");
         check(!act.contains("client.st")&&!read("apps/dashboard/src/com/veloster/dashboard/FloatService.java").contains("client.st"),"only holds start and stop the car data");}
        // the phone's settings (RemoteEdits) reach the window without the dashboard view (2026-12-09: saved, read only at the next start)
        {int i=vd.indexOf("public void apply(java.util.Map<String,Object> v");check(i>0,"EDIT_CAR.apply");String ap=vd.substring(i,vd.indexOf("public String backupJson()",i));
         int st=ap.indexOf("FloatService.startIfOn(engineCtx)");check(st>ap.indexOf("e.commit()")&&st<ap.indexOf("current.get()"),"the window reads the phone's settings after they are saved, view or not");
         check(ap.contains("SoundSettings.row(k)!=null")&&!ap.contains("SoundSettings.remote(k)"),"a 플로팅 setting from the phone does not start the app again");}
        System.out.println("PASS: BootOrderTest");
    }
}
