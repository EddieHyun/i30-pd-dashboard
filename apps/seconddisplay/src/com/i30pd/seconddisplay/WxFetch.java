package com.i30pd.seconddisplay;

import java.util.List;
import java.util.Map;

/** 날씨 (owner 12-10, i30pd_port/logs/2026-12-10/weather_probe.md): the Open-Meteo forecast (no key; non-commercial use, CC BY
 *  4.0: "Open-Meteo.com" beside it) for the 0.1° cell the car sends ({"loc"}), and the one line the car gets from it
 *  ({"cmd":"wx"}, ~600 B, Wx.parse). The phone judges nothing: the head unit does, with its own outside air and wipers.
 *  Plain Java: host-tested (WxFetchTest); WxJob does the network and the file. */
final class WxFetch {
    private WxFetch(){}
    static final String API="https://api.open-meteo.com/v1/forecast?";
    /** A new forecast at most once an hour per cell (the models change hourly); a kept one goes to the car until KEEP_MS old. */
    static final long EVERY_MS=3600_000L,KEEP_MS=12*3600_000L;
    /** Hours the car gets: 6 before now (the rain that wet the road) and 18 after (a long drive needs nothing new). */
    static final int PAST=6,AHEAD=18;
    /** "37.6,127.0" → {37.6, 127.0}; null for anything else (one decimal, in range). */
    static double[] cell(String g){
        if(g==null||!g.matches("-?\\d{1,2}\\.\\d,-?\\d{1,3}\\.\\d"))return null;
        String[] p=g.split(",");double la=Double.parseDouble(p[0]),lo=Double.parseDouble(p[1]);
        return Math.abs(la)<=90&&Math.abs(lo)<=180?new double[]{la,lo}:null;
    }
    /** The request: the past 6 h and the next 48 (an evening's fetch covers the next morning), unix times in UTC. */
    static String url(String g){
        return API+"latitude="+g.substring(0,g.indexOf(','))+"&longitude="+g.substring(g.indexOf(',')+1)
            +"&hourly=temperature_2m,apparent_temperature,dew_point_2m,precipitation,snowfall,weather_code,surface_temperature"
            +"&past_hours=6&forecast_hours=48&timeformat=unixtime&timezone=GMT";
    }
    /** A fetch is due: a cell known and no forecast for it, or the kept one an hour old. */
    static boolean due(String cell,String gotCell,long gotAt,long now){return cell!=null&&(!cell.equals(gotCell)||now-gotAt>=EVERY_MS||now<gotAt);}
    /** Kept long enough to go to the car. */
    static boolean fresh(long gotAt,long now){return gotAt>0&&now>=gotAt-60000&&now-gotAt<KEEP_MS;}
    /** The car's line from Open-Meteo's answer (json) for cell g, fetched at fetchedSec, cut to the hours around nowSec; null
     *  when the answer has none of them. Values ×10 as integers, null for a value the model lacks. */
    @SuppressWarnings("unchecked")
    static String carLine(String json,String g,long fetchedSec,long nowSec){
        try{Map<String,Object> m=com.veloster.vehicle.SettingsBackup.parseJson(json);Object h=m.get("hourly");if(!(h instanceof Map))return null;
            Map<String,Object> hr=(Map<String,Object>)h;Object to=hr.get("time");if(!(to instanceof List))return null;List<Object> time=(List<Object>)to;
            long from=nowSec/3600*3600-PAST*3600L;int i0=-1;
            for(int i=0;i<time.size();i++){Object t=time.get(i);if(t instanceof Number&&((Number)t).longValue()>=from){i0=i;break;}}
            if(i0<0)return null;int n=Math.min(PAST+AHEAD+1,time.size()-i0);long h0=((Number)time.get(i0)).longValue();
            if(h0%3600!=0||h0>nowSec)return null;   // the window must hold now
            StringBuilder b=new StringBuilder(700).append("{\"cmd\":\"wx\",\"v\":1,\"at\":").append(fetchedSec).append(",\"g\":\"").append(g).append("\",\"h0\":").append(h0);
            arr(b,"t",hr.get("temperature_2m"),i0,n,10);arr(b,"a",hr.get("apparent_temperature"),i0,n,10);arr(b,"td",hr.get("dew_point_2m"),i0,n,10);
            arr(b,"ts",hr.get("surface_temperature"),i0,n,10);arr(b,"p",hr.get("precipitation"),i0,n,10);arr(b,"s",hr.get("snowfall"),i0,n,10);
            arr(b,"c",hr.get("weather_code"),i0,n,1);
            return b.append('}').toString();}
        catch(RuntimeException e){return null;}   // not the answer we know: nothing for the car
    }
    private static void arr(StringBuilder b,String k,Object o,int i0,int n,int scale){
        b.append(",\"").append(k).append("\":[");List<?> l=o instanceof List?(List<?>)o:null;
        for(int i=0;i<n;i++){if(i>0)b.append(',');Object v=l!=null&&i0+i<l.size()?l.get(i0+i):null;
            if(v instanceof Number)b.append(Math.round(((Number)v).doubleValue()*scale));else b.append("null");}
        b.append(']');
    }
}
