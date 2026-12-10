package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** 페이지 목록 (the top bar's ☷), the dashboard's screen list (PitRenderer.pickerGrid) on a phone: a dark cover over the page,
 *  a tile a page with its name and kind, the one on show lit with the accent edge, then ＋ 추가; under them 다른 화면, every
 *  layout the set has no page of (Pages.others), a tap shows it at once. Tiles packed from the left, rows filling to the
 *  right; more than fits scrolls up and down (scroll). Units are dp; tap areas come back in px.
 *  편집 (hold, owner 2026-12-10): a 켬 · 끔 mark on each page, 완료 in the head, the dragged page under the finger; an off
 *  page is dimmed in both modes. */
public final class PageGrid extends ClusterKit {
    public static final float TILE_W=150,TILE_H=72,GAP=8,PAD=16,HEAD=30;
    private static final PageGrid P=new PageGrid();
    { themed=true; }
    private String[] names,kinds,more,moreKinds;private int cur;private float W,H,dp,sc;
    /** Out: each tile {left, top, right, bottom} px in the page: the pages, ＋ 추가, then 다른 화면's. Off screen: none. */
    public static final java.util.ArrayList<float[]> hits=new java.util.ArrayList<float[]>();
    /** Out: how far the list scrolls at most, px (0: it fits). */
    public static float maxScroll;
    /** Out (편집): each page's 켬 · 끔 mark {l, t, r, b} px (null off screen), and 완료's (null: not editing). */
    public static final java.util.ArrayList<float[]> marks=new java.util.ArrayList<float[]>();
    public static float[] done;

    /** w x h px under the bar, dp px a dp; more / moreKinds: 다른 화면 (cur -1: one of them is on show, peek, lit); scroll px down. */
    public static void draw(Canvas c,float w,float h,float dp,String[] names,String[] kinds,int cur,String[] more,String[] moreKinds,int peek,float scroll){
        draw(c,w,h,dp,names,kinds,cur,more,moreKinds,peek,scroll,false,new boolean[names.length],-1,0,0);}
    /** edit: 편집; off: the pages turned off; drag: the page under the finger at dx, dy px (-1 none). */
    public static void draw(Canvas c,float w,float h,float dp,String[] names,String[] kinds,int cur,String[] more,String[] moreKinds,int peek,float scroll,
            boolean edit,boolean[] off,int drag,float dx,float dy){
        synchronized(P){P.names=names;P.kinds=kinds;P.more=more;P.moreKinds=moreKinds;P.cur=cur;P.peek=peek;P.dp=dp;P.W=w/dp;P.H=h/dp;P.sc=scroll/dp;hits.clear();
            P.edit=edit;P.off=off;P.drag=drag;P.dx=dx/dp;P.dy=dy/dp;marks.clear();done=null;
            c.save();c.clipRect(0,0,w,h);c.scale(dp,dp);P.draw(c);c.restore();}
    }
    private int peek,drag;private boolean edit;private boolean[] off;private float dx,dy;
    /** 편집's 켬 · 끔 mark: its size and its tap area, dp. */
    static final float MARK=22,MARK_HIT=44;
    /** Columns for a page w dp wide: the tiles widen to fill it, never narrower than TILE_W. */
    public static int cols(float w){return Math.max(2,(int)((w-2*PAD+GAP)/(TILE_W+GAP)));}
    @Override protected void draw(Canvas c){
        fill(c,0,0,W,H,0xe6040506);
        int n=names.length+1,m=more.length,cols=cols(W);float tw=(W-2*PAD-(cols-1)*GAP)/cols;
        float top=-sc+PAD;
        if(edit){text(c,t("페이지 편집")+" "+names.length,PAD,top+18,16,PitRenderer.WHITE,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            String d=t("완료");float bw=Math.max(72,width(d,15,Typeface.DEFAULT_BOLD)+28),bl=W-PAD-bw,bt=top-4,bb=top+28;
            round(c,bl,bt,W-PAD,bb,8,PitRenderer.BLUE);text(c,d,W-PAD-bw/2,top+17,15,PitRenderer.BG,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
            if(bb>0)done=new float[]{(bl-8)*dp,Math.max(0,bt-8)*dp,W*dp,(bb+8)*dp};
            top+=HEAD+4;text(c,t("끌기: 순서 · ✓: 켬 · 끔 · 누르기: 메뉴"),PAD,top+12,13,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT);top+=22;}
        else{text(c,t("페이지")+" "+names.length,PAD,top+18,16,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            text(c,t("누르기: 이동 · 길게: 편집"),W-PAD,top+18,13,PitRenderer.MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);top+=HEAD;}
        float pagesTop=top;
        for(int i=0;i<n;i++){boolean add=i==names.length;tile(c,top,i,cols,tw,add?null:(i+1)+". "+t(names[i]),add?null:t(kinds[i]),i==cur,!add&&off[i],add?0:i==drag?2:1);}
        top+=(n+cols-1)/cols*(TILE_H+GAP);
        if(m>0){top+=GAP;text(c,t("다른 화면")+" "+m,PAD,top+18,16,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            text(c,t(edit?"누르기: 페이지로 추가":"길게: 페이지로 추가"),W-PAD,top+18,13,PitRenderer.MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);top+=HEAD;
            for(int i=0;i<m;i++)tile(c,top,i,cols,tw,t(more[i]),t(moreKinds[i]),i==peek,false,edit?3:0);
            top+=(m+cols-1)/cols*(TILE_H+GAP);}
        if(drag>=0&&drag<names.length){float l=dx-tw/2,tt=dy-TILE_H/2;   // the page under the finger, over the rest
            SpareCell.panel(c,p,path,this.r,l,tt,l+tw,tt+TILE_H,col(0xff1c303b),col(PitRenderer.BLUE),3);
            fit(c,(drag+1)+". "+t(names[drag]),l+tw/2,tt+31,19,tw-16,PitRenderer.WHITE,Typeface.DEFAULT_BOLD);fit(c,t(kinds[drag]),l+tw/2,tt+54,12,tw-16,PitRenderer.MUTED,Typeface.DEFAULT);}
        maxScroll=Math.max(0,top+sc+PAD-GAP-H)*dp;
    }
    /** Tile i of a section whose first row is at top; name null: ＋ 추가. dim: an off page; mark (편집): 0 none, 1 a page's
     *  켬 · 끔, 2 the slot of the page being dragged (empty), 3 다른 화면's ＋. */
    private void tile(Canvas c,float top,int i,int cols,float tw,String name,String kind,boolean on,boolean dim,int mark){
        float l=PAD+(i%cols)*(tw+GAP),t=top+(i/cols)*(TILE_H+GAP),r=l+tw,b=t+TILE_H;
        if(mark==1||mark==2)marks.add(null);
        if(b<0||t>H){hits.add(null);return;}
        hits.add(new float[]{l*dp,Math.max(0,t)*dp,r*dp,Math.min(H,b)*dp});
        if(mark==2&&edit){outline(c,l+1,t+1,r-1,b-1,12,1.5f,PitRenderer.LINE);return;}   // its place, the page itself under the finger
        SpareCell.panel(c,p,path,this.r,l,t,r,b,col(on?0xff1c303b:0xff101315),col(on?PitRenderer.BLUE:PitRenderer.LINE),on?3:1);
        float room=edit&&mark!=0?tw-2*(MARK+16):tw-16;
        if(name==null)text(c,t("＋ 추가"),(l+r)/2,t+TILE_H/2+7,19,PitRenderer.BLUE,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
        else{fit(c,name,(l+r)/2,t+31,19,room,on?PitRenderer.BLUE:PitRenderer.WHITE,Typeface.DEFAULT_BOLD);
            fit(c,dim&&!edit?kind+" · "+t("끔"):kind,(l+r)/2,t+54,12,room,PitRenderer.MUTED,Typeface.DEFAULT);}
        if(dim)fill(c,l,t,r,b,0xb0040506);   // 끔: the page under the list's own dark, its mark at full
        if(!edit||mark==0)return;
        float mx=r-8-MARK/2,my=t+8+MARK/2;
        if(mark==3){dot(c,mx,my,MARK/2,PitRenderer.BLUE);text(c,"＋",mx,my+6,17,PitRenderer.BG,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);return;}
        if(dim)ring(c,mx,my,MARK/2-1,2,PitRenderer.MUTED);
        else{dot(c,mx,my,MARK/2,PitRenderer.BLUE);text(c,"✓",mx,my+6,16,PitRenderer.BG,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);}
        marks.set(marks.size()-1,new float[]{(r-MARK_HIT)*dp,Math.max(0,t)*dp,r*dp,Math.min(H,t+MARK_HIT)*dp});
    }
    /** 편집: page i's 켬 · 끔 mark under px x, y. */
    public static boolean markAt(int i,float x,float y){synchronized(P){float[] r=i>=0&&i<marks.size()?marks.get(i):null;return r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3];}}
    /** 편집: 완료 under px x, y. */
    public static boolean doneAt(float x,float y){synchronized(P){float[] r=done;return r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3];}}
    private void fit(Canvas c,String s,float x,float y,float size,float room,int color,Typeface face){
        float w=width(s,size,face);text(c,s,x,y,w>room?size*room/w:size,color,Paint.Align.CENTER,face);}
    /** The tile under px x, y (hits: pages, then ＋ 추가 at names.length, then 다른 화면), -1 none. */
    public static int hit(float x,float y){synchronized(P){for(int i=0;i<hits.size();i++){float[] r=hits.get(i);if(r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3])return i;}return -1;}}
}
