package com.veloster.vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 세컨드 디스플레이 편집 (protocol 5): 정비 기록 and the synced screen settings (CarOutlet.SYNC) edited on the phone, even while
 * away from the car, sent here as {"cmd":"edit","id":n,"at":ms,...} lines.
 * <ul>
 * <li>Checked like manual entry: a record km above the odometer, a DOT week that is not one, a date to come, an unknown item
 *  or setting, a value of the wrong type are refused, with the reason.</li>
 * <li>The later edit wins, per item: an edit made before the car's own last change of that item is answered with the car's
 *  value ("older").</li>
 * <li>Records merge: fields the phone left empty keep the car's, so nothing is ever deleted. They save at once.</li>
 * <li>Settings change how the screen looks: they wait for 0 km/h, then go in together (Car.apply).</li>
 * </ul>
 * Replies {"ack":"edit","id":n,"state":"saved"|"applied"|"waiting"|"older"|"refused","what":"..","why":".."} go back through
 * CarOutlet.reply. The car's side of the conversation: {"maint":1,...} (line()), its records, the odometer and when each item
 * and setting last changed, sent before any edit is taken. Main thread only (VehicleDash.editsOut). No Android: host-tested.
 */
public final class RemoteEdits {
    private RemoteEdits(){}
    public static final int MAINT=1;
    /** What the edits need from the head unit. */
    public interface Car {
        float speed();float odo();int today();long now();
        MaintItems.Store store();
        /** The setting's value now (null: never set, the default). */
        Object pref(String key);
        /** When the setting last changed on the car, wall ms (0: not known, older than any edit). */
        long prefAt(String key);
        /** The waiting settings, together, with the time each was edited; then the dashboard shows them (it restarts). */
        void apply(Map<String,Object> values,Map<String,Long> at);
        /** One line on the dashboard: what came from the phone. */
        void notice(String text);
    }
    /** Settings the phone may not set: what the car learned (the speed calibration's numbers) and the language (another file). */
    static boolean editable(String k){return CarOutlet.synced(k)&&!k.equals("speed_cal_ratio")&&!k.equals("speed_cal_samples")&&!k.equals("language");}

    private static final Map<String,Object> waiting=new TreeMap<String,Object>();
    private static final Map<String,Long> waitingAt=new TreeMap<String,Long>();
    private static final Map<String,Integer> waitingId=new TreeMap<String,Integer>();

    /** One edit line; the reply line. */
    public static String edit(String line,Car car){
        Map<String,Object> m;
        try{m=SettingsBackup.parseJson(line);}catch(IllegalArgumentException e){return ack(-1,"refused","","JSON 아님");}
        int id=i(m.get("id"),-1);long at=m.get("at") instanceof Number?((Number)m.get("at")).longValue():0;
        if(m.get("maint") instanceof String)return maint(id,at,(String)m.get("maint"),m,car);
        if(m.get("key") instanceof String)return setting(id,at,(String)m.get("key"),m.get("v"),car);
        return ack(id,"refused","","무엇을 바꿀지 없음");
    }
    /** At 0 km/h the waiting settings go in; the replies for them (empty while moving or when none wait). */
    public static List<String> tick(Car car){
        List<String> out=new ArrayList<String>();
        if(waiting.isEmpty()||!parked(car.speed()))return out;
        Map<String,Object> v=new TreeMap<String,Object>(waiting);Map<String,Long> a=new TreeMap<String,Long>(waitingAt);
        for(Map.Entry<String,Integer> e:waitingId.entrySet())out.add(ack(e.getValue(),"applied",e.getKey(),""));
        waiting.clear();waitingAt.clear();waitingId.clear();
        car.notice("폰에서 받은 설정 적용: "+join(v.keySet()));
        car.apply(v,a);
        return out;
    }
    public static boolean pending(){return !waiting.isEmpty();}
    static boolean parked(float kmh){return Float.isNaN(kmh)||kmh<1;}   // as 정비's manual entry (MaintDialogs.parked)

    // ---- 정비 ----
    private static String maint(int id,long at,String item,Map<String,Object> m,Car car){
        MaintItems.Id it=null;for(MaintItems.Id x:MaintItems.Id.values())if(x.name().toLowerCase(Locale.US).equals(item))it=x;
        if(it==null)return ack(id,"refused",item,"모르는 정비 항목");
        String what=MaintItems.label(it);
        MaintItems.Store st=car.store();MaintItems.Rec cur=MaintItems.load(st,it);long carAt=maintAt(st,it);
        if(carAt>at)return ack(id,"older",what,"차에서 더 나중에 고침");
        int km=i(m.get("km"),-1),date=i(m.get("date"),0),ek=i(m.get("every_km"),-1),em=i(m.get("every_mo"),-1),dot=i(m.get("dot"),0),today=car.today();
        if(km<-1||ek<-1||em<-1||dot<0||date<0)return ack(id,"refused",what,"음수 값");
        if(MaintItems.kmAhead(km,car.odo()))return ack(id,"refused",what,String.format(Locale.US,"%,d km가 계기판 %,d km보다 큼",km,Math.round(car.odo())));
        if(date>0&&(MaintItems.parseDate(String.valueOf(date))!=date))return ack(id,"refused",what,"날짜가 맞지 않음");
        if(date>today&&it!=MaintItems.Id.INSPECTION)return ack(id,"refused",what,"아직 오지 않은 날짜");   // 정기검사 is a due date
        if(dot>0&&MaintItems.dotAgeMonths(dot,today)<0)return ack(id,"refused",what,"DOT 번호가 맞지 않음 (주·연 4자리)");
        if(ek>500000||em>240)return ack(id,"refused",what,"주기가 너무 김");
        MaintItems.Rec r=new MaintItems.Rec();   // merge: what the phone left empty keeps the car's
        r.km=km>=0?km:cur.km;r.date=date>0?date:cur.date;r.everyKm=ek>=0?ek:cur.everyKm;r.everyMo=em>=0?em:cur.everyMo;r.dot=dot>0?dot:cur.dot;
        MaintItems.save(st,it,r);st.put(atKey(it),String.valueOf(at));
        car.notice("폰에서 받은 정비 기록: "+what);
        return ack(id,"saved",what,"");
    }
    static String atKey(MaintItems.Id it){return "maint_"+it.name().toLowerCase(Locale.US)+"_at";}
    static long maintAt(MaintItems.Store st,MaintItems.Id it){try{String s=st.get(atKey(it));return s==null||s.isEmpty()?0:Long.parseLong(s);}catch(NumberFormatException e){return 0;}}

    // ---- 설정 ----
    private static String setting(int id,long at,String k,Object v,Car car){
        if(!editable(k))return ack(id,"refused",k,"폰에서 바꿀 수 없는 설정");
        if(car.prefAt(k)>at)return ack(id,"older",k,"차에서 더 나중에 고침");
        Object cur=car.pref(k),val=v;
        if(cur instanceof Float&&(v instanceof Integer||v instanceof Long))val=((Number)v).floatValue();
        if(val==null||!(val instanceof Integer||val instanceof Float||val instanceof Boolean||val instanceof String)||cur!=null&&cur.getClass()!=val.getClass())
            return ack(id,"refused",k,"값의 형식이 다름");
        if(k.equals("theme")&&!known(Theme.IDS,(String)val))return ack(id,"refused",k,"모르는 테마");
        if(val instanceof Integer&&((Integer)val<-1||(Integer)val>20000))return ack(id,"refused",k,"범위 밖");
        waiting.put(k,val);waitingAt.put(k,at);waitingId.put(k,id);
        return parked(car.speed())?null:ack(id,"waiting",k,"정차하면 적용");   // null: tick() applies it this same moment
    }
    private static boolean known(String[] ids,String s){for(String x:ids)if(x.equals(s))return true;return false;}

    /** The car's records and change times for the phone (before it sends anything). */
    public static String line(Car car,String[] keys){
        StringBuilder b=new StringBuilder("{\"maint\":").append(MAINT);
        float o=car.odo();if(!Float.isNaN(o)&&o>0)b.append(",\"odo\":").append(Math.round(o));
        b.append(",\"today\":").append(car.today()).append(",\"items\":{");
        MaintItems.Store st=car.store();String sep="";
        for(MaintItems.Id it:MaintItems.Id.values()){MaintItems.Rec r=MaintItems.load(st,it);long a=maintAt(st,it);if(!r.any()&&r.dot<=0&&r.everyKm<0&&r.everyMo<0&&a==0)continue;
            b.append(sep).append('"').append(it.name().toLowerCase(Locale.US)).append("\":{\"km\":").append(r.km).append(",\"date\":").append(r.date)
                .append(",\"every_km\":").append(r.everyKm).append(",\"every_mo\":").append(r.everyMo).append(",\"dot\":").append(r.dot).append(",\"at\":").append(a).append('}');sep=",";}
        b.append("},\"at\":{");sep="";
        for(String k:keys){long a=car.prefAt(k);if(a<=0)continue;b.append(sep).append('"').append(k).append("\":").append(a);sep=",";}
        return b.append("}}").toString();
    }

    static String ack(int id,String state,String what,String why){
        return "{\"ack\":\"edit\",\"id\":"+id+",\"state\":\""+state+"\",\"what\":\""+esc(what)+"\""+(why.isEmpty()?"":",\"why\":\""+esc(why)+"\"")+"}";}
    private static String esc(String s){return s.replace("\\","\\\\").replace("\"","\\\"");}
    private static int i(Object o,int d){return o instanceof Integer?(Integer)o:o instanceof Long?(int)(long)(Long)o:d;}
    private static String join(java.util.Collection<String> c){StringBuilder b=new StringBuilder();for(String s:c)b.append(b.length()>0?", ":"").append(s);return b.toString();}
}
