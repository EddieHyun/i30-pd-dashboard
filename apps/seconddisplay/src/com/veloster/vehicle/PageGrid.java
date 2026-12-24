package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** 페이지 목록 (the top bar's ☷), the dashboard's screen list (PitRenderer.pickerGrid) on a phone: a dark cover over the page,
 *  a tile a page with its name and kind, the one on show lit with the accent edge, then ＋ 추가; under them 다른 화면, every
 *  layout the set has no page of (Pages.others), a tap shows it at once. Tiles packed from the left, rows filling to the
 *  right; more than fits scrolls up and down (scroll). Units are dp; tap areas come back in px.
 *  편집 (hold, owner 2026-12-10): a 켬 · 끔 mark on each page, 완료 in the head, the dragged page under the finger; an off
 *  page is dimmed in both modes. owner 2026-12-11: 페이지 → 사용 화면, 다른 화면 → 미사용; 편집 scrolls on its rail (right band),
 *  a dragged page dropped on 미사용으로 (the foot) leaves the set, a hold on 미사용 asks where to put it (MainActivity.raise).
 *  미리보기 (owner 2026-12-10): each tile shows its page small (Thumbs, made and kept by the board), the page's shape: on a
 *  wide page over the name, on a tall one at the left of it. */
public final class PageGrid extends ClusterKit {
    public static final float TILE_W=150,GAP=8,PAD=16,HEAD=30;
    /** A preview's height at most, dp: a wide page's (over the name), a tall page's (at its left). */
    public static final float THUMB_WIDE=64,THUMB_TALL=108;
    /** The previews: tile i's (hits' numbering) as kept, null when it is not made yet (the tile shows an empty well, asked
     *  again next frame). Asked only for the tiles on screen. */
    public interface Thumbs{android.graphics.Bitmap get(int i);}
    private static final PageGrid P=new PageGrid();
    { themed=true; }
    private String[] names,kinds,more,moreKinds;private int cur;private float W,H,dp,sc,tileH,thW,thH;private boolean side;private Thumbs thumbs;
    private final android.graphics.RectF well=new android.graphics.RectF();private final Paint bmp=new Paint(Paint.FILTER_BITMAP_FLAG);
    /** Out: each tile {left, top, right, bottom} px in the page: the pages, ＋ 추가, then 다른 화면's. Off screen: none. */
    public static final java.util.ArrayList<float[]> hits=new java.util.ArrayList<float[]>();
    /** In: the tiles with NEW (NewMarks), numbered as thumbs asks for them: the pages, ＋ 추가, then 다른 화면. null: none. */
    public static boolean[] fresh;
    /** Out: how far the list scrolls at most, px (0: it fits). */
    public static float maxScroll;
    /** Out (편집): each page's 켬 · 끔 mark {l, t, r, b} px (null off screen), and 완료's (null: not editing). */
    public static final java.util.ArrayList<float[]> marks=new java.util.ArrayList<float[]>();
    public static float[] done;
    /** 편집 (owner 2026-12-11): the scroll rail at the right (px from its left edge; 0: not editing) and, while a page is
     *  dragged, 미사용으로's drop bar at the foot {l, t, r, b} px (null: none). */
    public static float railX;public static float[] trash;
    /** 미사용's heading: "미사용" (owner 2026-12-11); the catalog's 미사용 is the car's screen list's "Off", so other languages
     *  take 미사용 화면's word. */
    private static String unused(){return "ko".equals(com.veloster.i18n.UiText.language())?"미사용":t("미사용 화면");}
    /** 편집's scroll rail width and the drop bar's height, dp. */
    public static final float RAIL=32,TRASH=64;

    /** w x h px under the bar, dp px a dp; more / moreKinds: 다른 화면 (cur -1: one of them is on show, peek, lit); scroll px down. */
    public static void draw(Canvas c,float w,float h,float dp,String[] names,String[] kinds,int cur,String[] more,String[] moreKinds,int peek,float scroll){
        draw(c,w,h,dp,names,kinds,cur,more,moreKinds,peek,scroll,false,new boolean[names.length],-1,0,0,null);}
    /** edit: 편집; off: the pages turned off; drag: the page under the finger at dx, dy px (-1 none). */
    public static void draw(Canvas c,float w,float h,float dp,String[] names,String[] kinds,int cur,String[] more,String[] moreKinds,int peek,float scroll,
            boolean edit,boolean[] off,int drag,float dx,float dy,Thumbs thumbs){
        synchronized(P){P.thumbs=thumbs;P.names=names;P.kinds=kinds;P.more=more;P.moreKinds=moreKinds;P.cur=cur;P.peek=peek;P.dp=dp;P.W=w/dp;P.H=h/dp;P.sc=scroll/dp;hits.clear();
            P.edit=edit;P.off=off;P.drag=drag;P.dx=dx/dp;P.dy=dy/dp;marks.clear();done=null;trash=null;railX=0;
            c.save();c.clipRect(0,0,w,h);c.scale(dp,dp);P.draw(c);c.restore();}
    }
    private int peek,drag;private boolean edit;private boolean[] off;private float dx,dy;
    /** 편집's 켬 · 끔 mark: its size and its tap area, dp. */
    static final float MARK=22,MARK_HIT=44;
    /** Columns for a page w dp wide: the tiles widen to fill it, never narrower than TILE_W. */
    public static int cols(float w){return Math.max(2,(int)((w-2*PAD+GAP)/(TILE_W+GAP)));}
    @Override protected void draw(Canvas c){
        fill(c,0,0,W,H,0xe6040506);
        float tiles=W-(edit?RAIL:0);   // 편집: the rail keeps its own band, never under a tile (a drag there would start a page's drag)
        int n=names.length+1,m=more.length,cols=cols(tiles);float tw=(tiles-2*PAD-(cols-1)*GAP)/cols;
        float asp=W/Math.max(1,H);side=asp<1;   // the page's own shape (the list covers it)
        if(side){thH=THUMB_TALL;thW=thH*asp;tileH=thH+12;}else{thH=Math.min(THUMB_WIDE,(tw-12)/asp);thW=thH*asp;tileH=thH+56;}
        float top=-sc+PAD;
        if(edit){text(c,t("사용 화면 편집")+" "+names.length,PAD,top+18,16,PitRenderer.WHITE,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            String d=t("완료");float bw=Math.max(72,width(d,15,Typeface.DEFAULT_BOLD)+28),bl=W-PAD-bw,bt=top-4,bb=top+28;
            round(c,bl,bt,W-PAD,bb,8,PitRenderer.BLUE);text(c,d,W-PAD-bw/2,top+17,15,PitRenderer.BG,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
            if(bb>0)done=new float[]{(bl-8)*dp,Math.max(0,bt-8)*dp,W*dp,(bb+8)*dp};
            top+=HEAD+4;text(c,t("끌기: 순서 · ✓: 켬 · 끔 · 누르기: 메뉴"),PAD,top+12,13,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT);top+=22;}
        else{text(c,t("사용 화면")+" "+names.length,PAD,top+18,16,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            text(c,t("누르기: 이동 · 길게: 편집"),W-PAD,top+18,13,PitRenderer.MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);top+=HEAD;}
        float pagesTop=top;
        for(int i=0;i<n;i++){boolean add=i==names.length;tile(c,top,i,cols,tw,add?null:(i+1)+". "+t(names[i]),add?null:t(kinds[i]),i==cur,!add&&off[i],add?0:i==drag?2:1,add?-1:i);}
        top+=(n+cols-1)/cols*(tileH+GAP);
        if(m>0){top+=GAP;text(c,unused()+" "+m,PAD,top+18,16,PitRenderer.MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            text(c,t(edit?"누르기: 올리기":"누르기: 보기 · 길게: 올리기"),W-PAD,top+18,13,PitRenderer.MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);top+=HEAD;
            for(int i=0;i<m;i++)tile(c,top,i,cols,tw,t(more[i]),t(moreKinds[i]),i==peek,false,edit?3:0,n+i);
            top+=(m+cols-1)/cols*(tileH+GAP);}
        boolean dragging=edit&&drag>=0&&drag<names.length;
        maxScroll=Math.max(0,top+sc+PAD-GAP-H+(dragging?TRASH:0))*dp;   // a drag: the last row clear of the drop bar
        if(edit)rail(c,dragging?H-TRASH:H);
        if(dragging){float bt=H-TRASH,bl=PAD,br=W-PAD;boolean hot=dy>=bt;   // 미사용으로 (owner 2026-12-11): over the list's foot while a page is dragged
            fill(c,0,bt-PAD/2,W,H,0xf2040506);
            SpareCell.panel(c,p,path,this.r,bl,bt+6,br,H-10,col(hot?0xff2a2310:0xff101315),col(hot?PitRenderer.AMBER:PitRenderer.LINE),hot?3:1);
            text(c,t("미사용으로 놓기"),(bl+br)/2,(bt+6+H-10)/2+6,17,hot?PitRenderer.AMBER:PitRenderer.MUTED,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
            trash=new float[]{0,bt*dp,W*dp,H*dp};
            float l=dx-tw/2,tt=hot?bt-tileH-4:dy-tileH/2;   // the page under the finger, over the rest; over the bar: lifted above it, its words show
            SpareCell.panel(c,p,path,this.r,l,tt,l+tw,tt+tileH,col(0xff1c303b),col(hot?PitRenderer.AMBER:PitRenderer.BLUE),3);
            body(c,l,tt,l+tw,tt+tileH,(drag+1)+". "+t(names[drag]),t(kinds[drag]),true,tw-16,drag);}
    }
    /** 편집's scroll rail (owner 2026-12-11: a page under the finger drags, so the list scrolls here): a track down the right
     *  band, the thumb where the list is; bottom: where it ends, dp. Drawn faint when it all fits. */
    private void rail(Canvas c,float bottom){
        float x=W-RAIL/2,t0=HEAD+PAD,b0=bottom-PAD;railX=(W-RAIL)*dp;
        if(b0-t0<40)return;
        float all=H+maxScroll/dp,len=Math.max(36,(b0-t0)*H/all),at=maxScroll>0?t0+(b0-t0-len)*Math.min(1,sc*dp/maxScroll):t0;
        line(c,x,t0,x,b0,2,PitRenderer.LINE);
        if(maxScroll<=0)return;
        round(c,x-6,at,x+6,at+len,6,0xff1c303b);outline(c,x-6,at,x+6,at+len,6,1.5f,PitRenderer.BLUE);
        line(c,x-3,at+len/2-4,x+3,at+len/2-4,1.5f,PitRenderer.BLUE);line(c,x-3,at+len/2,x+3,at+len/2,1.5f,PitRenderer.BLUE);line(c,x-3,at+len/2+4,x+3,at+len/2+4,1.5f,PitRenderer.BLUE);   // the grip
    }
    /** Tile i of a section whose first row is at top; name null: ＋ 추가. dim: an off page; mark (편집): 0 none, 1 a page's
     *  켬 · 끔, 2 the slot of the page being dragged (empty), 3 다른 화면's ＋. */
    private void tile(Canvas c,float top,int i,int cols,float tw,String name,String kind,boolean on,boolean dim,int mark,int th){
        float l=PAD+(i%cols)*(tw+GAP),t=top+(i/cols)*(tileH+GAP),r=l+tw,b=t+tileH;
        if(mark==1||mark==2)marks.add(null);
        if(b<0||t>H){hits.add(null);return;}
        hits.add(new float[]{l*dp,Math.max(0,t)*dp,r*dp,Math.min(H,b)*dp});
        if(mark==2&&edit){outline(c,l+1,t+1,r-1,b-1,12,1.5f,PitRenderer.LINE);return;}   // its place, the page itself under the finger
        SpareCell.panel(c,p,path,this.r,l,t,r,b,col(on?0xff1c303b:0xff101315),col(on?PitRenderer.BLUE:PitRenderer.LINE),on?3:1);
        float room=tw-16;   // the 켬 · 끔 mark sits on the preview's corner, clear of the name
        if(name==null)text(c,t("＋ 추가"),(l+r)/2,t+tileH/2+7,19,PitRenderer.BLUE,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
        else body(c,l,t,r,b,name,dim&&!edit?kind+" · "+t("끔"):kind,on,room,th);
        if(!edit&&!on&&name!=null&&fresh!=null&&th>=0&&th<fresh.length&&fresh[th])NewMarks.draw(c,p,r-10,t,1.1f);
        if(dim)fill(c,l,t,r,b,0xb0040506);   // 끔: the page under the list's own dark, its mark at full
        if(!edit||mark==0)return;
        float mx=r-8-MARK/2,my=t+8+MARK/2;
        if(mark==3){dot(c,mx,my,MARK/2,PitRenderer.BLUE);text(c,"＋",mx,my+6,17,PitRenderer.BG,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);return;}
        if(dim)ring(c,mx,my,MARK/2-1,2,PitRenderer.MUTED);
        else{dot(c,mx,my,MARK/2,PitRenderer.BLUE);text(c,"✓",mx,my+6,16,PitRenderer.BG,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);}
        marks.set(marks.size()-1,new float[]{(r-MARK_HIT)*dp,Math.max(0,t)*dp,r*dp,Math.min(H,t+MARK_HIT)*dp});
    }
    /** A tile's preview and its name and kind under it (a wide page) or at its right (a tall one); room: the name's width. */
    private void body(Canvas c,float l,float t,float r,float b,String name,String kind,boolean on,float room,int th){
        float wl=side?l+6:(l+r-thW)/2,wt=t+6;well.set(wl,wt,wl+thW,wt+thH);
        android.graphics.Bitmap bm=thumbs!=null&&th>=0?thumbs.get(th):null;
        if(bm!=null&&!bm.isRecycled())c.drawBitmap(bm,null,well,bmp);else fill(c,well.left,well.top,well.right,well.bottom,0xff05070a);
        outline(c,well.left,well.top,well.right,well.bottom,0,1,PitRenderer.LINE);
        float cx=side?(well.right+r)/2:(l+r)/2,ny=side?t+tileH/2-2:well.bottom+24,ky=side?ny+20:ny+18;room=side?Math.min(room,r-well.right-12):room;
        fit(c,name,cx,ny,19,room,on?PitRenderer.BLUE:PitRenderer.WHITE,Typeface.DEFAULT_BOLD);
        fit(c,kind,cx,ky,12,room,PitRenderer.MUTED,Typeface.DEFAULT);
    }
    /** 편집: page i's 켬 · 끔 mark under px x, y. */
    public static boolean markAt(int i,float x,float y){synchronized(P){float[] r=i>=0&&i<marks.size()?marks.get(i):null;return r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3];}}
    /** 편집: 완료 under px x, y. */
    public static boolean doneAt(float x,float y){synchronized(P){float[] r=done;return r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3];}}
    /** 편집: the scroll rail under px x (anywhere down the right band). */
    public static boolean railAt(float x){synchronized(P){return railX>0&&x>=railX;}}
    /** 편집, a page dragged: 미사용으로's drop bar under px y. */
    public static boolean trashAt(float y){synchronized(P){float[] r=trash;return r!=null&&y>=r[1];}}
    private void fit(Canvas c,String s,float x,float y,float size,float room,int color,Typeface face){
        float w=width(s,size,face);text(c,s,x,y,w>room?size*room/w:size,color,Paint.Align.CENTER,face);}
    /** The tile under px x, y (hits: pages, then ＋ 추가 at names.length, then 다른 화면), -1 none. */
    /** Tile i's box as drawn last (hits), px, or null: 화면 설명's (Taps) places, the ones hit takes. */
    public static float[] box(int i){synchronized(P){float[] r=i>=0&&i<hits.size()?hits.get(i):null;return r==null?null:r.clone();}}
    public static int count(){synchronized(P){return hits.size();}}
    public static float[] doneBox(){synchronized(P){return done==null?null:done.clone();}}
    public static int hit(float x,float y){synchronized(P){for(int i=0;i<hits.size();i++){float[] r=hits.get(i);if(r!=null&&x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3])return i;}return -1;}}
}
