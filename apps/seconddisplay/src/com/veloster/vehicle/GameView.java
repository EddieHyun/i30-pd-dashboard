package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.i30pd.seconddisplay.GameStore;
import com.i30pd.seconddisplay.Games;
import com.i30pd.seconddisplay.LapGame;
import com.i30pd.seconddisplay.SmoothCombo;

/** The two game pages, laid out for any phone shape under the top bar, edge to edge: 매끄러움 콤보 over the Arcade scene
 *  (PixelCluster with its HUD off: the car's paint, weather, sky) and 서킷 한 바퀴 on the circuit baked once into pixel
 *  art. 8-bit look: the dashboard's 5 x 7 pixel font for numbers, opaque boxes with white borders, no blinking. Draws what
 *  Games holds; the only thing it decides is where the tap areas are (Games.btn). */
public final class GameView {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG),px=new Paint(0);private final RectF r=new RectF();
    private final PixelCluster scene=new PixelCluster(true);{scene.hud=false;}
    private Bitmap sceneBmp,trackBmp;private Canvas sceneCanvas;private final android.graphics.Rect src=new android.graphics.Rect();private int trackOf=-1;
    static final int BG=0xff000000,W=0xffffffff,Y=0xffffd84a,GREEN=0xff4ad66d,RED=0xffff3b3b,DIM=0xff2a2a3a,MUTED=0xff9a9aaa,BOX=0xff101218;
    private float u;

    /** One game page into w x h (the area under the bar). */
    public void draw(Canvas c,Games g,int game,int w,int h,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        u=Math.min(w,h)/480f;
        px.setColor(BG);c.drawRect(0,0,w,h,px);
        synchronized(g){if(game==Games.SMOOTH)smooth(c,g,w,h,q,model,prof,now);else lap(c,g,w,h,now);}
    }
    public void trim(){if(sceneBmp!=null)sceneBmp.recycle();sceneBmp=null;sceneCanvas=null;if(trackBmp!=null)trackBmp.recycle();trackBmp=null;trackOf=-1;}

    // ---- 매끄러움 콤보 ----
    private void smooth(Canvas c,Games g,int w,int h,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        SmoothCombo d=g.drive;
        if(d!=null&&!g.still(now)){driving(c,g,d,w,h,q,model,prof,now);return;}
        if(d!=null){summary(c,g,w,h,"이번 주행 · 정차",d.pct(),d.best,d.rings,d.cells,d.km(),d,null);return;}
        if(g.last!=null){SmoothCombo l=g.last;summary(c,g,w,h,g.lastBest?"지난 주행 · 최고 콤보":"지난 주행",l.pct(),l.best,l.rings,l.cells,l.km(),l,null);return;}
        GameStore.Drive s=g.store.drives.isEmpty()?null:g.store.drives.get(g.store.drives.size()-1);
        if(s!=null){summary(c,g,w,h,"지난 주행",s.pct(),s.best,s.rings,s.cells,s.km,null,s);return;}
        sceneBox(c,0,0,w,h,q,model,prof,now);
        plate(c,w/2f,h/2f,"주행 시작 시 자동",22*u,W);
    }
    private void driving(Canvas c,Games g,SmoothCombo d,int w,int h,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
        boolean port=h>w;
        if(port){
            float hc=h*.22f,hs=Math.min(w*428f/800,h*.36f),hk=h*.12f,y2=hc+hs,y3=y2+hk;
            combo(c,d,0,0,w,hc);
            sceneBox(c,0,hc,w,y2,q,model,prof,now);
            cells(c,d,u*12,y2+u*8,w-u*12,y3-u*8,10);
            float hb=h-y3,half=w/2f;
            gCircle(c,d,half/2,y3+hb/2,Math.min(half,hb)*.38f);
            ring(c,d,half,y3,w,h);
        }else{
            float ws=Math.min(w*.58f,h*800f/428);
            sceneBox(c,0,0,ws,h,q,model,prof,now);
            float cw=w-ws;
            combo(c,d,ws,0,w,h*.36f);
            cells(c,d,ws+u*10,h*.38f,w-u*10,h*.62f,5);
            float yb=h*.64f;gCircle(c,d,ws+cw*.27f,yb+(h-yb)/2,Math.min(cw*.25f,(h-yb)*.42f));
            ring(c,d,ws+cw*.5f,yb,w,h);
        }
        chip(c,w,h,g.fresh(now)?"터치 잠김":"연결 끊김");
    }
    private void combo(Canvas c,SmoothCombo d,float l,float t,float rr,float b){
        float hh=b-t,f=Math.max(1,(int)(hh*.5f/7)),lf=Math.max(1,(int)(hh*.16f/7));
        pix(c,"COMBO",(l+rr)/2,t+hh*.08f+7*lf,lf,Y,1);
        String n="x"+d.combo;f=Math.min(f,(rr-l)*.9f/(n.length()*6));
        pix(c,n,(l+rr)/2,t+hh*.30f+7*f,f,d.combo>0?W:MUTED,1);
    }
    /** This kilometre's 10 cells (green ring, red missed, dark to come), in rows of perRow. */
    private void cells(Canvas c,SmoothCombo d,float l,float t,float rr,float b,int perRow){
        box(c,l,t,rr,b);
        int rows=10/perRow,done=d.kmDone();float gx=u*6,cw=(rr-l-gx*(perRow+1))/perRow,ch=(b-t-gx*(rows+1))/rows,s=Math.min(cw,ch);
        float ox=l+(rr-l-(s*perRow+gx*(perRow-1)))/2,oy=t+(b-t-(s*rows+gx*(rows-1)))/2;
        for(int i=0;i<10;i++){int k=i<done?d.km[i]:0;px.setColor(k==1?GREEN:k==2?RED:DIM);
            float x=ox+(i%perRow)*(s+gx),y=oy+(i/perRow)*(s+gx);c.drawRect(x,y,x+s,y+s,px);}
    }
    private void ring(Canvas c,SmoothCombo d,float l,float t,float rr,float b){
        float hh=b-t,lf=Math.max(1,(int)(hh*.1f/7)),f=Math.max(1,(int)(hh*.26f/7));
        String n=String.valueOf(d.rings);f=Math.min(f,(rr-l)*.85f/(n.length()*6));
        float cy=t+hh*.42f;
        pix(c,"RING",(l+rr)/2,cy-7*f*.6f-lf*2,lf,MUTED,1);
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
    private void summary(Canvas c,Games g,int w,int h,String title,int pct,int best,int rings,int cells,double km,SmoothCombo live,GameStore.Drive kept){
        boolean port=h>w;
        float aw=port?w:w*.5f,ah=port?h*.52f:h;
        text(c,title,u*16,u*34,20*u,MUTED,Paint.Align.LEFT);
        String n=pct+"%";float f=Math.min(Math.max(1,(int)(ah*.36f/7)),aw*.8f/(n.length()*6));
        pix(c,n,aw/2,ah*.20f+7*f,f,W,1);
        text(c,"매끄러움",aw/2,ah*.20f+7*f+u*34,20*u,MUTED,Paint.Align.CENTER);
        float sy=ah*.80f,cw=aw/3;
        stat(c,cw*.5f,sy,"최고 콤보",String.valueOf(best));stat(c,cw*1.5f,sy,"링",rings+"/"+cells);stat(c,cw*2.5f,sy,"km",String.format(java.util.Locale.US,"%.1f",km));
        float l=port?0:aw,t=port?ah:0,rw=port?w:w-aw,rh=port?h-ah:h;
        float bh=rh*.52f;
        box(c,l+u*12,t+u*8,l+rw-u*12,t+bh-u*4);
        text(c,"끊김",l+u*26,t+u*38,18*u,MUTED,Paint.Align.LEFT);
        int[] cnt=live!=null?live.counts():kept.breaks;int lines=0;float ly=t+u*70,lh=Math.max(u*28,(bh-u*80)/4);
        if(live!=null)for(int i=live.breaks.size()-1;i>=0&&lines<4&&ly<t+bh-u*14;i--,lines++,ly+=lh){SmoothCombo.Break b=live.breaks.get(i);
            text(c,SmoothCombo.NAMES[b.kind],l+u*26,ly,20*u,W,Paint.Align.LEFT);
            text(c,String.format(java.util.Locale.US,b.kind==SmoothCombo.BRAKE||b.kind==SmoothCombo.PEDAL?"%.0f %s":"%.2f %s",b.val,SmoothCombo.UNITS[b.kind]),l+rw-u*26,ly,20*u,Y,Paint.Align.RIGHT);}
        else for(int k=0;k<cnt.length&&lines<4;k++)if(cnt[k]>0){text(c,SmoothCombo.NAMES[k],l+u*26,ly,20*u,W,Paint.Align.LEFT);text(c,cnt[k]+"회",l+rw-u*26,ly,20*u,Y,Paint.Align.RIGHT);ly+=lh;lines++;}
        if(lines==0)text(c,"없음",l+rw/2,t+bh/2+u*10,22*u,GREEN,Paint.Align.CENTER);
        history(c,g,l+u*12,t+bh+u*4,l+rw-u*12,t+rh-u*12);
    }
    private void stat(Canvas c,float x,float y,String label,String v){
        text(c,v,x,y,30*u,W,Paint.Align.CENTER);text(c,label,x,y+u*28,16*u,MUTED,Paint.Align.CENTER);
    }
    /** The last seven drives' score, oldest left. */
    private void history(Canvas c,Games g,float l,float t,float rr,float b){
        box(c,l,t,rr,b);text(c,"지난 7번",l+u*14,t+u*30,18*u,MUTED,Paint.Align.LEFT);
        java.util.List<GameStore.Drive> ds=g.store.drives;int n=Math.min(7,ds.size());if(n==0)return;
        float top=t+u*44,bot=b-u*30,slot=(rr-l-u*20)/7,bw=slot*.6f;
        for(int i=0;i<n;i++){GameStore.Drive d=ds.get(ds.size()-n+i);float x=l+u*10+slot*i+(slot-bw)/2,y=bot-(bot-top)*d.pct()/100f;
            px.setColor(i==n-1?GREEN:0xff3ad8ff);c.drawRect(x,Math.min(bot-2,y),x+bw,bot,px);
            text(c,String.valueOf(d.pct()),x+bw/2,bot+u*22,15*u,W,Paint.Align.CENTER);}
    }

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
        for(int i=0;i<LapGame.HEARTS;i++){px.setColor(i<LapGame.HEARTS-L.walls?RED:DIM);float x=al+u*14+i*u*26;c.drawRect(x,at+u*82,x+u*18,at+u*98,px);}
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
        r.set(cb[0],cb[1],cb[2],cb[3]);px.setColor(BG);c.drawRect(r,px);frame(c,cb);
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
        float sc=(float)Math.min((rr-l)/bwid,(b-t)/bhei),ox=(float)(l+((rr-l)-bwid*sc)/2),oy=(float)(t+((b-t)-bhei*sc)/2);
        bake(L,bx0,by1,bwid,bhei);
        r.set(ox,oy,ox+(float)(bwid*sc),oy+(float)(bhei*sc));c.drawBitmap(trackBmp,null,r,px);
        float[] gh=L.ghostAt();
        if(gh!=null&&g(L))car(c,ox+(float)((gh[0]-bx0)*sc),oy+(float)((by1-gh[1])*sc),L.hd,sc,true);
        car(c,ox+(float)((L.x-bx0)*sc),oy+(float)((by1-L.y)*sc),L.hd,sc,false);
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
        float len=Math.max(14*sc,u*16),wid=len*.5f;int[] body=CarPaint.body();
        c.save();c.translate(x,y);c.rotate((float)-Math.toDegrees(hd));
        if(ghost){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(2,u*2));p.setColor(0xffa8d4f4);c.drawRect(-len/2,-wid/2,len/2,wid/2,p);p.setStyle(Paint.Style.FILL);}
        else{px.setColor(BG);c.drawRect(-len/2-2,-wid/2-2,len/2+2,wid/2+2,px);px.setColor(body[0]);c.drawRect(-len/2,-wid/2,len/2,wid/2,px);
            px.setColor(0xff17191d);c.drawRect(len*.02f,-wid*.36f,len*.26f,wid*.36f,px);c.drawRect(-len*.38f,-wid*.32f,-len*.22f,wid*.32f,px);}
        c.restore();
    }

    // ---- shared bits ----
    /** The Arcade scene (no HUD) covering the box: cropped to its shape, never stretched. */
    private void sceneBox(Canvas c,float l,float t,float rr,float b,Telemetry.Sample[] q,Telemetry model,VehicleProfile prof,long now){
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
    private void box(Canvas c,float l,float t,float rr,float b){px.setColor(BOX);c.drawRect(l,t,rr,b,px);frame(c,new float[]{l,t,rr,b});}
    /** The 8-bit border: two pixels white, opaque. */
    private void frame(Canvas c,float[] b){float k=Math.max(2,Math.round(u*2));px.setColor(W);
        c.drawRect(b[0],b[1],b[2],b[1]+k,px);c.drawRect(b[0],b[3]-k,b[2],b[3],px);c.drawRect(b[0],b[1],b[0]+k,b[3],px);c.drawRect(b[2]-k,b[1],b[2],b[3],px);}
    private void text(Canvas c,String s,float x,float y,float size,int col,Paint.Align a){
        if(s==null||s.isEmpty())return;p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(size);p.setColor(col);p.setTextAlign(a);c.drawText(s,x,y,p);
    }
    /** The dashboard's 5 x 7 pixel font (PixelCluster), f screen px a font pixel, a one-pixel black shadow; baseline y;
     *  align 0 left, 1 centre, 2 right. */
    private void pix(Canvas c,String s,float x,float y,float f,int col,int align){
        f=Math.max(1,Math.round(f));float w=s.length()*6*f-f,x0=align==1?x-w/2:align==2?x-w:x,top=y-7*f;
        for(int pass=0;pass<2;pass++){px.setColor(pass==0?BG:col);float o=pass==0?f:0;
            for(int i=0;i<s.length();i++){int g=PixelCluster.glyph(s.charAt(i));if(g==0)continue;
                for(int rr=0;rr<7;rr++){int bits=PixelCluster.FONT_BITS[g*7+rr];for(int k=0;k<5;k++)if((bits&(16>>k))!=0){float xx=x0+(i*6+k)*f+o,yy=top+rr*f+o;c.drawRect(xx,yy,xx+f,yy+f,px);}}}}
    }
}
