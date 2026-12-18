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

        // hscan cut: the fast values go "—" FAST_STALE_MS into it and come back with the next block; at most MAX_S, then by itself
        TestShortcut.Cut cut=new TestShortcut.Cut();Telemetry h=new Telemetry();
        assert TestShortcut.Cut.secs(new String[]{"hscan","cut"},2)==TestShortcut.Cut.DEFAULT_S;
        assert TestShortcut.Cut.secs(new String[]{"hscan","cut","600"},2)==TestShortcut.Cut.MAX_S&&TestShortcut.Cut.secs(new String[]{"bt","cut","0"},2)==1;
        assert !cut.on(1000)&&cut.back(1000)==null&&cut.left(1000)==0;
        boolean dashed=false;
        for(long ms=8000;ms<=17000;ms+=81){
            if(ms==8000+81*25)cut.start(10000,5);   // the command, at 10 s (the first block at or after it is dropped)
            if(!cut.on(ms))h.tm(7,50,true,ms);
            boolean valid=h.sample(7,ms).valid;
            if(ms>=10000+Telemetry.FAST_STALE_MS&&ms<15000)assert !valid:"still shown "+ms;
            if(ms>=10000+Telemetry.FAST_STALE_MS&&ms<15000)dashed=true;
            if(ms>=15000||ms<10000)assert valid:"no value "+ms;
        }
        assert dashed&&!cut.on(15000)&&cut.back(15000+40).equals("5040 ms after the cut, 40 ms after the hold")&&cut.back(16000)==null;
        cut.start(0,60);assert cut.on(59999)&&!cut.on(60000);cut.start(0,60);cut.end(3000);assert !cut.on(3000)&&cut.back(3500).startsWith("3500 ms after the cut, 500");

        // rows · tap: a row named as typed, 켬 / 끔 in either language, a row's key from SettingsLayout-like constants
        assert TestShortcut.same("화면 전환 효과","화면전환효과")&&TestShortcut.same("Screen FX","screenfx")&&TestShortcut.same("열기  ›","열기")&&!TestShortcut.same("시계","로고");
        assert TestShortcut.onOff("켬")==Boolean.TRUE&&TestShortcut.onOff("OFF")==Boolean.FALSE&&TestShortcut.onOff("계기판")==null;
        assert "MODE_FX".equals(TestShortcut.key(Keys.class,3,"MODE_"))&&TestShortcut.key(Keys.class,9,"MODE_")==null;
        assert "INFO".equals(TestShortcut.key(Keys.class,7,"UNIT_","INFO"))&&"UNIT_RPM".equals(TestShortcut.key(Keys.class,6,"UNIT_","INFO"));
        assert "MODE_COLOR".equals(TestShortcut.key(Keys.class,0,"MODE_"));   // MODE_FIRST (also 0) is a stand-in, not the row
        System.out.println("TestShortcutTest PASS 0-60 "+s.launch60+" 0-100 "+s.launch100+" 201 m "+s.eighthS);
    }
    public static final class Keys{public static final int MODE_COLOR=0,MODE_FIRST=0,MODE_FX=3,UNIT_RPM=6,INFO=7;public static final float MODE_HEAD_H=9;}
}
