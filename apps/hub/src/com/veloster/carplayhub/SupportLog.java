package com.veloster.carplayhub;

import com.veloster.i18n.UiText;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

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

    /** logcat -v threadtime: "12-06 15:30:12.345  1234  1250 I Tag: text" (pid = third field). */
    static boolean ours(String line,Set<String> pids){
        if(line.contains("com.veloster."))return true;   // crashes and ActivityManager start / died lines of our apps
        // the third field by index, no split: logcat -d gives tens of thousands of lines (12-07 car: 31 GCs while saving)
        int i=0,n=line.length();
        for(int f=0;f<2;f++){while(i<n&&line.charAt(i)<=' ')i++;while(i<n&&line.charAt(i)>' ')i++;}
        while(i<n&&line.charAt(i)<=' ')i++;
        int e=i;while(e<n&&line.charAt(e)>' ')e++;
        if(e==i)return false;
        for(String p:pids)if(p.length()==e-i&&line.regionMatches(i,p,0,e-i))return true;
        return false;
    }

    private static final Pattern PRIVATE_TAG=Pattern.compile("(?i)\\s[VDIWEF]\\s+[^:]*(pbap|phonebook|contact|calllog|sms|mms|bluetoothmap|message)[^:]*:");
    private static final Pattern EMAIL=Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE=Pattern.compile("(?<![0-9.])(\\+?82[- ]?|0)[0-9]{1,2}[- ]?[0-9]{3,4}[- ]?[0-9]{4}(?![0-9])");
    private static final Pattern MAC=Pattern.compile("(?i)\\b([0-9a-f]{2}:){5}[0-9a-f]{2}\\b");
    // ponytail: any number with 4+ decimals is treated as a coordinate (a GPS fix has 5+); also hides rare long timings
    private static final Pattern COORD=Pattern.compile("-?[0-9]{1,3}\\.[0-9]{4,}");

    /** null: drop the line. */
    static String scrub(String line){
        if(PRIVATE_TAG.matcher(line).find())return null;
        line=EMAIL.matcher(line).replaceAll("***@***");
        line=MAC.matcher(line).replaceAll("XX:XX:XX:XX:XX:XX");
        line=COORD.matcher(line).replaceAll("#.####");
        return PHONE.matcher(line).replaceAll("***-****-****");
    }
}
