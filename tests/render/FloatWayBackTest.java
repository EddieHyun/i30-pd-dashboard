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
        // 돌아갈 길 (owner 12-08): every install / update / restore path reaches 내 앱's one decision (QuickEntryPolicy.wayBackNeeded)
        check(rx.contains("if(WAY_BACK_ASK.equals(a)){reportWayBack(context);return;}")&&rx.contains("if(REPLACED.equals(a))reportWayBack(app);"),"dashboard: answers the ask, reports after its update");
        check(m.substring(r,m.indexOf("</receiver>",r)).contains("com.veloster.dashboard.WAY_BACK_ASK"),"dashboard: the ask reaches its receiver");
        int ra=vd.indexOf("private void restartApp(){");String rs=vd.substring(ra,ra+300);
        check(rs.contains("BootReceiver.reportWayBack(activity)"),"settings restore and import (both restart through restartApp) report");
        String hm=read("apps/hub/AndroidManifest.xml");int sk=hm.indexOf("carplayhub.StarKey\"");
        check(hm.substring(sk,hm.indexOf("</receiver>",sk)).contains("com.veloster.carplayhub.WAY_BACK"),"내 앱: the report reaches its receiver");
        String star=read("apps/hub/src/com/veloster/carplayhub/StarKey.java");
        check(star.contains("QuickEntryPolicy.WAY_BACK.equals(action)")&&star.contains("QuickEntryPolicy.wayBackNeeded(floatOn,quick,star,mode)"),"내 앱: the report decides in one place");
        check(read("apps/hub/src/com/veloster/carplayhub/QuickEntryReceiver.java").contains("StarKey.askWayBack(context)"),"내 앱: its own update (installer, USB, self) asks");
        for(String p:new String[]{"i30pd_port/installer/install.ps1","i30pd_port/installer/설치.command","i30pd_port/installer/android/src/com/i30/installer/Flow.java"})
            check(read(p).contains("com.veloster.dashboard/.BootReceiver")&&read(p).contains("com.veloster.dashboard.WAY_BACK_ASK"),p+": a fresh install (no update broadcast) asks");
        System.out.println("PASS: FloatWayBackTest");
    }
}
