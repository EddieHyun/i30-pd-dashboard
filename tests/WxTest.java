package com.veloster.vehicle;

/** 날씨 · 노면 결빙 (Wx): the judgement table of weather_probe.md 2장, the hold against flicker, the outside-air sensor's
 *  settling, the wipers, the forecast line from the phone (parse, staleness, the far cell) and the car's cell line. */
public final class WxTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static final float NA=Float.NaN;
    public static void main(String[] args){
        com.veloster.i18n.UiText.configure("ko","ko");
        // ---- the table ----
        check(Wx.judge(5,5,0,true,false,false)==Wx.NONE,"5 °C and rain: nothing");
        check(Wx.judge(3,3,0,true,false,false)==Wx.CAUTION,"3 °C and wet: 결빙 주의 (owner: 3 °C)");
        check(Wx.judge(3.5f,3.5f,0,true,false,false)==Wx.NONE,"over 3 °C wet: nothing");
        check(Wx.judge(2,-0.5f,-5,true,false,false)==Wx.RISK,"a road under 0 °C and wet: 노면 결빙 위험");
        check(Wx.judge(-2,-2,-10,false,false,false)==Wx.COLD,"dry below zero: the icon only, no band");
        check(Wx.judge(1,-1,0,false,false,false)==Wx.FROST,"road under 0 °C, air near the dew point: 서리 주의");
        check(Wx.judge(1,-1,-5,false,false,false)==Wx.COLD,"dry air far from the dew point: no frost");
        check(Wx.judge(1,1,0,false,true,false)==Wx.RISK,"snowing at 1 °C: 위험");
        check(Wx.judge(8,8,0,false,false,true)==Wx.RISK,"freezing rain: 위험 whatever the air");
        check(Wx.judge(NA,NA,NA,true,false,false)==Wx.NONE,"nothing known: nothing");
        check(Wx.judge(0,NA,NA,true,false,false)==Wx.RISK,"no model surface: the air stands for the road");

        // ---- the car alone (no forecast): outside air and wipers ----
        Wx.fc=null;Wx.iceOn=true;Wx.State s=new Wx.State();long t=1_000_000,wall=1_800_000_000_000L;
        s.update(null,-1,0,0,wall,t,NA,NA,false);check(s.held==Wx.COLD&&Wx.level==Wx.COLD,"−1 °C dry, parked: cold only");
        s.update(null,-1,1,0,wall,t+1000,NA,NA,false);s.update(null,-1,1,0,wall,t+21_000,NA,NA,false);
        check(s.held==Wx.RISK&&Wx.band(t+21_000),"wipers 20 s below zero: 위험 and the band");
        check(!Wx.band(t+21_000+Wx.BAND_MS),"the band folds into the chip after a while");
        check(Wx.title.equals("노면 결빙 위험")&&Wx.detail.contains("와이퍼"),"the band says why: "+Wx.detail);
        s.update(null,5,0,60,wall,t+60_000,NA,NA,false);check(s.held==Wx.RISK,"warmer at once: held (no flicker)");
        s.update(null,5,0,60,wall,t+60_000+Wx.WET_MS+Wx.CLEAR_MS,NA,NA,false);check(s.held==Wx.NONE,"dry and 5 °C for long: off");

        // ---- the outside-air sensor: stopped it reads warm; the forecast's colder air counts until it settles ----
        int h0=1_800_000_000/3600*3600;
        String line="{\"cmd\":\"wx\",\"v\":1,\"at\":"+h0+",\"g\":\"37.6,127.0\",\"h0\":"+(h0-6*3600)+","
            +"\"t\":"+rep(7,10)+",\"a\":"+rep(7,-20)+",\"td\":"+rep(7,0)+",\"ts\":"+rep(7,10)+",\"p\":[0,0,0,2,5,0,0],\"s\":"+rep(7,0)+",\"c\":[3,3,3,61,61,3,3]}";
        Wx.Forecast f=Wx.parse(line);check(f!=null&&f.n==7&&f.t[0]==1f&&f.ts[0]==1f&&f.p[4]==.5f,"the phone's line parses (×10)");
        check(Wx.command(line).contains("true")&&Wx.fc!=null,"the car keeps it and says so");
        check(!f.off&&Wx.parse(line.replace("\"c\":","\"off\":1,\"c\":")).off,"오프라인 (P1): the phone's kept forecast says off");
        com.veloster.i18n.UiText.configure("ko","en");check(Wx.ago(3*3600_000L+5).equals("3시간 전")&&Wx.ago(5*60_000L).equals("5분 전")&&Wx.ago(3*86400_000L).equals("3일 전"),"ago: "+Wx.ago(3*3600_000L));
        check(Wx.parse("{\"cmd\":\"wx\",\"at\":1,\"h0\":5,\"t\":[1],\"c\":[1]}")==null,"an hour not on the hour: refused");
        check(Wx.parse("{\"cmd\":\"wx\",\"at\":1,\"h0\":3600,\"t\":[1,2],\"c\":[1]}")==null,"arrays of other lengths: refused");
        check(Wx.parse("{broken")==null,"a broken line: refused");
        long now=(long)h0*1000;s=new Wx.State();
        s.update(f,9,0,0,now,t,37.62,127.01,false);
        check(s.held==Wx.CAUTION,"parked at 9 °C on the car, 1 °C forecast and rain 0.7 mm in 6 h: the colder one, 결빙 주의 ("+s.held+")");
        check(Wx.kind==Wx.K_CLOUDY&&Wx.temp.equals("9°"),"the chip shows the car's own number and the forecast's icon");
        check(Wx.detail.endsWith("Open-Meteo.com"),"the source beside the forecast (CC BY): "+Wx.detail);
        s=new Wx.State();
        for(long k=0;k<=130_000;k+=10_000)s.update(f,9,0,50,now,t+k,37.62,127.01,false);
        check(s.settled&&s.held==Wx.CAUTION,"driven 2 min: the car's 9 °C is believed, the warning held a while");
        for(long k=140_000;k<=140_000+Wx.CLEAR_MS;k+=10_000)s.update(f,9,0,50,now,t+k,37.62,127.01,false);
        check(s.held==Wx.NONE,"then off");
        s=new Wx.State();s.update(f,9,0,0,now,t,38.2,127.0,false);
        check(s.held==Wx.NONE&&Wx.kind==Wx.K_NONE,"60 km from the forecast's cell: the car alone");
        s=new Wx.State();s.update(f,9,0,0,now+13*3600_000L,t,37.6,127.0,false);
        check(Wx.kind==Wx.K_NONE,"a forecast 13 h old: left out");
        String fr=line.replace("[3,3,3,61,61,3,3]","[3,3,3,3,3,3,66]");
        s=new Wx.State();s.update(Wx.parse(fr),9,0,0,now,t,NA,NA,false);check(s.held==Wx.RISK,"freezing rain at the hour: 위험");

        // ---- the car's cell for the phone ----
        check(Wx.locLine(Wx.cell(37.5651),Wx.cell(126.9895)).equals("{\"loc\":1,\"g\":\"37.6,127.0\"}"),"0.1° cell: "+Wx.locLine(Wx.cell(37.5651),Wx.cell(126.9895)));
        check(Wx.locLine(Wx.cell(-0.04),Wx.cell(-73.96)).equals("{\"loc\":1,\"g\":\"0.0,-74.0\"}"),"signs");
        check(Wx.locLine(-5,10).equals("{\"loc\":1,\"g\":\"-0.5,1.0\"}"),"just under zero keeps its sign");
        System.out.println("PASS: Wx (결빙 판단·보류·센서 안정·예보 줄·위치 칸)");
    }
    private static String rep(int n,int v){StringBuilder b=new StringBuilder("[");for(int i=0;i<n;i++)b.append(i>0?",":"").append(v);return b.append(']').toString();}
}
