import com.veloster.vehicle.SettingsLayout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Settings that put something back or wipe it (owner 12-10, car_settings_audit): no hidden reset on a row's name, a
 *  [기본값] chip instead; every wipe, reboot or mode switch asks first (an AlertDialog with 취소). */
public final class SettingsSafetyTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static String src(String f)throws Exception{return new String(Files.readAllBytes(Paths.get("shared/src/com/veloster/vehicle/"+f)),StandardCharsets.UTF_8);}
    /** The body of a method: from its declaration to the next member at the same indent. */
    static String method(String s,String decl){int a=s.indexOf(decl);check(a>=0,"method "+decl);int b=s.indexOf("\n    p",a+decl.length());int b2=s.indexOf("\n    static ",a+decl.length());
        if(b<0||b2>=0&&b2<b)b=b2;return s.substring(a,b<0?s.length():b);}
    static void asks(String s,String decl){String m=method(s,decl);check((m.contains("AlertDialog.Builder")||m.contains("new Win("))&&m.contains("setNegativeButton(UiText.t(\"취소\")"),decl+" asks first with 취소");}
    public static void main(String[] a)throws Exception{
        // no reset by the name: only the chip, which sits clear of the value and the − button
        float m=SettingsLayout.stepMinusL();
        for(float x=SettingsLayout.PANE_L;x<SettingsLayout.defL()-4;x+=4)check(SettingsLayout.stepZone(x)==-1,"the name at "+x+" does nothing");
        for(float x=SettingsLayout.defL()+SettingsLayout.DEF_W+5;x<m-12;x+=2)check(SettingsLayout.stepZone(x)==-1,"the value at "+x+" does nothing");
        check(SettingsLayout.stepZone(SettingsLayout.defL()+SettingsLayout.DEF_W/2)==0,"[기본값] resets");
        check(SettingsLayout.defL()+SettingsLayout.DEF_W+90<=m-14,"[기본값] clear of a 90 px value (6500 rpm, 105 km/h)");
        check(SettingsLayout.DEF_W>=64&&SettingsLayout.DEF_H>=32,"[기본값] big enough to tap");
        String r=src("PitRenderer.java"),v=src("VehicleDash.java");
        check(!r.contains("이름을 누르면"),"no line tells of a reset by the name");
        check(!r.contains("value=on?\"ON\":\"OFF\""),"USB 디버깅 says 켬 / 끔");
        // the chime's chip turns it off; while it is off there is no chip and zone 0 does nothing (it would turn it on)
        check(v.contains("if(zv==0&&SpeedChime.kmh<=0)break;"),"차임 속도 off: no reset turns it on");
        // every wipe, reboot and USB mode switch asks first
        check(v.contains("if(i==SettingsLayout.UNIT_SPEED_RESET){if(speedCalSamples()>0)speedResetAsk();break;}"),"속도 보정 초기화 goes through its question");
        asks(v,"private void speedResetAsk(");
        asks(v,"private void clearTestFiles(");
        asks(v,"private void powerAsk(");
        asks(v,"private void usbAsk(");
        check(v.contains("new Win(activity).setTitle(UiText.t(\"순정 내비로 되돌리기\"))"),"원래대로 asks");   // Win: the app's B window (an AlertDialog.Builder)
        check(v.contains("fontRebootAsk("),"재부팅 asks");
        System.out.println("PASS "+checks+" settings safety checks");
    }
}
