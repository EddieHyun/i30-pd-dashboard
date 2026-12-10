package com.i30pd.seconddisplay;

/** 날씨 on the phone (WxFetch): the car's cell, the request, when to fetch, and the car's line cut from Open-Meteo's answer
 *  (the head unit takes it: Wx.command). */
public final class WxFetchTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        check(WxFetch.cell("37.6,127.0")!=null&&WxFetch.cell("-0.5,-74.0")!=null,"cells");
        check(WxFetch.cell("37.61,127.0")==null&&WxFetch.cell("37.6")==null&&WxFetch.cell("91.0,1.0")==null&&WxFetch.cell(null)==null,"no finer than 0.1°, nothing else");
        String u=WxFetch.url("37.6,127.0");
        check(u.startsWith("https://api.open-meteo.com/v1/forecast?latitude=37.6&longitude=127.0&")&&u.contains("past_hours=6")&&u.contains("forecast_hours=48")&&!u.contains("apikey"),"the request: "+u);
        long H=3600_000L;
        check(WxFetch.due("37.6,127.0",null,0,10*H)&&WxFetch.due("37.6,127.0","37.5,127.0",9*H,10*H),"a new cell: due");
        check(!WxFetch.due("37.6,127.0","37.6,127.0",9*H+1,10*H)&&WxFetch.due("37.6,127.0","37.6,127.0",9*H,10*H),"the same cell: hourly");
        check(!WxFetch.due(null,null,0,10*H),"no cell from the car yet: nothing asked");
        check(WxFetch.fresh(10*H,21*H)&&!WxFetch.fresh(10*H,22*H)&&!WxFetch.fresh(0,H),"kept 12 h");

        // an answer: 54 hours from 6 h before now, the third hour without a surface temperature
        long now=1_800_000_000L,h=now/3600*3600-6*3600;StringBuilder t=new StringBuilder(),v=new StringBuilder(),c=new StringBuilder(),ts=new StringBuilder();
        for(int i=0;i<54;i++){String s=i>0?",":"";t.append(s).append(h+i*3600L);v.append(s).append(i%5==0?"-1.25":"2.0");c.append(s).append(i==6?71:3);ts.append(s).append(i==2?"null":"0.5");}
        String json="{\"latitude\":37.6,\"hourly_units\":{\"time\":\"unixtime\"},\"hourly\":{\"time\":["+t+"],\"temperature_2m\":["+v+"],\"apparent_temperature\":["+v+"],"
            +"\"dew_point_2m\":["+v+"],\"precipitation\":["+v.toString().replace("-1.25","0.40")+"],\"snowfall\":["+v.toString().replace("-1.25","0.00")+"],"
            +"\"weather_code\":["+c+"],\"surface_temperature\":["+ts+"]}}";
        String line=WxFetch.carLine(json,"37.6,127.0",now-600,now);
        check(line!=null&&line.startsWith("{\"cmd\":\"wx\",\"v\":1,\"at\":"+(now-600)+",\"g\":\"37.6,127.0\",\"h0\":"+h+","),"the head: "+line);
        check(line.contains("\"t\":[-12,20,20,20,20,-12,20,")&&line.contains("\"ts\":[5,5,null,5")&&line.contains("\"p\":[4,20"),"×10 integers, null kept: "+line);
        check(line.contains("\"c\":[3,3,3,3,3,3,71,3"),"codes as they are");
        check(line.split("\\],")[0].split(",").length>20&&line.length()<990,"25 hours in one Bluetooth frame: "+line.length()+" B");
        int n=line.substring(line.indexOf("\"c\":[")).split(",").length;check(n==25,"25 hours: "+n);
        check(com.veloster.vehicle.Wx.command(line).contains("true"),"the head unit takes it");
        check(WxFetch.carLine(json,"37.6,127.0",now,now+60*3600)==null,"past the answer's hours: nothing");
        check(WxFetch.carLine("{\"error\":true}","37.6,127.0",now,now)==null&&WxFetch.carLine("<html>","37.6,127.0",now,now)==null,"not an answer: nothing");
        System.out.println("PASS: WxFetch (칸·요청·주기·차 줄 "+line.length()+" B)");
    }
}
