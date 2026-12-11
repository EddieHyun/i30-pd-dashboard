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
 */
final class MusicCluster extends ClusterKit {
    static final int BG=PitRenderer.BG,PANEL=PitRenderer.PANEL,LINE=PitRenderer.LINE,BLUE=PitRenderer.BLUE,WHITE=PitRenderer.WHITE,MUTED=PitRenderer.MUTED,
        MUSIC_FILL=0xff12212a,COVER=0xff1c303b,DIM=0xff5f7079;
    /** The art (CV square at AL, TOP), the keys' cell under it (to BOT) with the bar and the three keys; the right panel (BL..BR,
     *  to INFO_B); the drive strip. Owner 12-09: the art narrower, its cell no wider than the picture, the room to the lyrics. */
    static final float AL=18,TOP=60,CV=272,AR=AL+CV,CTL_T=TOP+CV+8,BOT=468,BAR_Y=374,KEY_T=402,KEY_B=456,BL=AR+8,BR=782,INFO_B=390,STRIP_T=400;
    static final float[] KEY_L={34,117,200},KEY_R={108,191,274};
    MusicCluster(){themed=true;}
    /** 가사 글씨 (owner 12-10, pit_vehicle_ui "lyric_size", synced to the phone): LyricLayout.SCALE's step, 1 = 보통. */
    static volatile int lyricSize=1;
    /** 음악 화면 색 (owner 12-10): the accent and panel fill from the art, faded on a new track (AlbumColor); 테마: as before.
     *  Not the lyrics: they stay white (owner 12-10). */
    final AlbumColor album=new AlbumColor();
    private int acc,fillNow;
    /** acc and fillNow are final colours (the theme's already in them): drawn as they are, not through the theme again. */
    @Override protected int col(int c){return c==acc||c==fillNow?c:super.col(c);}   // ponytail: an N palette colour equal to one of them would skip its mapping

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
        fill(c,0,52,800,480,BG);
        MediaState.Snapshot m=music;boolean on=m!=null&&m.title.length()>0;
        acc=album.color(on?artwork:null,col(BLUE),col(MUSIC_FILL),now);fillNow=album.bg;   // 음악 화면 색: two ints a frame, the art measured once
        cover(c);
        cell(c,AL,CTL_T,AR,BOT,fillNow,LINE);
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
            cell(c,KEY_L[i],KEY_T,KEY_R[i],KEY_B,down?0xff233b46:PANEL,down?acc:LINE);
            bold(c,k[i],(KEY_L[i]+KEY_R[i])/2,(KEY_T+KEY_B)/2+8,22,i==1?WHITE:acc,Paint.Align.CENTER);}

        cell(c,BL,TOP,BR,INFO_B,fillNow,LINE);
        if(!on)nothing(c);
        else if(m.lyrics!=null)lyrics(c,m,pos,playing);
        else{bold(c,source(m),BL+16,TOP+24,12,acc,Paint.Align.LEFT);
            if(m.playState>=0)bold(c,t(playing?"재생 중":"일시정지"),BR-16,TOP+24,12,playing?acc:MUTED,Paint.Align.RIGHT);
            big(c,m);}
        strip(c);
    }
    /** The art filling its square (cut to the middle square when it is not one), scaled once per picture (the head unit draws
     *  in software); without one the empty cover in the same square. */
    private void cover(Canvas c){
        Bitmap a=artwork;
        if(a!=null&&!a.isRecycled()){
            if(a!=coverOf){coverOf=a;if(scaled!=null&&scaled!=a)scaled.recycle();scaled=null;
                int s=Math.min(a.getWidth(),a.getHeight());
                try{Bitmap sq=s==a.getWidth()&&s==a.getHeight()?a:Bitmap.createBitmap(a,(a.getWidth()-s)/2,(a.getHeight()-s)/2,s,s);
                    scaled=Bitmap.createScaledBitmap(sq,Math.round(CV),Math.round(CV),true);if(sq!=a&&sq!=scaled)sq.recycle();}
                catch(OutOfMemoryError e){scaled=null;}}
            if(scaled!=null){blitAt(c,scaled,AL,TOP);edge(c);return;}
        }
        fill(c,AL,TOP,AR,TOP+CV,COVER);
        bold(c,"♪",AL+CV/2,TOP+CV*.61f,CV*.35f,BLUE,Paint.Align.CENTER);
        text(c,"ALBUM ART",AL+CV/2,TOP+CV*.84f,13,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);
        edge(c);
    }
    private void edge(Canvas c){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(col(LINE));c.drawRect(AL+.5f,TOP+.5f,AR-.5f,TOP+CV-.5f,p);p.setStyle(Paint.Style.FILL);}
    private Bitmap coverOf,scaled;
    /** Off this screen (PitRenderer.trim): the scaled cover goes (ENGINE_UI_RULES 3-3); never the art itself (scaled may be it). */
    @Override void trim(){super.trim();if(scaled!=null&&scaled!=coverOf&&!scaled.isRecycled())scaled.recycle();scaled=null;coverOf=null;}
    private final Paint bmp=new Paint(Paint.FILTER_BITMAP_FLAG);
    private void blitAt(Canvas c,Bitmap b,float x,float y){c.drawBitmap(b,x,y,bmp);}

    /** Synced lyrics: the title (and play state), the artist · album (and source) in two short lines, then the lyrics
     *  (LyricLayout): the line now large, bold and white (owner 12-10: not the art's or the theme's colour, those are the bar's,
     *  the keys' and the panel's), the ones next to it muted, further ones dim; a gap is ♪. 가사 글씨 (lyricSize) scales both sizes. */
    private void lyrics(Canvas c,MediaState.Snapshot m,long pos,boolean playing){
        String st=m.playState>=0?t(playing?"재생 중":"일시정지"):"",src=source(m);
        float sw=st.isEmpty()?0:width(st,12,Typeface.DEFAULT_BOLD)+12,rw=width(src,11,Typeface.DEFAULT_BOLD)+12;
        fitted(c,m.title,BL+16,TOP+28,20,16,BR-BL-32-sw,WHITE,true);
        if(!st.isEmpty())bold(c,st,BR-16,TOP+27,12,playing?acc:MUTED,Paint.Align.RIGHT);
        fitted(c,sub(m),BL+16,TOP+50,14,12,BR-BL-32-rw,MUTED,false);
        bold(c,src,BR-16,TOP+50,11,acc,Paint.Align.RIGHT);
        fill(c,BL+16,TOP+62,BR-16,TOP+63,LINE);
        Lrc l=m.lyrics;
        float s=LyricLayout.scale(lyricSize);
        if(l.plain)text(c,t("시간 없는 가사 · LRCLIB"),BL+16,INFO_B-10,12,DIM,Paint.Align.LEFT,Typeface.DEFAULT);   // no times: spread over the track, taps step it
        lay.place(l,pos<0&&!l.plain?-1:l.shown(Math.max(0,pos)),TOP+68,INFO_B-(l.plain?22:6),BR-BL-36,24*s,15*s,12,Typeface.DEFAULT_BOLD,Typeface.DEFAULT);   // a long line no smaller than 12 px
        for(int k=0;k<lay.n;k++){int tr=lay.tier[k];
            text(c,lay.text[k],(BL+BR)/2,lay.y[k],lay.size[k],tr==0?WHITE:tr==1?MUTED:DIM,Paint.Align.CENTER,tr==0?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);}
    }
    private final LyricLayout lay=new LyricLayout();
    private static String source(MediaState.Snapshot m){return m.source.length()==0?"MEDIA":m.source;}
    /** No lyrics: the track in large type, over the room the lyrics would have (two lines for a long title). */
    private void big(Canvas c,MediaState.Snapshot m){
        float w=BR-BL-32;String[] tl=wrap(m.title,30,w);
        boolean al=m.album.length()>0,mt=m.meta.length()>0;   // no album, no year: no line (no gap)
        float h=tl.length*40+34+(al?32:0)+(mt?26:0),y=(TOP+36+INFO_B)/2-h/2+28;   // the block centred in the room under the source line
        for(String s:tl){fitted(c,s,BL+16,y,30,30,w,WHITE,true);y+=40;}
        fitted(c,m.artist.length()==0?"—":m.artist,BL+16,y+6,20,15,w,MUTED,false);y+=6;
        if(al){y+=32;fitted(c,m.album,BL+16,y,16,13,w,DIM,false);}
        if(mt){y+=26;fitted(c,m.meta,BL+16,y,14,12,w,DIM,false);}   // 2019 · K-Pop (the phone's iTunes search)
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
        float t=STRIP_T,b=BOT;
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
