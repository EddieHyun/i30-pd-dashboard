import com.veloster.carplayhub.StatsResetPolicy;
import com.veloster.i18n.UiText;

public final class StatsResetPolicyTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        // off (12-03: after our reset the stock system_server wrote the file back at 14.7 MB and 43 MB): no path may run it
        check(!StatsResetPolicy.ENABLED,"배터리 통계 자동 정리 is off");
        java.nio.file.Path hub=java.nio.file.Paths.get("apps/hub/src/com/veloster/carplayhub");
        try(java.util.stream.Stream<java.nio.file.Path> files=java.nio.file.Files.walk(java.nio.file.Paths.get("apps"))){
            for(java.nio.file.Path f:(Iterable<java.nio.file.Path>)files.filter(p->p.toString().endsWith(".java")&&!p.endsWith("StatsReset.java"))::iterator){
                String s=new String(java.nio.file.Files.readAllBytes(f),"UTF-8");
                check(!s.contains("StatsReset.schedule(")&&!s.contains("STATS_RESET")&&!s.contains("\"--reset\""),f+" runs or schedules the battery-stats reset");
            }
        }
        String reset=new String(java.nio.file.Files.readAllBytes(hub.resolve("StatsReset.java")),"UTF-8").replace("\r","");
        check(reset.contains("Context app=context.getApplicationContext();\n        if(!StatsResetPolicy.ENABLED){cancel(app);return;}"),"schedule() only cancels while off");
        check(reset.contains("public void onReceive(Context context,Intent intent){\n        if(!StatsResetPolicy.ENABLED)return;"),"a leftover alarm does nothing while off");
        check(!new String(java.nio.file.Files.readAllBytes(hub.resolve("HubActivity.java")),"UTF-8").contains("StatsReset.status("),"no row in My Apps");
        // once a boot, 10 min in (out of the boot rush: 12-01 the 4-min reset meant 53 system_server GC pauses)
        check(StatsResetPolicy.delay(20000)==StatsResetPolicy.AT_MS-20000,"boot broadcast at 20 s: run at 10 min");
        check(StatsResetPolicy.AT_MS==10*60*1000L,"10 min");
        check(StatsResetPolicy.delay(3600000)==StatsResetPolicy.MIN_WAIT_MS,"late (QuickBoot, update): still a short wait");
        check(StatsResetPolicy.due("b1","",false),"first boot runs");
        check(!StatsResetPolicy.due("b1","b1",false),"same boot: once only");
        check(StatsResetPolicy.due("b2","b1",false),"next boot runs again");
        check(!StatsResetPolicy.due("b2","b1",true),"shutting down: never");
        check(StatsResetPolicy.due("","",false),"unreadable boot id: runs");
        // only a big file: the reset itself costs system_server ~44 MB freed and taken back in ~40 GC pauses (11-30 18:23, 1.8 KB file)
        check(!StatsResetPolicy.big(1852)&&!StatsResetPolicy.big(256*1024-1),"small file: left alone");
        check(StatsResetPolicy.big(256*1024)&&StatsResetPolicy.big(1052668),"big file (12-01 morning 1.05 MB): reset");
        check(StatsResetPolicy.big(-1),"size unknown: reset as before");
        // the service's reply (the car on 11-30 printed these two lines)
        check(StatsResetPolicy.outcome("Battery stats reset.\nBattery stats written.\n").isEmpty(),"reset");
        check(StatsResetPolicy.outcome("Permission Denial: can't dump BatteryStats from from pid=1, uid=10050 without permission android.permission.DUMP").equals("권한 없음"),"no DUMP");
        check(StatsResetPolicy.outcome(null).equals("서비스 없음"),"no service");
        check(StatsResetPolicy.outcome("").equals("응답 없음"),"empty reply");
        // the row
        check(StatsResetPolicy.size(1214804).equals("1.2 MB")&&StatsResetPolicy.size(1712).equals("1.7 KB")&&StatsResetPolicy.size(-1).equals("?")&&StatsResetPolicy.size(10).equals("10 B"),"sizes");
        // the row in whichever language UiText resolves to (the CI runs in English)
        String row=StatsResetPolicy.status("11-30 08:23","",1214804,1712);
        check(row.equals(UiText.t("마지막")+" 11-30 08:23 · 1.2 MB → 1.7 KB"),row);
        check(StatsResetPolicy.status("11-30 08:23","권한 없음",1214804,1214804).endsWith("· "+UiText.t("권한 없음")),"failure reason shown");
        check(StatsResetPolicy.status(null,"",-1,-1).equals(UiText.t("부팅 10분 뒤 256 KB가 넘으면 순정 배터리 통계를 비웁니다")),"not yet run");
        check(StatsResetPolicy.status("12-01 17:53",StatsResetPolicy.SMALL,1852,1852).equals(UiText.t("마지막")+" 12-01 17:53 · 1.8 KB · "+UiText.t(StatsResetPolicy.SMALL)),"small: size and why");
        System.out.println("PASS: StatsResetPolicyTest");
    }
}
