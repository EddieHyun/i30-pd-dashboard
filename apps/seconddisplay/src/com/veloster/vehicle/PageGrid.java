package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** 페이지 목록 (the top bar's ☷), the dashboard's screen list (PitRenderer.pickerGrid) on a phone: a dark cover over the page,
 *  a tile a page with its name and kind, the one on show lit with the accent edge, then ＋ 추가; under them 다른 화면, every
 *  layout the set has no page of (Pages.others), a tap shows it at once. Tiles packed from the left, rows filling to the
 *  right; more than fits scrolls up and down (scroll). Units are dp; tap areas come back in px. */
public final class PageGrid extends ClusterKit {
    public static final float TILE_W=150,TILE_H=72,GAP=8,PAD=16,HEAD=30;
    private static final PageGrid P=new PageGrid();
    { themed=true; }
    private String[] names,kinds,more,moreKinds;private int cur;private float W,H,dp,sc;
    /** Out: each tile {left, top, right, bottom} px in the page: the pages, ＋ 추가, then 다른 화면's. Off screen: none. */
    public static final java.util.ArrayList<float[]> hits=new java.util.ArrayList<float[]>();
    /** Out: how far the list scrolls at most, px (0: it fits). */
    public static float maxScroll;

    /** w x h px under the bar, dp px a dp; more / moreKinds: 다른 화면 (cur -1: one of them is on show, peek, lit); scroll px down. */
    public static void draw(Canvas c,float w,float h,float dp,String[] names,String[] kinds,int cur,String[] more,String[] moreKinds,int peek,float scroll){
        synchronized(P){P.names=names;P.kinds=kinds;P.more=more;P.moreKinds=moreKinds;P.cur=cur;P.peek=peek;P.dp=dp;P.W=w/dp;P.H=h/dp;P.sc=scroll/dp;hits.clear();
            c.save();c.clipRect(0,0,w,h);c.scale(dp,dp);P.draw(c);c.restore();}
    }
    private int peek;
    /** Columns for a page w dp wide: the tiles widen to fill it, never narrower than TILE_W. */
    public static int cols(float w){return Math.max(2,(int)((w-2*PAD+GAP)/(TILE_W+GAP)));}
    @Override protected void draw(Canvas c){
        fill(c,0,0,W,H,0xe6040506);
        int n=names.length+1,m=more.length,cols=cols(W);float tw=(W-2*PAD-(cols-1)*GAP)/cols;
        float top=-sc+PAD;
        text(c,t("페이지")+" "+names.length,PAD,top+18,16,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        text(c,t("누르기: 이동 · 길게: 편집"),W-PAD,top+18,13,PitRenderer.MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);
        top+=HEAD;
        for(int i=0;i<n;i++){boolean add=i==names.length;tile(c,top,i,cols,tw,add?null:(i+1)+". "+t(names[i]),add?null:t(kinds[i]),i==cur);}
        top+=(n+cols-1)/cols*(TILE_H+GAP);
        if(m>0){top+=GAP;text(c,t("다른 화면")+" "+m,PAD,top+18,16,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            text(c,t("길게: 페이지로 추가"),W-PAD,top+18,13,PitRenderer.MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);top+=HEAD;
            for(int i=0;i<m;i++)tile(c,top,i,cols,tw,t(more[i]),t(moreKinds[i]),i==peek);
            top+=(m+cols-1)/cols*(TILE_H+GAP);}
        maxScroll=Math.max(0,top+sc+PAD-GAP-H)*dp;
    }
    /** Tile i of a section whose first row is at top; name null: ＋ 추가. */
    private void tile(Canvas c,float top,int i,int cols,float tw,String name,String kind,boolean on){
        float l=PAD+(i%cols)*(tw+GAP),t=top+(i/cols)*(TILE_H+GAP),r=l+tw,b=t+TILE_H;
        if(b<0||t>H){hits.add(null);return;}
        SpareCell.panel(c,p,path,this.r,l,t,r,b,col(on?0xff1c303b:0xff101315),col(on?PitRenderer.BLUE:PitRenderer.LINE),on?3:1);
        if(name==null)text(c,t("＋ 추가"),(l+r)/2,t+TILE_H/2+7,19,PitRenderer.BLUE,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
        else{fit(c,name,(l+r)/2,t+31,19,tw-16,on?PitRenderer.BLUE:PitRenderer.WHITE,Typeface.DEFAULT_BOLD);
            fit(c,kind,(l+r)/2,t+54,12,tw-16,PitRenderer.MUTED,Typeface.DEFAULT);}
        hits.add(new float[]{l*dp,Math.max(0,t)*dp,r*dp,Math.min(H,b)*dp});
    }
    private void fit(Canvas c,String s,float x,float y,float size,float room,int color,Typeface face){
        float w=width(s,size,face);text(c,s,x,y,w>room?size*room/w:size,color,Paint.Align.CENTER,face);}
    /** The tile under px x, y (hits: pages, then ＋ 추가 at names.length, then 다른 화면), -1 none. */
    public static int hit(float x,float y){synchronized(P){for(int i=0;i<hits.size();i++){float[] r=hits.get(i);if(r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3])return i;}return -1;}}
}
