package com.veloster.carplayhub;

import com.veloster.i18n.UiText;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

/**
 * 문의용 상태 한 줄과 로그 저장의 순수 부분 (no Android: tests/SupportLogTest). HubActivity reads the values and writes the file.
 * The log keeps only the dashboard's and My Apps' own lines, then masks what could identify a person: coordinates,
 * phone numbers, e-mail addresses, Bluetooth addresses; lines from contacts / message / phonebook tags are dropped whole.
 */
final class SupportLog {
    private SupportLog(){}
    static final String DASHBOARD="com.veloster.dashboard";
    /** Lines kept from logcat (the newest); about 400 KB at most on the stick. */
    static final int MAX_LINES=3000;

    static String unknown(){return UiText.t("알 수 없음");}

    /** v1.27.2 = 정식, test-1205-b65bd0ab (or any other name) = test, not installed = 알 수 없음. */
    static String kind(String versionName){
        if(versionName==null||versionName.length()==0)return unknown();
        return versionName.matches("v?[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}")?UiText.t("정식"):"test";
    }
    /** sys.usb.config: with adb = ON, another mode = OFF, unreadable = 알 수 없음. */
    static String usb(String config){
        if(config==null||config.length()==0)return unknown();
        return config.contains("adb")?"ON":"OFF";
    }
    /** stockCount < 0: could not read. */
    static String status(String dashboard,String hub,int stockCount,String usbConfig){
        String dash=dashboard==null?unknown():dashboard+" ("+kind(dashboard)+")";
        return UiText.t("계기판")+" "+dash+" · "+UiText.t("내 앱")+" "+(hub==null?unknown():hub)
            +" · "+UiText.t("바꾼 순정 설정")+" "+(stockCount<0?unknown():stockCount+UiText.t("개"))
            +" · "+UiText.t("USB 디버깅")+" "+usb(usbConfig);
    }
    /** FAT32 has no ':' in names. */
    static String fileName(Date when){return "i30-log-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(when)+".txt";}

    /** Our two apps' lines only (CarCrash.ours: the pid field, or our package named). */
    static boolean ours(String line,Set<String> pids){return com.veloster.diagnostics.CarCrash.ours(line,pids);}
    /** null: drop the line (CarCrash.scrub: one place with the crash records the phone gets). */
    static String scrub(String line){return com.veloster.diagnostics.CarCrash.scrub(line);}
}
