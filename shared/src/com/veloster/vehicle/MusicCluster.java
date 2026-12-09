package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * 음악 screen (ClusterPicker.MUSIC): the track is the main thing, the drive a strip. Left: the album art (the race page's
 * empty cover when there is none), the position bar and the stock media keys (◀◀ ▶/❚❚ ▶▶, VehicleDash.requestMedia through
 * CassetteCluster.keyCmd). Right: source and play state, the title, artist and album; under them the synced lyrics the phone
 * sent (the line now large, two before and after dim) or, without lyrics, the title, artist and album larger in that room.
 * Bottom right: speed, gear and an RPM bar. The race page's music panel look (PitRenderer drawCombined): its colours, the
 * theme's cell shape. Long titles end in … (one rule everywhere on this screen).
 */
final class MusicCluster extends ClusterKit {
    static final int BG=PitRenderer.BG,PANEL=PitRenderer.PANEL,LINE=PitRenderer.LINE,BLUE=PitRenderer.BLUE,WHITE=PitRenderer.WHITE,MUTED=PitRenderer.MUTED,
        MUSIC_FILL=0xff12212a,COVER=0xff1c303b,DIM=0xff5f7079;
    /** Left panel, the cover, the bar and the three keys; the right panel; the drive strip. */
    static final float AL=18,AR=392,TOP=60,BOT=468,CV=300,CX=55,CY=72,BAR_Y=388,KEY_T=422,KEY_B=462,BL=404,BR=782,INFO_B=390,STRIP_T=400;
    static final float[] KEY_L={40,154,268},KEY_R={142,256,370};
    MusicCluster(){themed=true;}

    @Override boolean showsMusic(){return true;}
    @Override boolean ownsMediaToggle(){return true;}
    /** ◀◀ previous, ▶/❚❚ play or pause (the race panel's toggle), ▶▶ next. */
    @Override boolean tap(float x,float y){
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
        cell(c,AL,TOP,AR,BOT,MUSIC_FILL,LINE);
        cover(c);
        long pos=on?m.nowMs():-1,dur=on?m.durationMs:-1;
        fill(c,40,BAR_Y,370,BAR_Y+4,LINE);
        if(pos>=0&&dur>0)fill(c,40,BAR_Y,40+330*Math.min(1f,pos/(float)dur),BAR_Y+4,BLUE);
        text(c,MediaState.time(pos),40,BAR_Y+24,14,WHITE,Paint.Align.LEFT,Typeface.DEFAULT);
        text(c,MediaState.time(dur),370,BAR_Y+24,14,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);
        boolean playing=on&&m.playState==1;
        String[] k={"◀◀",playing?"❚❚":"▶","▶▶"};
        for(int i=0;i<3;i++){boolean down=i==pressed&&now-pressedAt<250&&now>=pressedAt;
            cell(c,KEY_L[i],KEY_T,KEY_R[i],KEY_B,down?0xff233b46:PANEL,down?BLUE:LINE);
            bold(c,k[i],(KEY_L[i]+KEY_R[i])/2,(KEY_T+KEY_B)/2+8,22,i==1?WHITE:BLUE,Paint.Align.CENTER);}

        cell(c,BL,TOP,BR,INFO_B,MUSIC_FILL,LINE);
        if(!on)nothing(c);
        else{
            bold(c,m.source.length()==0?"MEDIA":m.source,BL+16,TOP+24,12,BLUE,Paint.Align.LEFT);
            if(m.playState>=0)bold(c,t(playing?"재생 중":"일시정지"),BR-16,TOP+24,12,playing?BLUE:MUTED,Paint.Align.RIGHT);
            if(m.lyrics!=null)lyrics(c,m,pos);else big(c,m);
        }
        strip(c);
    }
    /** The art, scaled once per picture (the head unit draws in software). */
    private void cover(Canvas c){
        fill(c,CX,CY,CX+CV,CY+CV,COVER);
        Bitmap a=artwork;
        if(a!=null&&!a.isRecycled()){
            if(a!=coverOf){coverOf=a;if(scaled!=null&&scaled!=a)scaled.recycle();
                float sc=Math.min(CV/a.getWidth(),CV/(float)a.getHeight());
                try{scaled=Bitmap.createScaledBitmap(a,Math.max(1,Math.round(a.getWidth()*sc)),Math.max(1,Math.round(a.getHeight()*sc)),true);}catch(OutOfMemoryError e){scaled=null;}}
            if(scaled!=null){float w=scaled.getWidth(),h=scaled.getHeight();blitAt(c,scaled,CX+(CV-w)/2,CY+(CV-h)/2);return;}
        }
        bold(c,"♪",CX+CV/2,CY+CV*.61f,CV*.35f,BLUE,Paint.Align.CENTER);
        text(c,"ALBUM ART",CX+CV/2,CY+CV*.84f,13,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);
    }
    private Bitmap coverOf,scaled;
    private final Paint bmp=new Paint(Paint.FILTER_BITMAP_FLAG);
    private void blitAt(Canvas c,Bitmap b,float x,float y){c.drawBitmap(b,x,y,bmp);}

    /** Synced lyrics: the line now large and white, two before and two after smaller and dim; a gap is ♪. */
    private void lyrics(Canvas c,MediaState.Snapshot m,long pos){
        fitted(c,m.title,BL+16,TOP+56,24,18,BR-BL-32,WHITE,true);
        fitted(c,sub(m),BL+16,TOP+80,15,13,BR-BL-32,MUTED,false);
        fill(c,BL+16,TOP+94,BR-16,TOP+95,LINE);
        Lrc l=m.lyrics;int i=pos<0?-1:l.index(pos);
        float[] y={200,236,284,330,364};float[] size={15,17,26,17,15};int[] color={DIM,MUTED,WHITE,MUTED,DIM};
        for(int d=-2;d<=2;d++){int j=i+d;String s=j<0?(d==0?"♪":""):j<l.line.length?l.line[j]:"";
            if(d==0&&s.isEmpty())s="♪";if(s.isEmpty())continue;
            fitted(c,s,(BL+BR)/2,y[d+2],size[d+2],d==0?18:13,BR-BL-36,color[d+2],d==0,Paint.Align.CENTER);}
    }
    /** No lyrics: the track in large type, over the room the lyrics would have (two lines for a long title). */
    private void big(Canvas c,MediaState.Snapshot m){
        float w=BR-BL-32;String[] tl=wrap(m.title,30,w);
        float h=tl.length*40+34+(m.album.length()>0?32:0),y=(TOP+36+INFO_B)/2-h/2+28;   // the block centred in the room under the source line
        for(String s:tl){fitted(c,s,BL+16,y,30,30,w,WHITE,true);y+=40;}
        fitted(c,m.artist.length()==0?"—":m.artist,BL+16,y+6,20,15,w,MUTED,false);
        if(m.album.length()>0)fitted(c,m.album,BL+16,y+38,16,13,w,DIM,false);
    }
    private void nothing(Canvas c){
        bold(c,"MEDIA",BL+16,TOP+24,12,BLUE,Paint.Align.LEFT);
        text(c,t("재생 중인 곡 없음"),(BL+BR)/2,232,22,MUTED,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
    }
    private static String sub(MediaState.Snapshot m){String a=m.artist.length()==0?"—":m.artist;return m.album.length()==0?a:a+" · "+m.album;}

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
