package com.veloster.vehicle;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** 플로팅 사라짐 (2026-12-05): an update of the dashboard killed the floating window and nothing brought it back until a cold
 *  boot or the dashboard was opened; and the window off never leaves 내 앱's edge button hidden. */
public final class FloatWayBackTest {
    private static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
    private static String read(String p)throws Exception{return new String(Files.readAllBytes(Paths.get(p)),StandardCharsets.UTF_8);}
    public static void main(String[] a)throws Exception{
        FloatPanel.shape=FloatPanel.OFF;FloatPanel.hideButton=true;FloatPanel.keepWayBack();
        check(!FloatPanel.hideButton,"window off: the edge button shows");
        FloatPanel.shape=FloatPanel.CARD;FloatPanel.hideButton=true;FloatPanel.keepWayBack();
        check(FloatPanel.hideButton,"window up: 숨김 stays as chosen");

        String m=read("apps/dashboard/AndroidManifest.xml");int r=m.indexOf("dashboard.BootReceiver\"");
        check(m.substring(r,m.indexOf("</receiver>",r)).contains("android.intent.action.MY_PACKAGE_REPLACED"),"the update broadcast reaches the boot receiver");
        String rx=read("apps/dashboard/src/com/veloster/dashboard/BootReceiver.java");
        check(rx.matches("(?s).*floatOn=[^;]*REPLACED\\.equals\\(a\\).*"),"an update starts the window again");
        String vd=read("shared/src/com/veloster/vehicle/VehicleDash.java");
        String lf=vd.substring(vd.indexOf("public static void loadFloat("),vd.indexOf("private static void saveFloat("));
        check(lf.lastIndexOf("FloatPanel.keepWayBack();")>lf.indexOf("catch(ClassCastException e){FloatPanel.shape=FloatPanel.OFF;}"),"after every load, the damaged-settings fallback too");
        System.out.println("PASS: FloatWayBackTest");
    }
}
