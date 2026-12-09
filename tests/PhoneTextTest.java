import com.veloster.i18n.UiText;
import com.veloster.vehicle.PhoneText;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 폰 앱 번역 (review 2 보통 8): in English, every Korean text the phone app shows (its string literals, menus, settings,
 *  toasts, game words) comes out with no Korean left through PhoneText.tr, the split the screens use. */
public final class PhoneTextTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static boolean korean(String s){for(char c:s.toCharArray())if(c>=0xac00&&c<=0xd7a3)return true;return false;}
    public static void main(String[] a)throws Exception{
        UiText.configure("en","en");
        check(PhoneText.tr("## 연결 · 기록").equals("## Connection · Records"),"heading split: "+PhoneText.tr("## 연결 · 기록"));
        check(PhoneText.tr("낮·밤 전환: 항상 밤").equals("Day / night: Always night"),"name: value");
        check(PhoneText.tr("3. 레이스").startsWith("3. "),"a number word kept");
        UiText.configure("ko","en");check(PhoneText.tr("낮·밤 전환: 항상 밤").equals("낮·밤 전환: 항상 밤"),"Korean: unchanged");UiText.configure("en","en");
        // one word, two meanings (2026-12-08: the 주행 page showed the taxi lamp's "Hired"): the page names read as pages, and a
        // the taxi lamp has its own key ("주행 / Taxi hired", Korean "주행")
        String[] want={"Drive","Performance","Status","Report"};
        Matcher nm=Pattern.compile("NAMES=\\{([^}]*)\\}").matcher(new String(Files.readAllBytes(new File("apps/seconddisplay/src/com/veloster/vehicle/PhonePage.java").toPath()),StandardCharsets.UTF_8));
        check(nm.find(),"PhonePage.NAMES");String[] names=nm.group(1).replace(String.valueOf((char)34),"").split(",");
        check(names.length==want.length,"page names: "+nm.group(1));
        for(int i=0;i<want.length;i++)check(PhoneText.tr(names[i].trim()).equals(want[i]),"page name "+names[i]+" -> "+PhoneText.tr(names[i].trim()));
        check(UiText.t("주행 / Taxi hired").equals("Hired"),"the taxi lamp keeps its own key");   // TaxiCluster
        UiText.configure("ko","en");check(UiText.t("주행 / Taxi hired").equals("주행"),"the taxi lamp in Korean");UiText.configure("en","en");
        Pattern lit=Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");List<String> bad=new ArrayList<String>();int n=0;
        for(String dir:new String[]{"apps/seconddisplay/src/com/i30pd/seconddisplay","apps/seconddisplay/src/com/veloster/vehicle"})
            for(File f:new File(dir).listFiles()){if(!f.getName().endsWith(".java"))continue;
                String src=new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8).replaceAll("(?s)/\\*.*?\\*/","").replaceAll("//[^\n]*","");
                Matcher m=lit.matcher(src);
                while(m.find()){String s=m.group(1).replace("\\n","\n");if(!korean(s)||s.contains("%"))continue;   // a format string: its result is checked by its parts
                    n++;String t=PhoneText.tr(s.trim());if(korean(t))bad.add(f.getName()+": "+s+" -> "+t);}}
        // a Korean literal joined to a value inside t() / panel(): UiText.t looks the whole text up, so "타이어 · "+unit never translates
        Pattern join=Pattern.compile("(?:\\bt\\(|\\bpanel\\(c,[^\"(]*?)\\s*\"[^\"]*[\\uac00-\\ud7a3][^\"]*\"\\s*\\+");
        for(String dir:new String[]{"apps/seconddisplay/src/com/i30pd/seconddisplay","apps/seconddisplay/src/com/veloster/vehicle"})
            for(File f:new File(dir).listFiles()){if(!f.getName().endsWith(".java"))continue;
                Matcher m=join.matcher(new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8));
                while(m.find())bad.add(f.getName()+": joined before lookup: "+m.group());}
        check(bad.isEmpty(),bad.size()+" of "+n+" phone texts keep Korean in English (add them to translations/en.json):\n"+String.join("\n",bad));
        System.out.println("PASS PhoneTextTest: "+n+" phone texts in English");
    }
}
