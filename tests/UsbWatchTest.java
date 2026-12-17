import com.veloster.carplayhub.UsbWatch;
import java.util.List;

/** USB 디버깅 A/B 시험: first read lists every value, later reads only changes, timed from the last press. */
public class UsbWatchTest {
    static void check(boolean value,Object why){if(!value)throw new AssertionError(why);}
    public static void main(String[] args){
        String[] k={"sys.usb.config","sys.usb.state"};
        UsbWatch w=new UsbWatch();
        List<String> first=w.read(k,new String[]{"mtp,adb","mtp,adb"},1000);
        check(first.size()==1&&first.get(0).equals("USBAB now sys.usb.config=mtp,adb sys.usb.state=mtp,adb"),first);
        check(w.read(k,new String[]{"mtp,adb","mtp,adb"},1100).isEmpty(),"no change, no line");
        check(w.press("A off",2000).equals("USBAB press A off"),"press");
        check(w.step("sent 65 00",2810).equals("USBAB +810 ms sent 65 00"),"step");
        List<String> c=w.read(k,new String[]{"mtp","mtp,adb"},3450);
        check(c.size()==1&&c.get(0).equals("USBAB +1450 ms after A off: sys.usb.config mtp,adb -> mtp"),c);
        w.reset();
        check(w.read(k,new String[]{"mtp","mtp"},3550).get(0).startsWith("USBAB now "),"reset lists all again");
        UsbWatch idle=new UsbWatch();idle.read(k,new String[]{"a","b"},0);
        check(idle.read(k,new String[]{"a","c"},100).get(0).equals("USBAB sys.usb.state b -> c"),"no press yet: untimed");
        System.out.println("UsbWatchTest PASS");
    }
}
