package com.veloster.carplayhub;

import com.veloster.i18n.UiText;

/** 배터리 통계 자동 정리 (StatsReset): when it runs and what its row says. No Android, so the host tests run it. */
public final class StatsResetPolicy {
    private StatsResetPolicy(){}
    /**
     * Off (12-03): right after our --reset --write took the file from 1 MB to 1.8 KB, the stock system_server wrote it
     * back at 14.7 MB (12-02) and 43 MB (12-03). The reset made the stock statistics bigger, so nothing runs it:
     * BootRestore no longer schedules it, a leftover alarm does nothing, and the row in My Apps is gone.
     */
    public static final boolean ENABLED=false;
    /**
     * Since boot. Every reset frees ~44 MB of system_server heap that the stock build then takes back 1 MB at a time,
     * each step a 0.5–1.6 s stop-the-world GC — even when the file was only 1.8 KB (11-30 18:23). At 4 min, still in
     * the boot rush, that was 20–53 such pauses (12-01 evening 41.7 s of 135 s, settings ANR); at 6 min 47 s (11-30 08:23)
     * the burst was ~8 pauses and over in 25 s. So: later, out of the boot rush.
     */
    public static final long AT_MS=10*60*1000L;
    /** A QuickBoot or an update late in the boot still waits this long. */
    public static final long MIN_WAIT_MS=30*1000L;
    /** Below this the file is harmless (the shutdown OOMs were at 1.2 MB) and a reset would only cost the GC burst. */
    public static final long MIN_BYTES=256*1024L;
    /** The row's reason for a run that left a small file alone (an en.json key). */
    public static final String SMALL="작아서 그대로 둠";
    public static long delay(long sinceBootMs){return Math.max(MIN_WAIT_MS,AT_MS-sinceBootMs);}

    /** Not yet done in this boot (kernel boot id), not shutting down. An unreadable boot id ("") runs every time. Always on (no switch). */
    public static boolean due(String boot,String doneBoot,boolean shuttingDown){
        return !shuttingDown&&(boot.length()==0||!boot.equals(doneBoot));
    }

    /** Worth a reset: the file is big, or its size is unknown (−1, the old behaviour). */
    public static boolean big(long bytes){return bytes<0||bytes>=MIN_BYTES;}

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

    /** The read-only line: the last run (when, the file size before → after, or why it failed), or what it will do. */
    public static String status(String when,String why,long before,long after){
        if(when==null)return UiText.t("부팅 10분 뒤 256 KB가 넘으면 순정 배터리 통계를 비웁니다");
        if(SMALL.equals(why))return UiText.t("마지막")+" "+when+" · "+size(before)+" · "+UiText.t(why);
        return UiText.t("마지막")+" "+when+" · "+(why.length()==0?size(before)+" → "+size(after):UiText.t(why));
    }
}
