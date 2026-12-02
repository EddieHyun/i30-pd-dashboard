package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

/**
 * 출력·토크 screen (proposal, not yet in ClusterPicker): what the engine makes at the rpm, speed and gear it is in now.
 * Four views under a tab strip (tap the strip), one data source (PowerCurve: the curve this car makes, learned while driving,
 * and the full-throttle runs):
 *   0 다이노    x = rpm: torque and power curves learned from hard pulls (dotted: the owner's dyno sheet), now = a dot on each.
 *   1 견인력    x = speed: wheel force per gear = torque x (rpm per km/h of the gear) x 0.377; where the next gear's curve
 *               crosses is the best shift speed; now = a dot. No tyre or ratio table needed: the gear's rpm per km/h carries both.
 *   2 파워밴드  the rpm bar coloured by torque, the torque and power bands (95 % of the peak) marked, now as % of the peaks.
 *   3 풀가속    a run recorded on its own (the pedal over 80 %): its curves against the best run and the dyno sheet, 0-100, 60-120.
 * miniBand() is the one-line band for the floating window and the race screen.
 *
 * Built for the head unit: every curve, axis and bar is drawn once into a bitmap (again when the curve, the unit, the theme
 * or the language changes, and at most every 500 ms while it grows); a frame adds the cursor, the dots and the numbers.
 * The learning and the run recorder run in tick() (every frame, whichever screen shows). No glow, no dash effects.
 */
final class PowerCluster extends ClusterKit {
    private static final float W=800,H=428;
    private static final int BG=0xff06080a,CELL=0xff0c1216,EDGE=0xff1f2a31,TRACK=0xff17212a,FG=0xffe9eef1,MUT=0xff8b979d,
        RED=0xffff3b30,GRN=0xff3ddc84,YEL=0xffffd23f,CYAN=0xff5fe3e0,GRID=0xff1a242b,REF=0xff9aa6ac,PSC=0xffffa83a;
    private static final int[] INK={0,0xffff5fa8,0xff9b5cff,0xffff6a4d,0xffffe04a,0xff2fe0c4,0xff5ab4ff,0xffc0c8ff};   // per gear, the 람다 / 타코 screens'
    { tintKey=CYAN;keep=new int[]{RED,GRN,YEL,PSC,0xffff5fa8,0xff9b5cff,0xffff6a4d,0xffffe04a,0xff2fe0c4,0xff5ab4ff,0xffc0c8ff}; }
    static final String[] TABS={"다이노","견인력","파워밴드","풀가속"};

    /** The owner's dyno sheet: 202.6 PS @5600, 32.2 kgf·m @3870, boost 1.29 bar. Only those two points are measured; the rest
     *  is a straight line between plausible nodes (a 1.6 T-GDi's plateau) that keeps both peaks where the sheet has them. */
    static final float[] REF_RPM={1000,1500,2000,2500,3000,3870,4500,5000,5600,6000,6500,7000};
    static final float[] REF_KGF={15,22.5f,28.5f,31.2f,31.9f,32.2f,30.4f,28.4f,25.9f,24.0f,21.6f,19.0f};
    static final float NM_PER_KGFM=9.80665f,PS_DIV=7025f;   // PS = N·m x rpm / 7025 (the app's own: tq x rpm / 716.2 / 9.81)
    static float refNm(float rpm){
        if(rpm<=REF_RPM[0])return REF_KGF[0]*NM_PER_KGFM;
        for(int i=0;i<REF_RPM.length-1;i++)if(rpm<=REF_RPM[i+1]){float u=(rpm-REF_RPM[i])/(REF_RPM[i+1]-REF_RPM[i]);return(REF_KGF[i]+(REF_KGF[i+1]-REF_KGF[i])*u)*NM_PER_KGFM;}
        return REF_KGF[REF_KGF.length-1]*NM_PER_KGFM;
    }
    static float refPs(float rpm){return refNm(rpm)*rpm/PS_DIV;}

    final PowerCurve pc=new PowerCurve();
    int view;                                   // 0..3, the tab on show
    private final Bitmap[] plots=new Bitmap[4];private final String[] plotKeys={"","","",""};private final long[] plotAts=new long[4];   // one cached picture per view
    private Bitmap mini;private String miniKey="";

    private int accent(){int m=Theme.modeAccent();return m!=0?0xff000000|m:Theme.current().accent;}
    private static Typeface num(){Typeface f=LambdaCluster.FACE_BOLD;return f!=null?f:Typeface.DEFAULT_BOLD;}
    private float load(){return s.length>Telemetry.ENGINE_LOAD&&s[Telemetry.ENGINE_LOAD].valid?s[Telemetry.ENGINE_LOAD].value:Float.NaN;}
    private float raw(int i){return i<s.length&&s[i].valid&&!Float.isNaN(s[i].value)?s[i].value:Float.NaN;}
    private float rpmMax(){return (float)(Math.ceil((prof.redline+300)/1000f)*1000);}

    @Override protected void tick(){
        if(s==null||s.length<=Telemetry.ENGINE_LOAD)return;
        float rpm=raw(0),nm=raw(Telemetry.TORQUE),ps=raw(Telemetry.POWER),ld=load(),kmh=raw(7),pedal=raw(9);
        pc.learn(rpm,nm,ps,pedal,ld);pc.frame(now,rpm,nm,ps,pedal,kmh);
    }
    @Override boolean tap(float x,float y){
        if(y<52+4||y>52+38)return false;
        int i=(int)((x-16)/194);if(i<0||i>3||i==view)return false;view=i;return true;
    }

    // ---- units ----
    private String tqText(float nm){return Float.isNaN(nm)?"—":Telemetry.format(Telemetry.torqueFormat(),Telemetry.displayValue(Telemetry.TORQUE,nm));}
    private String tqUnit(){return Telemetry.TORQUE_UNITS[Telemetry.torqueUnit];}
    private float tqDisp(float nm){return Telemetry.displayValue(Telemetry.TORQUE,nm);}
    /** The curves in use: what this car made (smoothed), the dyno sheet where it has not been driven hard enough yet. */
    /** The curves in use: what this car made (smoothed); where it has not been driven hard enough yet, the dyno sheet scaled by how
     *  far this car's learned bins sit from it (median), so the two join. learnedOnly: just what was learned. */
    private float[] tqCurve(boolean learnedOnly){return fill(PowerCurve.smooth(pc.tq),learnedOnly,false);}
    private float[] psCurve(boolean learnedOnly){return fill(PowerCurve.smooth(pc.ps),learnedOnly,true);}
    private static float[] fill(float[] l,boolean learnedOnly,boolean power){
        if(learnedOnly)return l;
        float[] q=new float[PowerCurve.N];int n=0;
        for(int i=0;i<l.length;i++)if(l[i]>0){float r=PowerCurve.rpmOf(i),ref=power?refPs(r):refNm(r);if(ref>0)q[n++]=l[i]/ref;}
        float scale=1;if(n>0){java.util.Arrays.sort(q,0,n);scale=q[n/2];}
        float[] o=new float[PowerCurve.N];
        for(int i=0;i<o.length;i++){float r=PowerCurve.rpmOf(i);o[i]=l[i]>0?l[i]:(r<=REF_RPM[REF_RPM.length-1]?(power?refPs(r):refNm(r))*scale:0);}
        return o;
    }

    @Override protected void draw(Canvas c){
        c.save();c.translate(0,52);
        int acc=accent();
        fill(c,0,0,W,H,BG);
        if(view==0)dyno(c,acc);else if(view==1)traction(c,acc);else if(view==2)band(c,acc);else runs(c,acc);
        tabs(c,acc);
        c.restore();
    }
    private void tabs(Canvas c,int acc){
        for(int i=0;i<4;i++){float x=16+i*194;boolean on=i==view;
            round(c,x,6,x+186,34,6,on?mix(acc,BG,.62f):CELL);outline(c,x,6,x+186,34,6,1,on?acc:EDGE);
            if(i==3&&pc.recording())dot(c,x+16,20,5,blink(now,600)?RED:mix(RED,BG,.6f));
            bold(c,t(TABS[i]),x+93,26,15,on?FG:MUT,Paint.Align.CENTER);}
    }
    /** The view's picture when it is still good (same key), or when the key changed less than 500 ms ago (a growing curve); null = build it. */
    private Bitmap cached(int i,String key,long now){Bitmap b=plots[i];if(b==null)return null;if(key.equals(plotKeys[i])||now-plotAts[i]<500)return b;return null;}
    /** The view's picture is redrawn in place (the fill covers all of it): no new 1.4 MB bitmap every half second of a pull. */
    private Bitmap target(int i){Bitmap b=plots[i];return b!=null&&!b.isRecycled()?b:bitmap((int)W,(int)H);}
    private void store(int i,Bitmap b,String key,long now){if(plots[i]!=b)recycle(plots[i]);plots[i]=b;plotKeys[i]=key;plotAts[i]=now;}
    @Override void trim(){super.trim();recycle(plots);for(int i=0;i<4;i++)plotKeys[i]="";mini=recycle(mini);miniKey="";}

    // ---- shared readouts ----
    private void bigNumbers(Canvas c,float x,int acc){
        float ps=v(Telemetry.POWER),nm=raw(Telemetry.TORQUE);
        label(c,t("출력"),x,60,acc);
        text(c,Float.isNaN(ps)?"—":Telemetry.format("%.0f",ps),x+110,112,56,FG,Paint.Align.RIGHT,num());text(c,"PS",x+116,112,16,MUT,Paint.Align.LEFT,Typeface.DEFAULT);
        label(c,t("토크"),x,142,acc);
        text(c,tqText(nm),x+110,194,56,FG,Paint.Align.RIGHT,num());text(c,tqUnit(),x+116,194,16,MUT,Paint.Align.LEFT,Typeface.DEFAULT);
        String g=gear();if(manualGate(g))g=g.substring(1);
        label(c,t("단"),x,224,acc);label(c,"km/h",x+96,224,acc);
        text(c,g,x+4,274,50,FG,Paint.Align.LEFT,num());text(c,fmt("%.0f",v(7)),x+164,274,50,FG,Paint.Align.RIGHT,num());
        String pp=Telemetry.POWER_PEAK.text(true,true),tp=Telemetry.TORQUE_PEAK.text(true,true);
        label(c,t("이번 주행"),x,306,acc);
        text(c,pp==null?"—":pp,x,332,15,MUT,Paint.Align.LEFT,Typeface.DEFAULT);text(c,tp==null?"—":tp,x,354,15,MUT,Paint.Align.LEFT,Typeface.DEFAULT);
    }
    private void label(Canvas c,String s,float x,float y,int acc){bold(c,s,x,y,13,acc,Paint.Align.LEFT);}

    // ---- 1. 다이노 ----
    private static final float PL=62,PR=520,PT=56,PB=372;
    private float xRpm(float rpm){return PL+(rpm-1000)/(rpmMaxS-1000)*(PR-PL);}
    private float rpmMaxS=7000;
    private float yTq(float nm,float top){return PB-clamp(tqDisp(nm)/top,0,1.02f)*(PB-PT);}
    private float yPs(float ps,float top){return PB-clamp(ps/top,0,1.02f)*(PB-PT);}
    private static float nice(float x,float[] steps){for(float st:steps)if(x<=st)return st;return steps[steps.length-1];}
    private float tqTop(){return Telemetry.torqueUnit==1?35:Telemetry.torqueUnit==2?260:350;}
    private static final float PS_TOP=240;
    private void dyno(Canvas c,int acc){
        rpmMaxS=rpmMax();
        String key=pc.version+"/"+Telemetry.torqueUnit+"/"+acc+"/"+Theme.current().id+"/"+com.veloster.i18n.UiText.language()+"/"+prof.redline;
        Bitmap plot=cached(0,key,now);if(plot==null){plot=buildDyno(acc);store(0,plot,key,now);}
        c.drawBitmap(plot,0,0,null);
        float rpm=v(0),nm=raw(Telemetry.TORQUE),ps=v(Telemetry.POWER);
        if(!Float.isNaN(rpm)&&rpm>=1000&&rpm<=rpmMaxS){float x=xRpm(rpm);line(c,x,PT,x,PB,1.5f,mix(FG,BG,.6f));
            if(!Float.isNaN(nm)){dot(c,x,yTq(nm,tqTop()),8,acc);ring(c,x,yTq(nm,tqTop()),8,2,BG);}
            if(!Float.isNaN(ps)){dot(c,x,yPs(ps,PS_TOP),8,PSC);ring(c,x,yPs(ps,PS_TOP),8,2,BG);}}
        bigNumbers(c,590,acc);
    }
    private Bitmap buildDyno(int acc){
        Bitmap b=target(0);Canvas c=new Canvas(b);fill(c,0,0,W,H,BG);
        round(c,PL-46,PT-20,PR+42,PB+40,8,CELL);
        float tt=tqTop();
        for(int k=0;k<=5;k++){float y=PB-(PB-PT)*k/5f;line(c,PL,y,PR,y,1,GRID);
            text(c,Telemetry.format(Telemetry.torqueUnit==1?"%.0f":"%.0f",tt*k/5f),PL-8,y+5,13,acc,Paint.Align.RIGHT,Typeface.DEFAULT);
            text(c,Telemetry.format("%.0f",PS_TOP*k/5f),PR+8,y+5,13,PSC,Paint.Align.LEFT,Typeface.DEFAULT);}
        for(int r=1000;r<=rpmMaxS;r+=1000){float x=xRpm(r);line(c,x,PT,x,PB,1,GRID);text(c,String.valueOf(r/1000),x,PB+20,14,MUT,Paint.Align.CENTER,Typeface.DEFAULT);}
        text(c,"x1000 rpm",(PL+PR)/2,PB+36,12,MUT,Paint.Align.CENTER,Typeface.DEFAULT);
        text(c,tqUnit(),PL-8,PT-14,13,acc,Paint.Align.RIGHT,Typeface.DEFAULT);text(c,"PS",PR+8,PT-14,13,PSC,Paint.Align.LEFT,Typeface.DEFAULT);
        // the dyno sheet: dotted
        dotted(c,true,acc,tt,true);dotted(c,false,PSC,tt,true);
        // this car: solid, only where it has been driven hard
        curve(c,tqCurve(true),true,acc,tt);curve(c,psCurve(true),false,PSC,tt);
        float[] pp=PowerCurve.peak(pc.ps),pt=PowerCurve.peak(pc.tq);   // the raw best bins: what the car made, not the smoothed line
        if(!Float.isNaN(pp[1])){marker(c,xRpm(pp[1]),yPs(pp[0],PS_TOP),Telemetry.format("%.0f",pp[0])+" PS",PSC);}
        if(!Float.isNaN(pt[1])){marker(c,xRpm(pt[1]),yTq(pt[0],tt),tqText(pt[0]),acc);}
        // legend
        line(c,PL+10,PT+12,PL+34,PT+12,3,FG);text(c,t("이 차")+" · "+pc.bins()+t("구간"),PL+40,PT+17,13,FG,Paint.Align.LEFT,Typeface.DEFAULT);
        for(int i=0;i<3;i++)line(c,PL+170+i*9,PT+12,PL+175+i*9,PT+12,3,REF);text(c,t("다이노표 202.6 PS · 32.2 kgf·m"),PL+204,PT+17,13,REF,Paint.Align.LEFT,Typeface.DEFAULT);
        return b;
    }
    private void marker(Canvas c,float x,float y,String s,int col){dot(c,x,y,5,col);text(c,s,x,y-10,13,col,Paint.Align.CENTER,num());}
    /** The dyno sheet as short dashes. */
    private void dotted(Canvas c,boolean torque,int col,float tt,boolean dash){
        float px=Float.NaN,py=0;int k=0;
        for(float r=1000;r<=Math.min(rpmMaxS,7000);r+=100){
            float x=xRpm(r),y=torque?yTq(refNm(r),tt):yPs(refPs(r),PS_TOP);
            if(!Float.isNaN(px)&&(k++%3)!=2)line(c,px,py,x,y,2,mix(col,BG,.35f));
            px=x;py=y;}
    }
    private void curve(Canvas c,float[] a,boolean torque,int col,float tt){
        Path pa=new Path();boolean on=false;
        for(int i=0;i<PowerCurve.N;i++){
            if(a[i]<=0){on=false;continue;}
            float r=PowerCurve.rpmOf(i);if(r>rpmMaxS)break;
            float x=xRpm(r),y=torque?yTq(a[i],tt):yPs(a[i],PS_TOP);
            if(!on){pa.moveTo(x,y);on=true;}else pa.lineTo(x,y);
        }
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.5f);p.setColor(col(col));c.drawPath(pa,p);p.setStyle(Paint.Style.FILL);
    }

    // ---- 2. 견인력 ----
    /** rpm per km/h of a gear (0 = unknown): the 6MT's table, else what was learned driving. */
    private float k(int g){
        float r=prof.trans==VehicleProfile.Trans.MT?Telemetry.mtRpmIn(100,g):st==null?Float.NaN:st.ratios.rpmIn(100,g);
        return Float.isNaN(r)?0:r/100f;
    }
    private static final float F_PER=0.37699f;   // 2π x 3.6 / 60: wheel force (N) = N·m x (rpm per km/h) x this
    private float force(float nm,float k){return nm*k*F_PER/1000f;}   // kN
    private void traction(Canvas c,int acc){
        float[] tq=tqCurve(false);int top=prof.topGear;
                String key=pc.version+"/"+acc+"/"+Theme.current().id+"/"+com.veloster.i18n.UiText.language()+"/"+prof.redline+"/"+k(1)+"/"+k(2)+"/"+k(3)+"/"+k(4)+"/"+k(5)+"/"+k(6)+"/"+k(7)+"/"+Telemetry.torqueUnit;
        Bitmap plot=cached(1,key,now);if(plot==null){plot=buildTraction(acc,tq);store(1,plot,key,now);}
        c.drawBitmap(plot,0,0,null);
        float kmh=v(7),rpm=v(0),nm=raw(Telemetry.TORQUE);
        float vmax=tractionVmax(),fmax=tractionFmax(tq);
        if(!Float.isNaN(kmh)&&kmh>=5&&!Float.isNaN(rpm)&&!Float.isNaN(nm)&&kmh<=vmax){
            float kk=rpm/kmh,f=force(nm,kk);float x=TL+kmh/vmax*(TR-TL),y=TB-clamp(f/fmax,0,1.02f)*(TB-TT);
            int g=(int)(Float.isNaN(raw(8))?0:raw(8));int col=g>=1&&g<=7?INK[g]:FG;
            line(c,x,TT,x,TB,1.5f,mix(FG,BG,.6f));dot(c,x,y,9,col);ring(c,x,y,9,2,BG);
            String s2=Telemetry.format("%.1f",f)+" kN";text(c,s2,Math.min(x+14,TR-60),Math.max(y-12,TT+16),16,col,Paint.Align.LEFT,num());}
    }
    private static final float TL=64,TR=772,TT=56,TB=372;
    private float tractionVmax(){float kt=0;for(int g=prof.topGear;g>=1&&kt==0;g--)kt=k(g);if(kt==0)return 240;return nice(prof.redline/kt,new float[]{120,160,200,220,240,260,280,300});}
    private float tractionFmax(float[] tq){float f=0;for(int g=1;g<=prof.topGear;g++){float kk=k(g);if(kk==0)continue;for(int i=0;i<PowerCurve.N;i++)f=Math.max(f,force(tq[i],kk));}return f==0?10:nice(f*1.05f,new float[]{4,6,8,10,12,14,16,18,20,24});}
    private Bitmap buildTraction(int acc,float[] tq){
        Bitmap b=target(1);Canvas c=new Canvas(b);fill(c,0,0,W,H,BG);
        round(c,TL-48,TT-18,TR+16,TB+36,8,CELL);
        float vmax=tractionVmax(),fmax=tractionFmax(tq);
        for(int i=0;i<=5;i++){float y=TB-(TB-TT)*i/5f;line(c,TL,y,TR,y,1,GRID);text(c,Telemetry.format("%.0f",fmax*i/5f),TL-8,y+5,13,acc,Paint.Align.RIGHT,Typeface.DEFAULT);}
        for(float v2=0;v2<=vmax;v2+=20){float x=TL+v2/vmax*(TR-TL);line(c,x,TT,x,TB,1,GRID);text(c,String.valueOf((int)v2),x,TB+20,13,MUT,Paint.Align.CENTER,Typeface.DEFAULT);}
        text(c,"km/h",TR,TB+36,12,MUT,Paint.Align.RIGHT,Typeface.DEFAULT);text(c,t("구동력 kN"),TL-8,TT-6,13,acc,Paint.Align.RIGHT,Typeface.DEFAULT);
        int top=prof.topGear;
        for(int g=1;g<=top;g++){float kk=k(g);if(kk==0)continue;
            Path pa=new Path();boolean on=false;
            for(int i=0;i<PowerCurve.N;i++){float r=PowerCurve.rpmOf(i);if(tq[i]<=0||r<1500||r>prof.redline)continue;
                float x=TL+(r/kk)/vmax*(TR-TL),y=TB-clamp(force(tq[i],kk)/fmax,0,1)*(TB-TT);if(!on){pa.moveTo(x,y);on=true;}else pa.lineTo(x,y);}
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(col(INK[g]));c.drawPath(pa,p);p.setStyle(Paint.Style.FILL);
            // gear number at the curve's start
            float r0=Math.max(1500,PowerCurve.LO),x0=TL+(r0/kk)/vmax*(TR-TL),y0=TB-clamp(force(PowerCurve.at(tq,r0)>0?PowerCurve.at(tq,r0):refNm(r0),kk)/fmax,0,1)*(TB-TT);
            dot(c,x0,y0,10,INK[g]);bold(c,String.valueOf(g),x0,y0+5,14,BG,Paint.Align.CENTER);}
        // best shift speeds: where the next gear pulls as hard as this one
        for(int g=1;g<top;g++){float ka=k(g),kb=k(g+1);if(ka==0||kb==0)continue;boolean found=false;
            for(float v2=10;v2<vmax;v2+=1){
                float fa=forceAtV(tq,ka,v2),fb=forceAtV(tq,kb,v2);if(Float.isNaN(fa)||Float.isNaN(fb))continue;
                float fa2=forceAtV(tq,ka,v2+1),fb2=forceAtV(tq,kb,v2+1);if(Float.isNaN(fa2)||Float.isNaN(fb2))continue;
                if(fa>=fb&&fa2<fb2){shiftMark(c,g,v2,fa,vmax,fmax,true);found=true;break;}}
            if(!found){float vr=prof.redline/ka;float fr=forceAtV(tq,ka,vr-1);if(!Float.isNaN(fr)&&vr<vmax)shiftMark(c,g,vr,fr,vmax,fmax,false);}}   // the next gear never pulls harder: shift at the redline
        text(c,t("○ 이웃 단 곡선이 만나는 속도 = 최적 변속점 (안 만나면 회색 = 레드라인에서)"),TL+8,TT-2,13,FG,Paint.Align.LEFT,Typeface.DEFAULT);
        return b;
    }
    private void shiftMark(Canvas c,int g,float v2,float f,float vmax,float fmax,boolean cross){
        float x=TL+v2/vmax*(TR-TL),y=TB-clamp(f/fmax,0,1)*(TB-TT);
        for(float yy=y;yy<TB;yy+=10)line(c,x,yy,x,Math.min(yy+5,TB),1.5f,INK[g+1]);
        ring(c,x,y,6,2.5f,cross?FG:MUT);text(c,(int)v2+"",x,TB-6-(g%2)*16,13,cross?FG:MUT,Paint.Align.CENTER,num());
    }
    /** Wheel force (kN) of a gear at a speed, NaN when that rpm is outside what the curve (learned or sheet) covers or over the redline. */
    private float forceAtV(float[] tq,float kk,float kmh){
        float r=kmh*kk;if(r<1500||r>prof.redline)return Float.NaN;
        float nm=PowerCurve.at(tq,r);return Float.isNaN(nm)?Float.NaN:force(nm,kk);
    }

    // ---- 3. 파워밴드 ----
    private static final float BL=30,BR=770,BY=100,BH=60;
    private float bx(float rpm){return BL+(rpm-1000)/(rpmMaxS-1000)*(BR-BL);}
    private void band(Canvas c,int acc){
        rpmMaxS=rpmMax();
        String key=pc.version+"/"+acc+"/"+Theme.current().id+"/"+com.veloster.i18n.UiText.language()+"/"+prof.redline+"/"+Telemetry.torqueUnit;
        Bitmap plot=cached(2,key,now);if(plot==null){plot=buildBand(acc);store(2,plot,key,now);}
        c.drawBitmap(plot,0,0,null);
        float rpm=v(0),ps=v(Telemetry.POWER),nm=raw(Telemetry.TORQUE);
        if(!Float.isNaN(rpm)&&rpm>=1000&&rpm<=rpmMaxS){float x=bx(rpm);
            path.reset();path.moveTo(x,BY+BH+4);path.lineTo(x-8,BY+BH+18);path.lineTo(x+8,BY+BH+18);path.close();poly(c,FG);
            line(c,x,BY-6,x,BY+BH,3,FG);
            text(c,Telemetry.format("%,d",Math.round(rpm/10)*10),clamp(x,60,W-60),BY+BH+38,20,FG,Paint.Align.CENTER,num());}
        float[] tq=tqCurve(false),psc=psCurve(false);float tpk=PowerCurve.peak(tq)[0],ppk=PowerCurve.peak(psc)[0];
        card(c,16,254,t("출력"),Float.isNaN(ps)?"—":Telemetry.format("%.0f",ps),"PS",ppk>0&&!Float.isNaN(ps)?ps/ppk:Float.NaN,PSC);
        card(c,408,254,t("토크"),tqText(nm),tqUnit(),tpk>0&&!Float.isNaN(nm)?nm/tpk:Float.NaN,acc);
    }
    private void card(Canvas c,float x,float y,String label,String val,String unit,float frac,int col){
        round(c,x,y,x+376,y+150,8,CELL);outline(c,x,y,x+376,y+150,8,1,EDGE);
        bold(c,label,x+16,y+28,14,col,Paint.Align.LEFT);
        text(c,val,x+16,y+96,72,FG,Paint.Align.LEFT,num());text(c,unit,x+22+width(val,72,num()),y+96,18,MUT,Paint.Align.LEFT,Typeface.DEFAULT);
        String pct=Float.isNaN(frac)?"—":Math.round(frac*100)+"%";
        text(c,pct,x+360,y+96,44,frac>=.95f?GRN:FG,Paint.Align.RIGHT,num());text(c,t("피크 대비"),x+360,y+28,12,MUT,Paint.Align.RIGHT,Typeface.DEFAULT);
        fill(c,x+16,y+116,x+360,y+130,TRACK);if(!Float.isNaN(frac))fill(c,x+16,y+116,x+16+344*clamp(frac,0,1),y+130,frac>=.95f?GRN:col);
    }
    private Bitmap buildBand(int acc){
        Bitmap b=target(2);Canvas c=new Canvas(b);fill(c,0,0,W,H,BG);
        float[] tq=tqCurve(false),psc=psCurve(false);float[] tp=PowerCurve.peak(tq),pp=PowerCurve.peak(psc);
        bold(c,t("파워 밴드"),16,62,15,acc,Paint.Align.LEFT);
        text(c,t("색이 진할수록 토크가 큼 · 파란 띠 = 최대 토크의 95 %↑ · 주황 띠 = 최대 출력의 95 %↑"),784,62,13,MUT,Paint.Align.RIGHT,Typeface.DEFAULT);
        fill(c,BL-4,BY-4,BR+4,BY+BH+4,CELL);
        bandBars(c,BL,BY,BR,BH,tq,tp[0],acc);
        for(int r=1000;r<=rpmMaxS;r+=1000){float x=bx(r);line(c,x,BY+BH,x,BY+BH+(r%2000==0?6:3),1,MUT);if(r%2000==0||r<=2000)text(c,String.valueOf(r/1000),x,BY+BH+(r%2000==0?20:18),13,MUT,Paint.Align.CENTER,Typeface.DEFAULT);}
        float[] bt=PowerCurve.band(tq,.95f),bp=PowerCurve.band(psc,.95f);
        if(!Float.isNaN(bt[0])){fill(c,bx(bt[0]),BY-12,bx(bt[1]),BY-6,acc);bold(c,tqText(tp[0])+" "+tqUnit()+" @"+Math.round(tp[1]/10)*10,(bx(bt[0])+bx(bt[1]))/2,BY-18,14,acc,Paint.Align.CENTER);}
        if(!Float.isNaN(bp[0])){fill(c,bx(bp[0]),BY+BH+50,bx(bp[1]),BY+BH+56,PSC);bold(c,Telemetry.format("%.0f",pp[0])+" PS @"+Math.round(pp[1]/10)*10,(bx(bp[0])+bx(bp[1]))/2,BY+BH+72,14,PSC,Paint.Align.CENTER);}
        // redline
        fill(c,bx(prof.redline),BY,BR,BY+3,RED);
        return b;
    }
    private void bandBars(Canvas c,float l,float y,float r2,float h,float[] tq,float peak,int acc){
        if(peak<=0)return;
        for(int i=0;i<PowerCurve.N;i++){float rpm=PowerCurve.LO+i*PowerCurve.STEP;if(rpm+PowerCurve.STEP>rpmMaxS)break;if(tq[i]<=0)continue;
            float f=clamp(tq[i]/peak,0,1);float x0=l+(rpm-1000)/(rpmMaxS-1000)*(r2-l),x1=l+(rpm+PowerCurve.STEP-1000)/(rpmMaxS-1000)*(r2-l);
            fill(c,x0,y,x1+.5f,y+h,mix(0xff10181d,acc,(float)Math.pow(f,3.2)));}
    }
    /** The one-line band (floating window, race screen): the torque-coloured rpm bar, the rpm now, PS and torque beside it. */
    void miniBand(Canvas c,float x,float y,float w,float h){
        int acc=accent();rpmMaxS=rpmMax();
        String key=pc.version+"/"+acc+"/"+Theme.current().id+"/"+(int)w+"x"+(int)h+"/"+prof.redline;
        if(mini==null||!key.equals(miniKey)){mini=recycle(mini);mini=bitmap((int)w,(int)h);Canvas m=new Canvas(mini);
            float[] tq=tqCurve(false);float pk=PowerCurve.peak(tq)[0];fill(m,0,0,w,h,CELL);bandBars(m,0,0,w,h,tq,pk,acc);
            float[] bt=PowerCurve.band(tq,.95f);if(!Float.isNaN(bt[0]))fill(m,(bt[0]-1000)/(rpmMaxS-1000)*w,h-3,(bt[1]-1000)/(rpmMaxS-1000)*w,h,FG);
            fill(m,(prof.redline-1000)/(rpmMaxS-1000)*w,0,w,2,RED);miniKey=key;}
        c.drawBitmap(mini,x,y,null);
        float rpm=v(0);if(!Float.isNaN(rpm)&&rpm>=1000&&rpm<=rpmMaxS){float cx=x+(rpm-1000)/(rpmMaxS-1000)*w;fill(c,cx-1.5f,y-3,cx+1.5f,y+h+3,FG);}
    }

    // ---- 4. 풀가속 ----
    private static final float RL=62,RR=520,RT=84,RB=372;
    private void runs(Canvas c,int acc){
        rpmMaxS=rpmMax();
        PowerCurve.Run a=pc.cur!=null?pc.cur:pc.last;
        String key=pc.version+"/"+acc+"/"+Theme.current().id+"/"+com.veloster.i18n.UiText.language()+"/"+prof.redline+"/"+Telemetry.torqueUnit+"/"+System.identityHashCode(a)+"/"+(a==null?0:a.n/12)+"/"+System.identityHashCode(pc.best);
        Bitmap plot=cached(3,key,now);if(plot==null){plot=buildRun(acc,a);store(3,plot,key,now);}
        c.drawBitmap(plot,0,0,null);
        // status pill
        boolean rec=pc.recording();
        round(c,RL,50,RL+210,76,6,rec?mix(RED,BG,.6f):CELL);
        if(rec){dot(c,RL+16,63,6,blink(now,600)?RED:mix(RED,BG,.5f));bold(c,t("기록 중")+"  "+Telemetry.format("%.1f",a==null?0:a.seconds())+" s",RL+30,69,15,FG,Paint.Align.LEFT);}
        else bold(c,t("대기 · 가속 페달 80 %↑로 자동 시작"),RL+10,69,13,MUT,Paint.Align.LEFT);
        // right column
        float x=548;PowerCurve.Run b=pc.best;
        runLine(c,x,60,rec?t("지금 런"):t("마지막 런"),a,acc,true);
        if(b!=null&&b!=a)runLine(c,x,200,t("최고 런"),b,acc,false);
        else if(b==null)text(c,t("풀가속하면 여기에 곡선과 기록이 쌓입니다"),x,230,14,MUT,Paint.Align.LEFT,Typeface.DEFAULT);
        PowerCurve.Run r=a!=null?a:b;
        if(r!=null){
            float refP=refPs(r.peakPsRpm>0?r.peakPsRpm:5600);
            float rel=r.peakPs/202.6f;
            bold(c,t("다이노표 대비 출력"),x,350,13,acc,Paint.Align.LEFT);
            text(c,Math.round(rel*100)+"%",x+240,372,40,rel>=1?GRN:FG,Paint.Align.RIGHT,num());
        }
    }
    private void runLine(Canvas c,float x,float y,String title,PowerCurve.Run r,int acc,boolean big){
        round(c,x,y,x+240,y+(big?132:128),8,CELL);outline(c,x,y,x+240,y+(big?132:128),8,1,EDGE);
        bold(c,title,x+12,y+22,13,acc,Paint.Align.LEFT);
        if(r==null){text(c,"—",x+12,y+70,36,MUT,Paint.Align.LEFT,num());return;}
        text(c,Telemetry.format("%.0f",r.peakPs),x+12,y+70,44,FG,Paint.Align.LEFT,num());text(c,"PS @"+Math.round(r.peakPsRpm/10)*10,x+14+width(Telemetry.format("%.0f",r.peakPs),44,num()),y+70,14,MUT,Paint.Align.LEFT,Typeface.DEFAULT);
        text(c,tqText(r.peakNm)+" "+tqUnit()+" @"+Math.round(r.peakNmRpm/10)*10,x+12,y+94,15,FG,Paint.Align.LEFT,num());
        String t1=Float.isNaN(r.t0100)?"—":Telemetry.format("%.1f",r.t0100),t2=Float.isNaN(r.t60120)?"—":Telemetry.format("%.1f",r.t60120);
        text(c,"0-100  "+t1+" s",x+12,y+118,15,Float.isNaN(r.t0100)?MUT:FG,Paint.Align.LEFT,num());text(c,"60-120  "+t2+" s",x+236,y+118,15,Float.isNaN(r.t60120)?MUT:FG,Paint.Align.RIGHT,num());
    }
    private Bitmap buildRun(int acc,PowerCurve.Run a){
        Bitmap b=target(3);Canvas c=new Canvas(b);fill(c,0,0,W,H,BG);
        round(c,RL-46,RT-14,RR+46,RB+34,8,CELL);
        float tt=tqTop();
        for(int k=0;k<=4;k++){float y=RB-(RB-RT)*k/4f;line(c,RL,y,RR,y,1,GRID);text(c,Telemetry.format("%.0f",tt*k/4f),RL-8,y+5,13,acc,Paint.Align.RIGHT,Typeface.DEFAULT);text(c,Telemetry.format("%.0f",PS_TOP*k/4f),RR+8,y+5,13,PSC,Paint.Align.LEFT,Typeface.DEFAULT);}
        for(int r=1000;r<=rpmMaxS;r+=1000){float x=RL+(r-1000)/(rpmMaxS-1000)*(RR-RL);line(c,x,RT,x,RB,1,GRID);text(c,String.valueOf(r/1000),x,RB+20,13,MUT,Paint.Align.CENTER,Typeface.DEFAULT);}
        // dyno sheet (dots), best run (dim), this run (bright)
        float px=Float.NaN,py=0,qx=Float.NaN,qy=0;int k=0;
        for(float r=1000;r<=Math.min(rpmMaxS,7000);r+=100){
            float x=RL+(r-1000)/(rpmMaxS-1000)*(RR-RL),y=RB-clamp(tqDisp(refNm(r))/tt,0,1)*(RB-RT),y2=RB-clamp(refPs(r)/PS_TOP,0,1)*(RB-RT);
            if(!Float.isNaN(px)&&(k++%3)!=2){line(c,px,py,x,y,2,mix(acc,BG,.4f));line(c,qx,qy,x,y2,2,mix(PSC,BG,.4f));}
            px=x;py=y;qx=x;qy=y2;}
        if(pc.best!=null&&pc.best!=a)runCurves(c,pc.best,true,acc,tt);
        if(a!=null)runCurves(c,a,false,acc,tt);
        text(c,"x1000 rpm",(RL+RR)/2,RB+36,12,MUT,Paint.Align.CENTER,Typeface.DEFAULT);
        text(c,tqUnit(),RL-8,RT-18,13,acc,Paint.Align.RIGHT,Typeface.DEFAULT);text(c,"PS",RR+8,RT-18,13,PSC,Paint.Align.LEFT,Typeface.DEFAULT);
        return b;
    }
    private void runCurves(Canvas c,PowerCurve.Run r,boolean dim,int acc,float tt){
        for(int pass=0;pass<2;pass++){boolean tq=pass==0;int col=tq?acc:PSC;if(dim)col=mix(col,BG,.55f);
            Path pa=new Path();boolean on=false;int n=Math.min(r.n,PowerCurve.MAXPTS);float lastX=-1;
            for(int i=0;i<n;i++){float rpm=r.rpm[i];if(rpm<1000||rpm>rpmMaxS)continue;
                float x=RL+(rpm-1000)/(rpmMaxS-1000)*(RR-RL);if(x<lastX+1.5f)continue;lastX=x;   // one point a screen pixel and a half
                float y=tq?RB-clamp(tqDisp(r.nm[i])/tt,0,1.02f)*(RB-RT):RB-clamp(r.ps[i]/PS_TOP,0,1.02f)*(RB-RT);
                if(!on){pa.moveTo(x,y);on=true;}else pa.lineTo(x,y);}
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dim?2:3.5f);p.setColor(col(col));c.drawPath(pa,p);p.setStyle(Paint.Style.FILL);}
    }
}
