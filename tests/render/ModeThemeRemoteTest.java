package com.veloster.vehicle;

import java.util.HashMap;
import java.util.Map;

/** 모드 테마 on the phone (owner 12-11): the car's switch and pair follow 차량 설정 따르기 (look), 따로 정하기 keeps the
 *  phone's own theme whatever the drive mode, and a drive-mode sample switches the shown theme as the dashboard's does. */
public final class ModeThemeRemoteTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        RemoteConfig cfg=new RemoteConfig();Map<String,Object> v=new HashMap<String,Object>();
        v.put("theme","teal");v.put("mode_theme",Boolean.TRUE);v.put("mode_theme_sport","magenta");cfg.merge(v,true);
        Telemetry.Sample sport=new Telemetry.Sample(1,true,false,true,false,0),eco=new Telemetry.Sample(3,true,false,true,false,0),normal=new Telemetry.Sample(0,true,false,true,false,0);
        cfg.apply(true,"n",true);
        cfg.mode(sport);check("magenta".equals(Theme.current().id)&&"teal".equals(Theme.chosen().id),"following: SPORT in the car's SPORT theme, the car's theme kept");
        cfg.mode(eco);check(Theme.ECO_DEFAULT.equals(Theme.current().id),"ECO not set on the car: the suggested one");
        cfg.mode(normal);check("teal".equals(Theme.current().id),"NORMAL: the car's theme");
        cfg.mode(null);check("teal".equals(Theme.current().id),"no car: the car's theme");
        cfg.apply(false,"rose",true);cfg.mode(sport);
        check("rose".equals(Theme.current().id),"따로 정하기: the phone's own theme in every mode");
        v.clear();v.put("mode_theme",Boolean.FALSE);cfg.merge(v,false);cfg.apply(true,"n",true);cfg.mode(sport);
        check("teal".equals(Theme.current().id),"the car turned it off: as before");
        Theme.show(null);Theme.modeThemeOn=false;Theme.select("n");
        System.out.println("PASS ModeThemeRemoteTest "+checks+" checks");
    }
}
