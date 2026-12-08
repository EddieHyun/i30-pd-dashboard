package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** 페이지 목록 (the top bar's ☷), the dashboard's screen list (PitRenderer.pickerGrid) on a phone: a dark cover over the page,
 *  a tile a page with its name and kind, the one on show lit with the accent edge, then ＋ 추가. Tiles packed from the left,
 *  rows filling to the right. Units are dp; tap areas come back in px. */
public final class PageGrid extends ClusterKit {
    public static final float TILE_W=150,TILE_H=72,GAP=8,PAD=16;
    private static final PageGrid P=new PageGrid();
    { themed=true; }
    private String[] names,kinds;private int cur;private float W,H,dp;
    /** Out: each tile {left, top, right, bottom} px in the page; the last one is ＋ 추가. */
    public static final java.util.ArrayList<float[]> hits=new java.util.ArrayList<float[]>();

    /** w x h px under the bar, dp px a dp. */
    public static void draw(Canvas c,float w,float h,float dp,String[] names,String[] kinds,int cur){
        synchronized(P){P.names=names;P.kinds=kinds;P.cur=cur;P.dp=dp;P.W=w/dp;P.H=h/dp;hits.clear();c.save();c.scale(dp,dp);P.draw(c);c.restore();}
    }
    /** Columns for a page w dp wide: the tiles widen to fill it, never narrower than TILE_W. */
    public static int cols(float w){return Math.max(2,(int)((w-2*PAD+GAP)/(TILE_W+GAP)));}
    @Override protected void draw(Canvas c){
        fill(c,0,0,W,H,0xe6040506);
        int n=names.length+1,cols=cols(W);float tw=(W-2*PAD-(cols-1)*GAP)/cols;
        text(c,t("페이지")+" "+names.length,PAD,PAD+18,16,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        float top=PAD+30;
        for(int i=0;i<n;i++){float l=PAD+(i%cols)*(tw+GAP),t=top+(i/cols)*(TILE_H+GAP),r=l+tw,b=t+TILE_H;boolean add=i==names.length,on=i==cur;
            SpareCell.panel(c,p,path,this.r,l,t,r,b,col(on?0xff1c303b:0xff101315),col(on?PitRenderer.BLUE:PitRenderer.LINE),on?3:1);
            if(add)text(c,t("＋ 추가"),(l+r)/2,t+TILE_H/2+7,19,PitRenderer.BLUE,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
            else{fit(c,(i+1)+". "+t(names[i]),(l+r)/2,t+31,19,tw-16,on?PitRenderer.BLUE:PitRenderer.WHITE,Typeface.DEFAULT_BOLD);
                fit(c,t(kinds[i]),(l+r)/2,t+54,12,tw-16,PitRenderer.MUTED,Typeface.DEFAULT);}
            hits.add(new float[]{l*dp,t*dp,r*dp,b*dp});}
        text(c,t("누르기: 이동 · 길게: 편집"),PAD,H-12,13,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT);
    }
    private void fit(Canvas c,String s,float x,float y,float size,float room,int color,Typeface face){
        float w=width(s,size,face);text(c,s,x,y,w>room?size*room/w:size,color,Paint.Align.CENTER,face);}
    /** The tile under px x, y (hits), -1 none. */
    public static int hit(float x,float y){synchronized(P){for(int i=0;i<hits.size();i++){float[] r=hits.get(i);if(x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3])return i;}return -1;}}
}
