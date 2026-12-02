package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * The one-line power band (race page's bottom line, the floating window's strip, the 출력·토크 screen's 파워밴드 tab):
 * the rpm bar coloured by the torque this car made at each rpm (PowerCurve), the 95 % torque band as a line under it, the
 * redline, and the rpm now as a white tick. The bar is drawn once into a bitmap (again when the curve, the size or the theme
 * changes, at most every 500 ms while the curve grows); a frame adds the tick.
 */
final class PowerBand {
    static final int TRACK=0xff10181d,CELL=0xff17212a,FG=0xffe9eef1,RED=0xffff3b30;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap bmp;private String key="";private long at=Long.MIN_VALUE/2;

    /** Torque-coloured bins of tq (peak = its highest) across l..r2 at rpm 1000..rpmMax; shared with the 파워밴드 tab. */
    static void bars(Canvas c,Paint p,float l,float y,float r2,float h,float[] tq,float peak,int acc,float rpmMax){
        if(peak<=0)return;
        for(int i=0;i<PowerCurve.N;i++){float rpm=PowerCurve.LO+i*PowerCurve.STEP;if(rpm+PowerCurve.STEP>rpmMax)break;if(tq[i]<=0)continue;
            float f=Math.max(0,Math.min(1,tq[i]/peak));float x0=l+(rpm-1000)/(rpmMax-1000)*(r2-l),x1=l+(rpm+PowerCurve.STEP-1000)/(rpmMax-1000)*(r2-l);
            p.setStyle(Paint.Style.FILL);p.setColor(Theme.current().map(ClusterKit.mix(TRACK,acc,(float)Math.pow(f,3.2))));c.drawRect(x0,y,x1+.5f,y+h,p);}
    }
    static float rpmMax(float redline){return (float)(Math.ceil((redline+300)/1000f)*1000);}
    static int accent(){int m=Theme.modeAccent();return m!=0?0xff000000|m:Theme.current().accent;}

    /** Draws the band in x,y,w,h (the tick may stand 3 px above and below it). Nothing learned yet = an empty track. */
    void draw(Canvas c,float x,float y,float w,float h,float rpm,float redline,long now){
        PowerCurve pc=PowerCurve.shared();int acc=accent();float mx=rpmMax(redline);
        String k=pc.version+"/"+acc+"/"+Theme.current().id+"/"+(int)w+"x"+(int)h+"/"+(int)redline;
        boolean size=bmp==null||bmp.isRecycled()||bmp.getWidth()!=(int)w||bmp.getHeight()!=(int)h;
        if(size||!k.equals(key)&&now-at>=500){
            if(size){if(bmp!=null&&!bmp.isRecycled())bmp.recycle();bmp=Bitmap.createBitmap((int)w,(int)h,Bitmap.Config.ARGB_8888);}
            Canvas m=new Canvas(bmp);p.setStyle(Paint.Style.FILL);p.setColor(Theme.current().map(CELL));m.drawRect(0,0,w,h,p);
            float[] tq=PowerCurve.smooth(pc.tq);bars(m,p,0,0,w,h,tq,PowerCurve.peak(tq)[0],acc,mx);
            float[] bt=PowerCurve.band(tq,.95f);
            if(!Float.isNaN(bt[0])){p.setColor(Theme.current().map(FG));m.drawRect((bt[0]-1000)/(mx-1000)*w,h-3,(bt[1]-1000)/(mx-1000)*w,h,p);}
            p.setColor(Theme.current().map(RED));m.drawRect((redline-1000)/(mx-1000)*w,0,w,2,p);
            key=k;at=now;}
        c.drawBitmap(bmp,x,y,null);
        if(!Float.isNaN(rpm)&&rpm>=1000&&rpm<=mx){float cx=x+(rpm-1000)/(mx-1000)*w;p.setStyle(Paint.Style.FILL);p.setColor(Theme.current().map(FG));c.drawRect(cx-1.5f,y-3,cx+1.5f,y+h+3,p);}
    }
    // ---- 설정 → 주행 모드 → RPM 바에 파워 밴드 (default off): two thin lines laid over the RPM bars of other screens ----
    /** On: F1, 퍼포먼스, 쇼, 클래식, 랠리, 야간, 서킷, 신스웨이브 and RPM (타코) draw marks(...) / TachoCluster its arcs under their RPM bar. */
    public static volatile boolean onBars;
    static final int PSC=0xffffa83a;   // power: the 출력·토크 screen's orange; torque takes the accent
    static float[] zones(){return PowerCurve.shared().zones();}
    /** The marks on a straight bar (x0..x1 = rpm lo..hi): the torque band h tall at y, the power band right under it. Two
     *  rects; nothing while the option is off or nothing is learned. The bar's own colours are not touched. */
    static void marks(Canvas c,Paint p,float x0,float x1,float lo,float hi,float y,float h){
        if(!onBars)return;float[] z=zones();
        span(c,p,x0,x1,lo,hi,z[0],z[1],y,h,accent());span(c,p,x0,x1,lo,hi,z[2],z[3],y+h+1,h,PSC);
    }
    private static void span(Canvas c,Paint p,float x0,float x1,float lo,float hi,float a,float b,float y,float h,int col){
        if(Float.isNaN(a))return;float f0=Math.max(0,Math.min(1,(a-lo)/(hi-lo))),f1=Math.max(0,Math.min(1,(b-lo)/(hi-lo)));if(f1<=f0)return;
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Theme.current().map(col));c.drawRect(x0+(x1-x0)*f0,y,x0+(x1-x0)*f1,y+h,p);
    }
    /** Frees the bitmap (the screen is left, the window is gone). */
    void trim(){if(bmp!=null&&!bmp.isRecycled())bmp.recycle();bmp=null;key="";}
}
