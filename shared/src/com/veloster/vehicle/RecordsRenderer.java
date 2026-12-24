package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * 기록 (owner 2026-12-23, the draft that keeps the arrangement): the five runs (0→100 · 60→100 · 80→120 · 100→0 · 400 m) on top, this drive's
 * peaks below (the 6MT has no clutch temperatures: five). Yellow is this drive's best, both the runs' and the peaks'; the accent
 * a run being timed; a run's bar is as long as it took, this drive's best at two thirds, so shorter is quicker. Figures from
 * DriveStats and 기록실 (Records); a tap on the runs opens 기록실 (TAP). 폰 세로 (port): the same cards, 0→100 wide on top
 * and the others two by two (Pages.ownPort).
 */
public final class RecordsRenderer extends PlateKit {
    private static final int N=5;
    private static final String[] TITLE={"0→100","60→100","80→120","100→0","400"},HINT={"정지에서 출발","달리면서 가속","달리면서 가속","100에서 급제동","정지에서 출발"};
    private static final long NEW_MS=8000;
    private final DriveStats none=new DriveStats();
    public void draw(Canvas c,Telemetry.Sample[] samples,DriveStats stats,long time,VehicleProfile v){frame(c,samples,null,stats==null?none:stats,v,time,null);}

    // ---- the runs: now this one's figure (its time so far while it runs), best this drive's, all 기록실's; fresh: a best made just now ----
    private static final class Ev{boolean live,fresh;float now,best,all;String sub="";}
    private final Ev[] ev={new Ev(),new Ev(),new Ev(),new Ev(),new Ev()};
    private final String[][] list=new String[N][];   // 기록실's list as last read: made a number again when it changes
    private void read(){
        for(int i=0;i<N;i++){Ev e=ev[i];long at;String[] l=Records.entries(Records.SHOWN[i]);if(l!=list[i]){list[i]=l;e.all=Records.best(Records.SHOWN[i]);}
            if(i<3){e.live=st.running[i];at=st.finishedAt[i];e.best=st.best[i];e.now=e.live?(now-st.runStart[i])/1000f:st.last[i];}
            else if(i==3){e.live=st.brakeRunning;at=st.brakeFinishedAt;e.best=st.brakeBestM;e.now=e.live?(now-st.brakeStart)/1000f:st.brakeLastM;
                e.sub=e.live||Float.isNaN(st.brakeLastS)?"":fmt("%.2f",st.brakeLastS)+" "+t("초");}
            else{e.live=st.quarterRunning;at=st.quarterFinishedAt;e.best=st.quarterBestS;e.now=e.live?(now-st.quarterStart)/1000f:st.quarterLastS;
                e.sub=e.live?fmt("%.0f",st.quarterDist)+" m":Float.isNaN(st.quarterTrap)?"":fmt("%.0f",st.quarterTrap)+" km/h";}
            e.fresh=!e.live&&at!=0&&now-at<NEW_MS&&e.now==e.best;}
    }
    private String big(int i){Ev e=ev[i];return fmt(e.live||i==3?"%.1f":"%.2f",e.now);}
    private static String best(int i,float v){return fmt(i==3?"%.1f":"%.2f",v);}
    private String unit(int i){return i==3&&!ev[i].live?"m":t("초");}
    private String note(int i){return t(ev[i].fresh?"새 기록":ev[i].live?"측정하는 중":HINT[i]);}
    private int noteInk(int i){return ev[i].live?acc:ev[i].fresh?YEL:mut;}
    private int ink(int i){Ev e=ev[i];return e.live?acc:e.fresh?YEL:on(e.now);}
    private void head(Canvas c,int i,float x,float y,float size,float small,int color,int unit){text(c,TITLE[i],x,y,size,color,LEFT,BOLD);text(c,i==4?"m":"km/h",x+width(TITLE[i],size,BOLD)+size*.3f,y,small,unit,LEFT,REG);}
    /** A card's head while its run is timed (accent) or has just made a new best (yellow). */
    private boolean band(Canvas c,int i,float l,float t,float rr,float b,float h){Ev e=ev[i];if(!e.live&&!e.fresh)return false;
        c.save();c.clipRect(l,t,rr,t+h);rr(c,l,t,rr,b,Look.R_CARD,e.live?acc:YEL);c.restore();return true;}
    private int bandInk(int i){return ev[i].live?onAcc():0xff14110a;}
    private void compare(Canvas c,int i,float x,float y,float w,float h){
        Ev e=ev[i];if(Float.isNaN(e.now)||i==3&&e.live)return;
        cut(c,x,x+w*clamp(Float.isNaN(e.best)?e.now/30:e.now/e.best*2/3,0,1),x,y,x+w,y+h,h/2,acc);
        if(!Float.isNaN(e.best))rect(c,x+w*2/3-1.5f,y-h*2/3,x+w*2/3+1.5f,y+h*5/3,YEL);
    }

    // ---- this drive's peaks ----
    private static final String[] PN={"횡가속","감속","부스트","회전수","속도","클러치 홀수 · 짝수"},PU={"G","G","bar","rpm","km/h","°C"},LONG={"0.00","0.00","+0.00","0000","000"};
    private int peaks(){return prof.trans==VehicleProfile.Trans.MT?5:6;}
    /** Peak k; 5 and 6: the odd and the even clutch, one cell. */
    private float pv(int k){switch(k){case 0:return st.maxLat;case 1:return st.maxDecel;case 2:return st.maxBoost;case 3:return st.maxRpm;case 4:return st.maxSpeed;case 5:return st.maxClutchOdd;default:return st.maxClutchEven;}}
    private float top(int k){switch(k){case 0:case 1:return 1.2f;case 2:return boostTop();case 3:return prof.maxRpm;case 4:return 260;default:return 200;}}
    private int pink(int k){int l=k<5?0:Telemetry.clutchLevel(pv(k));return l==2?red:l==1?AMB:on(pv(k));}
    /** The number at x, its bar from y2 (h tall, w wide) with the yellow end. */
    private void peak(Canvas c,int k,float x,float y,float size,float unit,float y2,float w,float h){
        float v=pv(k);String q=fmt(k<2?"%.2f":k==2?"%+.2f":"%.0f",k==3?RpmText.step(v):v);val(c,q,x,y,size,pink(k),LEFT);
        if(k<5)text(c,PU[k],x+wide(q,size)+unit*.4f,y,unit,mut,LEFT,REG);else if(!Float.isNaN(v))deg(c,q,x,y,size);
        float e=x+w*(Float.isNaN(v)?0:clamp(v/top(k),0,1));if(e>x){cut(c,x,e,x,y2,x+w,y2+h,h/2,acc);rect(c,e-1.5f,y2-3,e+1.5f,y2+h+3,YEL);}
    }

    @Override protected void ground(Canvas c){
        rect(c,0,52,800,port?2000:480,bg);if(port){portGround(c);return;}
        for(int i=0;i<N;i++){float l=ax(i);plate(c,l,AT,l+AW,AB);head(c,i,l+13,AT+26,17,13,fg,mut);rr(c,l+13,AT+144,l+AW-13,AT+150,3,trk);
            name(c,"주행 최고",l+13,AT+177,13,mut,LEFT);name(c,"역대 최고",l+13,AT+203,13,mut,LEFT);}
        plate(c,12,BT,788,BB);name(c,"이번 주행 최고값",26,BT+27,14,YEL,LEFT);if(Records.kept())text(c,t("측정 칸을 누르면 기록실"),774,BT+27,13,mut,RIGHT,REG);   // the car's; the phone has none to open
        place();for(int k=0;k<peaks();k++){fitText(c,t(PN[k]),px[k],BT+66,14,pw[k]+8,soft,LEFT,BOLD);if(k<5)rr(c,px[k],BT+132,px[k]+pw[k],BT+138,3,trk);else for(int z=0;z<2;z++)rr(c,px[k]+z*(half(k)+12),BT+132,px[k]+z*(half(k)+12)+half(k),BT+138,3,trk);}
    }
    @Override protected void live(Canvas c){
        read();if(port){portLive(c);return;}
        for(int i=0;i<N;i++){Ev e=ev[i];float l=ax(i),rr=l+AW-13;
            if(band(c,i,l,AT,l+AW,AB,40))head(c,i,l+13,AT+26,17,13,bandInk(i),bandInk(i));
            val(c,big(i),rr,AT+100,50,ink(i),RIGHT);text(c,unit(i),rr,AT+123,14,mut,RIGHT,REG);if(e.sub.length()>0)text(c,e.sub,l+13,AT+123,14,e.live?acc:soft,LEFT,REG);
            compare(c,i,l+13,AT+144,AW-26,6);
            val(c,best(i,e.best),rr,AT+178,20,Float.isNaN(e.best)?mut:YEL,RIGHT);val(c,best(i,e.all),rr,AT+204,20,on(e.all),RIGHT);
            text(c,note(i),l+13,AB-12,13,noteInk(i),LEFT,e.fresh?BOLD:REG);}
        for(int k=0;k<peaks();k++)if(k<5)peak(c,k,px[k],BT+112,38,13,BT+132,pw[k],6);else for(int z=0;z<2;z++)peak(c,5+z,px[k]+z*(half(k)+12),BT+112,38,13,BT+132,half(k),6);
    }
    private static final float AT=60,AB=300,BT=308,BB=468,AW=148.8f;static final float[] TAP={0,AT,800,AB};
    private static float ax(int i){return 12+156.8f*i;}
    /** The peaks in one row: each as wide as its longest number or its name, the same gap between (measured with the still part). */
    private final float[] px=new float[6],pw=new float[6];
    private float half(int k){return (pw[k]-12)/2;}
    private void place(){
        int n=peaks();float sum=0;
        for(int k=0;k<n;k++){pw[k]=k==5?2*(wide("000",38)+10)+12:Math.max(wide(LONG[k],38)+5+width(PU[k],13,REG),width(t(PN[k]),14,BOLD));sum+=pw[k];}
        for(int k=0;k<n;k++)px[k]=k==0?26:px[k-1]+pw[k-1]+(748-sum)/(n-1);
    }

    // ---- 폰 세로, 800 wide from under the header down ----
    private static final float P0=58,P1=388,P2=690,P3=992,PH=290;
    private static float gx(int i){return i%2==1?12:406;}
    private static float gy(int i){return i<3?P1:P2;}
    /** The peaks three to a row, the 6MT's last two sharing theirs. */
    private int inRow(int k){return k<3||peaks()==6?3:2;}
    private float cw(int k){int n=inRow(k);return (728-24*(n-1))/n;}
    private float cx(int k){return 36+k%3*(cw(k)+24);}
    private void portGround(Canvas c){
        plate(c,12,P0,788,P0+318);head(c,0,36,P0+46,40,26,fg,mut);firm(c,t("주행 최고"),580,P0+102,26,mut,LEFT);firm(c,t("역대 최고"),580,P0+196,26,mut,LEFT);rr(c,36,P0+276,764,P0+288,6,trk);
        for(int i=1;i<N;i++){float l=gx(i),t=gy(i);plate(c,l,t,l+382,t+PH);head(c,i,l+24,t+42,34,22,fg,mut);rr(c,l+24,t+178,l+358,t+188,5,trk);name(c,"주행 최고",l+24,t+224,22,mut,LEFT);name(c,"역대 최고",l+150,t+224,22,mut,LEFT);}
        plate(c,12,P3,788,P3+383);firm(c,t("이번 주행 최고값"),36,P3+48,28,YEL,LEFT);
        for(int k=0;k<peaks();k++){float x=cx(k),y=P3+k/3*162,w=cw(k);firm=true;fitText(c,t(PN[k]),x,y+100,26,w,soft,LEFT,BOLD);firm=false;
            if(k<5)rr(c,x,y+180,x+w,y+188,4,trk);else for(int z=0;z<2;z++)rr(c,x+z*(w+12)/2,y+180,x+z*(w+12)/2+(w-12)/2,y+188,4,trk);}
    }
    private void portLive(Canvas c){
        if(band(c,0,12,P0,788,P0+318,64))head(c,0,36,P0+46,40,26,bandInk(0),bandInk(0));
        firm(c,note(0),764,P0+44,26,ev[0].live||ev[0].fresh?bandInk(0):mut,RIGHT);
        val(c,big(0),500,P0+240,190,ink(0),RIGHT);text(c,unit(0),512,P0+240,34,mut,LEFT,REG);
        val(c,best(0,ev[0].best),580,P0+150,52,Float.isNaN(ev[0].best)?mut:YEL,LEFT);val(c,best(0,ev[0].all),580,P0+244,52,on(ev[0].all),LEFT);
        compare(c,0,36,P0+276,728,12);
        for(int i=1;i<N;i++){Ev e=ev[i];float l=gx(i),t=gy(i);
            if(band(c,i,l,t,l+382,t+PH,58))head(c,i,l+24,t+42,34,22,bandInk(i),bandInk(i));
            fitText(c,note(i),l+358,t+41,22,322-width(TITLE[i],34,BOLD)-10-width(i==4?"m":"km/h",22,REG),e.live||e.fresh?bandInk(i):mut,RIGHT,e.live||e.fresh?BOLD:REG);
            text(c,unit(i),l+358,t+154,26,mut,RIGHT,REG);val(c,big(i),l+350-Math.max(width(t("초"),26,REG),width("m",26,REG)),t+154,102,ink(i),RIGHT);
            compare(c,i,l+24,t+178,334,10);
            val(c,best(i,e.best),l+24,t+264,38,Float.isNaN(e.best)?mut:YEL,LEFT);val(c,best(i,e.all),l+150,t+264,38,on(e.all),LEFT);
            if(e.sub.length()>0)text(c,e.sub,l+358,t+264,22,e.live?acc:soft,RIGHT,REG);}
        for(int k=0;k<peaks();k++){float x=cx(k),y=P3+k/3*162,w=cw(k);
            if(k<5)peak(c,k,x,y+162,70,24,y+180,w,8);else for(int z=0;z<2;z++)peak(c,5+z,x+z*(w+12)/2,y+162,58,24,y+180,(w-12)/2,8);}
    }
}
