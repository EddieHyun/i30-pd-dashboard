package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * DCT 클러치 잔량 추이 graph (ClutchLife.Log): odd and even clutch life (0..100 %) over the odometer, or over the points
 * when the odometer is missing, a mark where a jump up reads as a replacement, the first and last date / km under it.
 * Drawn only when asked: the car bakes it into a bitmap when the card is pressed (MaintenanceCluster), the phone draws it
 * on its 리포트 page while open. One shared instance; the caller's canvas is in its own units.
 */
final class ClutchGraph extends ClusterKit {
    { themed=true; }
    private static final ClutchGraph G=new ClutchGraph();
    static final int PANEL=0xff101315,TRACK=0xff1d2326,WHITE=0xffe1edf2,MUTED=0xff91a5ae,ODD=0xffa4d9ef,EVEN=0xffffb84d,EDGE=0xff2c363b;
    private ClutchLife.Log log;private float L,T,R,B;private boolean bg;

    /** The graph in (l,t,r,b); bg: its own panel (the car), else on the caller's. */
    static void draw(Canvas c,float l,float t,float r,float b,ClutchLife.Log log,boolean bg){
        synchronized(G){G.log=log==null?ClutchLife.EMPTY:log;G.L=l;G.T=t;G.R=r;G.B=b;G.bg=bg;G.draw(c);}
    }
    @Override protected void draw(Canvas c){
        ClutchLife.Log g=log;int n=g.n;
        if(bg)round(c,L,T,R,B,14,PANEL);
        text(c,t("DCT 클러치 잔량 추이"),L+16,T+26,14,MUTED,Paint.Align.LEFT,Typeface.DEFAULT);
        text(c,t("닫기"),R-16,T+26,14,ODD,Paint.Align.RIGHT,Typeface.DEFAULT_BOLD);
        if(n>0){float x=L+16;String a=t("홀수단")+Fmt.f(" %.1f %%",g.odd[n-1]),e=t("짝수단")+Fmt.f(" %.1f %%",g.even[n-1]);
            dot(c,x+5,T+47,5,ODD);bold(c,a,x+16,T+53,16,WHITE,Paint.Align.LEFT);x+=16+width(a,16,Typeface.DEFAULT_BOLD)+20;
            dot(c,x+5,T+47,5,EVEN);bold(c,e,x+16,T+53,16,WHITE,Paint.Align.LEFT);}
        float pl=L+46,pr=R-18,pt=T+72,pb=B-58;
        for(int v=0;v<=100;v+=25){float y=pb-(pb-pt)*v/100f;line(c,pl,y,pr,y,1,v==0?EDGE:TRACK);
            text(c,String.valueOf(v),pl-8,y+4,11,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);}
        if(n==0){text(c,t("기록 없음"),(pl+pr)/2,(pt+pb)/2+6,16,MUTED,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
            text(c,t("값이 오면 하루 한 번 저장"),L+16,B-14,12,MUTED,Paint.Align.LEFT,Typeface.DEFAULT);return;}
        int k0=Integer.MAX_VALUE,k1=Integer.MIN_VALUE;boolean byKm=true;
        for(int i=0;i<n;i++){if(g.km[i]<0)byKm=false;k0=Math.min(k0,g.km[i]);k1=Math.max(k1,g.km[i]);}
        byKm&=k1>k0;
        for(int i=1;i<n;i++)if(g.replaced(i)){float x=x(g,i,byKm,k0,k1,pl,pr);line(c,x,pt,x,pb,1.5f,MUTED);
            text(c,t("교체"),x+5,pb-7,11,MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);}
        series(c,g.odd,g,byKm,k0,k1,pl,pr,pt,pb,ODD);series(c,g.even,g,byKm,k0,k1,pl,pr,pt,pb,EVEN);
        String first=label(g,0),last=label(g,n-1);
        if(n==1)text(c,first,(pl+pr)/2,pb+20,12,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);
        else{text(c,first,pl,pb+20,12,MUTED,Paint.Align.LEFT,Typeface.DEFAULT);text(c,last,pr,pb+20,12,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);}
        text(c,String.format(t("점 %d개"),n)+" · "+t("하루 한 번 · 0.5 % 바뀔 때 저장"),L+16,B-14,12,MUTED,Paint.Align.LEFT,Typeface.DEFAULT);
    }
    private static float x(ClutchLife.Log g,int i,boolean byKm,int k0,int k1,float pl,float pr){
        return g.n==1?(pl+pr)/2:byKm?pl+(pr-pl)*(g.km[i]-k0)/(float)(k1-k0):pl+(pr-pl)*i/(float)(g.n-1);
    }
    private void series(Canvas c,float[] v,ClutchLife.Log g,boolean byKm,int k0,int k1,float pl,float pr,float pt,float pb,int color){
        path.reset();
        for(int i=0;i<g.n;i++){float x=x(g,i,byKm,k0,k1,pl,pr),y=pb-(pb-pt)*v[i]/100f;if(i==0||g.replaced(i))path.moveTo(x,y);else path.lineTo(x,y);}
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);p.setColor(col(color));c.drawPath(path.kept(),p);p.setStyle(Paint.Style.FILL);
        for(int i=0;i<g.n;i++)dot(c,x(g,i,byKm,k0,k1,pl,pr),pb-(pb-pt)*v[i]/100f,3.5f,color);
    }
    private static String label(ClutchLife.Log g,int i){int d=g.day[i];
        return Fmt.f("%04d-%02d-%02d",d/10000,d/100%100,d%100)+(g.km[i]<0?"":Fmt.f(" · %,d km",g.km[i]));}
}
