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

        // the floating window's beeps from boot, before the dashboard is ever opened (2026-11-30): no dashboard view needed
        String vd=read("shared/src/com/veloster/vehicle/VehicleDash.java");
        for(String t:new String[]{"public static void shiftTick(","public static void chimeTick("}){int i=vd.indexOf(t);check(i>0,t);
            String head=vd.substring(i,vd.indexOf("long now",i));check(!head.contains("d==null||"),t+" plays without the dashboard view");}
        String lf=vd.substring(vd.indexOf("public static void loadFloat("),vd.indexOf("private static void saveFloat("));
        check(lf.contains("\"float_beep\"")&&lf.contains("\"speed_chime_kmh\"")&&lf.contains("\"shift_beep_sound\""),"the window loads the beep settings itself");
        check(lf.contains("SpeedChime.clean(p.getInt(\"speed_chime_kmh\"")&&lf.contains("Math.min(ShiftGuide.Beep.MAX_VOL,p.getInt(\"shift_beep_vol\""),"the window keeps the same ranges as the settings (chime 50-250 km/h, beep 300 %)");
        check(read("apps/dashboard/src/com/veloster/dashboard/FloatService.java").contains("VehicleDash.shiftTick(this)"),"FloatService hands its context for the beep");
        // 엔진 사운드 = 항상 without the dashboard view: one shared synth, driven by the window only after the boot rush
        check(vd.contains("EngineSound.shared(")&&!vd.contains("new EngineSound("),"the view and the window share one synth (never two at once)");
        {int i=vd.indexOf("public static void soundTick(");check(i>0&&!vd.substring(i,vd.indexOf("floatEngine.play(",i)).contains("d==null||"),"soundTick plays without the dashboard view");}
        check(read("apps/dashboard/src/com/veloster/dashboard/FloatService.java").contains("if(!rush)VehicleDash.soundTick(this)"),"the synth waits out the boot rush");
        System.out.println("PASS: BootOrderTest");
    }
}
