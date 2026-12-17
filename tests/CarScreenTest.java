import com.i30pd.seconddisplay.CarScreen;
import com.veloster.vehicle.SettingsLayout;
import com.veloster.vehicle.Theme;
import java.util.HashMap;
import java.util.Map;

/** 설정 → 차 화면 (owner 12-10 점검 3단계): names as the car's settings screen says them (테마 N · 레드, not n · red), and the
 *  draft holds only the phone's changes, as 소리 · 플로팅. */
public final class CarScreenTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] x){
        check(CarScreen.KEYS.length==13&&CarScreen.NAMES.length==13&&CarScreen.HEADS.length==13&&CarScreen.HEADS[0]!=null,"thirteen keys (모드 테마 12-11; 가사 글씨 to the 음악 screen 12-12; header_logo_n with 로고 12-14; 화면 전환 효과 12-18), a name and a place each");
        check(CarScreen.show("screen_fx",null).equals("켬")&&CarScreen.show("screen_fx",false).equals("끔")&&CarScreen.kind("screen_fx")==CarScreen.BOOL&&!CarScreen.defaultOn("eco_coins")&&com.veloster.vehicle.CarOutlet.synced("screen_fx"),"화면 전환 효과: on until the car says, synced");
        check(CarScreen.logo(null,null)==0&&CarScreen.logo(true,false)==1&&CarScreen.logo(true,true)==2&&CarScreen.logo(false,true)==0&&CarScreen.LOGOS.length==3,"로고: 끔 · i30 PD · N");
        check("모드 색".equals(CarScreen.NAMES[CarScreen.index("mode_color")]),"모드 색, the car's name");
        for(int i=0;i<Theme.IDS.length;i++)check(CarScreen.themeName(Theme.IDS[i]).equals(SettingsLayout.THEME_NAMES[i]),"theme "+Theme.IDS[i]);
        check(CarScreen.show("mode_theme_eco",null).equals("에메랄드")&&CarScreen.show("mode_theme_sport",null).equals("레드")&&CarScreen.kind("mode_theme_eco")==CarScreen.THEME&&CarScreen.kind("mode_theme")==CarScreen.BOOL,"모드 테마: the suggested pair until the car says");
        check(CarScreen.show("theme","n").equals("N")&&CarScreen.show("theme","red").equals("레드")&&CarScreen.show("theme","navy").equals("네이비"),"theme names, not ids");
        check(CarScreen.show("redline",0).equals("자동")&&CarScreen.show("redline",6500.0).equals("6,500 rpm")&&CarScreen.show("shift_target",null).equals("기본"),"rpm: 0 자동");
        check(CarScreen.show("clock_12h",true).equals("켬")&&CarScreen.show("lyric_color",0).equals("앨범 아트")&&CarScreen.show("lyric_size",1).equals("보통"),"switches and steps");

        Map<String,Object> car=new HashMap<String,Object>();CarScreen d=new CarScreen();
        car.put("theme","n");car.put("redline",6500.0);car.put("clock_12h",false);
        check(d.changes(car).isEmpty(),"nothing changed at the start");
        d.put(car,"theme","red");d.put(car,"redline",6500);
        check(d.changes(car).size()==1&&d.changes(car).get("theme").equals("\"red\""),"the car's own 6500.0 is no change; theme as Edits writes it");
        car.put("clock_12h",true);check(d.changes(car).size()==1,"a change on the car is not a phone change");
        check(CarScreen.show("clock_12h",d.view(car,"clock_12h")).equals("켬")&&d.view(car,"theme").equals("red"),"the view: the car's, the phone's");
        CarScreen back=new CarScreen();d.put(car,"eco_coins",true);back.load(d.save()+"nope\t1\nredline\tx\ntheme\tred\n");
        check(back.changes(car).size()==2&&back.get("eco_coins").equals(Boolean.TRUE)&&back.get("theme").equals("red"),"kept as text, junk skipped");
        car.put("theme","red");check(back.changes(car).size()==1&&back.get("theme")==null,"the car took it: gone");
        System.out.println("CarScreenTest PASS");
    }
}
