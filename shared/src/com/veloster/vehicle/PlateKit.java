package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * What 퍼포먼스, 게이지 and 기록 share (owner 2026-12-23): B's frameless faces (Look.R_CARD, 8 apart, 12 from the edge) in the colours
 * from before B (Look.info), thin numbers, flat accent bars. The only relief is a faint shade on a face; no gloss, shadow or glow,
 * so the value is what is seen first. What stands still is drawn once (PitRenderer.drawStill's bitmap: STILL), then each frame
 * the bars, needles and numbers over it (LIVE). A bar is a round rectangle of one size, clipped to its value: a rectangle or arc
 * that changes size is a new texture every frame on 4.2 (ENGINE_UI_RULES 3-3).
 */
abstract class PlateKit extends ClusterKit {
    static final int YEL=0xffffd23f,AMB=0xffffb84d,GRN=0xff4cd964;
    static final Paint.Align LEFT=Paint.Align.LEFT,MID=Paint.Align.CENTER,RIGHT=Paint.Align.RIGHT;
    static final Typeface REG=Typeface.DEFAULT,BOLD=Typeface.DEFAULT_BOLD;
    { themed=b=info=true; }
    /** RaceRenderer.ALL, STILL or LIVE (PitRenderer.layer). */
    int layer;
    /** 폰 세로 (Board, PitRenderer.tall): 퍼포먼스 and 기록 in their own arrangement, taller than the car's screen, drawn whole each time. */
    static boolean port;
    @Override void body(Canvas c){c.clipRect(0,52,800,port?2000:480);}
    /** What stands still, over the page's whole body; and what moves over it. */
    protected abstract void ground(Canvas c);
    protected abstract void live(Canvas c);
    @Override protected final void draw(Canvas c){ink();if(layer!=RaceRenderer.LIVE)ground(c);if(layer!=RaceRenderer.STILL)live(c);}
    /** What every ground depends on besides the theme (PitRenderer.drawStill adds that), then each screen's own. */
    protected int stillKey(VehicleProfile v){
        int k=v.trans.ordinal();k=k*31+Float.floatToIntBits(v.maxRpm);k=k*31+Float.floatToIntBits(v.redline);k=k*31+System.identityHashCode(Typeface.DEFAULT);
        return k*31+com.veloster.i18n.UiText.language().hashCode();
    }

    // ---- this frame's colours, out of the theme ----
    protected int bg,face,line,trk,fg,mut,acc,dim,red,zone,soft;
    protected final void ink(){
        bg=col(0xff070b0e);face=col(0xff101920);line=col(0xff293943);trk=mix(col(0xff2a343b),face,.72f);
        fg=col(0xfff2f6f8);mut=col(0xff8fa0a8);acc=col(0xffa4d9ef);dim=col(0xff233b46);red=danger();zone=col(0xffff4059);soft=mix(fg,mut,.45f);
    }
    /** Ink on a filled face: dark or white, whichever reads better; on the accent's. */
    protected final int inkOn(int fill){return Theme.contrast(0xff000000,fill)>=Theme.contrast(0xffffffff,fill)?mix(bg,fill,.94f):0xffffffff;}
    protected final int onAcc(){return inkOn(acc);}
    /** White on the redline's colour, black on the themes where that is a light one. */
    protected final int onZone(){return Theme.current().readableOn(zone,0xffffffff);}
    /** The scales' digits: Chakra Petch bold, as 람다. */
    static Typeface scale(){Typeface f=LambdaCluster.FACE_BOLD;return f!=null?f:BOLD;}

    // ---- faces (colours as given: already out of the theme) ----
    protected final void rr(Canvas c,float l,float t,float rr,float b,float rad,int color){p.setStyle(Paint.Style.FILL);p.setColor(color);r.set(l,t,rr,b);c.drawRoundRect(r,rad,rad,p);}
    protected final void rect(Canvas c,float l,float t,float rr,float b,int color){p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRect(l,t,rr,b,p);}
    /** Only x0..x1 of the round rectangle (l, t, rr, b): a bar's lit part. */
    protected final void cut(Canvas c,float x0,float x1,float l,float t,float rr,float b,float rad,int color){if(!(x1>x0))return;c.save();c.clipRect(x0,t,x1,b);rr(c,l,t,rr,b,rad,color);c.restore();}
    /** A B card with half the old 퍼포먼스 card's shade. ponytail: a new shader each, so on a still ground only (the phone's cards: a few a frame). */
    static void plate(Canvas c,Paint p,RectF r,float l,float t,float rr,float b,float rad){
        int face=Look.info(0xff101920);p.setShader(new LinearGradient(0,t,0,b,mix(Look.info(0xff1d262d),face,.55f),mix(face,Look.info(0xff070b0e),.78f),Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);r.set(l,t,rr,b);c.drawRoundRect(r,rad,rad,p);p.setShader(null);
    }
    protected final void plate(Canvas c,float l,float t,float rr,float b){plate(c,p,r,l,t,rr,b,Look.R_CARD);}
    protected final void tick(Canvas c,float x,float y,float r0,float r1,float deg,float w,int color){line(c,px(x,r0,deg),py(y,r0,deg),px(x,r1,deg),py(y,r1,deg),w,color);}

    // ---- text ----
    protected final void name(Canvas c,String ko,float x,float y,float size,int color,Paint.Align al){text(c,t(ko),x,y,size,color,al,BOLD);}
    protected final void val(Canvas c,String v,float x,float y,float size,int color,Paint.Align al){text(c,v,x,y,num(size),color,al,REG);}
    /** val()'s size and width. The places are for the factory font's digits (.5625 em); a wider font's (설정 → 글꼴, a phone's own) are that much smaller. */
    private float num(float size){if(narrow==0)narrow=Math.min(1,56.25f/width("0",100,REG));return size*narrow;}
    private static float narrow;
    protected final float wide(String v,float size){return width(v,num(size),REG);}
    /** The degree ring after the number v (its left edge x, its size), at the digits' top. */
    protected final void deg(Canvas c,String v,float x,float y,float size){size=num(size);float d=size*.62f;text(c,"°",x+width(v,size,REG)+1,y-(size-d)*.70f,d,mut,LEFT,REG);}
    /** A name over 26 px stays bold (폰 세로), the numbers' thin face is for numbers. */
    protected final void firm(Canvas c,String s,float x,float y,float size,int color,Paint.Align al){firm=true;text(c,s,x,y,size,color,al,BOLD);firm=false;}
    protected final int on(float v){return Float.isNaN(v)?mut:fg;}
    /** A value's ink by its warning step (Tiles.level). */
    protected final int warn(int sig,float v,int normal){int l=Tiles.level(sig,v);return Float.isNaN(v)?mut:l==2?red:l==1?AMB:normal;}
}
