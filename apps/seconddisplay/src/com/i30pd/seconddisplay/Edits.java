package com.i30pd.seconddisplay;

import com.veloster.vehicle.MaintItems;
import com.veloster.vehicle.SettingsBackup;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 폰에서 정비 기록 · 설정 편집 (protocol 5, the head unit's RemoteEdits): edits made here, with or without the car, wait as
 * 보낼 것 (kept in the preferences as text, one JSON line each; a newer edit of the same item replaces the waiting one). On
 * a connection the car's values come first ({"maint":1,..}: records, odometer, change times); only then the waiting edits
 * go, each once per connection. The car answers each: saved / applied (gone from 보낼 것), waiting (it waits for 0 km/h),
 * older (the car's later change stays), refused (why). Each answer leaves one line in the results. No Android: host-tested.
 */
public final class Edits {
    public static final class Edit { public int id;public long at;public String line,what;public boolean sent,waiting; }
    public final List<Edit> pending=new ArrayList<Edit>();
    /** The newest answers first, one line each. */
    public final List<String> results=new ArrayList<String>();
    /** The car's last {"maint"} line: null until it came on this connection. */
    public Map<String,Object> car;
    private int nextId=1;

    /** A record edit: only what was typed (-1 / 0: left as the car has it). */
    public Edit maint(MaintItems.Id it,int km,int date,int everyKm,int everyMo,int dot,long at){
        String item=it.name().toLowerCase(Locale.US);
        return add("maint:"+item,MaintItems.label(it),"{\"cmd\":\"edit\",\"id\":%d,\"at\":"+at+",\"maint\":\""+item+"\",\"km\":"+km+",\"date\":"+date
            +",\"every_km\":"+everyKm+",\"every_mo\":"+everyMo+",\"dot\":"+dot+"}",at);
    }
    /** A setting edit (Boolean, Integer, Float or String). */
    public Edit setting(String key,Object v,long at){return setting(key,v,at,key);}
    /** what: the setting's name as the list shows it. */
    public Edit setting(String key,Object v,long at,String what){
        String j=v instanceof String?"\""+((String)v).replace("\\","\\\\").replace("\"","\\\"")+"\"":String.valueOf(v);
        return add("key:"+key,what,"{\"cmd\":\"edit\",\"id\":%d,\"at\":"+at+",\"key\":\""+key+"\",\"v\":"+j.replace("%","%%")+"}",at);   // a % in a string value is no format
    }
    /** 차 설정 되돌리기: a whole backup (SettingsBackup JSON, one line) for the car to import at 0 km/h. */
    public Edit restore(String json,long at,String what){
        return add("restore",what,"{\"cmd\":\"edit\",\"id\":%d,\"at\":"+at+",\"restore\":"+oneLine(json).replace("%","%%")+"}",at);
    }
    /** JSON without its line breaks (strings in it never hold a raw one). */
    public static String oneLine(String json){return json.replace("\r","").replace("\n","");}
    private Edit add(String slot,String what,String fmt,long at){
        for(Iterator<Edit> i=pending.iterator();i.hasNext();){Edit e=i.next();if(slot.equals(slotOf(e)))i.remove();}   // the newer edit replaces the waiting one
        Edit e=new Edit();e.id=nextId++;e.at=at;e.what=what;e.line=String.format(Locale.US,fmt,e.id);pending.add(e);return e;
    }
    private static String slotOf(Edit e){if(e.line.contains("\"restore\":"))return "restore";int m=e.line.indexOf("\"maint\":\"");if(m>=0)return "maint:"+e.line.substring(m+9,e.line.indexOf('"',m+9));
        int k=e.line.indexOf("\"key\":\"");return k<0?"":"key:"+e.line.substring(k+7,e.line.indexOf('"',k+7));}

    /** The value of a setting edit still waiting for the car (sent or not), or null: a whole number or true / false only. */
    public Object waiting(String key){
        for(Edit e:pending){if(!("key:"+key).equals(slotOf(e)))continue;int v=e.line.indexOf("\"v\":");if(v<0)return null;
            String t=e.line.substring(v+4,e.line.length()-1);if(t.equals("true")||t.equals("false"))return Boolean.valueOf(t);
            try{return Integer.valueOf(t);}catch(NumberFormatException x){return null;}}
        return null;
    }
    /** The car's values came (a {"maint"} line): the waiting edits may go now. */
    public void car(Map<String,Object> m){car=m;}
    /** The lines to send now: none before the car's values came, each waiting edit once per connection. */
    public List<String> due(){
        List<String> out=new ArrayList<String>();if(car==null)return out;
        for(Edit e:pending)if(!e.sent){e.sent=true;out.add(e.line);}
        return out;
    }
    /** The link went: the next connection pulls the car's values again and sends what still waits. How many had gone without
     *  the car's answer (owner 12-10: those are not shown as sent; 보내기 실패). */
    public int offline(){car=null;int cut=0;for(Edit e:pending){if(e.sent&&!e.waiting)cut++;e.sent=false;}return cut;}
    /** An {"ack":"edit"} line's values. */
    public void ack(Map<String,Object> a){
        Object o=a.get("id");if(!(o instanceof Number))return;int id=((Number)o).intValue();
        String state=String.valueOf(a.get("state")),why=a.get("why") instanceof String?(String)a.get("why"):"";
        for(Iterator<Edit> i=pending.iterator();i.hasNext();){Edit e=i.next();if(e.id!=id)continue;
            if(state.equals("waiting")){e.waiting=true;result(e.what+": 정차 시 적용");return;}
            i.remove();
            result(e.what+": "+(state.equals("saved")?"저장됨 · 폰 값":state.equals("applied")?"적용됨 · 폰 값"
                :state.equals("older")?"차 값 유지 · 차 수정이 최신":"거부 · "+why));
            return;}
    }
    private void result(String s){results.add(0,s);while(results.size()>8)results.remove(results.size()-1);}
    /** The car's record of an item, from its last {"maint"} line (null: none, or not received). */
    @SuppressWarnings("unchecked")
    public MaintItems.Rec carRec(MaintItems.Id it){
        if(car==null||!(car.get("items") instanceof Map))return null;Object o=((Map<String,Object>)car.get("items")).get(it.name().toLowerCase(Locale.US));
        if(!(o instanceof Map))return null;Map<String,Object> m=(Map<String,Object>)o;MaintItems.Rec r=new MaintItems.Rec();
        r.km=n(m.get("km"),-1);r.date=n(m.get("date"),0);r.everyKm=n(m.get("every_km"),-1);r.everyMo=n(m.get("every_mo"),-1);r.dot=n(m.get("dot"),0);return r;
    }
    public float odo(){Object o=car==null?null:car.get("odo");return o instanceof Number?((Number)o).floatValue():Float.NaN;}
    private static int n(Object o,int d){return o instanceof Number?((Number)o).intValue():d;}

    // ---- kept in the preferences ----
    public String save(){StringBuilder b=new StringBuilder();for(Edit e:pending)b.append(e.at).append('\t').append(e.what.replace('\t',' ')).append('\t').append(e.line).append('\n');
        b.append("#results");for(String r:results)b.append('\t').append(r.replace('\t',' '));return b.toString();}
    public void load(String s){
        pending.clear();results.clear();if(s==null)return;
        for(String l:s.split("\n")){
            if(l.startsWith("#results")){String[] p=l.split("\t");for(int i=1;i<p.length;i++)results.add(p[i]);continue;}
            String[] p=l.split("\t",3);if(p.length<3)continue;
            try{SettingsBackup.parseJson(p[2]);Edit e=new Edit();e.at=Long.parseLong(p[0]);e.what=p[1];e.line=p[2];
                Object id=SettingsBackup.parseJson(p[2]).get("id");e.id=id instanceof Number?((Number)id).intValue():0;nextId=Math.max(nextId,e.id+1);pending.add(e);}
            catch(RuntimeException x){/* a damaged line: dropped */}}
    }
}
