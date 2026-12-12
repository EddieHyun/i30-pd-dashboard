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
 * title, artist and album large. Bottom right: speed, gear and an RPM bar. The race page's music panel look (PitRenderer
 * drawCombined): its colours, the theme's cell shape. Long titles end in … (one rule everywhere on this screen).
 * Owner 12-12: the art blurred large behind it all with two soft blobs of the music colour drifting, the cells see-through;
 * the line now fills from the left as it is sung; the art's edge glows with RPM and pedal, red flashing at the shift point
 * (차 연동 효과); a new track crossfades its art and backdrop and slides its title in. The blur and the blob are made once a
 * picture (Look), a frame only draws them (ENGINE_UI_RULES 3-4).
 */
final class MusicCluster extends ClusterKit {
    static final int BG=PitRenderer.BG,PANEL=PitRenderer.PANEL,LINE=PitRenderer.LINE,BLUE=PitRenderer.BLUE,WHITE=PitRenderer.WHITE,MUTED=PitRenderer.MUTED,
        MUSIC_FILL=0xff12212a,COVER=0xff1c303b,DIM=0xff5f7079;
    /** The art (CV square at AL, TOP), the keys' cell under it (to BOT) with the bar and the three keys; the right panel (BL..BR,
     *  to INFO_B); the drive strip. Owner 12-09: the art narrower, its cell no wider than the picture, the room to the lyrics. */
    static final float AL=18,TOP=60,CV=272,AR=AL+CV,CTL_T=TOP+CV+8,BOT=468,BAR_Y=374,KEY_T=402,KEY_B=456,BL=AR+8,BR=782,INFO_B=390,STRIP_T=400;
    static final float[] KEY_L={34,117,200},KEY_R={108,191,274};
    MusicCluster(){themed=true;lay.before=1;}
    /** 가사 글씨 (owner 12-10, pit_vehicle_ui "lyric_size", synced to the phone): a step of SCALE, 1 = 보통. */
    static volatile int lyricSize=1;
    /** The steps' factors on 24 / 15 px (owner 12-12: larger than the floating window's LyricLayout.SCALE; 보통 = the old 크게).
     *  A step saved before (on .8 / 1 / 1.25 / 1.5) moves to the step of the same size, 작게 to the new 작게 (fromOld). */
    static final float[] SCALE={1f,1.25f,1.5f,1.8f};
    static float scale(int step){return SCALE[LyricLayout.clean(step)];}
    static int fromOld(int old){old=LyricLayout.clean(old);return old<=1?0:old-1;}
    /** 차 연동 효과 (owner 12-12, pit_vehicle_ui "music_fx", synced to the phone, on by default): the art's edge glows with
     *  RPM and pedal, the backdrop breathes with them, red flashing at the shift point. */
    static volatile boolean carFx=true;
    /** 설정 → RPM's shift point (PitRenderer, every frame). */
    int shiftTarget=6000;
    /** 음악 화면 색 (owner 12-10): the accent and panel fill from the art, faded on a new track (AlbumColor); 테마: as before.
     *  Not the lyrics: they stay white (owner 12-10). */
    final AlbumColor album=new AlbumColor();
    private int acc,fillNow;
    /** acc and fillNow are final colours (the theme's already in them): drawn as they are, not through the theme again. */
    @Override protected int col(int c){int rgb=c&0xffffff;return rgb==(acc&0xffffff)||rgb==(fillNow&0xffffff)?c:super.col(c);}   // ponytail: an N palette colour equal to one of them would skip its mapping

    @Override boolean showsMusic(){return true;}
    @Override boolean ownsMediaToggle(){return true;}
    /** ◀◀ previous, ▶/❚❚ play or pause (the race panel's toggle), ▶▶ next. */
    @Override boolean tap(float x,float y){
        MediaState.Snapshot m=music;if(m!=null&&m.lyrics!=null&&m.lyrics.tap(x,y,m.nowMs()))return true;   // plain lyrics: a line back / on (Lrc.tap)
        if(y<KEY_T-6||y>KEY_B+6)return false;
        for(int i=0;i<3;i++)if(x>=KEY_L[i]-5&&x<=KEY_R[i]+5){CassetteCluster.keyCmd=i==0?-1:i==2?1:TOGGLE;pressed=i;pressedAt=now;return true;}
        return false;
    }
    /** keyCmd for the play / pause toggle (VehicleDash maps it to requestMedia(0)). */
    static final int TOGGLE=6;
    private int pressed=-1;private long pressedAt;

    @Override protected void draw(Canvas c){
        MediaState.Snapshot m=music;boolean on=m!=null&&m.title.length()>0;
        acc=album.color(on?artwork:null,col(BLUE),col(MUSIC_FILL),now);fillNow=album.bg;   // 음악 화면 색: two ints a frame, the art measured once
        look(on?artwork:null);track(m,on);
        float f=lookAt<0?1:AlbumColor.ease((now-lookAt)/(float)FADE_MS);if(f>=1)old=null;
        float e=carFx?drive():0;
        backdrop(c,f,e);
        cover(c,f);glow(c,e);
        int seeThrough=fillNow&0xffffff|SEE<<24;
        cell(c,AL,CTL_T,AR,BOT,seeThrough,LINE);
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
            cell(c,KEY_L[i],KEY_T,KEY_R[i],KEY_B,down?0xff233b46:PANEL&0xffffff|SEE<<24,down?acc:LINE);
            bold(c,k[i],(KEY_L[i]+KEY_R[i])/2,(KEY_T+KEY_B)/2+8,22,i==1?WHITE:acc,Paint.Align.CENTER);}

        cell(c,BL,TOP,BR,INFO_B,seeThrough,LINE);
        if(!on)nothing(c);
        else if(m.lyrics!=null)lyrics(c,m,pos,playing);
        else{bold(c,source(m),BL+16,TOP+24,12,acc,Paint.Align.LEFT);
            if(m.playState>=0)bold(c,t(playing?"재생 중":"일시정지"),BR-16,TOP+24,12,playing?acc:MUTED,Paint.Align.RIGHT);
            big(c,m);}
        strip(c);
    }
    /** The cells' fill alpha over the backdrop (owner 12-12: the blurred art shows through, the text stays readable). */
    static final int SEE=0x80;
    /** A track's pictures, made once when its art or colour changes, into one of two kept slots (the other holds the last
     *  track's while it fades out; ENGINE_UI_RULES 3-4: bitmaps reused, made only on first sight): the art's square at CV, the
     *  backdrop (the art blurred over the body, darkened, at 1:1), a soft blob in the music colour at 1:1. No art: no cover,
     *  no backdrop (the page's own background). */
    static final class Look{Bitmap art;int slot;boolean hasArt;int theme;boolean albumOn;int blobColor;}
    private Look cur,old;
    private final Bitmap[] coverS=new Bitmap[2],backS=new Bitmap[2],blobS=new Bitmap[2];
    /** Looks made (MusicLookTest: one a picture, none a frame). */
    static int looks;
    /** Whether a crossfade is running (MusicLookTest). */
    boolean fading(){return old!=null;}
    /** When cur came (the crossfade from old, FADE_MS); -1: shown at once (the first sight, back on screen). */
    private long lookAt=-1;
    static final long FADE_MS=700;
    private final Paint soft=new Paint(Paint.FILTER_BITMAP_FLAG),flat=new Paint(0);
    private final android.graphics.Rect src=new android.graphics.Rect();
    private final RectF dst=new RectF();
    private void look(Bitmap a){
        if(a!=null&&a.isRecycled())a=null;
        int th=col(BLUE);
        if(cur!=null&&cur.theme==th&&cur.albumOn==AlbumColor.on&&(cur.art==a||same(cur.art,a))){cur.art=a;return;}   // the same picture sent again (a URI source re-reads its file): kept
        Look l=new Look();looks++;l.art=a;l.theme=th;l.albumOn=AlbumColor.on;l.blobColor=AlbumColor.target(a,th);l.slot=cur==null?0:1-cur.slot;
        int k=l.slot;soft.setAlpha(255);
        if(a!=null&&a.getWidth()>0&&a.getHeight()>0)try{
            int w=a.getWidth(),h=a.getHeight(),sq=Math.min(w,h);
            coverS[k]=slot(coverS[k],Math.round(CV),Math.round(CV));src.set((w-sq)/2,(h-sq)/2,(w+sq)/2,(h+sq)/2);dst.set(0,0,CV,CV);
            new Canvas(coverS[k]).drawBitmap(a,src,dst,soft);
            backS[k]=slot(backS[k],800,BODY_H);backdrop(a,backS[k]);backS[k].setHasAlpha(false);   // opaque: a frame copies it without blending
            l.hasArt=true;}
        catch(OutOfMemoryError e){l.hasArt=false;}
        blobS[k]=slot(blobS[k],BLOB_D,BLOB_D);blob(l.blobColor,blobS[k]);
        if(cur!=null&&seen){old=cur;lookAt=now;}else lookAt=-1;   // ponytail: mid-fade the older one just goes (its slot is the new one's)
        cur=l;seen=true;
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
    /** The body under the header, the backdrop's size. */
    static final int BODY_H=428;
    /** The backdrop: the art's middle in the body's shape, BW x BH, blurred (three box passes, near a Gaussian), darkened to
     *  DARK, then drawn smooth over out (800 x BODY_H) once a track: a frame copies it 1:1. */
    static final int BW=96,BH=52,BLUR=4;static final float DARK=.42f;
    void backdrop(Bitmap a,Bitmap out){
        int w=a.getWidth(),h=a.getHeight(),bw=Math.min(w,Math.round(h*800f/BODY_H)),bh=Math.min(h,Math.round(bw*BODY_H/800f));
        src.set((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);
        Bitmap small=Bitmap.createBitmap(BW,BH,Bitmap.Config.ARGB_8888);dst.set(0,0,BW,BH);new Canvas(small).drawBitmap(a,src,dst,soft);
        int[] px=new int[BW*BH];small.getPixels(px,0,BW,0,0,BW,BH);
        blur(px,BW,BH,BLUR);blur(px,BW,BH,BLUR);blur(px,BW,BH,BLUR);
        for(int i=0;i<px.length;i++){int p=px[i];px[i]=0xff000000|Math.round(((p>>16)&255)*DARK)<<16|Math.round(((p>>8)&255)*DARK)<<8|Math.round((p&255)*DARK);}
        small.setPixels(px,0,BW,0,0,BW,BH);
        dst.set(0,0,800,BODY_H);new Canvas(out).drawBitmap(small,null,dst,soft);small.recycle();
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
    /** A soft round blob in colour c over out (BLOB_D square): full in the middle, gone at the edge (smoothstep), made at
     *  BLOB px and drawn smooth up to BLOB_D once a track; a frame copies it 1:1. */
    static final int BLOB=48,BLOB_D=280;
    void blob(int c,Bitmap out){
        int[] px=new int[BLOB*BLOB];float r=BLOB/2f;
        for(int y=0;y<BLOB;y++)for(int x=0;x<BLOB;x++){float d=(float)Math.hypot(x+.5f-r,y+.5f-r)/r,a=1-AlbumColor.ease(d);px[y*BLOB+x]=Math.round(a*255)<<24|c&0xffffff;}
        Bitmap b=Bitmap.createBitmap(BLOB,BLOB,Bitmap.Config.ARGB_8888);b.setPixels(px,0,BLOB,0,0,BLOB,BLOB);
        dst.set(0,0,BLOB_D,BLOB_D);new Canvas(out).drawBitmap(b,null,dst,soft);b.recycle();
    }
    /** b at x, y (whole pixels: a straight copy, no filtering) at alpha. */
    private void blit(Canvas c,Bitmap b,float x,float y,float alpha){
        if(b==null||alpha<=0)return;flat.setAlpha(Math.round(Math.min(1,alpha)*255));c.drawBitmap(b,Math.round(x),Math.round(y),flat);}
    private Bitmap back(Look l){return l!=null&&l.hasArt?backS[l.slot]:null;}
    private Bitmap coverOf(Look l){return l!=null&&l.hasArt?coverS[l.slot]:null;}
    /** The blurred art over the body (the page's background when there is no art), two blobs drifting over it (26 s and
     *  34 s rounds), brighter with e (차 연동). A new track's fades in over the last one's for FADE_MS. */
    private void backdrop(Canvas c,float f,float e){
        Bitmap ob=f<1?back(old):null,nb=back(cur);
        if(nb==null)fill(c,0,52,800,480,BG);   // no art (now): the page's own
        if(nb!=null){if(f<1)fill(c,0,52,800,480,BG);blit(c,ob,0,52,1);blit(c,nb,0,52,f);}
        else blit(c,ob,0,52,1-f);
        double t=now/1000.0;float aBase=(BLOB_A+BLOB_FX*e)/255f,r=BLOB_D/2f;
        float ax=250+150*(float)Math.sin(t*2*Math.PI/26),ay=220+70*(float)Math.cos(t*2*Math.PI/26),bx=590+130*(float)Math.cos(t*2*Math.PI/34),by=330+80*(float)Math.sin(t*2*Math.PI/34+1);
        for(int k=0;k<2;k++){Look l=k==0?old:cur;if(l==null||k==0&&f>=1)continue;float a=aBase*(k==0?1-f:f);Bitmap bl=blobS[l.slot];
            blit(c,bl,ax-r,ay-r,a);blit(c,bl,bx-r,by-r,a*.8f);}
    }
    static final int BLOB_A=90,BLOB_FX=80;
    /** The art in its square (the last track's under it while the new one fades in); without one the empty cover. */
    private void cover(Canvas c,float f){
        Bitmap ob=f<1?coverOf(old):null,nb=coverOf(cur);
        if(nb==null||ob==null&&f<1){fill(c,AL,TOP,AR,TOP+CV,COVER);
            bold(c,"♪",AL+CV/2,TOP+CV*.61f,CV*.35f,BLUE,Paint.Align.CENTER);
            text(c,"ALBUM ART",AL+CV/2,TOP+CV*.84f,13,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);}
        if(nb==null){blit(c,ob,AL,TOP,1-f);}
        else{blit(c,ob,AL,TOP,1);blit(c,nb,AL,TOP,f);}
        edge(c);
    }
    private void edge(Canvas c){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(col(LINE));c.drawRect(AL+.5f,TOP+.5f,AR-.5f,TOP+CV-.5f,p);p.setStyle(Paint.Style.FILL);}
    /** 차 연동: 0 idle .. 1 hard (RPM toward the shift point and the pedal, both already glided by PitRenderer). */
    private float drive(){
        float rpm=v(0),ped=v(9),top=shiftTarget>0?shiftTarget:prof.redline>0?prof.redline:6000;
        float rf=Float.isNaN(rpm)?0:clamp((rpm-1000)/Math.max(1000,top-1000),0,1),pf=Float.isNaN(ped)?0:clamp(ped/100,0,1);
        return clamp(.6f*rf+.4f*pf,0,1);
    }
    /** The art's edge: the music colour growing with e, three widening rings; at the shift point (설정 → RPM, a gear up
     *  left) red, flashing as the shift lights do. */
    private void glow(Canvas c,float e){
        if(!carFx)return;
        float rpm=v(0),g=v(8);
        boolean shift=!Float.isNaN(rpm)&&shiftTarget>0&&rpm>=shiftTarget&&!Float.isNaN(g)&&g>=1&&g<prof.topGear;
        int col=shift?danger():acc;float a=shift?(blink(now,180)?1:.25f):e;
        if(a<.08f)return;
        p.setStyle(Paint.Style.STROKE);
        for(int k=0;k<3;k++){float w=shift?4:3,o=w*(k+.5f);p.setStrokeWidth(w);   // rings side by side, fading outwards
            p.setColor(Math.round(a*(k==0?230:k==1?120:55))<<24|col&0xffffff);
            c.drawRect(AL-o,TOP-o,AR+o,TOP+CV+o,p);}
        p.setStyle(Paint.Style.FILL);
    }
    /** Off this screen (PitRenderer.trim): the looks go (ENGINE_UI_RULES 3-3); never the art itself (a cover may be it). Back
     *  on screen the track shows at once, no fade. */
    @Override void trim(){super.trim();recycle(coverS);recycle(backS);recycle(blobS);cur=null;old=null;seen=false;lookAt=-1;trackT=null;}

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
    private void lyrics(Canvas c,MediaState.Snapshot m,long pos,boolean playing){
        String st=m.playState>=0?t(playing?"재생 중":"일시정지"):"",src=source(m);
        float sw=st.isEmpty()?0:width(st,12,Typeface.DEFAULT_BOLD)+12,rw=width(src,11,Typeface.DEFAULT_BOLD)+12;
        float dx=slide();if(dx>0){c.save();c.clipRect(BL+1,TOP+1,BR-1,TOP+62);c.translate(dx,0);}   // a new track's title slides in
        fitted(c,m.title,BL+16,TOP+28,20,16,BR-BL-32-sw,WHITE,true);
        fitted(c,sub(m),BL+16,TOP+50,14,12,BR-BL-32-rw,MUTED,false);
        if(dx>0)c.restore();
        if(!st.isEmpty())bold(c,st,BR-16,TOP+27,12,playing?acc:MUTED,Paint.Align.RIGHT);
        bold(c,src,BR-16,TOP+50,11,acc,Paint.Align.RIGHT);
        fill(c,BL+16,TOP+62,BR-16,TOP+63,LINE);
        Lrc l=m.lyrics;
        float s=scale(lyricSize);
        if(l.plain)text(c,t("시간 없는 가사 · LRCLIB"),BL+16,INFO_B-10,12,DIM,Paint.Align.LEFT,Typeface.DEFAULT);   // no times: spread over the track, taps step it
        int i=pos<0&&!l.plain?-1:l.shown(Math.max(0,pos));
        lay.place(l,i,TOP+72,INFO_B-(l.plain?22:6),BR-BL-36,24*s,15*s,12,Typeface.DEFAULT_BOLD,Typeface.DEFAULT);   // a long line no smaller than 12 px
        if(lay.stamp!=laidAt){laidAt=lay.stamp;nowW=0;   // the line now's rows measured once a placing, for the fill
            for(int k=0;k<lay.n;k++){rowW[k]=lay.tier[k]==0?width(lay.text[k],lay.size[k],Typeface.DEFAULT_BOLD):0;nowW+=rowW[k];}}
        float sung=sung(l,i,pos)*nowW;   // 노래방: the sung part of the line now, in px over its rows (NaN: no fill)
        for(int k=0;k<lay.n;k++){int tr=lay.tier[k];
            if(tr!=0||Float.isNaN(sung)){text(c,lay.text[k],(BL+BR)/2,lay.y[k],lay.size[k],tr==0?WHITE:tr==1?MUTED:DIM,Paint.Align.CENTER,tr==0?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);continue;}
            float w=rowW[k],x0=(BL+BR)/2-w/2,got=clamp(sung,0,w),y=lay.y[k],z=lay.size[k];sung-=w;
            text(c,lay.text[k],(BL+BR)/2,y,z,UNSUNG,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
            if(got>0){c.save();c.clipRect(x0-2,y-z*1.2f,x0+got,y+z*.45f);text(c,lay.text[k],(BL+BR)/2,y,z,WHITE,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);c.restore();}}
    }
    /** The line now's still-unsung part: white, see-through (owner 12-10: the lyrics stay white). */
    static final int UNSUNG=WHITE&0xffffff|0x70<<24;
    private int laidAt=-1;private float nowW;private final float[] rowW=new float[LyricLayout.MAX];
    /** How much of line i is sung at pos, 0..1: its time over the time to the next line (no word times: LRCLIB's are per line),
     *  the last line LAST_MS. NaN: no fill (plain lyrics, before the first line, a gap, no position). */
    static float sung(Lrc l,int i,long pos){
        if(l.plain||i<0||i>=l.line.length||l.line[i].isEmpty()||pos<0)return Float.NaN;
        long a=l.at[i],b=i+1<l.at.length?l.at[i+1]:a+LAST_MS;
        return b>a?clamp((pos-a)/(float)(b-a),0,1):1;
    }
    static final long LAST_MS=5000;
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

    /** Speed, gear, RPM: small, the drive in a corner. */
    private void strip(Canvas c){
        float t=STRIP_T,b=BOT;int PANEL=MusicCluster.PANEL&0xffffff|SEE<<24;   // see-through, as the other cells
        cell(c,BL,t,BL+134,b,PANEL,LINE);
        text(c,"km/h",BL+122,t+22,11,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);
        bold(c,fmt("%.0f",v(7)),BL+122,b-14,32,WHITE,Paint.Align.RIGHT);
        cell(c,BL+142,t,BL+212,b,PANEL,LINE);
        String g=gear();if(g==null||g.isEmpty())g="—";
        text(c,"GEAR",BL+177,t+22,11,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);
        bold(c,g,BL+177,b-14,g.length()>1?24:32,WHITE,Paint.Align.CENTER);
        float l=BL+220;cell(c,l,t,BR,b,PANEL,LINE);
        float rpm=v(0),max=prof.maxRpm>0?prof.maxRpm:7000;
        text(c,"rpm",l+14,t+22,11,MUTED,Paint.Align.LEFT,Typeface.DEFAULT);
        bold(c,fmt("%.0f",Float.isNaN(rpm)?Float.NaN:RpmText.step(rpm)),BR-14,t+24,18,WHITE,Paint.Align.RIGHT);
        float bl=l+14,br=BR-14,by=b-24;fill(c,bl,by,br,by+8,LINE);
        if(!Float.isNaN(rpm))fill(c,bl,by,bl+(br-bl)*clamp(rpm/max,0,1),by+8,rpm>=max*.85f?danger():BLUE);
        ColdRpm.hbar(c,bl,by,br,by+8,max,4);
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
