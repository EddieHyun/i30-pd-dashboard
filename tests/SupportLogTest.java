package com.veloster.carplayhub;

import com.veloster.i18n.UiText;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class SupportLogTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        UiText.configure("ko","ko");
        check("정식".equals(SupportLog.kind("v1.27.2")),"release name");
        check("test".equals(SupportLog.kind("test-1205-b65bd0ab")),"test name");
        check("알 수 없음".equals(SupportLog.kind(null)),"not installed");
        check("ON".equals(SupportLog.usb("mtp,adb"))&&"OFF".equals(SupportLog.usb("mtp"))&&"알 수 없음".equals(SupportLog.usb("")),"usb");
        String line=SupportLog.status("test-1205-b65bd0ab","1.42",2,"mtp,adb");
        check(line.equals("계기판 test-1205-b65bd0ab (test) · 내 앱 1.42 · 바꾼 순정 설정 2개 · USB 디버깅 ON"),line);
        line=SupportLog.status(null,"1.42",-1,"");
        check(line.equals("계기판 알 수 없음 · 내 앱 1.42 · 바꾼 순정 설정 알 수 없음 · USB 디버깅 알 수 없음"),line);
        UiText.configure("en","ko");   // 개 is a count's unit, none in English (12-12 car: "Changed factory settings 2 full")
        line=SupportLog.status("test-1205-b65bd0ab","1.42",2,"mtp,adb");
        check(line.endsWith(" · Changed factory settings 2 · USB debugging ON"),line);
        check((2+UiText.t("개 (가득 찬 병)")).equals("2 full"),"eco bottles keep full");
        UiText.configure("ko","ko");
        check((2+UiText.t("개 (가득 찬 병)")).equals("2개"),"eco bottles ko");
        String name=SupportLog.fileName(new java.util.Date(0));
        check(name.matches("i30-log-19700101-\\d{6}\\.txt")&&!name.contains(":"),"FAT32 name: "+name);
        // pid filter (threadtime) and our package mentioned by another process
        Set<String> pids=new HashSet<String>(Arrays.asList("1234"));
        check((SupportLog.ours("12-06 15:30:12.345  1234  1250 I VehicleDash: status draw avg 12",pids)),"our pid");
        check(!(SupportLog.ours("12-06 15:30:12.345   999  1250 I Navi: speed(0)",pids)),"other pid");
        check((SupportLog.ours("12-06 15:30:12.345   400   410 I ActivityManager: Process com.veloster.dashboard (pid 1234) has died",pids)),"crash line");
        check(!SupportLog.ours("12-06 15:30:12.345  12345  1250 I X: y",pids)&&!SupportLog.ours("12-06 15:30:12.345  123  1250 I X: y",pids),"whole pid only");
        check(!SupportLog.ours("",pids)&&!SupportLog.ours("--------- beginning of /dev/log/main",pids)&&SupportLog.ours("  12-06 15:30:12.345 1234 1 I X: y",pids),"short lines, leading space");
        // private data: masked, timestamps and ordinary numbers kept
        String s=SupportLog.scrub("12-06 15:30:12.345  1234  1250 I VehicleDash: fix 37.56651,126.97801 call 010-1234-5678 mail a.b@x.co bt 00:1A:7D:DA:71:13 rpm 2450.5");
        check(s.startsWith("12-06 15:30:12.345  1234  1250 I VehicleDash:"),"timestamp kept: "+s);
        check(!s.contains("37.5665")&&!s.contains("126.978")&&!s.contains("5678")&&!s.contains("a.b@x.co")&&!s.contains("DA:71:13"),"masked: "+s);
        check(s.contains("rpm 2450.5"),"ordinary value kept: "+s);
        check(SupportLog.scrub("12-06 15:30:12.345  1234  1250 D BluetoothPbapService: name x")==null,"phonebook line dropped");
        check(SupportLog.scrub("12-06 15:30:12.345  1234  1250 I SmsReceiver: hi")==null,"message line dropped");
        System.out.println("PASS: SupportLogTest");
    }
}
