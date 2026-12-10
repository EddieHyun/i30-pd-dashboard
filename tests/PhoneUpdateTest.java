package com.i30pd.seconddisplay;

import java.io.File;
import java.nio.file.Files;

/** 폰 앱 업데이트 (Update): phone.json read, only a higher versionCode is new, an APK whose sha256 is not the json's is
 *  deleted, and the install screen waits while the car moves. */
public final class PhoneUpdateTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a)throws Exception{
        String sha="25d751e94b8ad8a654c69be4dad163f3648d48786a80b70e73f5cccd6df01d9e";
        Update.Info in=Update.parse("{\n \"versionCode\": 3, \"versionName\": \"0.3-abc1234\",\n \"sha256\": \""+sha.toUpperCase()+"\", \"apk\": \"seconddisplay.apk\"}",Update.TEST);
        check(in!=null&&in.code==3&&in.name.equals("0.3-abc1234")&&in.sha.equals(sha),"parse");
        check(in.url().equals(Update.TEST+"seconddisplay.apk"),"the asset of the same release");
        check(Update.parse("{\"versionCode\":19,\"sha256\":\""+sha+"\",\"apk\":\"seconddisplay.apk\"}",Update.base(false)).url().equals("https://github.com/sung9155/i30-pd-dashboard/releases/latest/download/seconddisplay.apk"),"정식: the latest release");
        check(Update.parse("{\"versionCode\":3,\"sha256\":\"abc\",\"apk\":\"x.apk\"}",Update.TEST)==null,"short sha refused");
        check(Update.parse("{\"versionCode\":3,\"sha256\":\""+sha+"\",\"apk\":\"../evil/x.apk\"}",Update.TEST)==null,"a path refused");
        check(Update.parse("{\"versionCode\":3,\"sha256\":\""+sha+"\",\"apk\":\"https://x.example/x.apk\"}",Update.TEST)==null,"a host refused");
        check(Update.parse("<html>",Update.TEST)==null&&Update.parse(null,Update.TEST)==null,"not json");
        // version compare
        check(Update.newer(2,in),"3 over 2");check(!Update.newer(3,in),"same");check(!Update.newer(4,in),"older");check(!Update.newer(2,null),"none");
        // sha256: kept when it matches, deleted when not
        File f=File.createTempFile("upd",".apk");Files.write(f.toPath(),"abc".getBytes("UTF-8"));
        String abc="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        check(Update.sha256(f).equals(abc),"sha256 abc");
        check(Update.keep(f,abc.toUpperCase())&&f.exists(),"match kept");
        check(!Update.keep(f,sha)&&!f.exists(),"mismatch deleted");
        File g=File.createTempFile("upd",".apk");check(!Update.keep(g,null)&&!g.exists(),"no sha: deleted");
        // driving: no install screen
        check(Update.driving(true,12.0),"moving");check(!Update.driving(true,0.0),"stopped");
        check(!Update.driving(false,40.0),"stale link: not driving");check(!Update.driving(true,null),"no speed");
        // the car's own speed only (a replay never sets it): no car → free; the car at 30 km/h → locked; at 0 or gone 2 s → free
        check(!Update.driving(0,Double.NaN,5000),"replaying at 100 km/h, no car: not driving");
        check(Update.driving(4000,30,5000),"the car's own line: 30 km/h, driving");
        check(!Update.driving(4000,0,5000)&&!Update.driving(2000,30,5000),"the car stopped, or its line 3 s old: not driving");
        System.out.println("PASS PhoneUpdateTest");
    }
}
