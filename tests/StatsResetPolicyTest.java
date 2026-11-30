import com.veloster.carplayhub.StatsResetPolicy;
import com.veloster.i18n.UiText;

public final class StatsResetPolicyTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        // once a boot, a few minutes in
        check(StatsResetPolicy.delay(20000)==StatsResetPolicy.AT_MS-20000,"boot broadcast at 20 s: run at 4 min");
        check(StatsResetPolicy.delay(3600000)==StatsResetPolicy.MIN_WAIT_MS,"late (QuickBoot, update): still a short wait");
        check(StatsResetPolicy.due(true,"b1","",false),"first boot runs");
        check(!StatsResetPolicy.due(true,"b1","b1",false),"same boot: once only");
        check(StatsResetPolicy.due(true,"b2","b1",false),"next boot runs again");
        check(!StatsResetPolicy.due(false,"b2","b1",false),"switch off: never");
        check(!StatsResetPolicy.due(true,"b2","b1",true),"shutting down: never");
        check(StatsResetPolicy.due(true,"","",false),"unreadable boot id: runs");
        // the service's reply (the car on 11-30 printed these two lines)
        check(StatsResetPolicy.outcome("Battery stats reset.\nBattery stats written.\n").isEmpty(),"reset");
        check(StatsResetPolicy.outcome("Permission Denial: can't dump BatteryStats from from pid=1, uid=10050 without permission android.permission.DUMP").equals("권한 없음"),"no DUMP");
        check(StatsResetPolicy.outcome(null).equals("서비스 없음"),"no service");
        check(StatsResetPolicy.outcome("").equals("응답 없음"),"empty reply");
        // the row
        check(StatsResetPolicy.size(1214804).equals("1.2 MB")&&StatsResetPolicy.size(1712).equals("1.7 KB")&&StatsResetPolicy.size(-1).equals("?")&&StatsResetPolicy.size(10).equals("10 B"),"sizes");
        // the row in whichever language UiText resolves to (the CI runs in English)
        String row=StatsResetPolicy.status(true,"11-30 08:23","",1214804,1712);
        check(row.equals(UiText.t("켬")+" · "+UiText.t("마지막")+" 11-30 08:23 · 1.2 MB → 1.7 KB"),row);
        check(StatsResetPolicy.status(true,"11-30 08:23","권한 없음",1214804,1214804).endsWith("· "+UiText.t("권한 없음")),"failure reason shown");
        check(StatsResetPolicy.status(false,null,"",-1,-1).equals(UiText.t("끔")),"off, never run");
        check(StatsResetPolicy.status(true,null,"",-1,-1).startsWith(UiText.t("켬")+" · "),"on, not yet run");
        System.out.println("PASS: StatsResetPolicyTest");
    }
}
