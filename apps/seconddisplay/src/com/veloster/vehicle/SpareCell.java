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
    private static final int PANEL=0xff101315,LINE=0xff303638,BLUE=0xffa4d9ef,MUTED=0xff91a5ae;   // PitRenderer's
    private final Paint p=new Paint(3);private final Path path=new Path();private final RectF r=new RectF();
    private static int T(int c){return Theme.current().map(c);}

    public void draw(Canvas c,int sig,float value){
        if(!ThemeShapes.cell(c,p,path,r,0,0,W,H,T(PANEL),T(LINE))){   // PitRenderer.panel: the cut corners
            path.reset();path.moveTo(0,0);path.lineTo(W-12,0);path.lineTo(W,12);path.lineTo(W,H);path.lineTo(12,H);path.lineTo(0,H-12);path.close();
            p.setStyle(Paint.Style.FILL);p.setColor(T(PANEL));c.drawPath(path,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(T(LINE));c.drawPath(path,p);}
        p.setStyle(Paint.Style.FILL);p.setColor(T(BLUE));c.drawRect(10,0,53,2,p);
        fit(c,UiText.t(Telemetry.LABELS[sig]),10,22,13,W-20,MUTED,Typeface.DEFAULT);
        fit(c,Tiles.text(sig,value),10,63,32,W-20,BLUE,Typeface.DEFAULT_BOLD);
        fit(c,Telemetry.UNITS[sig],10,85,11,W-20,MUTED,Typeface.DEFAULT);
    }
    private void fit(Canvas c,String s,float x,float y,float size,float width,int color,Typeface face){
        p.setTypeface(face);p.setTextSize(size);float m=NumText.width(s,p);if(m>width)p.setTextSize(size*width/m);
        p.setColor(T(color));NumText.draw(c,s,x,y,p);
    }
}
