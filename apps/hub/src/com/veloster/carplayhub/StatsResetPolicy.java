package com.veloster.carplayhub;

import com.veloster.i18n.UiText;

/** 배터리 통계 자동 정리 (StatsReset): when it runs and what its row says. No Android, so the host tests run it. */
public final class StatsResetPolicy {
    private StatsResetPolicy(){}
    /** Since boot: the system has settled by then (the car test on 11-30 ran at 6 min 47 s, no stall). */
    public static final long AT_MS=4*60*1000L;
    /** A QuickBoot or an update late in the boot still waits this long. */
    public static final long MIN_WAIT_MS=30*1000L;
    public static long delay(long sinceBootMs){return Math.max(MIN_WAIT_MS,AT_MS-sinceBootMs);}

    /** Switched on, not yet done in this boot (kernel boot id), not shutting down. An unreadable boot id ("") runs every time. */
    public static boolean due(boolean on,String boot,String doneBoot,boolean shuttingDown){
        return on&&!shuttingDown&&(boot.length()==0||!boot.equals(doneBoot));
    }

    /** The service's reply to --reset --write: "" when the stats were reset, else the reason shown in the row (an en.json key). */
    public static String outcome(String reply){
        if(reply==null)return "서비스 없음";
        if(reply.contains("Battery stats reset."))return "";
        if(reply.contains("Permission Denial"))return "권한 없음";
        return "응답 없음";
    }

    /** 1,214,804 → 1.2 MB, 1,712 → 1.7 KB, unknown (−1) → ?. */
    public static String size(long bytes){
        if(bytes<0)return "?";
        if(bytes<1024)return bytes+" B";
        double kb=bytes/1024.0;
        return kb<1024?String.format(java.util.Locale.US,"%.1f KB",kb):String.format(java.util.Locale.US,"%.1f MB",kb/1024);
    }

    /** The row: on/off, then the last run (when, the file size before → after, or why it failed). */
    public static String status(boolean on,String when,String why,long before,long after){
        String state=UiText.t(on?"켬":"끔");
        if(when==null)return on?state+" · "+UiText.t("부팅 4분 뒤 순정 배터리 통계를 비웁니다"):state;
        return state+" · "+UiText.t("마지막")+" "+when+" · "+(why.length()==0?size(before)+" → "+size(after):UiText.t(why));
    }
}
