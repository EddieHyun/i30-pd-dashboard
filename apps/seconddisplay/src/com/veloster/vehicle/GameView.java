package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.i30pd.seconddisplay.GameStore;
import com.i30pd.seconddisplay.Games;
import com.i30pd.seconddisplay.LapGame;
import com.i30pd.seconddisplay.PitGame;
import com.i30pd.seconddisplay.ParkGame;
import com.i30pd.seconddisplay.SmoothCombo;

/** The two game pages, laid out for any phone shape under the top bar, edge to edge: 매끄러움 콤보 over the Arcade scene
 *  (PixelCluster with its HUD off: the car's paint, weather, sky) and 서킷 한 바퀴 on the circuit baked once into pixel
 *  art. 8-bit look: the dashboard's 5 x 7 pixel font for numbers, opaque boxes with white borders, no blinking. Draws what
 *  Games holds; the only thing it decides is where the tap areas are (Games.btn). */
public final class GameView {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG),px=new Paint(0);private final RectF r=new RectF();
    { px.setFilterBitmap(false); }   // 8-bit art scaled up stays square pixels (Android 9+ filters by default)
    private final PixelCluster scene=new PixelCluster(true),road=new PixelCluster(true);{scene.hud=false;road.hud=false;road.padWheel=0;}
    private Bitmap sceneBmp,trackBmp;private Canvas sceneCanvas;private final android.graphics.Rect src=new android.graphics.Rect();private int trackOf=-1;
    // the 8-bit dashboard's inks (PixelCluster) and the dashboard's palette (PitRenderer, RaceRenderer) for the text and boxes;
    // text(), pix() and panel() pass them through the theme (yellow, green, red: semantic, left as they are)
    static final int BG=0xff000000,W=PixelCluster.W,Y=PixelCluster.Y,GREEN=RaceRenderer.GREEN,RED=PixelCluster.N_RED,DIM=RaceRenderer.TRACK,MUTED=PitRenderer.MUTED,BOX=PitRenderer.PANEL;
    private static int T(int c){return Theme.current().map(c);}
    private float u;

    /** One game page into w x h (the area under the bar). */
    public void draw(Canvas c,Games g,int game,int w,int h,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        u=Math.min(w,h)/480f;
        px.setColor(BG);c.drawRect(0,0,w,h,px);
        synchronized(g){if(game==Games.SMOOTH)smooth(c,g,w,h,q,model,prof,now);else if(game==Games.CONES)cones(c,g,w,h,q,model,prof,now);else if(game==Games.PIT)pit(c,g,w,h);else if(game==Games.PARK)park(c,g,w,h,now);else lap(c,g,w,h,now);}
    }
    /** A short line over any page for a few seconds (the lap game shut). */
    public void notice(Canvas c,int w,int h,String s){u=Math.min(w,h)/480f;plate(c,w/2f,h*.5f,s,24*u,Y);}
    public void trim(){if(sceneBmp!=null)sceneBmp.recycle();sceneBmp=null;sceneCanvas=null;if(trackBmp!=null)trackBmp.recycle();trackBmp=null;trackOf=-1;}

    // ---- 매끄러움 콤보 ----
    private void smooth(Canvas c,Games g,int w,int h,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        SmoothCombo d=g.drive;
        if(d!=null&&!g.still(now)){driving(c,g,d,w,h,q,model,prof,now);return;}
        if(d!=null){summary(c,g,w,h,"이번 주행 · 정차",d.pct(),d.best,d.rings,d.cells,d.km(),d,null,g.care==null?null:g.care.result());return;}
        if(g.last!=null){SmoothCombo l=g.last;summary(c,g,w,h,g.lastBest?"지난 주행 · 최고 콤보":"지난 주행",l.pct(),l.best,l.rings,l.cells,l.km(),l,null,g.lastCare);return;}
        GameStore.Drive s=g.store.drives.isEmpty()?null:g.store.drives.get(g.store.drives.size()-1);
        if(s!=null){summary(c,g,w,h,"지난 주행",s.pct(),s.best,s.rings,s.cells,s.km,null,s,s.care);return;}
        sceneBox(c,scene,0,0,w,h,q,model,prof,now);
        plate(c,w/2f,h/2f,"주행 시작 시 자동",22*u,W);
    }
    private void driving(Canvas c,Games g,SmoothCombo d,int w,int h,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        float m=u*6;
        if(h>w){
            float hc=h*.22f,hs=Math.min(w*428f/800,h*.36f),hk=h*.12f,y2=hc+hs,y3=y2+hk,half=w/2f;
            panel(c,m,m,w-m,hc-m);combo(c,d,m,m,w-m,hc-m);
            sceneBox(c,scene,0,hc,w,y2,q,model,prof,now);
            panel(c,m,y2+m,w-m,y3);cells(c,d,m,y2+m,w-m,y3,10);
            panel(c,m,y3+m,half-m/2,h-m);gCircle(c,d,(m+half)/2,(y3+h)/2,Math.min(half-2*m,h-y3-2*m)*.4f);
            panel(c,half+m/2,y3+m,w-m,h-m);ring(c,d,half,y3+m,w-m,h-m-u*40);
        }else{
            float ws=Math.min(w*.58f,h*800f/428),x0=ws+m,mid=(x0+w-m)/2;
            sceneBox(c,scene,0,0,ws,h,q,model,prof,now);
            panel(c,x0,m,w-m,h*.36f);combo(c,d,x0,m,w-m,h*.36f);
            panel(c,x0,h*.36f+m,w-m,h*.62f);cells(c,d,x0,h*.36f+m,w-m,h*.62f,5);
            float yb=h*.62f+m;
            panel(c,x0,yb,mid-m/2,h-m);gCircle(c,d,(x0+mid)/2,(yb+h-m)/2,Math.min(mid-x0,h-m-yb)*.4f);
            panel(c,mid+m/2,yb,w-m,h-m);ring(c,d,mid,yb,w-m,h-m-u*40);
        }
        chip(c,w,h,g.fresh(now)?"터치 잠김":"연결 끊김");
    }
    private void combo(Canvas c,SmoothCombo d,float l,float t,float rr,float b){
        float hh=b-t,f=Math.max(1,(int)(hh*.5f/7)),lf=Math.max(1,(int)(hh*.14f/7));
        pix(c,"COMBO",(l+rr)/2,t+hh*.10f+7*lf,lf,Y,1);
        String n="x"+d.combo;f=Math.min(f,(rr-l)*.9f/(n.length()*6));
        pix(c,n,(l+rr)/2,t+hh*.34f+7*f,f,d.combo>0?W:MUTED,1);
    }
    /** This kilometre's 10 cells (green ring, red missed, dark to come), in rows of perRow. */
    private void cells(Canvas c,SmoothCombo d,float l,float t,float rr,float b,int perRow){
        int rows=10/perRow,done=d.kmDone();float gx=u*8,cw=(rr-l-gx*(perRow+1))/perRow,ch=(b-t-gx*(rows+1))/rows,s=Math.min(cw,ch);
        float ox=l+(rr-l-(s*perRow+gx*(perRow-1)))/2,oy=t+(b-t-(s*rows+gx*(rows-1)))/2;
        for(int i=0;i<10;i++){int k=i<done?d.km[i]:0;px.setColor(k==1?GREEN:k==2?RED:T(DIM));
            float x=ox+(i%perRow)*(s+gx),y=oy+(i/perRow)*(s+gx);c.drawRect(x,y,x+s,y+s,px);}
    }
    private void ring(Canvas c,SmoothCombo d,float l,float t,float rr,float b){
        float hh=b-t,lf=Math.max(1,(int)(hh*.08f/7)),f=Math.max(1,(int)(hh*.3f/7));
        String n=String.valueOf(d.rings);f=Math.min(f,(rr-l)*.85f/(n.length()*6));
        float cy=t+hh*.5f;
        pix(c,"RING",(l+rr)/2,cy-7*f*.5f-lf*3,lf,MUTED,1);
        pix(c,n,(l+rr)/2,cy+7*f*.6f,f,W,1);
    }
    /** G now inside the 0.25 ring (the smooth zone), a square block like the HUD's. */
    private void gCircle(Canvas c,SmoothCombo d,float cx,float cy,float rad){
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(2,u*2));p.setColor(MUTED);c.drawCircle(cx,cy,rad,p);
        c.drawLine(cx-rad,cy,cx+rad,cy,p);c.drawLine(cx,cy-rad,cx,cy+rad,p);
        float k=rad/0.6f;boolean ok=!Double.isNaN(d.lat)&&!Double.isNaN(d.lon);double gg=ok?Math.hypot(d.lat,d.lon):0;
        p.setStrokeWidth(Math.max(3,u*4));p.setColor(gg<SmoothCombo.G_MAX?GREEN:RED);c.drawCircle(cx,cy,(float)(SmoothCombo.G_MAX*k),p);p.setStyle(Paint.Style.FILL);
        if(!ok)return;
        float x=cx+(float)(Math.max(-.6,Math.min(.6,d.lat))*k),y=cy-(float)(Math.max(-.6,Math.min(.6,d.lon))*k),s=Math.max(4,u*9);
        px.setColor(gg<SmoothCombo.G_MAX?GREEN:RED);c.drawRect(x-s,y-s,x+s,y+s,px);
    }
    /** 0 km/h or the drive's end: the score, the best combo, rings, distance, the breaks, the last seven drives. */
    private void summary(Canvas c,Games g,int w,int h,String title,int pct,int best,int rings,int cells,double km,SmoothCombo live,GameStore.Drive kept,int[] care){
        boolean port=h>w;float m=u*6;
        // panels: score | stats, breaks | history (portrait: stacked)
        float[] A,S,B,H;
        if(port){float y1=h*.38f,y2=h*.52f,y3=h*.74f;A=new float[]{m,m,w-m,y1};S=new float[]{m,y1+m,w-m,y2};B=new float[]{m,y2+m,w-m,y3};H=new float[]{m,y3+m,w-m,h-m};}
        else{float xm=w*.52f,y1=h*.70f,y2=h*.5f;A=new float[]{m,m,xm-m/2,y1};S=new float[]{m,y1+m,xm-m/2,h-m};B=new float[]{xm+m/2,m,w-m,y2};H=new float[]{xm+m/2,y2+m,w-m,h-m};}
        boolean anyCare=false;if(care!=null)for(int x:care)if(x>=0)anyCare=true;
        float[] C=null;if(anyCare){float mid=(B[0]+B[2])/2;C=new float[]{mid+m/2,B[1],B[2],B[3]};B=new float[]{B[0],B[1],mid-m/2,B[3]};}
        for(float[] r0:new float[][]{A,S,B,H,C})if(r0!=null)panel(c,r0[0],r0[1],r0[2],r0[3]);
        if(C!=null)care(c,g,care,C);
        text(c,title,A[0]+u*14,A[1]+u*32,20*u,MUTED,Paint.Align.LEFT);
        float aw=A[2]-A[0],ah=A[3]-A[1],cx=(A[0]+A[2])/2;
        String n=pct+"%";float f=Math.min(Math.max(1,(int)(ah*.42f/7)),aw*.8f/(n.length()*6));
        float base=A[1]+u*44+(ah-u*44-7*f-u*34)/2+7*f;
        pix(c,n,cx,base,f,W,1);
        text(c,"매끄러움",cx,base+u*30,20*u,MUTED,Paint.Align.CENTER);
        float sw=(S[2]-S[0])/3,sy=(S[1]+S[3])/2;
        stat(c,S[0]+sw*.5f,sy,"최고 콤보",String.valueOf(best));stat(c,S[0]+sw*1.5f,sy,"링",rings+"/"+cells);stat(c,S[0]+sw*2.5f,sy,"km",String.format(java.util.Locale.US,"%.1f",km));
        text(c,"끊김",B[0]+u*14,B[1]+u*30,18*u,MUTED,Paint.Align.LEFT);
        int[] cnt=live!=null?live.counts():kept.breaks;int lines=0;float lh=Math.max(u*26,(B[3]-B[1]-u*46)/4),ly=B[1]+u*44+lh*.75f;
        if(live!=null)for(int i=live.breaks.size()-1;i>=0&&lines<4&&ly<B[3]-u*6;i--,lines++,ly+=lh){SmoothCombo.Break b=live.breaks.get(i);
            text(c,SmoothCombo.NAMES[b.kind],B[0]+u*14,ly,20*u,W,Paint.Align.LEFT);
            text(c,String.format(java.util.Locale.US,b.kind==SmoothCombo.BRAKE||b.kind==SmoothCombo.PEDAL?"%.0f %s":"%.2f %s",b.val,SmoothCombo.UNITS[b.kind]),B[2]-u*14,ly,20*u,Y,Paint.Align.RIGHT);}
        else for(int k=0;k<cnt.length&&lines<4&&ly<B[3]-u*6;k++)if(cnt[k]>0){text(c,SmoothCombo.NAMES[k],B[0]+u*14,ly,20*u,W,Paint.Align.LEFT);text(c,cnt[k]+"회",B[2]-u*14,ly,20*u,Y,Paint.Align.RIGHT);ly+=lh;lines++;}
        if(lines==0)text(c,"없음",(B[0]+B[2])/2,(B[1]+B[3])/2+u*14,22*u,GREEN,Paint.Align.CENTER);
        history(c,g,H[0],H[1],H[2],H[3]);
    }
    /** 차 아끼기: the badges this drive judged (a lit block earned, a dark one missed), each one's total, and the title. */
    private void care(Canvas c,Games g,int[] care,float[] C){
        int t=com.i30pd.seconddisplay.CarCare.title(g.store.earned);
        text(c,t>=0?"칭호 · "+com.i30pd.seconddisplay.CarCare.NAMES[t]:"차 아끼기",C[0]+u*14,C[1]+u*30,18*u,t>=0?Y:MUTED,Paint.Align.LEFT);
        int n=0;for(int x:care)if(x>=0)n++;
        float lh=Math.max(u*24,Math.min(u*40,(C[3]-C[1]-u*46)/Math.max(1,n))),y=C[1]+u*44+lh*.75f,s=u*7;
        for(int i=0;i<care.length;i++){if(care[i]<0||y>C[3]-u*4)continue;
            px.setColor(care[i]==1?GREEN:T(DIM));c.drawRect(C[0]+u*14,y-u*7-s,C[0]+u*14+2*s,y-u*7+s,px);
            text(c,com.i30pd.seconddisplay.CarCare.NAMES[i],C[0]+u*36,y,18*u,care[i]==1?W:MUTED,Paint.Align.LEFT);
            text(c,g.store.earned[i]+"회",C[2]-u*14,y,18*u,Y,Paint.Align.RIGHT);y+=lh;}
    }
    private void stat(Canvas c,float x,float y,String label,String v){
        text(c,v,x,y,30*u,W,Paint.Align.CENTER);text(c,label,x,y+u*28,16*u,MUTED,Paint.Align.CENTER);
    }
    /** The last seven drives' score, oldest left. */
    private void history(Canvas c,Games g,float l,float t,float rr,float b){
        text(c,"지난 7번",l+u*14,t+u*30,18*u,MUTED,Paint.Align.LEFT);
        java.util.List<GameStore.Drive> ds=g.store.drives;int n=Math.min(7,ds.size());if(n==0)return;
        float top=t+u*44,bot=b-u*30,slot=(rr-l-u*20)/7,bw=slot*.6f;
        for(int i=0;i<n;i++){GameStore.Drive d=ds.get(ds.size()-n+i);float x=l+u*10+slot*i+(slot-bw)/2,y=bot-(bot-top)*d.pct()/100f;
            px.setColor(i==n-1?GREEN:T(PitRenderer.BLUE));c.drawRect(x,Math.min(bot-2,y),x+bw,bot,px);
            text(c,String.valueOf(d.pct()),x+bw/2,bot+u*22,15*u,W,Paint.Align.CENTER);}
    }

    // ---- 콘 피하기: the dashboard's 장애물 피하기 (ArcadeGame in PixelCluster), played by touch ----
    private void cones(Canvas c,Games g,int w,int h,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        ArcadeGame G=road.game;boolean port=h>w,parked=g.parked(now);
        if(!parked&&G.state!=ArcadeGame.IDLE)G.state=ArcadeGame.IDLE;   // shut: the run is dropped
        int was=G.state;
        road.padParked=parked;road.padWheel=g.coneSteer*90f;road.padGo=g.coneWant&&(G.state==ArcadeGame.IDLE||G.state==ArcadeGame.COUNT||G.state==ArcadeGame.OVER);
        float bw=port?w/2f:w*.15f,bh=port?h*.2f:h,al=port?0:bw,ar=port?w:w-bw,ab=port?h-bh:h;
        sceneBox(c,road,al,0,ar,ab,q,model,prof,now);
        if(G.state==ArcadeGame.PLAY)g.coneWant=false;
        if(was!=ArcadeGame.OVER&&G.state==ArcadeGame.OVER)g.conesOver(G.dist);
        g.conesPlaying=G.state==ArcadeGame.PLAY||G.state==ArcadeGame.COUNT;
        boolean play=G.state==ArcadeGame.PLAY;
        float[] lb=port?new float[]{0,h-bh,w/2f,h}:new float[]{0,0,bw,h},rb=port?new float[]{w/2f,h-bh,w,h}:new float[]{w-bw,0,w,h};
        g.btn[Games.B_LEFT]=null;g.btn[Games.B_RIGHT]=null;
        button(c,lb,"◀",play&&g.coneSteer<0);button(c,rb,"▶",play&&g.coneSteer>0);
        px.setColor(T(BOX));c.drawRect(al,0,ar,u*84,px);   // the HUD strip: the moon and stars never under the numbers
        for(int i=0;i<3;i++){px.setColor(i<G.hp||G.state!=ArcadeGame.PLAY?RED:T(DIM));float x=al+u*14+i*u*26;c.drawRect(x,u*12,x+u*18,u*28,px);}
        pix(c,String.format(java.util.Locale.US,"%.2fKM",G.on()?G.dist:0),al+u*14,u*70,4*u,W,0);
        double best=g.store.score("cones");
        pix(c,"BEST",ar-u*14,u*30,2*u,Y,2);pix(c,Double.isNaN(best)?"-.--KM":String.format(java.util.Locale.US,"%.2fKM",best),ar-u*14,u*70,4*u,Y,2);
        float cx=(al+ar)/2,cy=ab/2;
        if(G.state==ArcadeGame.COUNT){pix(c,String.valueOf(G.count(now)),cx,cy+14*u,8*u,Y,1);g.btn[Games.B_CENTER]=null;return;}
        if(play){g.btn[Games.B_CENTER]=null;if(now-G.hitAt<900)pix(c,"CRASH!",cx,cy,6*u,RED,1);return;}
        boolean over=G.state==ArcadeGame.OVER||!Double.isNaN(g.coneLast);
        float pw=Math.min((ar-al)*.8f,u*330),ph=u*150;float[] cb={cx-pw/2,cy-ph/2,cx+pw/2,cy+ph/2};g.btn[Games.B_CENTER]=cb;
        px.setColor(BG);c.drawRect(cb[0],cb[1],cb[2],cb[3],px);frame(c,cb);
        if(over){pix(c,String.format(java.util.Locale.US,"%.2fKM",g.coneLast),cx,cb[1]+u*52,4*u,g.coneBest?Y:W,1);text(c,g.coneBest?"새 기록":"끝",cx,cb[1]+u*84,20*u,g.coneBest?Y:MUTED,Paint.Align.CENTER);}
        else{text(c,"콘 피하기",cx,cb[1]+u*46,26*u,W,Paint.Align.CENTER);text(c,"◀ ▶ 피하기",cx,cb[1]+u*84,20*u,MUTED,Paint.Align.CENTER);}
        px.setColor(g.coneWant?DIM:GREEN);c.drawRect(cb[0]+u*10,cb[3]-u*52,cb[2]-u*10,cb[3]-u*10,px);
        text(c,over?"한 판 더":"시작",cx,cb[3]-u*22,24*u,g.coneWant?W:BG,Paint.Align.CENTER);
    }
    // ---- 핏스톱: the car from above (four tyres) and one gauge; a tap anywhere stops the needle ----
    private void pit(Canvas c,Games g,int w,int h){
        PitGame P=g.pit;boolean port=h>w,play=P.state==PitGame.PLAY;java.util.Locale L=java.util.Locale.US;
        px.setColor(0xff1a1d26);c.drawRect(0,0,w,h,px);   // the pit floor
        float hud=u*84;px.setColor(T(BOX));c.drawRect(0,0,w,hud,px);
        pix(c,String.format(L,"%.1fs",P.state==PitGame.READY?0:P.t),u*14,u*70,4*u,P.state==PitGame.OVER?RED:W,0);
        double best=g.store.score("pit");pix(c,"BEST",w-u*14,u*30,2*u,Y,2);pix(c,Double.isNaN(best)?"--.-s":String.format(L,"%.1fs",best),w-u*14,u*70,4*u,Y,2);
        // the car (top view) and its tyres
        float cl,ct,cr,cb;if(port){cl=0;ct=hud;cr=w;cb=hud+(h-hud)*.55f;}else{cl=0;ct=hud;cr=w*.45f;cb=h;}
        float ccx=(cl+cr)/2,ccy=(ct+cb)/2,bh=Math.min((cb-ct)*.8f,(cr-cl)*1.1f),bw=bh*.5f;
        px.setColor(0xff8a93a6);c.drawRect(ccx-bw/2,ccy-bh/2,ccx+bw/2,ccy+bh/2,px);
        px.setColor(0xff2a3446);c.drawRect(ccx-bw*.38f,ccy-bh*.22f,ccx+bw*.38f,ccy+bh*.02f,px);c.drawRect(ccx-bw*.38f,ccy+bh*.22f,ccx+bw*.38f,ccy+bh*.36f,px);
        float tw=bw*.26f,th=bh*.2f;
        for(int i=0;i<4;i++){float x=i%2==0?ccx-bw/2-tw*.6f:ccx+bw/2-tw*.4f,y=i<2?ccy-bh*.32f:ccy+bh*.12f;
            boolean now=P.wheel()==i,done=!Double.isNaN(P.set[i])&&P.state!=PitGame.READY;
            px.setColor(now?Y:done?GREEN:0xff111111);c.drawRect(x,y,x+tw,y+th,px);
            String v=done?String.format(L,"%.0f",P.set[i]):P.state==PitGame.READY?(Double.isNaN(g.psi[i])?"--":String.format(L,"%.0f",g.psi[i])):String.format(L,"%.0f",P.start[i]);
            boolean left=i%2==0;pix(c,PitGame.WHEELS[i],left?x-u*8:x+tw+u*8,y+th*.45f,2*u,now?Y:MUTED,left?2:0);
            pix(c,v,left?x-u*8:x+tw+u*8,y+th*.45f+u*26,3*u,done?GREEN:W,left?2:0);}
        // the gauge: LO..HI, the target band, the needle
        float gl,gt,gr,gb;if(port){gl=u*24;gt=cb+u*10;gr=w-u*24;gb=h-u*20;}else{gl=w*.47f;gt=hud+u*20;gr=w-u*24;gb=h-u*20;}
        float bt=(gt+gb)/2-u*22,bb=(gt+gb)/2+u*22;boolean end=P.state!=PitGame.READY&&!play;
        float sx=(float)((gr-gl)/(PitGame.HI-PitGame.LO));
        if(!end){px.setColor(T(DIM));c.drawRect(gl,bt,gr,bb,px);
        px.setColor(GREEN);c.drawRect(gl+(float)(PitGame.TARGET-PitGame.BAND-PitGame.LO)*sx,bt,gl+(float)(PitGame.TARGET+PitGame.BAND-PitGame.LO)*sx,bb,px);
        frame(c,new float[]{gl,bt,gr,bb});
        for(int k=(int)PitGame.LO;k<=PitGame.HI;k+=4){float x=gl+(k-(float)PitGame.LO)*sx;pix(c,String.valueOf(k),x,bb+u*30,2*u,MUTED,1);}}
        if(play){float x=gl+(float)(P.needle-PitGame.LO)*sx;px.setColor(W);c.drawRect(x-u*3,bt-u*16,x+u*3,bb+u*4,px);
            boolean in=Math.abs(P.needle-PitGame.TARGET)<=PitGame.BAND;float lw=u*4*6*6;pix(c,String.format(L,"%.0fPSI",P.needle),Math.max(gl+lw/2,Math.min(gr-lw/2,x)),bt-u*24,4*u,in?GREEN:W,1);
            text(c,"탭 · 멈춤",(gl+gr)/2,gb-u*4,20*u,MUTED,Paint.Align.CENTER);g.btn[Games.B_CENTER]=null;return;}
        if(!end)pix(c,String.format(L,"%.0f PSI",PitGame.TARGET),gl+(float)(PitGame.TARGET-PitGame.LO)*sx,bt-u*24,3*u,GREEN,1);
        // ready / done / over: the box with the button
        float cx=port?w/2f:(gl+gr)/2,cy=(gt+gb)/2;   // over the gauge: the car and its tyres stay in view
        int low=P.low();
        float pw=Math.min((port?w:gr-gl)*.8f,u*330),ph=u*150+(end&&low>=0?u*30:0);float[] cb2={cx-pw/2,cy-ph/2,cx+pw/2,cy+ph/2};g.btn[Games.B_CENTER]=cb2;
        px.setColor(BG);c.drawRect(cb2[0],cb2[1],cb2[2],cb2[3],px);frame(c,cb2);
        if(P.state==PitGame.DONE){pix(c,String.format(L,"%.1fs",P.t),cx,cb2[1]+u*52,4*u,g.pitBest?Y:W,1);text(c,g.pitBest?"새 기록":"끝",cx,cb2[1]+u*84,20*u,g.pitBest?Y:MUTED,Paint.Align.CENTER);}
        else if(P.state==PitGame.OVER){pix(c,"TIME UP",cx,cb2[1]+u*52,4*u,RED,1);text(c,P.at+"/4",cx,cb2[1]+u*84,20*u,MUTED,Paint.Align.CENTER);}
        else{text(c,"핏스톱",cx,cb2[1]+u*46,26*u,W,Paint.Align.CENTER);text(c,String.format(L,"%.0f psi · 30초",PitGame.TARGET),cx,cb2[1]+u*84,20*u,MUTED,Paint.Align.CENTER);}
        if(end&&low>=0)text(c,String.format(L,"실제 %s %.0f psi · 점검",PitGame.WHEELS[low],P.psi[low]),cx,cb2[1]+u*114,20*u,RED,Paint.Align.CENTER);
        px.setColor(GREEN);c.drawRect(cb2[0]+u*10,cb2[3]-u*52,cb2[2]-u*10,cb2[3]-u*10,px);
        text(c,end?"한 판 더":"시작",cx,cb2[3]-u*22,24*u,BG,Paint.Align.CENTER);
    }
    // ---- 주차 맞추기: the lot from above, 내 차 (the 3D mesh drawn from above, TopCar) and two parked cars ----
    /** The cars' pictures: mine (paint, doors) and the parked ones (grey); baked off the screen thread, true: on this one
     *  (host tests). */
    public static boolean syncBake;
    private volatile TopCar mine,other;private volatile Bitmap mineBmp,otherBmp;private volatile int mineKey=-1;private volatile boolean baking;
    private int litKey=-1;
    private void bakeCars(final Games g,final float ppm){
        final com.veloster.car3d.CarModel m=g.model;if(m==null)return;
        final int doors=com.i30pd.seconddisplay.CarFeed.doors(g.values),paint=CarPaint.index(),key=doors*1000+paint*40+Math.round(ppm/8);
        if(key==mineKey||baking)return;baking=true;
        Runnable job=new Runnable(){public void run(){
            try{com.veloster.car3d.CarState st=new com.veloster.car3d.CarState();st.update(null,doors,0);
                TopCar a=TopCar.bake(m,ppm,paint==0?0:CarPaint.color(paint),st),b=other!=null&&Math.abs(other.ppm-ppm)<1?other:TopCar.bake(m,ppm,0xff5d6f86,null);
                Bitmap ba=Bitmap.createBitmap(a.w,a.h,Bitmap.Config.ARGB_8888);ba.setPixels(a.argb,0,a.w,0,0,a.w,a.h);
                Bitmap bb=otherBmp!=null&&b==other?otherBmp:Bitmap.createBitmap(b.w,b.h,Bitmap.Config.ARGB_8888);if(b!=other)bb.setPixels(b.argb,0,b.w,0,0,b.w,b.h);
                mine=a;mineBmp=ba;other=b;otherBmp=bb;mineKey=key;litKey=-1;}
            finally{baking=false;}}};
        if(syncBake)job.run();else new Thread(job,"top-car").start();
    }
    private void park(Canvas c,Games g,int w,int h,long now){
        ParkGame P=g.parking;boolean port=h>w,play=P.state==ParkGame.PLAY;java.util.Locale L=java.util.Locale.US;
        px.setColor(0xff2b2e34);c.drawRect(0,0,w,h,px);
        float hud=u*84;
        // world metres to screen: landscape +x right, +y up; portrait +x up, +y left (a turn, not a mirror)
        float ww=(float)(ParkGame.X1-ParkGame.X0),wh=(float)(ParkGame.Y1+1.2),aw=port?h-hud:w,ah=port?w:h-hud,s=Math.min(aw/ww,ah/wh)*.97f;
        float midX=(float)((ParkGame.X0+ParkGame.X1)/2),midY=(float)(ParkGame.Y1/2-.3),cu=w/2f,cv=hud+(h-hud)/2f;
        float exu=port?0:s,exv=port?-s:0,eyu=port?-s:0,eyv=port?0:-s,ou=cu-midX*exu-midY*eyu,ov=cv-midX*exv-midY*eyv;
        float[] q=new float[8];
        // the kerb behind the bays, the wall across the aisle
        quad(c,q,ou,ov,exu,exv,eyu,eyv,ParkGame.X0-2,-3,ParkGame.X1+2,0,0xff5a5e66);
        quad(c,q,ou,ov,exu,exv,eyu,eyv,ParkGame.X0-2,ParkGame.Y1,ParkGame.X1+2,ParkGame.Y1+3,0xff15171b);
        // bay lines
        for(double x=-ParkGame.BAY_W/2-ParkGame.BAY_W*4;x<=ParkGame.X1;x+=ParkGame.BAY_W)quad(c,q,ou,ov,exu,exv,eyu,eyv,x-.06,0,x+.06,ParkGame.BAY_D,0xffe8e8e8);
        boolean in=P.inBay();int bay=P.state==ParkGame.DONE?GREEN:in&&play?GREEN:Y;
        double b=ParkGame.BAY_W/2-.15;float t=.1f;
        quad(c,q,ou,ov,exu,exv,eyu,eyv,-b,.15,b,.15+t,bay);quad(c,q,ou,ov,exu,exv,eyu,eyv,-b,.15,-b+t,ParkGame.BAY_D-.15,bay);quad(c,q,ou,ov,exu,exv,eyu,eyv,b-t,.15,b,ParkGame.BAY_D-.15,bay);
        float ppm=Math.max(20,Math.min(160,s*1.5f));bakeCars(g,ppm);
        TopCar me=mine,ot=other;Bitmap mb=mineBmp,ob=otherBmp;
        float rot=port?-90:0;
        if(ot!=null&&ob!=null)for(double x:ParkGame.PARKED)car(c,ot,ob,ou+(float)x*exu+(float)(ParkGame.BAY_D/2)*eyu,ov+(float)x*exv+(float)(ParkGame.BAY_D/2)*eyv,rot+90,s,0);
        float mu=ou+(float)P.x*exu+(float)P.y*eyu,mv=ov+(float)P.x*exv+(float)P.y*eyv;
        if(me!=null&&mb!=null){
            int lk=0;for(int k=1;k<=7;k++)lk=lk*3+Math.round(g.car.state.glow[k]*2);
            if(lk!=litKey&&me.light(g.car.state.glow)){mb.setPixels(me.argb,0,me.w,0,0,me.w,me.h);}litKey=lk;
            car(c,me,mb,mu,mv,rot-(float)Math.toDegrees(P.hd),s,(float)-Math.toDegrees(P.wheel()));}
        else{px.setColor(W);float r=s*.9f;c.drawRect(mu-r,mv-r,mu+r,mv+r,px);}   // the mesh still loading
        // HUD: time left, best
        px.setColor(T(BOX));c.drawRect(0,0,w,hud,px);
        pix(c,String.format(L,"%.1fs",P.state==ParkGame.READY?ParkGame.LIMIT:ParkGame.LIMIT-P.t),u*14,u*70,4*u,P.state==ParkGame.OVER&&P.why==0?RED:W,0);
        double best=g.store.score("park");pix(c,"BEST",w-u*14,u*30,2*u,Y,2);pix(c,Double.isNaN(best)?"--":String.valueOf(Math.round(best)),w-u*14,u*70,4*u,Y,2);
        if(play){g.btn[Games.B_CENTER]=null;
            if(!Float.isNaN(g.dragX)){float r=w*.18f;px.setColor(W);ring(c,g.dragX,g.dragY+hud*0,r);px.setColor(Y);c.drawRect(g.dragNowX-u*14,g.dragNowY-u*14,g.dragNowX+u*14,g.dragNowY+u*14,px);}
            else text(c,"끌기 · 핸들 · 앞뒤",w/2f,h-u*24,20*u,MUTED,Paint.Align.CENTER);
            if(in)text(c,"멈추면 끝",w/2f,hud+u*40,22*u,GREEN,Paint.Align.CENTER);
            return;}
        float cx=w/2f,cy=port?hud+(h-hud)*.3f:hud+(h-hud)*.45f;
        float pw=Math.min(w*.8f,u*360),ph=u*150+(P.state==ParkGame.DONE?u*30:0);float[] cb={cx-pw/2,cy-ph/2,cx+pw/2,cy+ph/2};g.btn[Games.B_CENTER]=cb;
        px.setColor(BG);c.drawRect(cb[0],cb[1],cb[2],cb[3],px);frame(c,cb);
        if(P.state==ParkGame.DONE){pix(c,String.valueOf(P.score),cx,cb[1]+u*56,6*u,g.parkBest?Y:W,1);
            text(c,(g.parkBest?"새 기록 · ":"")+(P.noseIn?"전면":"후면"),cx,cb[1]+u*88,20*u,g.parkBest?Y:MUTED,Paint.Align.CENTER);
            text(c,String.format(L,"각도 %.1f° · 중앙 %.2f m",P.angle,P.offset),cx,cb[1]+u*116,20*u,W,Paint.Align.CENTER);}
        else if(P.state==ParkGame.OVER){pix(c,P.why==1?"CRASH":"TIME UP",cx,cb[1]+u*52,4*u,RED,1);text(c,P.why==1?"충돌":"시간 끝",cx,cb[1]+u*84,20*u,MUTED,Paint.Align.CENTER);}
        else{text(c,"주차 맞추기",cx,cb[1]+u*46,26*u,W,Paint.Align.CENTER);text(c,"끌기 · 핸들 · 앞뒤",cx,cb[1]+u*84,20*u,MUTED,Paint.Align.CENTER);}
        px.setColor(GREEN);c.drawRect(cb[0]+u*10,cb[3]-u*52,cb[2]-u*10,cb[3]-u*10,px);
        text(c,P.state==ParkGame.READY?"시작":"한 판 더",cx,cb[3]-u*22,24*u,BG,Paint.Align.CENTER);
    }
    private final android.graphics.Path poly=new android.graphics.Path();
    /** A world rectangle (x0,y0)-(x1,y1) on screen. */
    private void quad(Canvas c,float[] q,float ou,float ov,float exu,float exv,float eyu,float eyv,double x0,double y0,double x1,double y1,int col){
        double[][] k={{x0,y0},{x1,y0},{x1,y1},{x0,y1}};poly.reset();
        for(int i=0;i<4;i++){float a=ou+(float)k[i][0]*exu+(float)k[i][1]*eyu,b=ov+(float)k[i][0]*exv+(float)k[i][1]*eyv;if(i==0)poly.moveTo(a,b);else poly.lineTo(a,b);}
        poly.close();px.setColor(col);c.drawPath(poly,px);
    }
    private void ring(Canvas c,float x,float y,float r){float k=Math.max(2,Math.round(u*3));px.setStyle(Paint.Style.STROKE);px.setStrokeWidth(k);c.drawCircle(x,y,r,px);px.setStyle(Paint.Style.FILL);}
    private final RectF dst=new RectF();
    /** A car picture centred at (x, y) turned deg (clockwise, nose right at 0), s px a metre; front wheels turned wheel deg. */
    private void car(Canvas c,TopCar t,Bitmap b,float x,float y,float deg,float s,float wheel){
        float k=s/t.ppm;c.save();c.translate(x,y);c.rotate(deg);
        px.setColor(0xff0c0c0c);
        for(int i=0;i<4;i++){float[] W4=t.wheels;float wu=(W4[i*4]-t.cu)*k,wv=(W4[i*4+1]-t.cv)*k,rl=W4[i*4+2]*k,rw=W4[i*4+3]*k;
            if(i<2){c.save();c.rotate(wheel,wu,wv);c.drawRect(wu-rl,wv-rw,wu+rl,wv+rw,px);c.restore();}else c.drawRect(wu-rl,wv-rw,wu+rl,wv+rw,px);}
        dst.set(-t.cu*k,-t.cv*k,(t.w-t.cu)*k,(t.h-t.cv)*k);c.drawBitmap(b,(android.graphics.Rect)null,dst,bmpPaint);c.restore();
    }
    private final Paint bmpPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    // ---- 서킷 한 바퀴 ----
    private void lap(Canvas c,Games g,int w,int h,long now){
        LapGame L=g.lap;boolean port=h>w,play=g.playing();
        float bw=port?w/2f:w*.15f,bh=port?h*.2f:h;
        float al=port?0:bw,at=0,ar=port?w:w-bw,ab=port?h-bh:h;
        track(c,L,al,at,ar,ab,now);
        float[] lb=port?new float[]{0,h-bh,w/2f,h}:new float[]{0,0,bw,h},rb=port?new float[]{w/2f,h-bh,w,h}:new float[]{w-bw,0,w,h};
        g.btn[Games.B_LEFT]=lb;g.btn[Games.B_RIGHT]=rb;
        button(c,lb,play?"◀":"◀ 코스",L.steer<0&&play);button(c,rb,play?"▶":"코스 ▶",L.steer>0&&play);
        // corners: lap time and hearts, best
        long best=g.store.best(L.id());
        pix(c,"LAP",al+u*14,at+u*30,2*u,MUTED,0);pix(c,clock(L.ms),al+u*14,at+u*70,4*u,W,0);
        for(int i=0;i<LapGame.HEARTS;i++){px.setColor(i<LapGame.HEARTS-L.walls?RED:T(DIM));float x=al+u*14+i*u*26;c.drawRect(x,at+u*82,x+u*18,at+u*98,px);}
        pix(c,"BEST",ar-u*14,at+u*30,2*u,Y,2);pix(c,best>0?clock(best):"-:--.-",ar-u*14,at+u*70,4*u,Y,2);
        float cx=(al+ar)/2,cy=(at+ab)/2;
        if(L.state==LapGame.COUNT)pix(c,String.valueOf((L.count+999)/1000),cx,cy+14*u,8*u,Y,1);
        if(play){g.btn[Games.B_CENTER]=null;return;}
        String[] lines;int col=W;
        if(L.state==LapGame.DONE){lines=new String[]{clock(L.ms),g.place==0?"새 기록":g.place>0?(g.place+1)+"위":"순위 밖","한 판 더"};col=g.place==0?Y:W;}
        else if(L.state==LapGame.OVER)lines=new String[]{"벽 3번 · 끝","","한 판 더"};
        else lines=new String[]{L.name(),Circuits.lengthM(L.track)+" m","시작"};
        float pw=Math.min((ar-al)*.8f,u*330),ph=u*150;
        float[] cb={cx-pw/2,cy-ph/2,cx+pw/2,cy+ph/2};g.btn[Games.B_CENTER]=cb;
        px.setColor(BG);c.drawRect(cb[0],cb[1],cb[2],cb[3],px);frame(c,cb);
        if(L.state==LapGame.DONE)pix(c,lines[0],cx,cb[1]+u*52,4*u,col,1);else text(c,lines[0],cx,cb[1]+u*46,26*u,W,Paint.Align.CENTER);
        text(c,lines[1],cx,cb[1]+u*84,20*u,L.state==LapGame.DONE?col:MUTED,Paint.Align.CENTER);
        px.setColor(GREEN);c.drawRect(cb[0]+u*10,cb[3]-u*52,cb[2]-u*10,cb[3]-u*10,px);
        text(c,lines[2],cx,cb[3]-u*22,24*u,BG,Paint.Align.CENTER);
    }
    static String clock(long ms){long t=ms/100;return (t/600)+":"+String.format(java.util.Locale.US,"%02d.%d",(t/10)%60,t%10);}
    /** The track fitted into the box: grass all over, the baked circuit, the ghost (outline) and the car. */
    private void track(Canvas c,LapGame L,float l,float t,float rr,float b,long now){
        px.setColor(0xff3f8a3f);c.drawRect(l,t,rr,b,px);
        float st=Math.max(4,u*12);px.setColor(0xff368a3b);for(float y=t;y<b;y+=st*2)c.drawRect(l,y,rr,Math.min(b,y+st),px);
        double m=LapGame.WALL+12,bx0=L.minX-m,by1=L.maxY+m,bwid=L.maxX-L.minX+2*m,bhei=L.maxY-L.minY+2*m;
        float aw=rr-l,ah=b-t;boolean turn=Math.min(ah/bwid,aw/bhei)>Math.min(aw/bwid,ah/bhei)*1.15f;   // a wide track on a tall area (or the other way): turned a quarter
        if(turn){float x=aw;aw=ah;ah=x;}
        float sc=(float)Math.min(aw/bwid,ah/bhei),ox=(float)(-bwid*sc/2),oy=(float)(-bhei*sc/2);
        bake(L,bx0,by1,bwid,bhei);
        c.save();c.translate((l+rr)/2,(t+b)/2);if(turn)c.rotate(90);
        r.set(ox,oy,ox+(float)(bwid*sc),oy+(float)(bhei*sc));c.drawBitmap(trackBmp,null,r,px);
        float[] gh=L.ghostAt();
        if(gh!=null&&g(L))car(c,ox+(float)((gh[0]-bx0)*sc),oy+(float)((by1-gh[1])*sc),L.hd,sc,true);
        car(c,ox+(float)((L.x-bx0)*sc),oy+(float)((by1-L.y)*sc),L.hd,sc,false);
        c.restore();
    }
    private static boolean g(LapGame L){return L.state==LapGame.PLAY||L.state==LapGame.COUNT;}
    private static final float ART=4;   // track units a pixel
    private void bake(LapGame L,double x0,double y1,double bw,double bh){
        if(trackBmp!=null&&trackOf==L.track)return;
        if(trackBmp!=null)trackBmp.recycle();
        int nw=(int)Math.ceil(bw/ART),nh=(int)Math.ceil(bh/ART);int[] pix=new int[nw*nh];
        for(int j=0;j<nh;j++)for(int i=0;i<nw;i++){double x=x0+(i+.5)*ART,y=y1-(j+.5)*ART;double[] q=L.near(x,y);double d=q[1],s=q[0];int col=0;
            if(d<LapGame.HALF)col=(s<6||s>L.length-6)?(((i+j)&1)==0?W:BG):0xff3a3a44;
            else if(d<LapGame.HALF+4)col=((int)(s/10)&1)==0?0xffe0312f:W;
            else if(d<LapGame.WALL)col=0xffc8b070;
            else if(d<LapGame.WALL+5)col=((int)(s/8)&1)==0?0xff1a1a1a:0xff5a5a66;
            pix[j*nw+i]=col;}
        trackBmp=Bitmap.createBitmap(nw,nh,Bitmap.Config.ARGB_8888);trackBmp.setPixels(pix,0,nw,0,0,nw,nh);trackOf=L.track;
    }
    /** The car from above: body in the car's paint, dark glass; the ghost as an outline. */
    private void car(Canvas c,float x,float y,double hd,float sc,boolean ghost){
        float len=Math.max(14*sc,u*22),wid=len*.5f;int[] body=CarPaint.body();
        c.save();c.translate(x,y);c.rotate((float)-Math.toDegrees(hd));
        if(ghost){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(2,u*2));p.setColor(0xffa8d4f4);c.drawRect(-len/2,-wid/2,len/2,wid/2,p);p.setStyle(Paint.Style.FILL);}
        else{px.setColor(BG);c.drawRect(-len/2-2,-wid/2-2,len/2+2,wid/2+2,px);px.setColor(body[0]);c.drawRect(-len/2,-wid/2,len/2,wid/2,px);
            px.setColor(0xff17191d);c.drawRect(len*.02f,-wid*.36f,len*.26f,wid*.36f,px);c.drawRect(-len*.38f,-wid*.32f,-len*.22f,wid*.32f,px);}
        c.restore();
    }

    // ---- shared bits ----
    /** The Arcade scene (no HUD) covering the box: cropped to its shape, never stretched. */
    private void sceneBox(Canvas c,PixelCluster scene,float l,float t,float rr,float b,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        if(q==null||q.length<Telemetry.LABELS.length)return;
        if(sceneBmp==null){sceneBmp=Bitmap.createBitmap(800,480,Bitmap.Config.ARGB_8888);sceneCanvas=new Canvas(sceneBmp);}
        scene.frame(sceneCanvas,q,model,null,prof,now,null);
        float sw=800,sh=428,k=Math.max((rr-l)/sw,(b-t)/sh),cw=(rr-l)/k,ch=(b-t)/k;
        src.set(Math.round((sw-cw)/2),Math.round(52+(sh-ch)),Math.round((sw+cw)/2),480);   // keep the road and the car (bottom), crop the sky
        r.set(l,t,rr,b);c.save();c.clipRect(l,t,rr,b);c.drawBitmap(sceneBmp,src,r,px);c.restore();
    }
    private void chip(Canvas c,int w,int h,String s){
        p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(18*u);float tw=p.measureText(s)+u*24;
        float[] b={w-tw-u*10,h-u*44,w-u*10,h-u*10};px.setColor(BG);c.drawRect(b[0],b[1],b[2],b[3],px);frame(c,b);
        text(c,s,(b[0]+b[2])/2,b[3]-u*10,18*u,W,Paint.Align.CENTER);
    }
    private void plate(Canvas c,float x,float y,String s,float size,int col){
        p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(size);float tw=p.measureText(s)/2+u*20;
        float[] b={x-tw,y-size,x+tw,y+size*.7f};px.setColor(BG);c.drawRect(b[0],b[1],b[2],b[3],px);frame(c,b);text(c,s,x,y+size*.3f,size,col,Paint.Align.CENTER);
    }
    private void button(Canvas c,float[] b,String s,boolean held){
        float m=u*8;float[] q={b[0]+m,b[1]+m,b[2]-m,b[3]-m};px.setColor(held?0xff3a3a44:0xff1c1c24);c.drawRect(q[0],q[1],q[2],q[3],px);frame(c,q);
        text(c,s,(q[0]+q[2])/2,(q[1]+q[3])/2+u*12,(s.length()>2?24:44)*u,W,Paint.Align.CENTER);
    }
    /** A filled panel with a one-step darker border (opaque). */
    private void panel(Canvas c,float l,float t,float rr,float b){px.setColor(T(PitRenderer.LINE));c.drawRect(l,t,rr,b,px);float k=Math.max(2,Math.round(u*2));px.setColor(T(BOX));c.drawRect(l+k,t+k,rr-k,b-k,px);}
    private void box(Canvas c,float l,float t,float rr,float b){px.setColor(T(BOX));c.drawRect(l,t,rr,b,px);frame(c,new float[]{l,t,rr,b});}
    /** The 8-bit border: two pixels white, opaque. */
    private void frame(Canvas c,float[] b){float k=Math.max(2,Math.round(u*2));px.setColor(W);
        c.drawRect(b[0],b[1],b[2],b[1]+k,px);c.drawRect(b[0],b[3]-k,b[2],b[3],px);c.drawRect(b[0],b[1],b[0]+k,b[3],px);c.drawRect(b[2]-k,b[1],b[2],b[3],px);}
    private void text(Canvas c,String s,float x,float y,float size,int col,Paint.Align a){
        if(s==null||s.isEmpty())return;p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(size);p.setColor(T(col));p.setTextAlign(a);NumText.draw(c,PhoneText.tr(s),x,y,p);
    }
    /** The dashboard's 5 x 7 pixel font (PixelCluster), f screen px a font pixel, a one-pixel black shadow; baseline y;
     *  align 0 left, 1 centre, 2 right. */
    private void pix(Canvas c,String s,float x,float y,float f,int col,int align){
        f=Math.max(1,Math.round(f));float w=s.length()*6*f-f,x0=Math.round(align==1?x-w/2:align==2?x-w:x),top=Math.round(y-7*f);
        for(int pass=0;pass<2;pass++){px.setColor(pass==0?BG:T(col));float o=pass==0?Math.max(1,Math.round(Math.min(f,u*2))):0;
            for(int i=0;i<s.length();i++){int g=PixelCluster.glyph(s.charAt(i));if(g==0)continue;
                for(int rr=0;rr<7;rr++){int bits=PixelCluster.FONT_BITS[g*7+rr];for(int k=0;k<5;k++)if((bits&(16>>k))!=0){float xx=x0+(i*6+k)*f+o,yy=top+rr*f+o;c.drawRect(xx,yy,xx+f,yy+f,px);}}}}
    }
}
