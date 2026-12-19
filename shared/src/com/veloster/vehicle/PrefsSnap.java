package com.veloster.vehicle;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.Map;
import java.util.TreeMap;

/** Every preference file of the app as SettingsBackup's text (file TAB key TAB type TAB value), and back: the settings backup
 *  and the adb "prefs save" · "prefs load" (기기 상태 스냅샷, owner 12-19 S2: before a test, then put back as it was). */
public final class PrefsSnap {
    private PrefsSnap(){}
    public static Map<String,Map<String,?>> all(Context c){
        Map<String,Map<String,?>> all=new TreeMap<String,Map<String,?>>();
        String[] files=new File(c.getApplicationInfo().dataDir,"shared_prefs").list();
        if(files!=null)for(String n:files)if(n.endsWith(".xml")){String name=n.substring(0,n.length()-4);all.put(name,c.getSharedPreferences(name,0).getAll());}
        return all;
    }
    /** Each file in the text replaces that file's values (cleared first); the number of values put. */
    public static int put(Context c,Map<String,Map<String,Object>> all){
        int n=0;
        for(Map.Entry<String,Map<String,Object>> f:all.entrySet()){
            SharedPreferences.Editor ed=c.getSharedPreferences(f.getKey(),0).edit().clear();
            for(Map.Entry<String,Object> v:f.getValue().entrySet()){Object o=v.getValue();n++;
                if(o instanceof Integer)ed.putInt(v.getKey(),(Integer)o);else if(o instanceof Boolean)ed.putBoolean(v.getKey(),(Boolean)o);
                else if(o instanceof Float)ed.putFloat(v.getKey(),(Float)o);else if(o instanceof Long)ed.putLong(v.getKey(),(Long)o);else ed.putString(v.getKey(),(String)o);}
            ed.commit();}
        return n;
    }
    /** Where "prefs save" writes (the first that takes it) and "prefs load" reads (the first there): name given, else the
     *  app's own external folder (adb reads it: /sdcard/Android/data/PACKAGE/files/prefs.txt), else /sdcard/i30pd_prefs-PACKAGE.txt. */
    public static File[] places(Context c,String name){
        if(name!=null)return new File[]{new File(name)};
        File x=c.getExternalFilesDir(null),sd=new File("/sdcard/i30pd_prefs-"+c.getPackageName()+".txt");
        return x==null?new File[]{sd}:new File[]{new File(x,"prefs.txt"),sd};
    }
    /** "prefs save [FILE]" · "prefs load [FILE]": the result line (TEST …). A load needs the app started again to show. */
    public static String test(Context c,String how,String name){
        if(how.equals("save")){String text=SettingsBackup.text(all(c));int n=text.isEmpty()?0:text.split("\n").length;
            for(File f:places(c,name))try{SettingsBackup.write(f,text);return "TEST prefs saved "+n+" values to "+f;}catch(Exception e){/* the next place */}
            return "TEST prefs save: no place to write";}
        if(how.equals("load")){for(File f:places(c,name))if(f.isFile())
            try{Map<String,Map<String,Object>> v=SettingsBackup.values(SettingsBackup.read(f));int gone=0;
                for(String n:all(c).keySet())if(!v.containsKey(n)){c.getSharedPreferences(n,0).edit().clear().commit();gone++;}   // as saved: a file made since (records, language) emptied
                return "TEST prefs loaded "+put(c,v)+" values from "+f+(gone>0?", "+gone+" files emptied":"")+" (restart to show)";}catch(Exception e){return "TEST prefs load "+f+": "+e;}
            return "TEST prefs load: no saved file";}
        return "TEST prefs save [FILE] | prefs load [FILE]";
    }
}
