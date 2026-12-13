package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Calendar;
import java.util.Locale;

/**
 * Taxi meter: seven-segment fare in the theme's accent, lamps, the classic running horse in an LED window, and a receipt. The fare is
 * TaxiFare on the table of the area where the trip started (TaxiZones from the GPS, TaxiTariff), with that area's
 * out-of-area surcharge once the car is in another 시·군 (a metropolitan city, 세종 and 제주 are one area each). Without a
 * GPS fix it keeps the last area's table (Seoul before any). The trip starts when the car moves or with the 운행 시작
 * button, and ends with the 운행 종료 button (the same button, labelled by state); it keeps counting while another
 * page is up (tick runs every frame). The right panel is
 * the car radio (now playing) until a trip ends; then it is that trip's receipt until tapped or the next trip starts.
 */
final class TaxiCluster extends ClusterKit {
    /** 모습 (owner 12-13): the look on show, kept as its setting (PitRenderer.lookKey); 0 = the original. */
    static final String[] NAMES={"기본","기계식","LED","카드형"};static final int COUNT=NAMES.length;static int style;
    static int validStyle(int s){return s>=0&&s<COUNT?s:0;}
    // Meter LEDs in the theme's accent (user choice 2026-11-03): the fare, horse and bar; the distance and time cells and
    // the radio too. Unlit segments and the window tints are the accent scaled toward black (opaque, no blending).
    private int RED,RED_OFF,AMB,AMB_OFF,WIN_BG,WIN_EDGE,LBL,HINT,WON,HORSE_BG,CELL_BG,ALBL,ALT,RADIO_BG,RADIO_EDGE,ledFor;
    private static int dim(int c,float f){return 0xff000000|(int)(((c>>16)&255)*f)<<16|(int)(((c>>8)&255)*f)<<8|(int)((c&255)*f);}
    private void leds(){
        int a=Theme.current().accent;
        if(a==ledFor)return;
        ledFor=a;recycle(horseBmp);   // the horse stamps carry the LED colour
        RED=a;RED_OFF=dim(a,0.17f);WIN_BG=dim(a,0.03f);WIN_EDGE=dim(a,0.23f);LBL=dim(a,0.55f);HINT=dim(a,0.64f);WON=a;HORSE_BG=dim(a,0.07f);
        AMB=a;AMB_OFF=dim(a,0.15f);CELL_BG=dim(a,0.03f);ALBL=dim(a,0.55f);ALT=dim(a,0.78f);RADIO_BG=dim(a,0.07f);RADIO_EDGE=dim(a,0.23f);
    }
    private boolean hired;
    private final TaxiFare fare=new TaxiFare();
    { fare.start(0); }   // the idle meter shows the base fare
    /** Hour of day, read once a second (the surcharge and its lamp). */
    private int hour=-1;private long hourAt;
    /** The last trip ended with the 빈차 button: show its receipt instead of the radio. */
    private boolean ended;
    /** Ended while still moving: the next trip waits for a stop (3 km/h or less) so the receipt stays up. */
    private boolean waitStop;
    private float km,slowSec,tripSec;
    private long last;
    private int frame;
    private long frameAt;
    private float stride;   // gallop phase in frames
    /**
     * One gallop stride (10 frames, 0.4 s at 25 fps) traced from a video of a horse running on a beach: the dark
     * silhouette above the waterline, lined up on the torso and averaged into 48x28 cells (lit when 38 % covered).
     * Row-major bits, 4 per hex digit.
     */
    private static final String[] STRIDE={
        "00000000000000000000200000000007fc0000000007fc000000000ffc000000001ffc000000007ffc000001e0fffe000003ffff9e0003dfffff8f0007ffffff86000fffffff00003fcfffff00003f07ffff80000003ffff00000003cfff00000001c1ff00000001c01f80000003c003c0000006c001e0000006e001200000023003200000021806300000020c0c10000003060018000001820018000000c0000000000080000000",
        "00000000000000000000000000000001f8000000000ffc000000000ffc000000001ffe000000007ffe000000c0fffe000007ffffde00079fffff8f000fffffff03001fffffff00003f1fffff00003e0fffff00000007ffff000000078fff0000000783ff0000000f800f8000001d8003800000198001c0000011c000c0000010c000c00000104000e00000102000b000001030009800000c18008c00000c08000400001000000000",
        "00000000000000000000000000000000f80000000007fc000000001ffc000000000ffe000000007ffe000000807fff000007f1ffff00077fffffc7800fffffff83001fffffff80003c1fffff00003c1fffff0000301fffff0000001f1ffe0000000e07fe0000001c001e00000038001f00000070000b800000700009c00000e00008c00003b000086000001000083000001000081800001800080c00000c000c0e00000800000000",
        "00000000000000000000000000000000f80000000003f8000000001ffc000000000ffe000000003ffe000001c03fff00000ffdffff0003ffffffc7800fffffff81801fffffff80003c1fffff0000301fffff0000001ffffe0000001f9ffe0000003e07fe00000038007e00000060007e000000600066000003c000630000018000418000008000c1800000800080c000008000804000008000806000008000c03000000000000000",
        "00000000000000000000000000000000fc0000000001fc000000001ffe000000000ffe000000001fff000003f07fff80001fffffef8003ffffffc38007ffffff80001fffffff80003c1fffff0000381fffff0000001ffffe0000001fdffe0000003e03fe00000030007c00000070007c0000006000cc000000e0018c0000008001840000018003040000070002060000000006020000000004020000000004020000000002000000",
        "00000000000000000000380000000000f80000000001fc000000000ffe000000001ffe000000001fff000003f87fff80001fffffc38003ffffffc18007ffffff80000fffffff80003e1fffff0000001fffff0000001ffffe0000001fcffe0000003c01fc00000078007c0000006800700000004c0060000000c800e00000039000e00000038001a0000000000620000000001c200000000000200000000000200000000000000000",
        "00000000000000000000780000000000fc0000000003fc000000000ffe000000000fff000000e01fff800003feffef80000fffffc18001bfffffc00003ffffff80000fffffff80001f8fffff0000100fffff0000000fffff0000003fe3fe0000003f00fe0000003200780000002100f80000002080f00000002080f00000006180a0000000c10fe00000008001000000000001000000000003000000000001000000000000000000",
        "00000000300000000000780000000001fc0000000007fe0000000007fe000000000fff000001f83fff800003ffffe780000fffffc18001ffffffc00003ffffff800007ffffff80001fcfffff80000f07ffff80000007ffff0000001ff1fe0000001dc07c00000019807c00000008c07c00000008604c0000000c30cc0000000c11fc0000001831e0000000000200000000000600000000000c000000000008000000000008000000",
        "00000000f00000000003f80000000007fc0000000007fe000000000ffe000000001ffe000001f87fff000007ffffc700000fffffc30001bfffffc00003ffffff800003ffffff80000fe7ffff80001f03ffff80000203ffff00000003b3ff00000003307f000000073033800000033031c0000001b03040000000d830800000004fb10000000067ef0000000062000000000003000000000001000000000000000000000000000000",
        "00000000f00000000003f80000000007fc000000001ffc000000001ffe000000001ffe000001e07fff000007ffffcf00000fffffc38003ffffff830003ffffff800007ffffff80000fefffff80001e07ffff80001c01ffff00000001e7ff00000000e07fc0000000e01de0000001e00e70000000c00230000000e00630000000703c200000007838200000002c006000000014004000000018000000000008000000000000000000"
    };
    private static boolean[][] horse(){
        boolean[][] f=new boolean[STRIDE.length][48*28];
        for(int k=0;k<STRIDE.length;k++)for(int i=0;i<48*28;i++)f[k][i]=(Character.digit(STRIDE[k].charAt(i>>2),16)>>(3-(i&3))&1)!=0;
        return f;
    }
    /** Gallop frames on a 48x28 dot grid (STRIDE), decoded once. */
    private static final boolean[][] HORSE=horse();
    /** The same frames as small bitmaps, painted on first use (one stamp per frame instead of ~250 squares). */
    private final Bitmap[] horseBmp=new Bitmap[HORSE.length];

    /** The table in use: the trip's, or while vacant the one where the car is. */
    private TaxiTariff tariff=TaxiTariff.of("서울");
    /** Area (TaxiZones) the car was last placed in, and the one the trip started in (-1: none yet). */
    private int zone=-1,startZone=-1;
    /** In another area than the trip's start, after FLIP agreeing seconds (the borders are simplified to 200 m). */
    private boolean outside;
    private int flip;
    private static final int FLIP=3;
    private float sur(){return tariff.surcharge(hour,outside);}   // hour -1: not read yet, no night surcharge
    /** Once a second: where the car is, and whether that is out of the trip's area. */
    private void place(){
        if(!GpsFix.fresh())return;
        int z=TaxiZones.at(GpsFix.lat,GpsFix.lon);
        if(z<0)return;   // at sea or abroad: keep what was known
        zone=z;
        if(!hired){
            TaxiTariff t=TaxiTariff.of(TaxiZones.tariff(z));
            if(t!=tariff&&!ended){tariff=t;fare.start(t,sur());}   // the idle meter shows this area's base fare
            return;
        }
        if(startZone<0)startZone=z;   // started before the first fix: this is the trip's area
        boolean o=z!=startZone;
        if(o==outside)flip=0;else if(++flip>=FLIP){outside=o;flip=0;}
    }
    @Override protected void tick(){
        if(remote)return;   // a phone: the head unit's numbers only (restore)
        float v=s[7].valid?s[7].value:Float.NaN;   // the car's own speed: the fare distance is not GPS-calibrated
        long dt=last==0?0:now-last;last=now;
        if(hour<0||now-hourAt>=1000){hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);hourAt=now;place();}
        float sur=sur();
        if(waitStop&&!Float.isNaN(v)&&v<=3)waitStop=false;
        if(!hired&&!waitStop&&!Float.isNaN(v)&&v>3)startTrip(sur);
        if(dt>0&&dt<2000&&hired&&!Float.isNaN(v)){km+=v*dt/3600000f;tripSec+=dt/1000f;if(v<=15)slowSec+=dt/1000f;fare.add(v,dt/1000f,sur);}
    }
    private void startTrip(float sur){
        if(zone>=0)tariff=TaxiTariff.of(TaxiZones.tariff(zone));
        startZone=GpsFix.fresh()?zone:-1;outside=false;flip=0;
        hired=true;ended=false;km=0;slowSec=0;tripSec=0;fare.start(tariff,sur());
    }
    /** The table's name line and its night · 시계외 line, made once per table and language (String.format every frame was
     *  a Formatter and its strings at each draw: ENGINE_UI_RULES 3-4). */
    private TaxiTariff wordsFor;private String wordsLang;private final String[] words=new String[2];
    private String[] words(){
        String l=com.veloster.i18n.UiText.language();
        if(tariff!=wordsFor||!l.equals(wordsLang)){wordsFor=tariff;wordsLang=l;String r=t(tariff.region);
            words[0]=tariff.borrowed?String.format(t("%s · 서울 요금"),r):String.format(t("%s 요금"),r);
            words[1]=String.format(Locale.US,t("심야 %s시 최대 %d%%"),tariff.nightHours(),tariff.nightMax())+" · "+(tariff.out>0?Fmt.f(t("시계외 %d%%"),tariff.out):t("시계외 없음"));}
        return words;
    }
    /** The table's name, borrowed (세종), out of area, or no GPS yet, for the meter's top line. */
    private String areaLabel(){
        String r=words()[0];
        if(hired&&outside)r+=" · "+t("시계외");
        if(!(remote?gpsSeen:GpsFix.any()))r+=" · "+t("GPS 없음");
        return r;
    }
    @Override protected void draw(Canvas c){
        leds();style=validStyle(style);themeLook();float v=v(7),sur=sur();
        // Gallop phase by elapsed time, so frames step at the right rate between 50 ms redraws: 95 ms a frame (0.95 s a
        // stride) at a walk, down to the source video's 40 ms (0.4 s) from 60 km/h.
        if(hired&&!Float.isNaN(v)&&v>0.5f&&frameAt>0)stride+=Math.min(500,now-frameAt)/Math.max(40f,100-v);
        stride%=HORSE.length;frameAt=now;frame=(int)stride;
        int total=fare.total();roll(total);
        if(style==0)draw0(c,v,sur,total);
        else{
            String key=style+"/"+thAcc+"/"+ownPal+"/"+Theme.current().id+"/"+com.veloster.i18n.UiText.language();
            if(face==null||!key.equals(faceKey)){face=recycle(face);face=buildFace();faceKey=key;}
            c.drawBitmap(face,0,52,null);
            if(style==1)drawDrum(c,v,sur,total);else if(style==2)drawLed(c,v,sur,total);else drawCard(c,v,sur,total);
        }
        if(ended)receipt(c,total,v);else radio(c);
        lookDots(c,style,COUNT,476);
        lookBanner(c,NAMES[style],style,COUNT,bannerUntil);
    }
    /** 기본: the meter as it was (horse, seven-segment fare in the theme's accent). */
    private void draw0(Canvas c,float v,float sur,int total){
        fill(c,0,52,800,480,0xff14110e);
        round(c,14,60,522,470,14,0xff1d1d20);round(c,22,68,514,462,10,0xff0c0c0d);
        text(c,"KOREA DIGITAL TAXIMETER",34,88,12,0xff5d5d63,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        bold(c,areaLabel(),502,88,12,hired&&outside?0xffffb020:0xff8a8a90,Paint.Align.RIGHT);
        // lamps
        String[] ln={t("빈차"),t("주행 / Taxi hired"),t("할증"),t("예약"),t("호출")};boolean[] on={!hired,hired,sur>0,false,false};int[] lc={0xffff3b2f,0xff2fe06a,0xffffb020,0xff3fa2ff,0xffff3b2f};
        for(int i=0;i<5;i++){float x=34+i*94;round(c,x,98,x+84,128,5,on[i]?lc[i]:0xff1a1a1c);bold(c,ln[i],x+42,119,16,on[i]?0xff111111:0xff4a4a50,Paint.Align.CENTER);}
        // fare window: horse + fare
        round(c,34,140,502,290,8,WIN_BG);outline(c,34,140,502,290,8,1.5f,WIN_EDGE);
        bold(c,v>0.5f?t("요금 · 주행"):t("요금 · 정차"),46,162,13,LBL,Paint.Align.LEFT);
        boolean[] dots=HORSE[hired&&v>0.5f?frame:3];
        fill(c,44,174,154,240,HORSE_BG);   // ponytail: lit dots only (about 250 squares), no ghost grid: cheap in software
        int hf=hired&&v>0.5f?frame:3;
        if(horseBmp[hf]==null){Bitmap b=bitmap(108,63);Canvas bc=new Canvas(b);
            for(int y=0;y<28;y++)for(int x=0;x<48;x++)if(dots[y*48+x])fill(bc,x*2.25f,y*2.25f,1.8f+x*2.25f,1.8f+y*2.25f,RED);horseBmp[hf]=b;}
        blit(c,horseBmp[hf],0,0,108,63,46,176,154,239);
        String shown=String.valueOf(total);while(shown.length()<5)shown=" "+shown;
        seg7(c,shown,452,160,90,RED,RED_OFF,false);
        fitText(c,t("원"),494,252,22,40,WON,Paint.Align.RIGHT,Typeface.DEFAULT_BOLD);   // "won" ran into the last digit
        boolean slowNow=!Float.isNaN(v)&&v<=15;
        text(c,waitStop?t("멈추면 다음 운행 준비"):!hired?t("움직이면 자동 시작 · 버튼으로 바로 시작"):slowNow?Fmt.f(t("시간 요금 · %d초당 100원"),tariff.stepS):Fmt.f(t("다음 100원까지 %.0f m"),Math.ceil(fare.toNext())),46,280,12,HINT,Paint.Align.LEFT,Typeface.DEFAULT);
        fill(c,290,272,490,280,RED_OFF);fill(c,290,272,290+200*fare.progress(),280,RED);
        // distance / time / slow time
        String[] lab={t("주행 거리 km"),t("주행 시간"),t("저속 시간")};
        String[] val={Fmt.f("%.2f",km),mmss(tripSec),mmss(slowSec)};
        for(int i=0;i<3;i++)cell(c,34+i*158,302,148,72,lab[i],val[i]);
        // one button, labelled by state: start (vacant), end (hired), or a note while an ended trip still rolls
        // A raised meter key: dark recess, shadow lip, face, a highlight along the top edge, and a lamp in the state's colour.
        key(c,34,386,268,452,hired?t("운행 종료 · 버튼"):waitStop?t("정차 후 다음 운행"):t("운행 시작"),26,hired?KEY_RED:waitStop?KEY_GREY:KEY_GREEN,0);
        fitText(c,Fmt.f(t("기본 %,d원 (%.1f km)"),tariff.base,tariff.baseM/1000f),282,414,13,226,0xff8a8a90,Paint.Align.LEFT,Typeface.DEFAULT);
        fitText(c,words()[1],282,438,13,226,0xff8a8a90,Paint.Align.LEFT,Typeface.DEFAULT);   // English ran under the radio panel
    }
    // ---- 모습 1-3 (owner 12-13): the same meter drawn as an old mechanical one, LED digits, and cards. Only the drawing
    // differs: the fare, its lamps and the one button mean the same in every look. The still parts are one bitmap (face).
    private Bitmap face;private String faceKey="";
    @Override void trim(){super.trim();recycle(horseBmp);face=recycle(face);faceKey="";}
    private long bannerUntil;
    @Override boolean lookStep(int dir){style=stepped(validStyle(style),dir,COUNT);bannerUntil=now+1800;return true;}
    /** The fare as the drums show it: rolls up to the meter's fare (about 0.4 s a 100-won step), jumps back at a new trip. */
    private float shownFare=-1;private long rollAt;
    private void roll(int total){
        long dt=rollAt==0||now<rollAt||now-rollAt>500?0:now-rollAt;rollAt=now;   // after a gap (another page) the roll starts now
        if(shownFare<0||total<shownFare||total-shownFare>3000)shownFare=total;   // a new trip, or a jump (the phone's first line): no long spin
        else if(shownFare<total)shownFare=Math.min(total,shownFare+Math.max(100,(total-shownFare)*2)*dt/400f);
    }
    private String hint(float v){
        boolean slowNow=!Float.isNaN(v)&&v<=15;
        return waitStop?t("멈추면 다음 운행 준비"):!hired?t("움직이면 자동 시작 · 버튼으로 바로 시작"):slowNow?Fmt.f(t("시간 요금 · %d초당 100원"),tariff.stepS):Fmt.f(t("다음 100원까지 %.0f m"),Math.ceil(fare.toNext()));
    }
    private String buttonLabel(){return hired?t("운행 종료 · 버튼"):waitStop?t("정차 후 다음 운행"):t("운행 시작");}
    private String baseLine(){return Fmt.f(t("기본 %,d원 (%.1f km)"),tariff.base,tariff.baseM/1000f);}
    private static final String[] LAMP={"빈차","주행","할증"};
    private static final int LAMP_RED=0xffff3b2f,LAMP_GREEN=0xff2fe06a,LAMP_AMBER=0xffffb020;   // meaning colours: never themed
    private boolean[] lampsOn(float sur){lampOn[0]=!hired;lampOn[1]=hired;lampOn[2]=sur>0;return lampOn;}
    private final boolean[] lampOn=new boolean[3];
    private static final int[] LAMP_COL={LAMP_RED,LAMP_GREEN,LAMP_AMBER};
    private Bitmap buildFace(){
        Bitmap b=bitmap(800,428);Canvas c=new Canvas(b);c.translate(0,-52);
        if(style==1)faceDrum(c);else if(style==2)faceLed(c);else faceCard(c);
        return b;
    }
    // 기계식: a hammered black case in a chrome rim, brass lettering, the fare on five rolling drums, flag plates for the lamps
    private static final int M_CASE=0xff24211d,M_BRASS=0xffc9a24a,M_DRUM=0xff181715,M_DIGIT=0xfff2efe6,M_CHROME=0xff8c8f94;
    private static final float DRUM_W=60,DRUM_GAP=6,DRUM_L=118,DRUM_T=154,DRUM_B=254;
    private static final String[] DIG={"0","1","2","3","4","5","6","7","8","9"};
    private int brass(){return th(M_BRASS,M_BRASS);}
    private int brassDim(){return th(0xff7d6631,M_BRASS);}
    private void faceDrum(Canvas c){
        fill(c,0,52,800,480,0xff12100d);
        round(c,14,60,522,470,16,M_CHROME);round(c,17,63,519,467,14,0xff4a4c50);round(c,21,67,515,463,11,M_CASE);
        java.util.Random rnd=new java.util.Random(1975);   // the hammered finish: faint dots, drawn once
        for(int i=0;i<1400;i++){float x=24+rnd.nextFloat()*488,y=70+rnd.nextFloat()*390;fill(c,x,y,x+2,y+2,rnd.nextBoolean()?0xff2c2925:0xff1d1a17);}
        for(float[] q:new float[][]{{30,76},{506,76},{30,454},{506,454}}){dot(c,q[0],q[1],4,0xff6a6c70);dot(c,q[0]-1,q[1]-1,2,0xffb9bcc0);}
        text(c,"TAXIMETER",42,90,13,brass(),Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        for(int i=0;i<3;i++){float x=34+i*158;round(c,x,98,x+148,130,4,0xff0e0d0b);}
        round(c,34,140,502,270,8,M_CHROME);round(c,38,144,498,266,6,0xff0b0a09);
        for(int k=0;k<5;k++){float l=DRUM_L+k*(DRUM_W+DRUM_GAP);round(c,l-2,DRUM_T-2,l+DRUM_W+2,DRUM_B+2,4,0xff050505);fill(c,l,DRUM_T,l+DRUM_W,DRUM_B,M_DRUM);}
        bold(c,t("원"),494,246,26,brass(),Paint.Align.RIGHT);
        fill(c,290,276,490,282,0xff0e0d0b);
        String[] lab={t("주행 거리 km"),t("주행 시간"),t("저속 시간")};
        for(int i=0;i<3;i++){float x=34+i*158;round(c,x,302,x+148,374,6,0xff5a5d62);round(c,x+2,304,x+146,372,5,0xff141210);
            text(c,lab[i],x+10,322,12,brassDim(),Paint.Align.LEFT,Typeface.DEFAULT);fill(c,x+10,330,x+138,366,M_DRUM);}
    }
    private void drawDrum(Canvas c,float v,float sur,int total){
        bold(c,areaLabel(),502,90,12,hired&&outside?LAMP_AMBER:0xff8a8070,Paint.Align.RIGHT);
        boolean[] on=lampsOn(sur);
        for(int i=0;i<3;i++){float x=34+i*158;   // flag plates: the raised one in its colour, the others dark metal
            if(on[i]){round(c,x+2,100,x+146,128,3,LAMP_COL[i]);fill(c,x+6,102,x+142,104,0x40ffffff);}
            bold(c,t(LAMP[i]),x+74,121,17,on[i]?0xff15120e:0xff4e4940,Paint.Align.CENTER);}
        text(c,v>0.5f?t("요금 · 주행"):t("요금 · 정차"),46,162,13,brassDim(),Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        // the drums: tens and ones stand (the fare moves in hundreds); from the hundreds up each rolls as the one below it
        // passes 9 (an odometer), so a 100-won step turns the hundreds drum and carries into the next
        float roll=0;
        for(int i=0;i<5;i++){
            float l=DRUM_L+(4-i)*(DRUM_W+DRUM_GAP),cx=l+DRUM_W/2;double pw=Math.pow(10,i);
            if(total<pw&&i>0)continue;   // no leading zeros
            int d;float f;
            if(i<2){d=(int)(total/pw)%10;f=0;}
            else{double x=shownFare/pw;d=(int)Math.floor(x)%10;f=i==2?(float)(x-Math.floor(x)):roll;}
            if(i>=2)roll=d==9?f:0;   // carried into the next drum
            c.save();c.clipRect(l,DRUM_T,l+DRUM_W,DRUM_B);
            float base=DRUM_T+(DRUM_B-DRUM_T)/2+23,h=DRUM_B-DRUM_T;
            bold(c,DIG[d],cx,base-f*h,64,M_DIGIT,Paint.Align.CENTER);
            if(f>0)bold(c,DIG[(d+1)%10],cx,base+(1-f)*h,64,M_DIGIT,Paint.Align.CENTER);
            c.restore();
            fill(c,l,DRUM_T,l+DRUM_W,DRUM_T+18,0x70000000);fill(c,l,DRUM_B-18,l+DRUM_W,DRUM_B,0x70000000);   // the drum's curve: darker at top and bottom
        }
        text(c,hint(v),46,290,12,brassDim(),Paint.Align.LEFT,Typeface.DEFAULT);
        fill(c,290,276,290+200*fare.progress(),282,brass());
        String[] val={Fmt.f("%.2f",km),mmss(tripSec),mmss(slowSec)};
        for(int i=0;i<3;i++)bold(c,val[i],34+i*158+132,360,26,M_DIGIT,Paint.Align.RIGHT);
        float[] k=BUTTON[1];key(c,k[0],k[1]-2,k[2],k[3]+2,buttonLabel(),26,hired?KEY_RED:waitStop?KEY_GREY:KEY_SLATE,hired?0:waitStop?0:LAMP_GREEN);
        fitText(c,baseLine(),282,414,13,226,0xff8a8070,Paint.Align.LEFT,Typeface.DEFAULT);
        fitText(c,words()[1],282,438,13,226,0xff8a8070,Paint.Align.LEFT,Typeface.DEFAULT);
    }
    // LED: a black panel, the fare in red seven-segment LEDs behind a smoked window, the speed and the cells in green
    private static final int L_RED=0xffff3324,L_GREEN=0xff3dff6a;
    private int ledRed(){return th(L_RED,L_RED);}
    private int ledGreen(){return th(L_GREEN,L_RED);}
    private void faceLed(Canvas c){
        fill(c,0,52,800,480,0xff060606);
        round(c,14,60,522,470,14,0xff1b1b1d);round(c,20,66,516,464,10,0xff030303);
        text(c,"TAXI METER",34,88,12,0xff4a4a4e,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        for(int i=0;i<3;i++){float x=34+i*158;round(c,x,98,x+148,130,5,0xff0b0b0c);outline(c,x,98,x+148,130,5,1,0xff222225);}
        round(c,34,140,502,290,8,dim(ledRed(),0.06f));outline(c,34,140,502,290,8,1.5f,dim(ledRed(),0.22f));
        round(c,44,170,156,262,6,dim(ledGreen(),0.05f));
        text(c,"km/h",100,186,12,dim(ledGreen(),0.6f),Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
        bold(c,t("원"),494,252,22,ledRed(),Paint.Align.RIGHT);
        fill(c,290,272,490,280,dim(ledRed(),0.17f));
        String[] lab={t("주행 거리 km"),t("주행 시간"),t("저속 시간")};
        for(int i=0;i<3;i++){float x=34+i*158;round(c,x,302,x+148,374,6,0xff080808);outline(c,x,302,x+148,374,6,1,0xff1e1e20);
            text(c,lab[i],x+10,320,12,0xff6a6a70,Paint.Align.LEFT,Typeface.DEFAULT);}
    }
    private void drawLed(Canvas c,float v,float sur,int total){
        bold(c,areaLabel(),502,88,12,hired&&outside?LAMP_AMBER:0xff7a7a80,Paint.Align.RIGHT);
        boolean[] on=lampsOn(sur);
        for(int i=0;i<3;i++){float x=34+i*158;if(on[i])round(c,x+3,101,x+145,127,4,dim(LAMP_COL[i],0.18f));
            bold(c,t(LAMP[i]),x+74,121,18,on[i]?LAMP_COL[i]:0xff262628,Paint.Align.CENTER);}
        text(c,v>0.5f?t("요금 · 주행"):t("요금 · 정차"),46,162,13,dim(ledRed(),0.6f),Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        String shown=String.valueOf(total);while(shown.length()<5)shown=" "+shown;
        segGlow=3;seg7(c,shown,452,162,90,ledRed(),dim(ledRed(),0.12f),false);segGlow=0;
        seg7(c,Float.isNaN(v)?"--":String.valueOf(Math.round(v)),146,198,48,ledGreen(),dim(ledGreen(),0.10f),false);
        text(c,hint(v),46,282,12,dim(ledRed(),0.62f),Paint.Align.LEFT,Typeface.DEFAULT);
        fill(c,290,272,290+200*fare.progress(),280,ledRed());
        String[] val={Fmt.f("%.2f",km),mmss(tripSec),mmss(slowSec)};
        for(int i=0;i<3;i++)seg7(c,val[i],34+i*158+138,330,34,ledGreen(),dim(ledGreen(),0.10f),false);
        float[] k=BUTTON[2];key(c,k[0],k[1]-2,k[2],k[3]+2,buttonLabel(),26,hired?KEY_RED:waitStop?KEY_GREY:KEY_GREEN,0);
        fitText(c,baseLine(),282,414,13,226,0xff7a7a80,Paint.Align.LEFT,Typeface.DEFAULT);
        fitText(c,words()[1],282,438,13,226,0xff7a7a80,Paint.Align.LEFT,Typeface.DEFAULT);
    }
    // 카드형: dark cards, the fare in plain large figures, a status pill, one wide button
    private static final int C_BG=0xff0d0f12,C_CARD=0xff171a1f,C_MUTED=0xff8b929c,C_ACC=0xff4da3ff;
    private void faceCard(Canvas c){
        fill(c,0,52,800,480,C_BG);
        round(c,22,106,514,290,18,C_CARD);
        text(c,t("요금"),40,138,15,C_MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        round(c,40,240,496,248,4,0xff262a31);
        String[] lab={t("주행 거리 km"),t("주행 시간"),t("저속 시간")};
        for(int i=0;i<3;i++){float x=22+i*166;round(c,x,302,x+158,380,14,C_CARD);text(c,lab[i],x+14,326,12,C_MUTED,Paint.Align.LEFT,Typeface.DEFAULT);}
    }
    private void drawCard(Canvas c,float v,float sur,int total){
        boolean[] on=lampsOn(sur);float x=22;
        for(int i=0;i<3;i++){if(!on[i])continue;String w=t(LAMP[i]);float pw=Math.max(84,width(w,17,Typeface.DEFAULT_BOLD)+32);
            round(c,x,64,x+pw,96,16,LAMP_COL[i]);bold(c,w,x+pw/2,86,17,0xff111214,Paint.Align.CENTER);x+=pw+10;}
        fitText(c,areaLabel(),514,86,13,514-x-8,hired&&outside?LAMP_AMBER:C_MUTED,Paint.Align.RIGHT,Typeface.DEFAULT_BOLD);
        fitText(c,baseLine(),496,138,12,300,C_MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);
        fitText(c,words()[1],496,156,11,300,0xff5f6670,Paint.Align.RIGHT,Typeface.DEFAULT);
        bold(c,Fmt.f("%,d",total),452,226,78,0xfff4f6f8,Paint.Align.RIGHT);
        bold(c,t("원"),460,226,26,0xfff4f6f8,Paint.Align.LEFT);
        float pr=fare.progress();if(pr>0.02f)round(c,40,240,40+456*pr,248,4,th(C_ACC,C_ACC));
        text(c,hint(v),40,276,13,C_MUTED,Paint.Align.LEFT,Typeface.DEFAULT);
        String[] val={Fmt.f("%.2f",km),mmss(tripSec),mmss(slowSec)};
        for(int i=0;i<3;i++)bold(c,val[i],22+i*166+144,364,30,0xfff4f6f8,Paint.Align.RIGHT);
        float[] k=BUTTON[3];int bc=hired?0xffe5484d:waitStop?0xff2a2e35:0xff30a46c;
        round(c,k[0],k[1],k[2],k[3],(k[3]-k[1])/2,bc);fitText(c,buttonLabel(),(k[0]+k[2])/2,(k[1]+k[3])/2+9,24,k[2]-k[0]-40,waitStop?0xff8b929c:0xffffffff,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
    }
    /** One readout cell of the meter (주행 거리 · 시간 · 저속 시간): the tinted box, the label, the seven-segment value
     *  right-aligned. The phone's extra cells on its 택시 page draw this too (spare). */
    void cell(Canvas c,float x,float y,float w,float h,String label,String value){cell(c,x,y,w,h,label,value,12);}
    private void cell(Canvas c,float x,float y,float w,float h,String label,String value,float ls){
        leds();round(c,x,y,x+w,y+h,6,CELL_BG);text(c,label,x+10,y+18,ls,ALBL,Paint.Align.LEFT,Typeface.DEFAULT);
        seg7(c,value,x+w-10,y+28,h-38,AMB,AMB_OFF,false);
    }
    /** A cell in the meter's frame (draw(): the bezel, its dark face), w x h: the phone's 택시 page extra values. */
    void spare(Canvas c,float w,float h,String label,String value,float least){
        float ls=Math.max(12,least);round(c,0,0,w,h,14,0xff1d1d20);round(c,5,5,w-5,h-5,10,0xff0c0c0d);float m=width(label,ls,Typeface.DEFAULT),room=w-40;
        cell(c,10,10,w-20,h-20,label,value,m>room?Math.max(9,ls*room/m):ls);   // a long label shrinks to the cell; least: the phone's caption floor
    }
    /** Taxi dash radio: source, play state, title over two lines, artist, progress, in the meter's amber. */
    private void radio(Canvas c){
        leds();float l=538,tp=64,rr=784,b=452;
        round(c,l,tp,rr,b,12,0xff1d1d20);round(c,l+4,tp+4,rr-4,b-4,9,0xff0c0c0d);
        boolean has=music!=null&&music.title!=null&&!music.title.isEmpty();
        text(c,"CAR AUDIO",l+16,tp+26,12,0xff5d5d63,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        if(has&&music.source!=null)bold(c,music.source,rr-16,tp+26,12,AMB,Paint.Align.RIGHT);
        round(c,l+14,tp+40,rr-14,tp+250,6,RADIO_BG);outline(c,l+14,tp+40,rr-14,tp+250,6,1.5f,RADIO_EDGE);
        if(!has){
            bold(c,t("재생 중인 곡 없음"),(l+rr)/2,tp+140,17,ALBL,Paint.Align.CENTER);
        }else{
            boolean playing=music.playState==1;
            if(music.playState>=0){   // -1: the source never said; show neither
                bold(c,playing?"▶":"❚❚",l+30,tp+72,16,AMB,Paint.Align.LEFT);
                text(c,playing?t("재생 중"):t("일시정지"),l+54,tp+71,12,ALBL,Paint.Align.LEFT,Typeface.DEFAULT);
            }
            float lw=rr-l-56;
            String[] lines=wrap(music.title,20,lw);
            boolean cut=lines[lines.length-1].endsWith("…")&&!music.title.endsWith("…");   // does not fit two lines: scroll it on one instead of ending in …
            if(cut){lines=new String[]{music.title};marquee(c,music.title,l+28,tp+108,lw,20,AMB,Typeface.DEFAULT_BOLD,45);}
            else for(int i=0;i<lines.length;i++)bold(c,lines[i],l+28,tp+108+i*28,20,AMB,Paint.Align.LEFT);
            if(music.artist!=null&&!music.artist.isEmpty())marquee(c,music.artist,l+28,tp+108+lines.length*28+4,lw,14,ALT,Typeface.DEFAULT,38);
            long pos=Math.min(music.durationMs,music.positionMs+(playing?music.timeAgeMs:0));
            if(music.hasProgress()){   // position and duration both known
                float f=clamp(pos/(float)music.durationMs,0,1);
                fill(c,l+28,tp+214,rr-28,tp+218,AMB_OFF);fill(c,l+28,tp+214,l+28+(rr-l-56)*f,tp+218,AMB);
                mono(c,clock(pos),l+28,tp+238,13,ALT,Paint.Align.LEFT);mono(c,clock(music.durationMs),rr-28,tp+238,13,ALBL,Paint.Align.RIGHT);
            }
        }
        // volume and tune knobs
        for(float x:new float[]{l+66,rr-66}){ring(c,x,tp+306,26,3,0xff3a3a40);dot(c,x,tp+306,20,0xff232326);dot(c,x,tp+290,3,0xff8a8a90);}
        fitText(c,t("운행 마치면 영수증"),(l+rr)/2,b-20,12,rr-l-24,0xff5a5a60,Paint.Align.CENTER,Typeface.DEFAULT);
    }
    /** Up to two lines that fit maxW at this size, breaking anywhere (titles may have no spaces); the rest becomes …. */
    private String[] wrap(String s,float size,float maxW){
        java.util.List<String> out=new java.util.ArrayList<String>();int i=0;
        while(i<s.length()&&out.size()<2){
            int j=i+1;while(j<s.length()&&width(s.substring(i,j+1),size,Typeface.DEFAULT_BOLD)<=maxW)j++;
            String line=s.substring(i,j);
            if(out.size()==1&&j<s.length()){while(line.length()>1&&width(line+"…",size,Typeface.DEFAULT_BOLD)>maxW)line=line.substring(0,line.length()-1);line+="…";}
            out.add(line.trim());i=j;
        }
        return out.toArray(new String[0]);
    }
    private static String clock(long ms){long sec=Math.max(0,ms)/1000;return Fmt.f("%d:%02d",sec/60,sec%60);}
    private void receipt(Canvas c,int total,float v){
        float l=538,t=64,rr=784,b=444;
        fill(c,l+6,t+6,rr+4,b+6,0x80000000);fill(c,l,t,rr,b,0xfff1ede3);
        for(float x=l;x<rr;x+=12)fill(c,x,b,x+6,b+8,0xfff1ede3);
        int ink=0xff2a2724,soft=0xff7a756c;
        bold(c,t("영 수 증"),(l+rr)/2,t+30,18,0xff1d1b18,Paint.Align.CENTER);
        for(float x=l+16;x<rr-16;x+=6)fill(c,x,t+44,x+3,t+45,0xffbdb7aa);
        mono(c,t("거리  ")+Fmt.f("%.2f km",km),l+16,t+68,13,ink,Paint.Align.LEFT);
        mono(c,t("시간  ")+mmss(tripSec),l+16,t+88,13,ink,Paint.Align.LEFT);
        for(float x=l+16;x<rr-16;x+=6)fill(c,x,t+102,x+3,t+103,0xffbdb7aa);
        TaxiTariff tf=fare.tariff();
        String[] a={Fmt.f(t("기본요금 %.1f km"),tf.baseM/1000f),Fmt.f(t("거리 %d m × "),tf.stepM)+fare.distUnits,
            Fmt.f(t("시간 %d초 × "),tf.stepS)+fare.timeUnits,t("할증 (심야·시계외)")};
        int[] w={tf.base,fare.distWon,fare.timeWon,fare.surcharge()};
        for(int i=0;i<4;i++){text(c,a[i],l+16,t+126+i*24,13,ink,Paint.Align.LEFT,Typeface.DEFAULT);mono(c,Fmt.f("%,d",w[i]),rr-16,t+126+i*24,14,ink,Paint.Align.RIGHT);}
        fill(c,l+16,t+212,rr-16,t+214,ink);
        bold(c,t("합계"),l+16,t+242,16,0xff1d1b18,Paint.Align.LEFT);bold(c,Fmt.f(t("%,d원"),total),rr-16,t+242,20,0xffb3261e,Paint.Align.RIGHT);
        text(c,hired?t("운행 중"):t("운행 종료"),l+16,t+268,12,soft,Paint.Align.LEFT,Typeface.DEFAULT);
        text(c,t("현재 ")+fmt("%.0f",v)+" km/h · "+gear(),l+16,t+288,12,soft,Paint.Align.LEFT,Typeface.DEFAULT);
        for(int i=0,x=(int)l+30;x<rr-30;i++){int bw=1+((i*7)%3);fill(c,x,t+310,x+bw,t+344,ink);x+=bw+1+((i*5)%2);}
        text(c,t("누르면 음악으로"),(l+rr)/2,t+370,12,soft,Paint.Align.CENTER,Typeface.DEFAULT);
    }
    @Override boolean showsMusic(){return !ended;}   // the radio panel, until a receipt replaces it
    /** The 운행 시작 · 종료 button of each look {l, t, r, b} (car body px); the receipt is the right panel in every look. */
    private static final float[][] BUTTON={{34,388,268,450},{34,388,268,450},{34,388,268,450},{22,392,514,460}};
    /** The control at x, y (car body px): "button" (운행 시작 · 종료), "receipt" (the receipt back to the radio), or null. The
     *  phone sends the name to the car (Board.taxiTap, press); the look on show answers for its own places. */
    String which(float x,float y){
        float[] k=BUTTON[validStyle(style)];
        if(x>=k[0]&&x<=k[2]&&y>=k[1]&&y<=k[3])return "button";
        if(x>=538&&x<=784&&y>=64&&y<=452&&ended)return "receipt";
        return null;
    }
    @Override boolean control(float x,float y){return which(x,y)!=null;}
    /** A control's tap; elsewhere the left or right half steps the look (모습). The button is taken even when it does
     *  nothing (정차 후 다음 운행), so a tap there never changes the look. */
    @Override boolean tap(float x,float y){String w=which(x,y);if(w==null)return lookStep(x<400?-1:1);act(w);return true;}
    private boolean act(String w){
        if("button".equals(w)){
            if(hired){hired=false;ended=true;waitStop=true;return true;}
            if(!waitStop){startTrip(sur());return true;}   // 운행 시작 by hand (also starts it parked)
            return false;
        }
        if("receipt".equals(w)&&ended){ended=false;return true;}   // receipt back to the radio
        return false;
    }
    private static String mmss(float sec){int s=(int)sec;return Fmt.f("%02d:%02d",s/60,s%60);}

    // ---- the phone (apps/seconddisplay) over CarOutlet: the head unit counts, the phone shows its numbers ----
    /** Shown on a phone: the numbers come from restore, the GPS label from there too. */
    private boolean remote,gpsSeen;
    /** The bits that go out at once when they change (CarOutlet.taxi), the rest at most once a second. */
    int status(){return (hired?1:0)|(ended?2:0)|(waitStop?4:0)|(outside?8:0);}
    /** The meter as one line: "fare" and "sur" for a reader that only wants the total, the rest to put it back (restore). */
    String line(){
        return new StringBuilder(300).append("{\"taxi\":1,\"fare\":").append(fare.total()).append(",\"sur\":").append(fare.surcharge())
            .append(",\"hired\":").append(hired).append(",\"ended\":").append(ended).append(",\"wait\":").append(waitStop).append(",\"out\":").append(outside)
            .append(",\"gps\":").append(GpsFix.any()).append(",\"hour\":").append(hour).append(",\"region\":\"").append(tariff.region)
            .append("\",\"km\":").append(km).append(",\"trip\":").append(tripSec).append(",\"slow\":").append(slowSec)
            .append(",\"m\":").append(fare.meters()).append(",\"du\":").append(fare.distUnits).append(",\"tu\":").append(fare.timeUnits)
            .append(",\"dw\":").append(fare.distWon).append(",\"tw\":").append(fare.timeWon).append(",\"won\":").append(fare.won()).append('}').toString();
    }
    /** A line's values (SettingsBackup.parseJson of line()) on the phone. Never ticks there: nothing is counted twice. */
    void restore(java.util.Map<String,Object> v){
        remote=true;hired=b(v,"hired");ended=b(v,"ended");waitStop=b(v,"wait");outside=b(v,"out");gpsSeen=b(v,"gps");hour=(int)n(v,"hour",-1);
        Object r=v.get("region");tariff=TaxiTariff.of(r instanceof String?(String)r:"서울");
        km=n(v,"km",0);tripSec=n(v,"trip",0);slowSec=n(v,"slow",0);
        fare.restore(tariff,n(v,"m",0),(int)n(v,"du",0),(int)n(v,"tu",0),(int)n(v,"dw",0),(int)n(v,"tw",0),n(v,"won",tariff.base));
    }
    private static boolean b(java.util.Map<String,Object> m,String k){return Boolean.TRUE.equals(m.get(k));}
    private static float n(java.util.Map<String,Object> m,String k,float d){Object o=m.get(k);return o instanceof Number?((Number)o).floatValue():d;}
    /** A press sent from the phone (CarOutlet command "taxi"), on the main thread: the same tap as on the screen. */
    boolean press(String a){return act(a);}

}
