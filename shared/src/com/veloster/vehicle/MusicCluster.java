package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * 음악 screen (ClusterPicker.MUSIC): the track is the main thing, the drive a strip. Left: the album art in a square cell of
 * its own, edge to edge (the race page's empty cover, the same size, when there is none), under it the position bar between
 * the times and the stock media keys (◀◀ ▶/❚❚ ▶▶, VehicleDash.requestMedia through CassetteCluster.keyCmd). Right, the wide
 * part: with lyrics the title and artist in two short lines, then the synced lyrics the phone sent (LyricLayout: the line now
 * large and centred, as many before and after as fit, a long line on two lines); without, the source, play state and the
 * title, artist and album large. Bottom right, one cell (owner 12-12 3rd): speed and gear large, then the RPM bar
 * and boost · oil · coolant · intake, in the track's colours (values white as the lyrics, labels and the bar the music
 * colour). The race page's music panel look (PitRenderer drawCombined): its colours, the theme's cell shape. Long titles
 * end in … (one rule everywhere on this screen).
 * Owner 12-12: the art blurred large behind it all with two soft blobs of the music colour, the cells see-through; a new
 * track crossfades and slides its title in. Owner 12-12 (2nd, "너무 끊기네"): no 노래방 fill, the blobs stay put, and
 * everything that does not move (backdrop, blobs, the cover, every cell) is one opaque picture made once a track (Look): a
 * frame copies it and draws the text over. 3rd: 차 연동 효과 (the art's edge glowing with RPM, red at the shift point) out,
 * it stuttered in the car.
 */
final class MusicCluster extends ClusterKit {
    static final int BG=PitRenderer.BG,PANEL=PitRenderer.PANEL,LINE=PitRenderer.LINE,BLUE=PitRenderer.BLUE,WHITE=PitRenderer.WHITE,MUTED=PitRenderer.MUTED,
        MUSIC_FILL=0xff12212a,COVER=0xff1c303b,DIM=0xff5f7079;
    /** The art (CV square at AL, TOP), the keys' cell under it (to BOT) with the bar and the three keys; the right panel (BL..BR,
     *  to INFO_B); the drive strip. Owner 12-09: the art narrower, its cell no wider than the picture, the room to the lyrics. */
    static final float AL=18,TOP=60,CV=272,AR=AL+CV,CTL_T=TOP+CV+8,BOT=468,BAR_Y=374,KEY_T=402,KEY_B=456,BL=AR+8,BR=782,INFO_B=356,STRIP_T=364;
    static final float[] KEY_L={34,117,200},KEY_R={108,191,274};
    MusicCluster(){themed=true;lay.before=1;}
    /** 가사 글씨 (owner 12-10, pit_vehicle_ui "lyric_size", synced to the phone): a step of SCALE, 1 = 보통. */
    static volatile int lyricSize=1;
    /** The steps' factors on 24 / 15 px (owner 12-12: larger than the floating window's LyricLayout.SCALE; 보통 = the old 크게).
     *  A step saved before (on .8 / 1 / 1.25 / 1.5) moves to the step of the same size, 작게 to the new 작게 (fromOld). */
    static final float[] SCALE={1f,1.25f,1.5f,1.8f};
    static float scale(int step){return SCALE[LyricLayout.clean(step)];}
    static int fromOld(int old){old=LyricLayout.clean(old);return old<=1?0:old-1;}
    /** 음악 화면 색 (owner 12-10): the accent and panel fill from the art, faded on a new track (AlbumColor); 테마: as before.
     *  Not the lyrics: they stay white (owner 12-10). */
    final AlbumColor album=new AlbumColor();
    private int acc,fillNow;
    /** acc and fillNow are final colours (the theme's already in them): drawn as they are, not through the theme again. */
    @Override protected int col(int c){int rgb=c&0xffffff;return rgb==(acc&0xffffff)||rgb==(fillNow&0xffffff)?c:super.col(c);}   // ponytail: an N palette colour equal to one of them would skip its mapping

    @Override boolean showsMusic(){return true;}
    @Override boolean ownsMediaToggle(){return true;}
    /** ◀◀ previous, ▶/❚❚ play or pause (the race panel's toggle), ▶▶ next; the gear opens the screen's own settings (a tap
     *  outside them closes them). */
    @Override boolean tap(float x,float y){
        if(panel)return panelTap(x,y);
        if(x>=BR-46&&x<=BR&&y>=TOP&&y<=TOP+40){panel=true;return true;}
        MediaState.Snapshot m=music;if(m!=null&&m.lyrics!=null&&m.lyrics.tap(x,y,m.nowMs()))return true;   // plain lyrics: a line back / on (Lrc.tap)
        if(y<KEY_T-6||y>KEY_B+6)return false;
        for(int i=0;i<3;i++)if(x>=KEY_L[i]-5&&x<=KEY_R[i]+5){CassetteCluster.keyCmd=i==0?-1:i==2?1:TOGGLE;pressed=i;pressedAt=now;return true;}
        return false;
    }
    @Override void taps(Taps t){
        if(panel){t.add("music.close","close","",CL_L,CL_T,PX1-10,CL_B,Taps.TAP);
            if(syncs(music)){t.add("music.slower","lyrics later","",SL_L,SB_T,SL_R,SB_B,Taps.TAP|Taps.HOLD);t.add("music.faster","lyrics earlier","",FA_L,SB_T,FA_R,SB_B,Taps.TAP|Taps.HOLD);t.add("music.sync0","lyrics timing reset","",RS_L,SB_T,RS_R,SB_B,Taps.TAP);}
            for(int i=0;i<SCALE.length;i++)t.add("music.size"+i,"lyrics size "+(i+1),i==lyricSize?"selected":"",SL_L+i*SZ_W,SZ_T-4,Math.min(RS_R,SL_L+(i+1)*SZ_W),SZ_B+4,Taps.TAP);
            t.add("music.color0","album art colour",AlbumColor.on?"selected":"",SL_L,CO_T-4,SL_L+CO_W,CO_B+4,Taps.TAP);t.add("music.color1","theme colour",AlbumColor.on?"":"selected",SL_L+CO_W,CO_T-4,RS_R,CO_B+4,Taps.TAP);
            return;}
        t.add("music.settings","music screen settings","",BR-46,TOP,BR,TOP+40,Taps.TAP);
        String[] k={"previous (sound: no test)","play / pause (sound: no test)","next (sound: no test)"};
        for(int i=0;i<3;i++)t.add("music.key"+i,k[i],"",KEY_L[i]-5,KEY_T-6,KEY_R[i]+5,KEY_B+6,Taps.TAP);}
    /** keyCmd for the play / pause toggle (VehicleDash maps it to requestMedia(0)). */
    static final int TOGGLE=6;
    private int pressed=-1;private long pressedAt;

    @Override protected void draw(Canvas c){
        MediaState.Snapshot m=music;boolean on=m!=null&&m.title.length()>0;
        acc=album.color(on?artwork:null,col(BLUE),col(MUSIC_FILL),now);fillNow=album.bg;   // 음악 화면 색: two ints a frame, the art measured once
        look(on?artwork:null);track(m,on);
        float f=lookAt<0?1:AlbumColor.ease((now-lookAt)/(float)FADE_MS);if(f>=1)old=null;
        if(f<1)blit(c,backS[old.slot],0,52,1);   // the last track's under the new one while it fades in
        if(backS[cur.slot]!=null)blit(c,backS[cur.slot],0,52,f);else still(c,null,0);   // no room for the picture: drawn as it is
        long pos=on?m.nowMs():-1,dur=on?m.durationMs:-1;
        String ts=MediaState.time(pos),te=MediaState.time(dur);   // the times either side of the bar
        float bl=KEY_L[0]+width(ts,13,Typeface.DEFAULT)+8,br=KEY_R[2]-width(te,13,Typeface.DEFAULT)-8;
        text(c,ts,KEY_L[0],BAR_Y+5,13,WHITE,Paint.Align.LEFT,Typeface.DEFAULT);
        text(c,te,KEY_R[2],BAR_Y+5,13,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);
        fill(c,bl,BAR_Y-2,br,BAR_Y+2,LINE);
        if(pos>=0&&dur>0)fill(c,bl,BAR_Y-2,bl+(br-bl)*Math.min(1f,pos/(float)dur),BAR_Y+2,acc);
        boolean playing=on&&m.playState==1;
        String[] k={"◀◀",playing?"❚❚":"▶","▶▶"};
        for(int i=0;i<3;i++){boolean down=i==pressed&&now-pressedAt<250&&now>=pressedAt;
            if(down)cell(c,KEY_L[i],KEY_T,KEY_R[i],KEY_B,0xff233b46,acc);   // the rest are in the still
            bold(c,k[i],(KEY_L[i]+KEY_R[i])/2,(KEY_T+KEY_B)/2+8,22,i==1?WHITE:acc,Paint.Align.CENTER);}

        if(!on)nothing(c);
        else if(m.lyrics!=null)lyrics(c,m,playing);
        else{bold(c,source(m),BL+16,TOP+24,12,acc,Paint.Align.LEFT);
            if(m.playState>=0)bold(c,t(playing?"재생 중":"일시정지"),ST_X,TOP+24,12,playing?acc:MUTED,Paint.Align.RIGHT);
            if(!panel)big(c,m);}
        strip(c);
        if(panel)panel(c,on?m:null);
    }
    /** The cells' fill alpha over the backdrop (owner 12-12: the blurred art shows through, the text stays readable). */
    static final int SEE=0x80;
    /** A track's still, made once when its art, colour or theme changes, into one of two kept bitmaps (the other holds the
     *  last track's while it fades out; ENGINE_UI_RULES 3-3, 3-4: made only on first sight, reused): the body (800 x BODY_H,
     *  opaque) with the art blurred over it, darkened (no art: the page's background), two soft blobs in the music colour, the
     *  art in its square (or the empty cover) and every cell, see-through. A frame copies it 1:1 (owner 12-12: it drew the
     *  backdrop, two moving blobs, the cover and seven see-through cells each frame, 13 ms against 9 before them on a 4.2
     *  emulator, and the blobs and the fill moved in jumps at the page's 5 frames a second). */
    static final class Look{Bitmap art;int slot;int key;boolean albumOn;}
    private Look cur,old;
    private final Bitmap[] backS=new Bitmap[2];
    /** Looks made (MusicLookTest: one a picture, none a frame). */
    static int looks;
    /** Whether a crossfade is running (MusicLookTest). */
    boolean fading(){return old!=null;}
    /** Whether a frame now differs from the next without new values: a crossfade, a title sliding in (VehicleDash and the
     *  phone draw faster only then; the page is otherwise still between values). */
    boolean moving(){return old!=null||slide()>0;}
    /** When cur came (the crossfade from old, FADE_MS); -1: shown at once (the first sight, back on screen). */
    private long lookAt=-1;
    static final long FADE_MS=700;
    private final Paint soft=new Paint(Paint.FILTER_BITMAP_FLAG),flat=new Paint(0);
    private final android.graphics.Rect src=new android.graphics.Rect();
    private final RectF dst=new RectF();
    private void look(Bitmap a){
        if(a!=null&&a.isRecycled())a=null;
        int bg=album.bgTo(),key=(((col(BLUE)*31+col(LINE))*31+col(PANEL))*31+bg+Theme.current().shape)*31+com.veloster.i18n.UiText.language().hashCode();   // what the still is drawn in (its labels: the language)
        if(cur!=null&&cur.key==key&&cur.albumOn==AlbumColor.on&&(cur.art==a||same(cur.art,a))){cur.art=a;return;}   // the same picture sent again (a URI source re-reads its file): kept
        Look l=new Look();looks++;l.art=a;l.key=key;l.albumOn=AlbumColor.on;l.slot=cur==null?0:1-cur.slot;
        int shown=fillNow,shownAcc=acc,to=AlbumColor.target(a,col(BLUE));fillNow=bg;acc=to;   // the cells and labels in the colours the fade ends on (col() leaves fillNow and acc as they are)
        try{Bitmap b=backS[l.slot]=slot(backS[l.slot],800,BODY_H);Canvas bc=new Canvas(b);bc.translate(0,-52);still(bc,a,to);b.setHasAlpha(false);}   // opaque: a frame copies it without blending
        catch(OutOfMemoryError e){backS[l.slot]=null;}
        finally{fillNow=shown;acc=shownAcc;}
        if(cur!=null&&seen&&backS[cur.slot]!=null&&backS[l.slot]!=null){old=cur;lookAt=now;}else{old=null;lookAt=-1;}   // ponytail: mid-fade the older one just goes (its slot is the new one's)
        cur=l;seen=true;
    }
    /** What does not move, in screen coordinates (look() draws it into the still; a frame only when the still could not be
     *  made: then without the blurred art). */
    private void still(Canvas c,Bitmap a,int blobColor){
        boolean art=a!=null&&a.getWidth()>0&&a.getHeight()>0;soft.setAlpha(255);
        Bitmap s=art?blurred(a):null;
        if(s!=null){dst.set(0,52,800,480);c.drawBitmap(s,null,dst,soft);s.recycle();}else fill(c,0,52,800,480,BG);
        if(blobColor!=0){Bitmap bl=blob(blobColor);float r=BLOB_D/2f;   // two soft blobs, where they used to drift around
            soft.setAlpha(BLOB_A);dst.set(250-r,220-r,250+r,220+r);c.drawBitmap(bl,null,dst,soft);
            soft.setAlpha(BLOB_A*4/5);dst.set(590-r,330-r,590+r,330+r);c.drawBitmap(bl,null,dst,soft);soft.setAlpha(255);bl.recycle();}
        if(art){int w=a.getWidth(),h=a.getHeight(),sq=Math.min(w,h);src.set((w-sq)/2,(h-sq)/2,(w+sq)/2,(h+sq)/2);dst.set(AL,TOP,AR,TOP+CV);c.drawBitmap(a,src,dst,soft);}
        else{fill(c,AL,TOP,AR,TOP+CV,COVER);
            bold(c,"♪",AL+CV/2,TOP+CV*.61f,CV*.35f,BLUE,Paint.Align.CENTER);
            text(c,"ALBUM ART",AL+CV/2,TOP+CV*.84f,13,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);}
        edge(c);
        int see=fillNow&0xffffff|SEE<<24,panel=PANEL&0xffffff|SEE<<24;
        cell(c,AL,CTL_T,AR,BOT,see,LINE);
        for(int i=0;i<3;i++)cell(c,KEY_L[i],KEY_T,KEY_R[i],KEY_B,panel,LINE);
        cell(c,BL,TOP,BR,INFO_B,see,LINE);gear(c);
        cell(c,BL,STRIP_T,BR,BOT,see,LINE);stripStill(c);
    }
    /** Whether a and b look the same: their size and a 5 x 5 grid of pixels (no copy: getPixel). */
    static boolean same(Bitmap a,Bitmap b){
        if(a==null||b==null||a.isRecycled()||b.isRecycled()||a.getWidth()!=b.getWidth()||a.getHeight()!=b.getHeight())return false;
        int w=a.getWidth(),h=a.getHeight();
        for(int y=0;y<5;y++)for(int x=0;x<5;x++){int px=(2*x+1)*w/10,py=(2*y+1)*h/10;if(a.getPixel(px,py)!=b.getPixel(px,py))return false;}
        return true;
    }
    /** b cleared for a new picture, or made w x h when there is none (only then). */
    private static Bitmap slot(Bitmap b,int w,int h){
        if(b!=null&&!b.isRecycled()&&b.getWidth()==w&&b.getHeight()==h){b.eraseColor(0);return b;}   // eraseColor also marks it changed (4.2 re-uploads the texture)
        return Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
    }
    private boolean seen;
    /** The body under the header, the still's size. */
    static final int BODY_H=428;
    /** The art's middle in the body's shape, BW x BH, blurred (three box passes, near a Gaussian), darkened to DARK (the
     *  caller draws it smooth over the body and recycles it). */
    static final int BW=96,BH=52,BLUR=4;static final float DARK=.42f;
    Bitmap blurred(Bitmap a){
        int w=a.getWidth(),h=a.getHeight(),bw=Math.min(w,Math.round(h*800f/BODY_H)),bh=Math.min(h,Math.round(bw*BODY_H/800f));
        src.set((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);
        Bitmap small=Bitmap.createBitmap(BW,BH,Bitmap.Config.ARGB_8888);dst.set(0,0,BW,BH);new Canvas(small).drawBitmap(a,src,dst,soft);
        int[] px=new int[BW*BH];small.getPixels(px,0,BW,0,0,BW,BH);
        blur(px,BW,BH,BLUR);blur(px,BW,BH,BLUR);blur(px,BW,BH,BLUR);
        for(int i=0;i<px.length;i++){int p=px[i];px[i]=0xff000000|Math.round(((p>>16)&255)*DARK)<<16|Math.round(((p>>8)&255)*DARK)<<8|Math.round((p&255)*DARK);}
        small.setPixels(px,0,BW,0,0,BW,BH);return small;
    }
    /** A box blur of radius r over w x h ARGB pixels, rows then columns, the edges held. */
    static void blur(int[] px,int w,int h,int r){
        int[] t=new int[px.length];
        for(int pass=0;pass<2;pass++){int[] src=pass==0?px:t,dst=pass==0?t:px;int len=pass==0?w:h,lines=pass==0?h:w;
            for(int ln=0;ln<lines;ln++){int sr=0,sg=0,sb=0,n=2*r+1;
                for(int k=-r;k<=r;k++){int q=src[at(ln,Math.max(0,Math.min(len-1,k)),w,pass)];sr+=(q>>16)&255;sg+=(q>>8)&255;sb+=q&255;}
                for(int i=0;i<len;i++){dst[at(ln,i,w,pass)]=0xff000000|(sr/n)<<16|(sg/n)<<8|(sb/n);
                    int out=src[at(ln,Math.max(0,i-r),w,pass)],in=src[at(ln,Math.min(len-1,i+r+1),w,pass)];
                    sr+=((in>>16)&255)-((out>>16)&255);sg+=((in>>8)&255)-((out>>8)&255);sb+=(in&255)-(out&255);}}}
    }
    private static int at(int line,int i,int w,int pass){return pass==0?line*w+i:i*w+line;}
    /** A soft round blob in colour c, BLOB px (full in the middle, gone at the edge: smoothstep), drawn smooth at BLOB_D. */
    static final int BLOB=48,BLOB_D=280,BLOB_A=90;
    static Bitmap blob(int c){
        int[] px=new int[BLOB*BLOB];float r=BLOB/2f;
        for(int y=0;y<BLOB;y++)for(int x=0;x<BLOB;x++){float d=(float)Math.hypot(x+.5f-r,y+.5f-r)/r,a=1-AlbumColor.ease(d);px[y*BLOB+x]=Math.round(a*255)<<24|c&0xffffff;}
        Bitmap b=Bitmap.createBitmap(BLOB,BLOB,Bitmap.Config.ARGB_8888);b.setPixels(px,0,BLOB,0,0,BLOB,BLOB);return b;
    }
    /** b at x, y (whole pixels: a straight copy, no filtering) at alpha. */
    private void blit(Canvas c,Bitmap b,float x,float y,float alpha){
        if(b==null||alpha<=0)return;flat.setAlpha(Math.round(Math.min(1,alpha)*255));c.drawBitmap(b,Math.round(x),Math.round(y),flat);}
    private void edge(Canvas c){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(col(LINE));c.drawRect(AL+.5f,TOP+.5f,AR-.5f,TOP+CV-.5f,p);p.setStyle(Paint.Style.FILL);}
    /** Off this screen (PitRenderer.trim): the looks go (ENGINE_UI_RULES 3-3); never the art itself (a cover may be it). Back
     *  on screen the track shows at once, no fade. */
    @Override void trim(){super.trim();recycle(backS);cur=null;old=null;seen=false;lookAt=-1;trackT=null;panel=false;}

    /** A new track (title or artist): its title slides in from the right over SLIDE_MS (not on the first sight). */
    private void track(MediaState.Snapshot m,boolean on){
        String t=on?m.title:"",a=on?m.artist:"";
        if(trackT!=null&&(!t.equals(trackT)||!a.equals(trackA)))trackAt=now;
        trackT=t;trackA=a;
    }
    private String trackT,trackA;private long trackAt=Long.MIN_VALUE/2;
    static final long SLIDE_MS=450;
    /** How far right the title block is now (0 when in place). */
    private float slide(){long d=now-trackAt;return d>=SLIDE_MS||d<0?0:(1-AlbumColor.ease(d/(float)SLIDE_MS))*56;}

    /** Synced lyrics: the title (and play state), the artist · album (and source) in two short lines, then the lyrics
     *  (LyricLayout): the line now large, bold and white (owner 12-10: not the art's or the theme's colour, those are the bar's,
     *  the keys' and the panel's), the ones next to it muted, further ones dim; a gap is ♪. 가사 글씨 (lyricSize) scales both sizes. */
    private void lyrics(Canvas c,MediaState.Snapshot m,boolean playing){
        String st=m.playState>=0?t(playing?"재생 중":"일시정지"):"",src=source(m);
        float sw=st.isEmpty()?0:width(st,12,Typeface.DEFAULT_BOLD)+12,rw=width(src,11,Typeface.DEFAULT_BOLD)+12;
        float dx=slide();if(dx>0){c.save();c.clipRect(BL+1,TOP+1,BR-1,TOP+62);c.translate(dx,0);}   // a new track's title slides in
        fitted(c,m.title,BL+16,TOP+28,20,16,BR-BL-32-sw-GEAR_W,WHITE,true);
        fitted(c,sub(m),BL+16,TOP+50,14,12,BR-BL-32-rw,MUTED,false);
        if(dx>0)c.restore();
        if(!st.isEmpty())bold(c,st,ST_X,TOP+27,12,playing?acc:MUTED,Paint.Align.RIGHT);
        bold(c,src,BR-16,TOP+50,11,acc,Paint.Align.RIGHT);
        fill(c,BL+16,TOP+62,BR-16,TOP+63,LINE);
        if(panel)return;   // the settings cover the lines
        Lrc l=m.lyrics;long pos=m.lyricMs();   // 가사 싱크 (LyricSync)
        float s=scale(lyricSize);
        if(l.plain)text(c,t("시간 없는 가사 · LRCLIB"),BL+16,INFO_B-10,12,DIM,Paint.Align.LEFT,Typeface.DEFAULT);   // no times: spread over the track, taps step it
        int i=pos<0&&!l.plain?-1:l.shown(Math.max(0,pos));
        lay.place(l,i,TOP+72,INFO_B-(l.plain?22:6),BR-BL-36,24*s,15*s,12,Typeface.DEFAULT_BOLD,Typeface.DEFAULT);   // a long line no smaller than 12 px; again only when the line changes
        for(int k=0;k<lay.n;k++){int tr=lay.tier[k];   // line by line (owner 12-12: no 노래방 fill)
            text(c,lay.text[k],(BL+BR)/2,lay.y[k],lay.size[k],tr==0?WHITE:tr==1?MUTED:DIM,Paint.Align.CENTER,tr==0?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);}
    }
    private final LyricLayout lay=new LyricLayout();
    private static String source(MediaState.Snapshot m){return m.source.length()==0?"MEDIA":m.source;}
    /** No lyrics: the track in large type, over the room the lyrics would have (two lines for a long title). */
    private void big(Canvas c,MediaState.Snapshot m){
        float w=BR-BL-32;String[] tl=wrap(m.title,30,w);
        boolean al=m.album.length()>0,mt=m.meta.length()>0;   // no album, no year: no line (no gap)
        float h=tl.length*40+34+(al?32:0)+(mt?26:0),y=(TOP+36+INFO_B)/2-h/2+28;   // the block centred in the room under the source line
        float dx=slide();if(dx>0){c.save();c.clipRect(BL+1,TOP+36,BR-1,INFO_B-24);c.translate(dx,0);}   // a new track's slides in
        for(String s:tl){fitted(c,s,BL+16,y,30,30,w,WHITE,true);y+=40;}
        fitted(c,m.artist.length()==0?"—":m.artist,BL+16,y+6,20,15,w,MUTED,false);y+=6;
        if(al){y+=32;fitted(c,m.album,BL+16,y,16,13,w,DIM,false);}
        if(mt){y+=26;fitted(c,m.meta,BL+16,y,14,12,w,DIM,false);}   // 2019 · K-Pop (the phone's iTunes search)
        if(dx>0)c.restore();
        if(m.noLyrics)text(c,t("가사 없음 · LRCLIB"),BL+16,INFO_B-14,12,DIM,Paint.Align.LEFT,Typeface.DEFAULT);   // the phone looked: none (12-11)
        else if(m.lyrics==null&&MediaState.offline!=null)text(c,MediaState.offline,BL+16,INFO_B-14,12,DIM,Paint.Align.LEFT,Typeface.DEFAULT);   // the phone without internet (P1): why there are none yet
    }
    private void nothing(Canvas c){
        bold(c,"MEDIA",BL+16,TOP+24,12,BLUE,Paint.Align.LEFT);
        text(c,t("재생 중인 곡 없음"),(BL+BR)/2,232,22,MUTED,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
    }
    /** artist · album · year, made once per track (the snapshot's strings stay the same objects while it plays). */
    private String sub(MediaState.Snapshot m){
        if(m.artist==subA&&m.album==subB&&m.year==subC)return sub;
        subA=m.artist;subB=m.album;subC=m.year;String y=m.year;
        StringBuilder b=new StringBuilder(m.artist.length()==0?"—":m.artist);if(m.album.length()>0)b.append(" · ").append(m.album);if(y.length()>0)b.append(" · ").append(y);
        return sub=b.toString();
    }
    private String sub="",subA,subB,subC;

    /** The drive cell (owner 12-12 3rd: in the track's colours, two or three values more): speed and gear large on the left,
     *  then the RPM number and bar, under them boost · oil (the ECU's, Telemetry 1) · coolant · intake. Labels, units, the
     *  divider and the bar's track are in the still (stripStill, the music colour); a frame draws the values (white, bold as
     *  the title) and the bar's fill. Every value is one the engine already has (hscan, oil from the 5 s 22 E001): nothing asked more. */
    static final float SP_X=BL+16,GR_X=BL+120,DIV_X=BL+190,RL=BL+204,RR=BR-16,LAB_Y=STRIP_T+22,BAR_T=STRIP_T+31,BAR_B=BAR_T+8,
        SUB_Y=STRIP_T+64,VAL_Y=BOT-14,SUB_W=(RR-RL)/4;
    static final int[] SUB={Telemetry.BOOST,1,2,Telemetry.INTAKE};
    static final String[] SUB_KO={"부스트","유온","냉각수","흡기"};
    private void stripStill(Canvas c){
        bold(c,"km/h",SP_X,LAB_Y,11,acc,Paint.Align.LEFT);bold(c,"GEAR",GR_X,LAB_Y,11,acc,Paint.Align.LEFT);
        fill(c,DIV_X,STRIP_T+12,DIV_X+1,BOT-12,acc&0xffffff|0x60<<24);
        bold(c,"rpm",RL,LAB_Y,11,acc,Paint.Align.LEFT);
        fill(c,RL,BAR_T,RR,BAR_B,acc&0xffffff|0x48<<24);
        for(int i=0;i<SUB.length;i++)fitText(c,t(SUB_KO[i])+" "+Telemetry.UNITS[SUB[i]],RL+i*SUB_W,SUB_Y,11,SUB_W-6,acc,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
    }
    private void strip(Canvas c){
        bold(c,val(0,7,v(7)),SP_X,VAL_Y+1,52,WHITE,Paint.Align.LEFT);
        String g=gear();if(g==null||g.isEmpty())g="—";
        bold(c,g,GR_X,VAL_Y+1,g.length()>1?36:52,WHITE,Paint.Align.LEFT);
        float rpm=v(0),max=prof.maxRpm>0?prof.maxRpm:7000;
        bold(c,val(1,0,rpm),RR,LAB_Y+2,20,WHITE,Paint.Align.RIGHT);
        if(!Float.isNaN(rpm))fill(c,RL,BAR_T,RL+(RR-RL)*clamp(rpm/max,0,1),BAR_B,rpm>=max*.85f?danger():acc);
        ColdRpm.hbar(c,RL,BAR_T,RR,BAR_B,max,4);
        for(int i=0;i<SUB.length;i++)bold(c,val(2+i,SUB[i],v(SUB[i])),RL+i*SUB_W,VAL_Y,20,WHITE,Paint.Align.LEFT);
    }
    /** Tiles.text(sig, x), made again only when its digits change (String.format on Dalvik allocates; ENGINE_UI_RULES 3-4). */
    private String val(int k,int sig,float x){
        long key=Tiles.textKey(sig,x);if(vals[k]!=null&&valKeys[k]==key)return vals[k];
        valKeys[k]=key;return vals[k]=Tiles.text(sig,x);
    }
    private final String[] vals=new String[6];private final long[] valKeys=new long[6];

    // ---- 음악 화면 설정 (owner 12-12 3rd): the gear (in the still) opens a window over the lyrics: 가사 싱크 for this track
    // (LyricSync, synced lyrics only) and 가사 글씨 (lyricSize, moved here from 설정 → 화면 옵션). Closed: nothing drawn.
    /** The gear's room right of the play state, its middle. */
    static final float GEAR_W=26,ST_X=BR-16-GEAR_W,GX=BR-22,GY=TOP+22;
    /** The window and its rows: the sync buttons (slower, the value between, faster, reset), the four sizes. */
    static final float PX0=BL+10,PY0=TOP+68,PX1=BR-10,PY1=PY0+250,CL_L=PX1-74,CL_T=PY0+6,CL_B=PY0+34,
        SB_T=PY0+56,SB_B=PY0+96,SL_L=PX0+112,SL_R=PX0+196,FA_L=PX0+280,FA_R=PX0+364,RS_L=PX0+376,RS_R=PX1-16,
        SZ_T=PY0+112,SZ_B=PY0+152,SZ_W=(RS_R-SL_L)/4,CO_T=PY0+168,CO_B=PY0+208,CO_W=(RS_R-SL_L)/2;   // CO: 음악 화면 색 (owner 12-14, M5; 설정 → 화면 옵션 too)
    /** The window is open (a tap on the gear; a tap outside it, 닫기 or leaving the screen closes it). */
    boolean panel;
    /** A setting changed here: the host saves it (VehicleDash: pit_vehicle_ui) or sends it to the car (the phone's Board). */
    static volatile boolean edited;
    static boolean consumeEdited(){boolean e=edited;edited=false;return e;}
    private void gear(Canvas c){
        ring(c,GX,GY,5.5f,3,acc);
        for(int k=0;k<8;k++){double a=k*Math.PI/4;float cx=(float)Math.cos(a),cy=(float)Math.sin(a);line(c,GX+cx*7,GY+cy*7,GX+cx*10.5f,GY+cy*10.5f,3,acc);}
    }
    private static boolean in(float x,float y,float l,float t,float r,float b){return x>=l-4&&x<=r+4&&y>=t-4&&y<=b+4;}
    private boolean syncs(MediaState.Snapshot m){return m!=null&&m.title.length()>0&&m.lyrics!=null&&!m.lyrics.plain;}
    private boolean panelTap(float x,float y){
        MediaState.Snapshot m=music;
        if(!in(x,y,PX0,PY0,PX1,PY1)||in(x,y,CL_L,CL_T,PX1-10,CL_B)){panel=false;return true;}
        int d=holdDir(x,y);if(d!=0){step(d);return true;}
        if(syncs(m)&&in(x,y,RS_L,SB_T,RS_R,SB_B)){LyricSync.set(LyricSync.key(m),0);edited=true;return true;}
        if(y>=SZ_T-4&&y<=SZ_B+4&&x>=SL_L&&x<=RS_R){lyricSize=Math.max(0,Math.min(SCALE.length-1,(int)((x-SL_L)/SZ_W)));edited=true;}
        if(y>=CO_T-4&&y<=CO_B+4&&x>=SL_L&&x<=RS_R){AlbumColor.on=x<SL_L+CO_W;edited=true;}   // 앨범 아트 · 테마 (lyric_color)
        return true;
    }
    /** -1 / +1: the finger is on 느리게 / 빠르게 (the host repeats step while it stays, 길게 누르면 계속); 0 elsewhere. */
    int holdDir(float x,float y){
        if(!panel||!syncs(music))return 0;
        return in(x,y,SL_L,SB_T,SL_R,SB_B)?-1:in(x,y,FA_L,SB_T,FA_R,SB_B)?1:0;
    }
    /** The lyrics half a second earlier (+1) or later (-1) on this track. */
    void step(int d){MediaState.Snapshot m=music;if(!syncs(m))return;String k=LyricSync.key(m);LyricSync.set(k,LyricSync.get(k)+d*LyricSync.STEP);edited=true;}
    private void panel(Canvas c,MediaState.Snapshot m){
        cell(c,PX0,PY0,PX1,PY1,fillNow|0xff000000,acc);
        bold(c,t("음악 화면 설정"),PX0+16,PY0+25,14,WHITE,Paint.Align.LEFT);
        cell(c,CL_L,CL_T,PX1-10,CL_B,PANEL,LINE);bold(c,t("닫기"),(CL_L+PX1-10)/2,CL_B-9,12,WHITE,Paint.Align.CENTER);
        fill(c,PX0+16,PY0+42,PX1-16,PY0+43,LINE);
        boolean on=syncs(m);int ink=on?WHITE:DIM;
        bold(c,t("가사 싱크"),PX0+16,PY0+76,13,acc,Paint.Align.LEFT);
        if(!on)text(c,t("시간 가사 없음"),PX0+16,PY0+93,11,DIM,Paint.Align.LEFT,Typeface.DEFAULT);
        cell(c,SL_L,SB_T,SL_R,SB_B,PANEL,LINE);bold(c,t("느리게"),(SL_L+SL_R)/2,SB_B-15,13,ink,Paint.Align.CENTER);
        cell(c,FA_L,SB_T,FA_R,SB_B,PANEL,LINE);bold(c,t("빠르게"),(FA_L+FA_R)/2,SB_B-15,13,ink,Paint.Align.CENTER);
        cell(c,RS_L,SB_T,RS_R,SB_B,PANEL,LINE);bold(c,t("초기화"),(RS_L+RS_R)/2,SB_B-15,12,on?MUTED:DIM,Paint.Align.CENTER);
        bold(c,on?LyricSync.text(LyricSync.get(LyricSync.key(m))):"—",(SL_R+FA_L)/2,SB_B-12,20,ink,Paint.Align.CENTER);
        bold(c,t("가사 글씨"),PX0+16,PY0+136,13,acc,Paint.Align.LEFT);
        int sel=LyricLayout.clean(lyricSize);
        for(int i=0;i<SCALE.length;i++){float l=SL_L+i*SZ_W,r=l+SZ_W-6;boolean s=i==sel;
            cell(c,l,SZ_T,r,SZ_B,s?0xff233b46:PANEL,s?acc:LINE);fitText(c,t(FloatSettings.SIZES[i]),(l+r)/2,SZ_B-15,13,r-l-8,s?acc:WHITE,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);}
        bold(c,t("음악 화면 색"),PX0+16,PY0+192,13,acc,Paint.Align.LEFT);
        for(int i=0;i<2;i++){float l=SL_L+i*CO_W,r=l+CO_W-6;boolean s=(i==0)==AlbumColor.on;
            cell(c,l,CO_T,r,CO_B,s?0xff233b46:PANEL,s?acc:LINE);fitText(c,t(SettingsLayout.LYR_COLORS[i]),(l+r)/2,CO_B-15,13,r-l-8,s?acc:WHITE,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);}
        text(c,t("길게 누르면 계속 · 곡마다 저장"),PX0+16,PY1-14,11,DIM,Paint.Align.LEFT,Typeface.DEFAULT);
    }

    // ---- the race page's look: the theme's cell shape (cut corners by default) and text fitted to a width
    private final RectF cellRect=new RectF();
    private void cell(Canvas c,float l,float t,float rr,float b,int fill,int edge){
        if(ThemeShapes.cell(c,p,path,cellRect,l,t,rr,b,col(fill),col(edge)))return;
        path.reset();path.moveTo(l,t);path.lineTo(rr-12,t);path.lineTo(rr,t+12);path.lineTo(rr,b);path.lineTo(l+12,b);path.lineTo(l,b-12);path.close();
        long k=key(key(key(key(31,l),t),rr),b);
        poly(c,fill,k);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(col(edge));c.drawPath(memo(k),p);p.setStyle(Paint.Style.FILL);
    }
    private void fitted(Canvas c,String s,float x,float y,float size,float min,float w,int color,boolean bold){fitted(c,s,x,y,size,min,w,color,bold,Paint.Align.LEFT);}
    /** One line in w: shrunk down to min, then ended in …. */
    private void fitted(Canvas c,String s,float x,float y,float size,float min,float w,int color,boolean bold,Paint.Align a){
        Typeface f=bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT;float sz=size;
        while(sz>min&&width(s,sz,f)>w)sz--;
        text(c,cut(s,sz,f,w),x,y,sz,color,a,f);
    }
    private String cut(String s,float size,Typeface f,float w){
        if(width(s,size,f)<=w)return s;
        int lo=0,hi=s.length();while(lo<hi){int m=(lo+hi+1)/2;if(width(s.substring(0,m)+"…",size,f)<=w)lo=m;else hi=m-1;}
        return s.substring(0,lo).trim()+"…";
    }
    /** A title in at most two lines at size: broken at the last space that fits (else by characters), the rest ellipsised by fitted. */
    String[] wrap(String s,float size,float w){
        Typeface f=Typeface.DEFAULT_BOLD;if(width(s,size,f)<=w)return new String[]{s};
        int lo=1,hi=s.length();while(lo<hi){int m=(lo+hi+1)/2;if(width(s.substring(0,m),size,f)<=w)lo=m;else hi=m-1;}
        int cut=s.lastIndexOf(' ',lo);if(cut<lo/2)cut=lo;
        return new String[]{s.substring(0,cut).trim(),s.substring(cut).trim()};
    }
}
