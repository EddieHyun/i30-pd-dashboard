package com.i30pd.seconddisplay;

import com.veloster.vehicle.MaintItems;
import com.veloster.vehicle.SettingsBackup;
import java.util.Locale;
import java.util.Map;

/** 마지막 차 상태: the last values the connected car sent, kept for when it is away: odometer, fuel and range, the four tyre
 *  pressures, the battery, the DCT clutch life, the 정비 item due first (the car's own records, Edits), and when each came. Each value keeps its
 *  own last one (a line without the tyres does not wipe them). Saved as one JSON line (prefs "last_car"). Plain Java:
 *  host-tested. */
public final class LastCar {
    public static final String[] KEYS={"주행거리","연료 잔량","주행가능거리","앞 왼쪽 공기압","앞 오른쪽 공기압","뒤 왼쪽 공기압","뒤 오른쪽 공기압","배터리 전압",
        com.veloster.vehicle.Telemetry.LABELS[com.veloster.vehicle.Telemetry.DCT_LIFE_ODD],com.veloster.vehicle.Telemetry.LABELS[com.veloster.vehicle.Telemetry.DCT_LIFE_EVEN]};
    public static final int ODO=0,FUEL=1,RANGE=2,FL=3,FR=4,RL=5,RR=6,BAT=7,LIFE_ODD=8,LIFE_EVEN=9;
    /** Older than this: the card shows it greyed. */
    public static final long OLD_MS=24*3600000L;
    public final double[] v={Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN};
    /** When the last value came (wall ms, 0: never). */
    public long at;
    /** The 정비 item due first: its name and the odometer it is due at (NaN: none known). */
    public String maint="";public double maintDue=Double.NaN;

    /** One state line; true when it held any of the kept values. */
    public synchronized boolean feed(Map<String,Double> m,long wall){
        boolean any=false;
        for(int i=0;i<KEYS.length;i++){Double d=m.get(KEYS[i]);if(d==null||d.isNaN()||d.isInfinite()||i==ODO&&d<=0)continue;v[i]=d;any=true;}
        if(any)at=wall;
        return any;
    }
    /** The car's 정비 records ({"maint"} line, Edits.car): the item with the fewest km left, as the dashboard counts it. */
    public synchronized void maint(Edits e,com.veloster.vehicle.VehicleProfile prof,int today){
        double odo=!Float.isNaN(e.odo())?e.odo():v[ODO];if(Double.isNaN(odo)||e.car==null)return;
        String best="";double due=Double.NaN;
        for(MaintItems.Id it:MaintItems.shown(prof)){MaintItems.Rec r=e.carRec(it);if(r==null)continue;
            MaintItems.Left l=MaintItems.left(it,r,false,(float)odo,today,0);
            if(Float.isNaN(l.km))continue;
            if(Double.isNaN(due)||odo+l.km<due){due=odo+l.km;best=MaintItems.label(it);}}
        maint=best;maintDue=due;
    }
    /** km left to the first 정비 item (negative: past it), NaN unknown. */
    public synchronized double maintLeft(){return Double.isNaN(maintDue)||Double.isNaN(v[ODO])?Double.NaN:maintDue-v[ODO];}
    public synchronized boolean any(){return at>0;}
    public synchronized boolean old(long wall){return at>0&&wall-at>OLD_MS;}

    /** "방금", "12분 전", "3시간 전", "2일 전". */
    public static String ago(long ms){
        long m=Math.max(0,ms)/60000;
        if(m<1)return com.veloster.i18n.UiText.t("방금");
        return m<60?m+com.veloster.i18n.UiText.t("분 전"):m<48*60?m/60+com.veloster.i18n.UiText.t("시간 전"):m/1440+com.veloster.i18n.UiText.t("일 전");
    }

    /** The saved name of value i. The clutch life's is new since 12-22: v8 / v9 may hold candidate E's (12-10). */
    private static String name(int i){return (i<LIFE_ODD?"v":"life")+i;}
    public synchronized String save(){
        StringBuilder b=new StringBuilder("{\"at\":").append(at);
        for(int i=0;i<KEYS.length;i++)b.append(",\"").append(name(i)).append("\":").append(Double.isNaN(v[i])?"null":String.format(Locale.US,"%.3f",v[i]));
        b.append(",\"maint\":\"").append(maint.replace("\\","").replace("\"","")).append("\",\"due\":").append(Double.isNaN(maintDue)?"null":String.format(Locale.US,"%.1f",maintDue));
        return b.append('}').toString();
    }
    public static LastCar load(String s){
        LastCar c=new LastCar();if(s==null)return c;
        try{Map<String,Object> m=SettingsBackup.parseJson(s);
            c.at=m.get("at") instanceof Number?((Number)m.get("at")).longValue():0;
            for(int i=0;i<KEYS.length;i++){Object o=m.get(name(i));if(o instanceof Number)c.v[i]=((Number)o).doubleValue();}
            if(m.get("maint") instanceof String)c.maint=(String)m.get("maint");
            if(m.get("due") instanceof Number)c.maintDue=((Number)m.get("due")).doubleValue();}
        catch(RuntimeException e){return new LastCar();}
        return c;
    }
}
