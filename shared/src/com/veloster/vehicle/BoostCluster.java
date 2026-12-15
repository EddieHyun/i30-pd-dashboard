package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * 부스트 screen (ClusterPicker.BOOST, owner 2026-12-15: B1 picked, B2 a tap away). Two looks, a tap anywhere swaps them
 * (PitRenderer.LOOK_SCREENS, "boost_look"):
 *   0 큰 바늘     one large boost dial (-0.2 .. top bar: the PD's signal sits near 0 at idle, so no vacuum side), this drive's peak as a yellow mark and
 *                "+1.29 @ 4,610 rpm" under it; rpm, gear, throttle, intake on the right.
 *   1 부스트·RPM  boost against rpm: the last 3 s as a fading trail, this drive's highest boost per 250 rpm (DriveStats.boostByRpm,
 *                kept on the main thread) as a yellow curve; the same values on the right.
 * Values are the ones the engine already gets (hscan): no target boost, no wastegate, no knock (no PD source); no request added.
 * The needle, the arc and the trail glide (Glide.bar); the numbers are the samples. The labels, scales and panels are one
 * cached bitmap (key: theme, accent, language, look, top); a frame adds the values.
 */
final class BoostCluster extends ClusterKit {
    private static final float W=800,H=428;
    private static final int BG=0xff06080a,CELL=0xff0c1216,EDGE=0xff1f2a31,TRACK=0xff17212a,FG=0xffe9eef1,MUT=0xff8b979d,
        YEL=0xffffd23f,CYAN=0xff5fe3e0;
    { tintKey=CYAN;keep=new int[]{YEL}; }
    /** 모습: 0 큰 바늘, 1 부스트·RPM. */
    static int style;static final int COUNT=2;
    static final String[] NAMES={"큰 바늘","부스트·RPM"};
    static int validStyle(int v){return v>=0&&v<COUNT?v:0;}
    /** The boost scale's bottom, bar: the PD petrol signal reads about -0.02 at idle (owner 12-15), lower ones sit on the stop. */
    static final float LO=-0.2f;
    /** The graph's rpm axis. */
    static final float RPM_LO=1000,RPM_HI=7000;
    /** Both looks share the split (the phone's pieces, Pages): the main panel left of SPLIT, the values right of it. */
    static final float SPLIT=552;
    private Bitmap still;private long stillKey;private long bannerUntil;

    @Override boolean tap(float x,float y){return lookStep(x<400?-1:1);}
    @Override boolean lookStep(int dir){if(lookArmed(this,now))style=stepped(validStyle(style),dir,COUNT);bannerUntil=now+1800;return true;}   // driving: a first tap only names the look (M2)

    private int accent(){int m=Theme.modeAccent();return m!=0?0xff000000|m:Theme.current().accent;}
    private static Typeface num(){Typeface f=LambdaCluster.FACE_BOLD;return f!=null?f:Typeface.DEFAULT_BOLD;}
    /** Scale top: 2.0 bar, wider in 0.5 steps past it (the owner's mapped 1.29 sits well inside). */
    private float top(){return Math.max(2f,boostTop());}
    private float frac(float bar){return clamp((bar-LO)/(top()-LO),0,1);}
    private float boostNum(){return v(Telemetry.BOOST);}
    private float boostNeedle(){return Glide.bar(Telemetry.BOOST,boostNum());}
    private float peak(){return st==null?Float.NaN:st.maxBoost;}
    private float peakRpm(){return st==null?Float.NaN:st.maxBoostRpm;}
    /** "+1.29 @ 4,610 rpm", made again only when the peak changes (no string a frame). */
    private String peakText="—";private float peakAt=Float.NaN,peakRpmAt=Float.NaN;
    private String peakLine(){
        float pk=peak(),pr=peakRpm();
        if(!same(pk,peakAt)||!same(pr,peakRpmAt)){peakAt=pk;peakRpmAt=pr;
            peakText=Float.isNaN(pk)?"—":Telemetry.format("%+.2f",pk)+(Float.isNaN(pr)?"":" @ "+String.format(java.util.Locale.US,"%,d",Math.round(pr/10)*10)+" rpm");}
        return peakText;
    }
    private String rpmText="";private float rpmTextAt=Float.NaN;
    private String peakRpmText(float pr){if(!same(pr,rpmTextAt)){rpmTextAt=pr;rpmText="@ "+String.format(java.util.Locale.US,"%,d",Math.round(pr/10)*10);}return rpmText;}
    private static boolean same(float a,float b){return a==b||Float.isNaN(a)&&Float.isNaN(b);}

    @Override void trim(){super.trim();still=recycle(still);stillKey=0;tN=0;}

    @Override protected void draw(Canvas c){
        themeLook();
        int look=validStyle(style),acc=accent();
        c.save();c.translate(0,52);
        long k=Theme.current().hashCode();k=key(k,acc);k=key(k,com.veloster.i18n.UiText.language().hashCode());k=key(k,look);k=key(k,top());
        if(still==null||still.isRecycled()||k!=stillKey){if(still==null||still.isRecycled())still=bitmap((int)W,(int)H);
            Canvas b=new Canvas(still);fill(b,0,0,W,H,BG);
            if(look==1)graphStill(b,acc);else dialStill(b,acc);
            stillKey=k;}
        c.drawBitmap(still,0,0,null);
        if(look==1)graphLive(c,acc);else dialLive(c,acc);
        c.restore();
        lookDots(c,look,COUNT,474);lookBanner(c,NAMES[look],look,COUNT,bannerUntil);
    }
    private void panel(Canvas c,float l,float t,float rr,float b){round(c,l,t,rr,b,10,CELL);outline(c,l,t,rr,b,10,1,EDGE);}
    private void label(Canvas c,String str,float x,float y,int acc){bold(c,str,x,y,13,acc,Paint.Align.LEFT);}
    private void value(Canvas c,String v,String unit,float x,float y,float size){
        text(c,v,x,y,size,FG,Paint.Align.LEFT,num());
        if(unit!=null)text(c,unit,x+width(v,size,num())+5,y,13,MUT,Paint.Align.LEFT,Typeface.DEFAULT);
    }

    // ---- 0 큰 바늘 ----
    static final float DX=278,DY=226,DR=176,A0=135,SWEEP=270;
    private float ang(float bar){return A0+SWEEP*frac(bar);}
    private void dialStill(Canvas c,int acc){
        panel(c,8,8,SPLIT-4,420);panel(c,SPLIT+4,8,792,420);
        label(c,t("부스트"),24,34,acc);text(c,"bar",SPLIT-20,34,13,MUT,Paint.Align.RIGHT,Typeface.DEFAULT);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(18);p.setColor(col(TRACK));r.set(DX-DR,DY-DR,DX+DR,DY+DR);c.drawArc(r,A0,SWEEP,false,p);
        p.setStyle(Paint.Style.FILL);
        for(int i=Math.round(LO*10);i<=Math.round(top()*10);i++){float b=i/10f,a=ang(b)+90;boolean maj=i%5==0;
            line(c,px(DX,DR+12,a),py(DY,DR+12,a),px(DX,DR+(maj?28:20),a),py(DY,DR+(maj?28:20),a),maj?3:1.5f,i==0?acc:maj?FG:MUT);
            if(maj)text(c,i==0?"0":Telemetry.format("%.1f",b),px(DX,DR-30,a),py(DY,DR-30,a)+6,17,i==0?acc:FG,Paint.Align.CENTER,num());}
        text(c,t("이번 주행 최고"),DX,DY+DR-34,13,MUT,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
        side(c,acc);
    }
    private void dialLive(Canvas c,int acc){
        float bg=boostNeedle(),pk=peak();
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(18);r.set(DX-DR,DY-DR,DX+DR,DY+DR);
        if(!Float.isNaN(bg)){float z=ang(0),a=ang(bg);p.setColor(col(bg>=0?acc:mix(acc,BG,.45f)));c.drawArc(r,Math.min(z,a),Math.abs(a-z),false,p);}
        p.setStyle(Paint.Style.FILL);
        if(!Float.isNaN(pk)){float a=ang(pk)+90;line(c,px(DX,DR-10,a),py(DY,DR-10,a),px(DX,DR+30,a),py(DY,DR+30,a),4,YEL);}
        if(!Float.isNaN(bg)){float a=ang(bg)+90;line(c,px(DX,-22,a),py(DY,-22,a),px(DX,DR-46,a),py(DY,DR-46,a),5,FG);}   // stops short of the numbers: it rests on 0 most of a drive
        dot(c,DX,DY,13,EDGE);dot(c,DX,DY,7,FG);
        text(c,fmt("%+.2f",boostNum()),DX,DY+92,64,FG,Paint.Align.CENTER,num());
        text(c,peakLine(),DX,DY+DR-10,19,YEL,Paint.Align.CENTER,num());
        sideLive(c,acc);
    }
    /** The right column of both looks: RPM (and its bar), gear, throttle, intake. */
    private static final float SX=SPLIT+20,SR=776;
    private void side(Canvas c,int acc){
        String[] l={"RPM",t("기어"),t("스로틀"),t("흡기 온도")};
        for(int i=0;i<4;i++){float y=8+103*i;if(i>0)line(c,SX-2,y,SR+2,y,1,EDGE);label(c,l[i],SX,y+28,acc);}
        fill(c,SX,100,SR,105,TRACK);
    }
    private void sideLive(Canvas c,int acc){
        float rpm=v(0);
        value(c,fmt("%.0f",rpm),null,SX,90,40);
        if(!Float.isNaN(rpm))fill(c,SX,100,SX+(SR-SX)*clamp(rpm/prof.redline,0,1),105,acc);
        text(c,gear(),SX,193,52,FG,Paint.Align.LEFT,num());
        value(c,fmt("%.0f",v(Telemetry.THROTTLE_POS)),"%",SX,294,40);
        value(c,fmt("%.0f",v(Telemetry.INTAKE)),"°C",SX,397,40);
    }

    // ---- 1 부스트·RPM ----
    static final float GL=60,GR=528,GT=56,GB=372;
    private float gx(float rpm){return GL+(GR-GL)*clamp((rpm-RPM_LO)/(RPM_HI-RPM_LO),0,1);}
    private float gy(float bar){return GB-(GB-GT)*frac(bar);}
    /** The trail: where the dot was each frame (glided), the last TRAIL_MS. Display only, so it lives here. */
    private static final int TRAIL=160;static final long TRAIL_MS=3000;
    private final float[] tr=new float[TRAIL],tb=new float[TRAIL];private final long[] tt=new long[TRAIL];private int tHead,tN;
    private void graphStill(Canvas c,int acc){
        panel(c,8,8,SPLIT-4,420);panel(c,SPLIT+4,8,792,420);
        label(c,t("부스트 · RPM"),24,34,acc);text(c,"bar",SPLIT-20,34,13,MUT,Paint.Align.RIGHT,Typeface.DEFAULT);
        line(c,GL,GB,GR,GB,1,EDGE);   // the -0.2 floor, unlabelled
        for(int i=0;i<=Math.round(top()*2);i++){float b=i/2f,y=gy(b);
            line(c,GL,y,GR,y,i==0?1.5f:1,i==0?mix(acc,BG,.6f):EDGE);
            text(c,i==0?"0":Telemetry.format("%.1f",b),GL-8,y+5,13,i==0?acc:MUT,Paint.Align.RIGHT,num());}
        for(int r0=(int)RPM_LO;r0<=RPM_HI;r0+=1000){float x=gx(r0);line(c,x,GT,x,GB,1,EDGE);
            text(c,String.valueOf(r0/1000),x,GB+20,13,MUT,Paint.Align.CENTER,num());}
        text(c,"×1000 rpm",GR,GB+38,12,MUT,Paint.Align.RIGHT,Typeface.DEFAULT);
        line(c,GL+4,GB+34,GL+24,GB+34,3,YEL);text(c,t("이번 주행 최고"),GL+30,GB+39,12,MUT,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        float lx=GL+40+width(t("이번 주행 최고"),12,Typeface.DEFAULT_BOLD);
        line(c,lx,GB+34,lx+20,GB+34,3,acc);text(c,t("최근 3초"),lx+26,GB+39,12,MUT,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        label(c,t("부스트"),SX,34,acc);text(c,"bar",SR,34,13,MUT,Paint.Align.RIGHT,Typeface.DEFAULT);
        line(c,SX-2,150,SR+2,150,1,EDGE);label(c,t("최고"),SX,174,acc);
        line(c,SX-2,236,SR+2,236,1,EDGE);label(c,"RPM",SX,260,acc);label(c,t("기어"),SX+120,260,acc);
        line(c,SX-2,330,SR+2,330,1,EDGE);label(c,t("스로틀"),SX,354,acc);label(c,t("흡기"),SX+110,354,acc);
    }
    private void graphLive(Canvas c,int acc){
        if(st!=null){float[] m=st.boostByRpm;float lx=Float.NaN,ly=0;   // this drive's highest boost per rpm bin
            for(int i=0;i<m.length;i++){float rpm=(i+.5f)*DriveStats.RPM_BIN;if(Float.isNaN(m[i])||rpm<RPM_LO||rpm>RPM_HI){lx=Float.NaN;continue;}
                float x=gx(rpm),y=gy(m[i]);if(!Float.isNaN(lx))line(c,lx,ly,x,y,3,YEL);lx=x;ly=y;}}
        float rpm=v(0),bg=boostNeedle();
        if(!Float.isNaN(rpm)&&!Float.isNaN(bg)&&(tN==0||tt[(tHead-1+TRAIL)%TRAIL]!=now)){tr[tHead]=rpm;tb[tHead]=bg;tt[tHead]=now;tHead=(tHead+1)%TRAIL;if(tN<TRAIL)tN++;}
        float lx=Float.NaN,ly=0;
        for(int j=tN-1;j>=0;j--){int i=(tHead-1-j+TRAIL*2)%TRAIL;long age=now-tt[i];
            if(age>TRAIL_MS||age<0){lx=Float.NaN;continue;}
            float x=gx(tr[i]),y=gy(tb[i]),f=1-age/(float)TRAIL_MS;
            if(!Float.isNaN(lx))line(c,lx,ly,x,y,2+3*f,mix(acc,CELL,.15f+.85f*f));lx=x;ly=y;}
        if(!Float.isNaN(rpm)&&!Float.isNaN(bg)){float x=gx(rpm),y=gy(bg);dot(c,x,y,10,mix(acc,CELL,.35f));dot(c,x,y,6,FG);}
        text(c,fmt("%+.2f",boostNum()),SR,120,60,FG,Paint.Align.RIGHT,num());
        float pk=peak(),pr=peakRpm();
        text(c,fmt("%+.2f",pk),SR,214,34,YEL,Paint.Align.RIGHT,num());
        if(!Float.isNaN(pr))text(c,peakRpmText(pr),SX,214,15,MUT,Paint.Align.LEFT,num());
        text(c,fmt("%.0f",rpm),SX,306,32,FG,Paint.Align.LEFT,num());text(c,gear(),SR,306,40,FG,Paint.Align.RIGHT,num());
        value(c,fmt("%.0f",v(Telemetry.THROTTLE_POS)),"%",SX,396,30);value(c,fmt("%.0f",v(Telemetry.INTAKE)),"°C",SX+110,396,30);
    }
}
