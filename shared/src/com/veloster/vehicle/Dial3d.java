package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/**
 * 클래식 입체's pictures (owner 12-23), baked from our own 3D shapes (scripts/classic_dial_render.py, classic_dial_pack.py).
 * still() paints the baked body into the page's still bitmap once per theme / day or night / car, then lets the big
 * pictures go; every frame only the needle's shadow, the needle, the hub cap and the two gauges' lit parts are drawn.
 * The light never turns with the needle: its picture is baked under 16 light directions, the two nearest its angle are mixed.
 */
final class Dial3d {
    static final float CX=400,CY=262;
    /** The phone's own assets (2x WebP, Board); null: the car's (ClusterKit.ASSETS, 1x). Neither, or unreadable: flat ground, a drawn needle. */
    static volatile android.content.res.AssetManager PHONE;
    private static final int L=270,T=132,N=260;   // the dial pictures' square on the 800x480 canvas
    /** The needle's shadow falls (.42 h, .58 h) px for the height it stands at (the render's KEY light). */
    private static final float H=4.6f;
    private final Paint p=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.DITHER_FLAG);private final Rect src=new Rect();private final RectF dst=new RectF();
    private Bitmap needle,shadow,cap,seg;private boolean asked;
    private static Bitmap load(String name){
        android.content.res.AssetManager a=PHONE!=null?PHONE:ClusterKit.ASSETS;if(a==null)return null;
        BitmapFactory.Options o=new BitmapFactory.Options();o.inScaled=false;
        try{java.io.InputStream in=a.open("dial3d/"+name+(PHONE!=null?".webp":name.equals("body")||name.equals("foot")?".jpg":".png"));try{return BitmapFactory.decodeStream(in,null,o);}finally{in.close();}}
        catch(java.io.IOException e){android.util.Log.w("VehicleDash","classic dial: "+e);}
        catch(OutOfMemoryError e){android.util.Log.w("VehicleDash","classic dial: "+e);}
        return null;
    }
    void trim(){needle=ClusterKit.recycle(needle);shadow=ClusterKit.recycle(shadow);cap=ClusterKit.recycle(cap);seg=ClusterKit.recycle(seg);asked=false;}
    /** What every frame draws, read once with the still body (and once more after trim). */
    private void live(){if(asked)return;asked=true;needle=load("needle");shadow=load("shadow");cap=load("cap");seg=load("seg");}
    private static LightingColorFilter mul(int rgb){return new LightingColorFilter(rgb&0xffffff,0);}
    private void once(Canvas c,String name,float l,float t,float r,float b,int tint,int alpha){
        Bitmap m=load(name);if(m==null)return;
        src.set(0,0,m.getWidth(),m.getHeight());dst.set(l,t,r,b);p.setAlpha(alpha);p.setColorFilter(tint==0xffffffff?null:mul(tint));c.drawBitmap(m,src,dst,p);p.setColorFilter(null);ClusterKit.recycle(m);
    }
    /** Everything that stands still. grooves: which of the eight tiles carry a bar; red: the redline as 0..1 of the scale. */
    void still(Canvas c,boolean diesel,float red,boolean[] grooves,int accent,int text,int redCol,boolean night){
        live();int body=night?0xff5c5f66:0xffffffff;
        once(c,"body",0,52,800,480,0xffffffff,255);if(ClusterRenderer.split)once(c,"foot",0,388,800,480,0xffffffff,255);
        // night: a dark sheet over it, not a colour filter (K88: 108 ms of the page's first frame went into the filter over the whole ground)
        if(night){flat.setColor(0xa0000000);flat.setStyle(Paint.Style.FILL);c.drawRect(0,52,800,480,flat);}
        Bitmap g=load("groove");
        if(g!=null){int w=g.getWidth()/8;for(int i=0;i<8;i++)if(grooves[i]){float[] r=Tiles.RECTS[Tiles.CLASSIC][i];src.set(i*w,0,(i+1)*w,g.getHeight());dst.set(r[0]+6,r[3]-21,r[0]+116,r[3]-7);p.setColorFilter(night?mul(body):null);p.setAlpha(255);c.drawBitmap(g,src,dst,p);}p.setColorFilter(null);ClusterKit.recycle(g);}
        float a=135+270*red-1.6f;   // the tick on the redline whole in red
        // the ring's own light, the part past the redline in red; by day it is lit too, only fainter
        if(night)halves(c,diesel?"tickglow_d":"tickglow_p",a,accent,redCol,190,190);
        halves(c,diesel?"tick_d":"tick_p",a,text,redCol,255,255);
        halves(c,"ring",a,accent,0,night?120:80,0);halves(c,"red",a,0,redCol,0,255);
        once(c,"capshadow",350,212,450,312,0xffffffff,255);
    }
    /** A dial picture read once: the part before the angle a in one colour, the part past it in the other (alpha 0: not drawn). */
    private void halves(Canvas c,String name,float a,int low,int high,int lowA,int highA){
        Bitmap m=load(name);if(m==null)return;
        for(int k=0;k<2;k++){int al=k==0?lowA:highA;if(al==0)continue;
            c.save();sector(c,k==0?120:a,k==0?a:420);src.set(0,0,m.getWidth(),m.getHeight());dst.set(L,T,L+N,T+N);p.setAlpha(al);p.setColorFilter(mul(k==0?low:high));c.drawBitmap(m,src,dst,p);c.restore();}
        p.setColorFilter(null);ClusterKit.recycle(m);
    }
    private final android.graphics.Path wedge=new android.graphics.Path();
    private void sector(Canvas c,float a0,float a1){
        wedge.reset();wedge.moveTo(CX,CY);dst.set(CX-190,CY-190,CX+190,CY+190);wedge.arcTo(dst,a0,a1-a0);wedge.close();c.clipPath(wedge);
    }
    /** A segment gauge's lit part, 0..1, in the module whose left edge is l: one picture cut at whole segments. */
    void segs(Canvas c,float l,float frac,int col){
        live();if(Float.isNaN(frac))return;int n=(int)Math.ceil(Math.max(0,Math.min(1,frac))*10);if(n==0)return;
        if(seg==null){flat.setColor(col);flat.setStyle(Paint.Style.FILL);c.drawRect(l+75,97,l+73+n*15.2f,110,flat);return;}
        float k=seg.getWidth()/250f,w=74+n*15.2f;src.set(0,0,Math.round(w*k),seg.getHeight());dst.set(l,82,l+w,125);p.setAlpha(255);p.setColorFilter(tint(l<400?1:2,col));c.drawBitmap(seg,src,dst,p);p.setColorFilter(null);
    }
    private final Paint flat=new Paint(Paint.ANTI_ALIAS_FLAG);   // no pictures: the needle and the gauges still tell their value
    private final int[] tints=new int[3];private final LightingColorFilter[] tinted=new LightingColorFilter[3];
    /** slot: 0 the needle, 1 and 2 the gauges; no new object a frame while its colour holds. */
    private LightingColorFilter tint(int slot,int col){if(tinted[slot]==null||tints[slot]!=col){tints[slot]=col;tinted[slot]=mul(col);}return tinted[slot];}
    /** The needle's tip, px from the centre: the numbers begin outside it. */
    static final float TIP=101;
    void needle(Canvas c,float deg,int col){
        live();
        if(needle==null){c.save();c.translate(CX,CY);c.rotate(deg);flat.setColor(col);flat.setStyle(Paint.Style.FILL);c.drawRect(18,-2.5f,TIP,2.5f,flat);c.restore();return;}
        if(shadow!=null){c.save();c.translate(CX+.42f*H,CY+.58f*H);c.rotate(deg);src.set(0,0,shadow.getWidth(),shadow.getHeight());dst.set(8,-14,112,14);p.setAlpha(255);c.drawBitmap(shadow,src,dst,p);c.restore();}
        // the picture baked with the light turned by k * 22.5 degrees (anticlockwise) is what the needle turned as far clockwise shows
        float at=((deg%360+360)%360)/22.5f;int k=(int)at;float f=at-k;int h1=needle.getHeight()/16,w=needle.getWidth();
        c.save();c.translate(CX,CY);c.rotate(deg);dst.set(14,-6,106,6);p.setColorFilter(tint(0,col));
        for(int j=0;j<2;j++){int i=(k+j)%16;p.setAlpha(j==0?255:Math.round(255*f));src.set(0,i*h1,w,(i+1)*h1);c.drawBitmap(needle,src,dst,p);}
        c.restore();p.setColorFilter(null);p.setAlpha(255);
    }
    private static final LightingColorFilter NIGHT=mul(0xff7a7d84);
    void cap(Canvas c,boolean night){live();if(cap==null){flat.setColor(0xff15191d);flat.setStyle(Paint.Style.FILL);c.drawCircle(CX,CY,27.4f,flat);return;}
        src.set(0,0,cap.getWidth(),cap.getHeight());dst.set(364,226,436,298);p.setAlpha(255);p.setColorFilter(night?NIGHT:null);c.drawBitmap(cap,src,dst,p);p.setColorFilter(null);}
}
