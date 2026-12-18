import com.veloster.vehicle.DriveStats;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.TestShortcut;

/** 시험용 바로가기: set's types, and the made-up launch gives 기록 · 드래그 their 0-100 through the same DriveStats as a drive. */
public final class TestShortcutTest {
    public static void main(String[] args){
        assert TestShortcut.typed(Boolean.FALSE,"true").equals(Boolean.TRUE);
        assert TestShortcut.typed(null,"3").equals(3)&&TestShortcut.typed(7,"3").equals(3);
        assert TestShortcut.typed(1.5f,"2").equals(2f)&&TestShortcut.typed(null,"0.5").equals(.5f);
        assert TestShortcut.typed("n","3").equals("3")&&TestShortcut.typed(null,"n").equals("n");

        Telemetry t=new Telemetry();DriveStats s=new DriveStats();
        for(long ms=0;ms<=TestShortcut.LAUNCH_END_S*1000;ms+=81){
            float[] v=TestShortcut.launchAt(ms/1000f);
            for(int i=0;i<v.length;i++){t.tm(TestShortcut.LAUNCH_SIGS[i],v[i],true,ms);assert !Float.isNaN(v[i]);}
            assert v[0]<=6500&&v[2]>=1&&v[2]<=7;
            s.update(t.snapshot(ms),ms);
        }
        assert TestShortcut.launchKmh(TestShortcut.LAUNCH_END_S)==0&&TestShortcut.launchKmh(1)==0;
        assert s.launch100>7&&s.launch100<10:"0-100 "+s.launch100;
        assert s.launch60>3&&s.launch60<s.launch100:"0-60 "+s.launch60;
        System.out.println("TestShortcutTest PASS 0-60 "+s.launch60+" 0-100 "+s.launch100+" 201 m "+s.eighthS);
    }
}
