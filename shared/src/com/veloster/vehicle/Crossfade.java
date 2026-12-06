package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * A colour change (테마, the floating window's day / night look) that does not snap: the frame before the change is caught
 * once in a bitmap (begin, then the caller draws the old look into the canvas it returns, then start), and drawn over the
 * new look with its alpha going 255 -> 0 in MS. One bitmap per window, made again only when the size changes (no new
 * allocation per change: GC on 4.2). Off while /sdcard/i30pd_nofade exists (looked at on begin).
 */
public final class Crossfade {
    public static final long MS=500;
    public static final String OFF_FLAG="i30pd_nofade";
    private Bitmap bmp;private Canvas canvas;private long startAt=-1;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);

    /** The old frame's alpha t ms after the change: 255 at 0, 0 from MS on (and before 0: a clock step must not stick). */
    public static int alpha(long t){return t<0||t>=MS?0:(int)((255*(MS-t)+MS-1)/MS);}

    /** A canvas to draw the old look into (cleared), or null when off / no size. */
    public Canvas begin(int w,int h){
        if(w<=0||h<=0||off())return null;
        if(bmp==null||bmp.getWidth()!=w||bmp.getHeight()!=h){bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);canvas=new Canvas(bmp);}
        bmp.eraseColor(0);startAt=-1;return canvas;
    }
    /** The old frame is in: fade from now. */
    public void start(long now){if(bmp!=null)startAt=now;}
    public boolean running(long now){return startAt>=0&&alpha(now-startAt)>0;}
    /** Over the new look; true while another frame is wanted. */
    public boolean draw(Canvas c,long now){
        if(startAt<0)return false;
        int a=alpha(now-startAt);
        if(a<=0){startAt=-1;return false;}
        paint.setAlpha(a);c.drawBitmap(bmp,0,0,paint);return true;
    }
    private static boolean off(){return new java.io.File("/sdcard/"+OFF_FLAG).exists();}
}
