package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import java.util.List;
import java.util.Map;

/**
 * 날씨 · 노면 결빙 (owner 12-10, i30pd_port/logs/2026-12-10/weather_probe.md). The phone (i30 보조화면) fetches the Open-Meteo
 * forecast for the 0.1° cell the car's GPS is in (CarOutlet's {"loc"} line) and sends it here as one {"cmd":"wx"} line when it
 * changes; the head unit judges: its own outside air and wipers first, the forecast adds the rain of the last hours, the dew
 * point, the model's road-surface temperature and freezing rain. Without a phone it still judges from the car alone.
 * tick() runs on the main thread (VehicleDash.engineMain, at most once a second); the screens read the volatile results only
 * (no work, no allocation in a frame). No Android: host-tested (WxTest).
 */
public final class Wx {
    private Wx(){}
    // ---- levels (IceRisk) ------------------------------------------------------------------------------------------------
    /** COLD: ❄ beside the temperature only (dry cold, no band: it would stay on all winter); FROST and CAUTION amber; RISK red. */
    public static final int NONE=0,COLD=1,FROST=2,CAUTION=3,RISK=4;
    /** 결빙 주의 at or under this air temperature with a wet road (owner 12-10: 3 °C); snow on the road at or under SNOW_C. */
    public static final float CAUTION_C=3,SNOW_C=1;
    /** A forecast older than this, or for a cell farther than FAR_KM from the car, is left out (the car alone judges). */
    static final long STALE_S=12*3600;static final double FAR_KM=30;
    /** Off: the conditions false for CLEAR_MS and the air a degree over the level's threshold (no flicker at the line). */
    static final long CLEAR_MS=600000,SETTLE_MS=120000,UNSETTLE_MS=300000,WIPE_MS=20000,WET_MS=1800000,BAND_MS=8000;

    /** The judgement (weather_probe.md 2장). T: the air (°C, NaN unknown); road: the lower of T and the model's surface;
     *  td: dew point; wet: wipers or rain / snow in the last 6 h or now; snowNow: snowing; freezing: freezing rain or drizzle. */
    static int judge(float T,float road,float td,boolean wet,boolean snowNow,boolean freezing){
        if(freezing)return RISK;
        if(Float.isNaN(T))return NONE;
        if(Float.isNaN(road))road=T;
        if(road<=0&&wet||T<=SNOW_C&&snowNow)return RISK;
        if(T<=CAUTION_C&&wet)return CAUTION;
        if(road<=0&&!Float.isNaN(td)&&T-td<=2)return FROST;
        return T<=CAUTION_C?COLD:NONE;
    }

    // ---- the forecast from the phone -------------------------------------------------------------------------------------
    /** One {"cmd":"wx"} line: hourly values from h0 (epoch s), ×10 integers (null = unknown), WMO codes in c. */
    static final class Forecast {
        long at,h0;double lat=Double.NaN,lon=Double.NaN;int n;boolean off;   // off: the phone had no internet when it sent this (P1)
        float[] t,a,td,ts,p,s;int[] c;
    }
    static volatile Forecast fc;
    /** {"cmd":"wx",..} (CarOutlet's reader thread): kept for tick(); the answer for the phone. */
    public static String command(String line){
        Forecast f=parse(line);if(f!=null)fc=f;
        return "{\"ack\":\"wx\",\"ok\":"+(f!=null)+"}";
    }
    static Forecast parse(String line){
        try{Map<String,Object> m=SettingsBackup.parseJson(line);Forecast f=new Forecast();
            f.at=num(m.get("at"));f.h0=num(m.get("h0"));f.off=num(m.get("off"))==1;if(f.at<=0||f.h0<=0||f.h0%3600!=0)return null;
            Object g=m.get("g");if(g instanceof String){String[] ll=((String)g).split(",");if(ll.length==2){f.lat=Double.parseDouble(ll[0]);f.lon=Double.parseDouble(ll[1]);}}
            f.t=arr(m.get("t"),-600,600);f.a=arr(m.get("a"),-800,700);f.td=arr(m.get("td"),-700,500);f.ts=arr(m.get("ts"),-700,900);
            f.p=arr(m.get("p"),0,5000);f.s=arr(m.get("s"),0,5000);
            Object co=m.get("c");if(!(co instanceof List))return null;List<?> cl=(List<?>)co;
            f.n=f.t==null?0:f.t.length;if(f.n<1||f.n>72||cl.size()!=f.n)return null;
            for(float[] x:new float[][]{f.a,f.td,f.ts,f.p,f.s})if(x!=null&&x.length!=f.n)return null;
            f.c=new int[f.n];for(int i=0;i<f.n;i++){Object o=cl.get(i);f.c[i]=o instanceof Number?((Number)o).intValue():-1;}
            return f;}
        catch(RuntimeException e){return null;}   // a broken line: refused, the last forecast stays
    }
    private static long num(Object o){return o instanceof Number?((Number)o).longValue():0;}
    private static float[] arr(Object o,int lo,int hi){
        if(!(o instanceof List))return null;List<?> l=(List<?>)o;float[] r=new float[l.size()];
        for(int i=0;i<r.length;i++){Object x=l.get(i);float v=x instanceof Number?((Number)x).floatValue():Float.NaN;r[i]=v>=lo&&v<=hi?v/10f:Float.NaN;}
        return r;
    }
    private static float at(float[] v,double x){
        if(v==null)return Float.NaN;int i=(int)Math.floor(x);if(i<0||i>=v.length)return Float.NaN;
        if(i==v.length-1)return v[i];float f=(float)(x-i),a=v[i],b=v[i+1];
        return Float.isNaN(b)?a:Float.isNaN(a)?b:a+(b-a)*f;
    }
    /** Rain (or snow) of the hours ending in (now-6 h, now+1 h]: the last six hours and the one under way. */
    private static float sum6(float[] v,double x){
        if(v==null)return 0;float r=0;for(int i=(int)Math.floor(x-6)+1;i<=(int)Math.floor(x)+1;i++)if(i>=0&&i<v.length&&!Float.isNaN(v[i]))r+=v[i];return r;}
    static boolean rainy(int c){return c>=51&&c<=67||c>=80&&c<=82;}
    static boolean snowy(int c){return c>=71&&c<=77||c==85||c==86;}
    static boolean freezing(int c){return c==56||c==57||c==66||c==67;}
    /** Kilometres between two points (equirectangular: fine at 30 km). */
    static double km(double la1,double lo1,double la2,double lo2){
        double x=Math.toRadians(lo2-lo1)*Math.cos(Math.toRadians((la1+la2)/2)),y=Math.toRadians(la2-la1);return Math.sqrt(x*x+y*y)*6371;}

    // ---- the car's side: the hold, the settling of the outside-air sensor, the wipers --------------------------------------
    /** What the screens draw (set by tick, read every frame). kind: the icon; version: bumps on any change (header key). */
    public static final int K_NONE=0,K_CLEAR=1,K_CLOUDY=2,K_RAIN=3,K_SNOW=4,K_FREEZE=5;
    public static volatile int level,kind,version;public static volatile boolean night;
    /** The chip's number ("3°", "-1°", "" unknown), the band's two lines, the floating cells' texts. */
    public static volatile String temp="",tempNum="—",title="",detail="",name="날씨";
    /** Until when (tick's clock, ms) the band shows: a new RISK, or a tap on the chip. */
    public static volatile long bandUntil;
    /** 설정 → 화면 옵션: 상단 바 날씨, 결빙 경고 (both on by default, owner 12-10). */
    public static volatile boolean headerOn=true,iceOn=true;

    static final State S=new State();
    /** Main thread (engineMain), every engine state: the judging at most once a second. wall: epoch ms, now: the engine's clock. */
    public static void tick(Telemetry.Sample[] q,long wall,long now){
        if(S.last!=0&&now-S.last<1000&&now>=S.last)return;S.last=now;
        java.util.Calendar cal=java.util.Calendar.getInstance();cal.setTimeInMillis(wall);
        boolean nightNow=DayPhase.of(cal.get(java.util.Calendar.MONTH)+1,cal.get(java.util.Calendar.HOUR_OF_DAY)*60+cal.get(java.util.Calendar.MINUTE))==DayPhase.NIGHT;
        float amb=val(q,Telemetry.AMBIENT),wip=val(q,Telemetry.WIPER),kmh=val(q,7);
        boolean gps=GpsFix.any();S.update(fc,amb,wip,kmh,wall,now,gps?GpsFix.lat:Double.NaN,gps?GpsFix.lon:Double.NaN,nightNow);
    }
    /** A tap on the weather chip: the band with the details for a while. */
    public static void showBand(long now){bandUntil=now+BAND_MS;version++;}
    /** The band shows now (header on or the warning; both off: never). */
    public static boolean band(long now){return now<bandUntil&&!title.isEmpty();}
    private static float val(Telemetry.Sample[] q,int i){Telemetry.Sample s=q==null||i>=q.length?null:q[i];return s!=null&&s.valid?s.value:Float.NaN;}

    static final class State {
        long last,fastSince=-1,slowSince=-1,wipeSince=-1,wetUntil,clearSince=-1;boolean settled;int held;
        /** Inputs to the texts, so they are built only when one changes. */
        private int key=Integer.MIN_VALUE;
        void update(Forecast f,float amb,float wiper,float kmh,long wall,long now,double lat,double lon,boolean nightNow){
            // the outside-air sensor sits behind the bumper: stopped, slow or just started it reads the engine's and the road's heat
            if(!Float.isNaN(kmh)&&kmh>=20){slowSince=-1;if(fastSince<0||now<fastSince)fastSince=now;if(now-fastSince>=SETTLE_MS)settled=true;}
            else{fastSince=-1;if(slowSince<0||now<slowSince)slowSince=now;if(now-slowSince>=UNSETTLE_MS)settled=false;}
            if(!Float.isNaN(wiper)&&wiper>0){if(wipeSince<0||now<wipeSince)wipeSince=now;if(now-wipeSince>=WIPE_MS)wetUntil=now+WET_MS;}else wipeSince=-1;
            boolean wiped=now<wetUntil;
            double sec=wall/1000.0;boolean fresh=f!=null&&sec-f.at<=STALE_S&&sec>=f.at-3600
                &&(Double.isNaN(lat)||Double.isNaN(f.lat)||km(lat,lon,f.lat,f.lon)<=FAR_KM);
            double x=fresh?(sec-f.h0)/3600.0:-1;if(fresh&&(x<0||x>f.n-1))fresh=false;
            float tf=fresh?at(f.t,x):Float.NaN,td=fresh?at(f.td,x):Float.NaN,ts=fresh?at(f.ts,x):Float.NaN,feel=fresh?at(f.a,x):Float.NaN;
            float p6=fresh?sum6(f.p,x):0,s6=fresh?sum6(f.s,x):0;
            int i=fresh?(int)Math.floor(x+.5):-1,cNow=i>=0?f.c[i]:-1,cNext=i>=0&&i+1<f.n?f.c[i+1]:-1;
            float s1=fresh&&i>=0&&f.s!=null&&!Float.isNaN(f.s[i])?f.s[i]:0;
            float T=settled&&!Float.isNaN(amb)?amb:Float.isNaN(tf)?amb:Float.isNaN(amb)?tf:Math.min(amb,tf);
            float road=Float.isNaN(ts)||Float.isNaN(T)?T:Math.min(T,ts);
            boolean snowNow=snowy(cNow)||s1>0,wet=wiped||p6>=.2f||s6>0||rainy(cNow)||snowy(cNow);
            int raw=judge(T,road,td,wet,snowNow,freezing(cNow)||freezing(cNext));
            int before=held;held=hold(raw,T,now);
            if(held==RISK&&before!=RISK&&iceOn)bandUntil=now+BAND_MS;   // a new 노면 결빙 위험: the band for a while, then the chip
            int k=cNow<0?K_NONE:freezing(cNow)?K_FREEZE:snowy(cNow)?K_SNOW:rainy(cNow)?K_RAIN:cNow>=2?K_CLOUDY:K_CLEAR;
            float shown=Float.isNaN(amb)?tf:amb;   // the number: the car's own sensor, the forecast without one
            int t10=Float.isNaN(shown)?Integer.MIN_VALUE:Math.round(shown),f10=Float.isNaN(feel)?Integer.MIN_VALUE:Math.round(feel),r10=Math.round(Math.max(p6,s6*10)*10);
            int offH=fresh&&f.off?(int)Math.max(0,(sec-f.at)/3600):-1;   // 오프라인 · N시간 전 (P1): the band says how old the kept forecast is
            int nk=(((((held*7+k)*31+t10)*31+f10)*31+r10)*31+offH)*31+(fresh?1:0)+(nightNow?2:0)+(s6>0?4:0)+(wiped?8:0)+UiText.language().hashCode();
            if(nk==key)return;key=nk;
            // ---- the texts, built here only when something shown changed ----
            String ts1=t10==Integer.MIN_VALUE?"":t10+"°";
            String nm=k==K_FREEZE?"어는 비":k==K_SNOW?"눈":k==K_RAIN?"비":k==K_CLOUDY?"흐림":k==K_CLEAR?"맑음":"날씨";
            String tl=held==RISK?"노면 결빙 위험":held==CAUTION?"결빙 주의":held==FROST?"서리 주의":k!=K_NONE||!ts1.isEmpty()?nm:"";
            StringBuilder b=new StringBuilder();
            if(!ts1.isEmpty())b.append(t10).append("°C");
            if(f10!=Integer.MIN_VALUE&&f10!=t10)sep(b).append(UiText.t("체감")).append(' ').append(f10).append('°');
            if(p6>=.2f||s6>0)sep(b).append(UiText.t(s6>0?"6시간 눈":"6시간 비")).append(' ').append(s6>0?Fmt.f("%.1f cm",s6):Fmt.f("%.1f mm",p6));
            else if(wiped)sep(b).append(UiText.t("와이퍼"));
            if(offH>=0)sep(b).append(UiText.t("오프라인")).append(" · ").append(ago((long)((sec-f.at)*1000)));
            if(fresh)sep(b).append("Open-Meteo.com");
            temp=ts1;tempNum=t10==Integer.MIN_VALUE?"—":String.valueOf(t10);name=nm;title=tl;detail=b.toString();kind=k;night=nightNow;level=held;version++;
        }
        private static StringBuilder sep(StringBuilder b){if(b.length()>0)b.append(" · ");return b;}
        int hold(int raw,float T,long now){
            if(raw>=held){clearSince=-1;return raw;}
            if(clearSince<0||now<clearSince)clearSince=now;
            float th=held>=FROST?0:CAUTION_C;   // RISK / FROST: a road at 0 °C (snow: 1 °C); CAUTION / COLD: CAUTION_C
            if(held==RISK)th=SNOW_C;
            if(now-clearSince>=CLEAR_MS&&(Float.isNaN(T)||T>th+1)){clearSince=-1;return raw;}
            return held;
        }
    }

    /** How long ago, in a few characters: "12분 전", "3시간 전", "2일 전" (English: "12 min ago", "3 h ago", "2 d ago"). */
    public static String ago(long ms){long m=Math.max(0,ms)/60000;boolean ko="ko".equals(UiText.language());
        return m<60?m+(ko?"분 전":" min ago"):m<48*60?m/60+(ko?"시간 전":" h ago"):m/1440+(ko?"일 전":" d ago");}

    // ---- the car's position for the phone (CarOutlet) ---------------------------------------------------------------------
    /** The 0.1° cell (about 11 x 9 km: the forecast's own grid is 9 km, nothing finer goes out) as {"loc":1,"g":"37.6,127.0"}. */
    public static int cell(double deg){return (int)Math.round(deg*10);}
    public static String locLine(int la,int lo){return "{\"loc\":1,\"g\":\""+tenth(la)+","+tenth(lo)+"\"}";}
    static String tenth(int v){return (v<0?"-":"")+Math.abs(v)/10+"."+Math.abs(v)%10;}
}
