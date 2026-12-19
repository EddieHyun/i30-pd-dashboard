package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;

/** A phone-only value card for the spare column on pages without Tiles of their own (전체 조망, 택시 …): 전체 조망's card as
 *  PitRenderer.overviewCard draws it (number style): the panel and its edge in the theme's shape, the short strip on top,
 *  the caption, the number, the unit. Car px, W x H; the caller scales it like the page's own pieces. */
public final class SpareCell {
    private static final float W=com.i30pd.seconddisplay.Pages.CARD_W,H=com.i30pd.seconddisplay.Pages.CARD_H;
    private static final int PANEL=PitRenderer.PANEL,LINE=PitRenderer.LINE,BLUE=PitRenderer.BLUE,MUTED=PitRenderer.MUTED;
    private final Paint p=new Paint(3);private final Path path=new Path();private final RectF r=new RectF();
    private static int T(int c){return Look.b?Look.map(c):Theme.current().map(c);}
    /** B's thin digits (the car's TachoCluster.light). */
    public static Typeface light(){return TachoCluster.light();}

    /** The caption's least size, car px at the scale the caller draws at (Board: 11 dp, design review 3: a tile's caption
     *  came out about 7 sp on a 20:9 phone). */
    public float minLabel;
    /** RPM's card with a bar under the number (부스트 세로, owner 12-15): rpm over the redline, as the car's column. */
    public boolean rpmBar;
    public void draw(Canvas c,int sig,float value){
        panel(c,p,path,r,0,0,W,H,T(PANEL),T(LINE),1);boolean b=Look.b;
        p.setStyle(Paint.Style.FILL);p.setColor(T(BLUE));if(!b)c.drawRect(10,0,53,2,p);   // B: no stub (faces only)
        float ls=Math.max(13,minLabel);   // a caption grown to its least size sits under the strip, not through it (12-17)
        fit(c,UiText.t(Telemetry.LABELS[sig]),10,Math.max(22,4+ls),ls,W-20,MUTED,Typeface.DEFAULT);
        fit(c,Tiles.text(sig,value),10,63,32,W-20,b?PitRenderer.WHITE:BLUE,b?light():Typeface.DEFAULT_BOLD);   // B: the number thin, in text colour
        fit(c,Telemetry.UNITS[sig],10,85,Math.max(11,minLabel*9/11),W-20,MUTED,Typeface.DEFAULT);   // the unit 9 dp at least (12-17: 7 px on a K88)
        if(rpmBar&&sig==0){float f=Tiles.fraction(0,value);p.setStyle(Paint.Style.FILL);p.setColor(b?Look.S3:T(LINE));if(b){r.set(10,71,W-10,74);c.drawRoundRect(r,1.5f,1.5f,p);}else c.drawRect(10,70,W-10,74,p);
            if(!Float.isNaN(f)){p.setColor(T(BLUE));float e=10+(W-20)*Math.max(0,Math.min(1,f));if(b){r.set(10,71,Math.max(13,e),74);c.drawRoundRect(r,1.5f,1.5f,p);}else c.drawRect(10,70,e,74,p);}}   // B: a 3 px line
        Telemetry.Peak pk=Telemetry.peak(sig);String mx=pk==null?null:pk.text(false,true);   // 출력 · 토크: this drive's peak, as 전체 조망's card
        if(mx!=null){p.setTypeface(Typeface.DEFAULT);p.setTextSize(11);float m=Math.min(NumText.width(mx,p),W-56);fit(c,mx,W-10-m,85,11,m,MUTED,Typeface.DEFAULT);}
    }
    private static TaxiCluster taxi;
    /** 택시 page: the meter's own readout cell in its frame (TaxiCluster.spare), not 전체 조망's card (owner 2026-12-08). */
    public void taxi(Canvas c,int sig,float value){
        if(taxi==null)taxi=new TaxiCluster();
        String v=Tiles.text(sig,value).replace('—','-').replaceAll("[^0-9.: -]","");if(v.isEmpty())v="-";
        String l=UiText.t(Telemetry.LABELS[sig]).replaceAll("\\s*\\(.*",""),u=Telemetry.UNITS[sig],s=u.isEmpty()?l:l+" "+u;
        if(s.length()*6.5f>W-40)s=l;   // ponytail: char-count guess; the unit goes first, (…) always, TaxiCluster.spare shrinks the rest
        taxi.spare(c,W,H,s,v,minLabel);
    }
    /** The dashboard's cell (PitRenderer.panel) for every value box the phone draws itself (자유 배치 tiles, 주행 · 성능 · 상태,
     *  the cover boxes): the theme's shape (ThemeShapes.cell; N: the 12 px cut corners), fill and edge already themed. A wider
     *  edge (a warning) repeats the cell inset a pixel at a time, so it keeps the shape. Car px: the caller scales. */
    public static void panel(Canvas c,Paint p,Path path,RectF r,float l,float t,float rr,float b,int fill,int edge,int width){
        if(Look.b){float rad=Math.min(Look.R_CARD,Math.min(rr-l,b-t)/2);r.set(l,t,rr,b);p.setStyle(Paint.Style.FILL);p.setColor(fill);c.drawRoundRect(r,rad,rad,p);   // B: a rounded face, no frame; a warning or the chosen one keeps a clear edge
            if(width>1){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(edge);r.set(l+width/2f,t+width/2f,rr-width/2f,b-width/2f);c.drawRoundRect(r,rad,rad,p);p.setStyle(Paint.Style.FILL);}
            return;}
        for(int i=0;i<Math.max(1,width);i++){float L=l+i,T=t+i,R=rr-i,B=b-i,k=Math.min(12,Math.min(R-L,B-T)/3);
            if(ThemeShapes.cell(c,p,path,r,L,T,R,B,fill,edge))continue;
            path.reset();path.moveTo(L,T);path.lineTo(R-k,T);path.lineTo(R,T+k);path.lineTo(R,B);path.lineTo(L+k,B);path.lineTo(L,B-k);path.close();
            p.setStyle(Paint.Style.FILL);p.setColor(fill);c.drawPath(path,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(edge);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);}
    }
    private void fit(Canvas c,String s,float x,float y,float size,float width,int color,Typeface face){
        p.setTypeface(face);p.setTextSize(size);float m=NumText.width(s,p);if(m>width)p.setTextSize(size*width/m);
        p.setColor(T(color));NumText.draw(c,s,x,y,p);
    }
}
