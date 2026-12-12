package com.veloster.vehicle;

import android.graphics.Bitmap;

/**
 * 음악 화면 색 = 앨범 아트 (owner 12-10): the 음악 screen's and the floating 가사 shape's accent (the progress bar, the keys;
 * not the lyrics, which stay white) and the 음악 panel's fill taken from the track's art, fading from the last track's over MS. The colour is measured
 * once per picture (a SIDE x SIDE copy, kept per Bitmap in a weak map: the same art again is not measured again), never per
 * frame (ENGINE_UI_RULES 3-4); a frame only blends two ints. Too dark, grey or no art: the theme's accent. One instance per
 * renderer (its own clock and theme colours); UI thread.
 */
public final class AlbumColor {
    /** 음악 화면 색: true 앨범 아트 (default), false 테마 (pit_vehicle_ui "lyric_color" 0 / 1, synced to the phone). */
    public static volatile boolean on=true;
    public static final long MS=700;
    static final int SIDE=32;
    /** The panel's share of the art's colour (아주 어둡게: the fill stays dark, the lyrics read on it). */
    static final float TINT=.12f;
    private static final java.util.Map<Bitmap,Integer> picked=new java.util.WeakHashMap<Bitmap,Integer>();
    /** Pictures measured (AlbumColorTest: the same art twice is one). */
    static int measured;
    /** Until when (the caller's clock) a fade runs in any instance: the phone's board keeps drawing meanwhile. */
    private static volatile long until=Long.MIN_VALUE;
    public static boolean fading(long now){return now<until;}

    private int fromAcc,fromBg,toAcc,toBg;private long at=-1;private boolean seen;
    /** The fill at the last color() call. */
    int bg;

    /** The accent at now for art (null: none) over the theme's accent and fill; the fill (bg) follows: the fill with TINT of the
     *  art's colour, or the fill as is when the theme's accent shows. A new target fades from what showed over MS. */
    int color(Bitmap art,int theme,int fill,long now){
        int c=on?of(art):0,acc=(c!=0?c:theme)|0xff000000,back=c!=0?mix(fill|0xff000000,c,TINT):fill|0xff000000;
        if(!seen||acc!=toAcc||back!=toBg){
            int sa=seen?shownAcc(now):acc,sb=seen?shownBg(now):back;
            fromAcc=sa;fromBg=sb;toAcc=acc;toBg=back;at=seen?now:-1;seen=true;
            if(at>=0)until=now+MS;}
        bg=shownBg(now);return shownAcc(now);
    }
    /** The fill color() fades to (the 음악 screen's still is drawn in it once, not in each step of the fade). */
    int bgTo(){return toBg;}
    /** What color() fades to, without a fade (a still: the settings' sheets are kept as a bitmap). */
    static int target(Bitmap art,int theme){int c=on?of(art):0;return (c!=0?c:theme)|0xff000000;}
    /** The next color() shows its target at once (the previews' and tests' stills). */
    void snap(){seen=false;at=-1;}
    private float f(long now){return at<0?1:ease((now-at)/(float)MS);}
    private int shownAcc(long now){return mix(fromAcc,toAcc,f(now));}
    private int shownBg(long now){return mix(fromBg,toBg,f(now));}
    static float ease(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    static int mix(int a,int b,float f){int out=0;
        for(int sh=24;sh>=0;sh-=8){int x=(a>>>sh)&255,y=(b>>>sh)&255;out|=Math.round(x+(y-x)*f)<<sh;}return out;}

    /** art's colour (0: none), measured on its first sight only. */
    static int of(Bitmap art){
        if(art==null||art.isRecycled()||art.getWidth()<=0)return 0;
        Integer k=picked.get(art);if(k!=null)return k;
        int c=0;
        try{Bitmap s=Bitmap.createScaledBitmap(art,SIDE,SIDE,true);int[] px=new int[SIDE*SIDE];s.getPixels(px,0,SIDE,0,0,SIDE,SIDE);if(s!=art)s.recycle();c=pick(px);}
        catch(OutOfMemoryError e){c=0;}
        measured++;picked.put(art,c);return c;
    }
    static final int BINS=24;
    /** The main coloured hue of px (ARGB): pixels too dark or grey are left out, the rest weighed by saturation x value into BINS
     *  hues (each with its neighbours' half), the heaviest's mean colour then lit to a bright accent (value >= .85, saturation
     *  .4-.85). 0 when the coloured part is under MIN of the picture (grey, black, a photo of the night). */
    static int pick(int[] px){
        float[] w=new float[BINS],r=new float[BINS],g=new float[BINS],b=new float[BINS];
        for(int p:px){if((p>>>24)<128)continue;int R=(p>>16)&255,G=(p>>8)&255,B=p&255,mx=Math.max(R,Math.max(G,B)),mn=Math.min(R,Math.min(G,B));
            float v=mx/255f,s=mx==0?0:(mx-mn)/(float)mx;if(v<.25f||s<.3f)continue;
            int bin=(int)(hue(R,G,B,mx,mn)/360f*BINS)%BINS;float wt=s*v;
            w[bin]+=wt;r[bin]+=R*wt;g[bin]+=G*wt;b[bin]+=B*wt;}
        int best=-1;float top=0;
        for(int i=0;i<BINS;i++){float sc=w[i]+.5f*(w[(i+1)%BINS]+w[(i+BINS-1)%BINS]);if(sc>top){top=sc;best=i;}}
        if(best<0||w[best]<px.length*MIN)return 0;
        int R=Math.round(r[best]/w[best]),G=Math.round(g[best]/w[best]),B=Math.round(b[best]/w[best]),mx=Math.max(R,Math.max(G,B)),mn=Math.min(R,Math.min(G,B));
        float s=mx==0?0:(mx-mn)/(float)mx;
        return hsv(hue(R,G,B,mx,mn),Math.max(.4f,Math.min(.85f,s)),Math.max(.85f,mx/255f));
    }
    static final float MIN=.03f;
    private static float hue(int R,int G,int B,int mx,int mn){
        if(mx==mn)return 0;float d=mx-mn,h=mx==R?(G-B)/d:mx==G?2+(B-R)/d:4+(R-G)/d;h*=60;return h<0?h+360:h;}
    static int hsv(float h,float s,float v){
        float c=v*s,x=c*(1-Math.abs((h/60f)%2-1)),m=v-c,r,g,b;int i=(int)(h/60f)%6;
        if(i==0){r=c;g=x;b=0;}else if(i==1){r=x;g=c;b=0;}else if(i==2){r=0;g=c;b=x;}else if(i==3){r=0;g=x;b=c;}else if(i==4){r=x;g=0;b=c;}else{r=c;g=0;b=x;}
        return 0xff000000|Math.round((r+m)*255)<<16|Math.round((g+m)*255)<<8|Math.round((b+m)*255);
    }
}
