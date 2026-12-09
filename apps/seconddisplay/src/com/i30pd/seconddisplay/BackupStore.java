package com.i30pd.seconddisplay;

import com.veloster.vehicle.SettingsBackup;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 차 설정 백업 on the phone: the car's whole settings (SettingsBackup JSON, as its USB export) kept as dated files
 * (car_settings_yyyyMMdd_HHmmss.json, newest first), checked before one goes back to the car. No Android: host-tested.
 */
public final class BackupStore {
    private BackupStore(){}
    static final String PREFIX="car_settings_";
    /** The car's line carries at most 16 KB (CarOutlet.readLine): a backup bigger than that cannot go back in one edit. */
    public static final int MAX_SEND=15000;
    /** The backup in the car's answer ({"ack":"edit",..,"state":"backup",..,"backup":{..}}), its JSON as sent; else null. */
    public static String extract(String line){
        if(line==null||!line.startsWith("{\"ack\":\"edit\"")||!line.contains("\"state\":\"backup\""))return null;
        int i=line.indexOf(",\"backup\":");if(i<0||!line.endsWith("}"))return null;
        String j=line.substring(i+10,line.length()-1);
        return check(j)==null?j:null;
    }
    /** Why this text cannot go back to the car (null: it can): JSON, a settings object the import takes, the size. */
    public static String check(String json){
        try{Map<String,Object> m=SettingsBackup.parseJson(json);SettingsBackup.imported(m,new TreeMap<String,Map<String,?>>());}
        catch(RuntimeException e){return "형식 오류";}
        if(Edits.oneLine(json).length()>MAX_SEND)return "용량 초과";
        return null;
    }
    public static String name(long wall){
        java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US);return PREFIX+f.format(new java.util.Date(wall))+".json";
    }
    /** The saved backups, newest first. */
    public static List<File> list(File dir){
        File[] fs=dir.listFiles();List<File> out=new ArrayList<File>();if(fs==null)return out;
        Arrays.sort(fs);for(int i=fs.length-1;i>=0;i--)if(fs[i].getName().startsWith(PREFIX)&&fs[i].getName().endsWith(".json"))out.add(fs[i]);
        return out;
    }
    public static File save(File dir,String json,long wall)throws IOException{dir.mkdirs();File f=new File(dir,name(wall));SettingsBackup.write(f,json);return f;}
    /** "2026-12-08 14:03" from a file's name. */
    public static String when(File f){String n=f.getName();if(n.length()<PREFIX.length()+15)return n;String d=n.substring(PREFIX.length());
        return d.substring(0,4)+"-"+d.substring(4,6)+"-"+d.substring(6,8)+" "+d.substring(9,11)+":"+d.substring(11,13);}
}
