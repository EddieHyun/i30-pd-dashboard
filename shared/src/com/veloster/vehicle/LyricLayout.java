package com.veloster.vehicle;

import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Synced lyrics laid out round the line sung now, for the 음악 screen (MusicCluster), the floating 가사 shape (FloatMusic) and
 * the phone app's 음악 screen: the line now large and centred in the room, the lines before and after it smaller above and
 * below for as many as fit. A long line breaks onto a second line (at the last space that fits, else between characters);
 * one too long for two lines is never cut (owner 12-10): that line alone gets smaller, from the 가사 글씨 step's size down to
 * FLOOR of it (not under the caller's min), and at the floor takes as many lines as it needs, the lines around it moving
 * aside. Only a line now longer than the whole room at the floor ends its last row in … (a rap verse in one LRC line on a
 * small floating window). The lines' breaks and sizes are kept per track and the placing per line sung, so a frame that
 * changes nothing measures and allocates nothing (ENGINE_UI_RULES 3-4). One per renderer, UI thread only.
 */
final class LyricLayout {
    static final int MAX=24;
    /** 한자 가사 (owner 12-19, 劉德華 "爸爸 · 它" a different weight): the head unit's Mobis fonts have no Han at all and their
     *  first fallback (Mobis-Fallback1) lacks some (爸 它 你), which then come from DroidSansFallback in another design. A line
     *  with Han or kana is drawn all in DroidSansFallback (in every PD image; 설정 → 글꼴 leaves the fallbacks), the line now
     *  in fake bold (cjkBold: its own instance, ClusterKit.text / FloatMusic.say set Paint.setFakeBoldText for it). API 17 ~ 19
     *  only: newer phones have Noto CJK with weights. Null where the file is missing: the face asked for. */
    static final String CJK_FILE="/system/fonts/DroidSansFallback.ttf";
    static Typeface cjk,cjkBold;private static boolean cjkTried;
    static Typeface face(String s,Typeface f,boolean bold){
        if(!cjk(s))return f;
        if(!cjkTried){cjkTried=true;if(android.os.Build.VERSION.SDK_INT<=19)try{cjk=Typeface.createFromFile(CJK_FILE);cjkBold=Typeface.createFromFile(CJK_FILE);}catch(RuntimeException e){cjk=cjkBold=null;}}
        Typeface c=bold?cjkBold:cjk;return c==null?f:c;
    }
    /** Han (CJK ideographs, extension A, compatibility) or kana in s. */
    static boolean cjk(String s){
        for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c>=0x3040&&c<=0x30ff||c>=0x3400&&c<=0x9fff||c>=0xf900&&c<=0xfaff)return true;}
        return false;
    }
    /** 가사 글씨 (owner 12-10): 작게 · 보통 · 크게 · 아주 크게 (FloatSettings.SIZES), a factor on both sizes, so the line heights and
     *  gaps (made from the sizes) and the breaks follow; 보통 = the sizes before (음악 24 / 15 px, 플로팅 17 / 12 at size k). */
    static final float[] SCALE={.8f,1f,1.25f,1.5f};
    static float scale(int step){return SCALE[Math.max(0,Math.min(SCALE.length-1,step))];}
    /** A stored step in range (a bad one: 보통). */
    static int clean(int step){return step>=0&&step<SCALE.length?step:1;}
    /** A long line shrinks to no less than this share of its size (owner 12-10: smaller, not cut), in steps of STEP of it. */
    static final float FLOOR=.7f,STEP=.05f;
    /** The placed lines: text, baseline y, size, tier (0 the line now, 1 the lines next to it, 2 further). */
    final String[] text=new String[MAX];final float[] y=new float[MAX],size=new float[MAX];final int[] tier=new int[MAX];int n;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Lrc of;private String[][] wrapNow,wrapOther;private float[] fitNow,fitOther;
    private int at=Integer.MIN_VALUE;private float kTop,kBot,kW,kNow,kOther,kMin;private Typeface kFaceNow,kFace;
    /** Ahead (the 음악 screen, owner 12-12): at most this many sung lines above, dim, the line now right under them and the
     *  lines to come below it, all muted (-1: the line now in the middle, as many either side as fit; the floating window). */
    int before=-1;
    /** 가사 전체 화면 (owner 12-24): a sung line too long for one row ends in … (the room is for the lines to come). */
    boolean pastOne;
    private String[] past(int j){String[] s=lines(j,false);if(!pastOne||s.length<2)return s;p.setTypeface(face(of.line[j],kFace,false));p.setTextSize(fitOther[j]);return new String[]{cut(of.line[j],kW,p)};}

    /** Lays out lyrics l with line i sung (-1 before the first) between top and bottom, w wide: the line now at sizeNow in
     *  faceNow, the rest at size in face, a line too long for two lines smaller (not under min). The same arguments as last
     *  time: nothing done. */
    void place(Lrc l,int i,float top,float bottom,float w,float sizeNow,float size,float min,Typeface faceNow,Typeface face){
        if(l!=of||w!=kW||sizeNow!=kNow||size!=kOther||min!=kMin||faceNow!=kFaceNow||face!=kFace){
            of=l;kW=w;kNow=sizeNow;kOther=size;kMin=min;kFaceNow=faceNow;kFace=face;int m=l.line.length;
            wrapNow=new String[m][];wrapOther=new String[m][];fitNow=new float[m];fitOther=new float[m];at=Integer.MIN_VALUE;}
        if(i==at&&top==kTop&&bottom==kBot)return;
        at=i;kTop=top;kBot=bottom;n=0;
        boolean note=i<0||l.line[i].isEmpty();
        String[] now=note?NOTE:lines(i,true);float sn=note?sizeNow:fitNow[i],lhNow=sn*1.22f;
        int room=Math.max(1,(int)((bottom-top)/lhNow));
        if(now.length>room){   // longer than the room even at the floor: the rows that fit, the last one ending in …
            String[] c=java.util.Arrays.copyOf(now,room);StringBuilder rest=new StringBuilder(c[room-1]);for(int k=room;k<now.length;k++)rest.append(' ').append(now[k]);
            p.setTypeface(face(rest.toString(),faceNow,true));p.setTextSize(sn);c[room-1]=cut(rest.toString(),w,p);now=c;}
        float gap=size*.4f,gapNow=sizeNow*.4f,hNow=now.length*lhNow,cy=(top+bottom)/2,t0=cy-hNow/2;
        int above=Integer.MAX_VALUE;
        if(before>=0){float h=0;above=0;   // ahead: the line now under the last `before` sung lines (those that leave it room)
            for(int j=i-1;j>=0&&above<before;j--){if(l.line[j].isEmpty())continue;String[] s=past(j);float hh=s.length*fitOther[j]*1.25f+(above==0?gapNow:gap);
                if(top+h+hh+hNow>bottom)break;h+=hh;above++;}
            t0=top+h;}
        for(int k=0;k<now.length;k++)put(now[k],t0+k*lhNow+sn*.95f,sn,0);
        float up=t0-gapNow;int tierUp=before>=0?2:1,shownUp=0;   // above: the lines before, nearest first
        for(int j=i-1;j>=0&&n<MAX&&shownUp<above;j--){if(l.line[j].isEmpty())continue;String[] s=past(j);float sz=fitOther[j],lh=sz*1.25f,h=s.length*lh;
            if(up-h<top-.5f||n+s.length>MAX)break;for(int k=s.length-1;k>=0;k--)put(s[k],up-h+k*lh+sz*.95f,sz,tierUp);up-=h+gap;tierUp=2;shownUp++;}
        float down=t0+hNow+gapNow;int tierDown=1;   // below: the lines after
        for(int j=Math.max(0,i+1);j<l.line.length&&n<MAX;j++){if(l.line[j].isEmpty())continue;String[] s=lines(j,false);float sz=fitOther[j],lh=sz*1.25f,h=s.length*lh;
            if(down+h>bottom||n+s.length>MAX)break;for(int k=0;k<s.length;k++)put(s[k],down+k*lh+sz*.95f,sz,tierDown);down+=h+gap;if(before<0)tierDown=2;}
    }
    private static final String[] NOTE={"♪"};
    private void put(String s,float yy,float sz,int t){text[n]=s;y[n]=yy;size[n]=sz;tier[n]=t;n++;}
    /** Lines shown: the placed lines that are lyrics (♪ alone for a gap or before the first line counts 0). */
    int lyricLines(){int c=0;for(int k=0;k<n;k++)if(!"♪".equals(text[k]))c++;return c;}
    /** Line j's rows (and its size into fitNow / fitOther), measured once a track and size. */
    private String[] lines(int j,boolean now){
        String[][] cache=now?wrapNow:wrapOther;
        if(cache[j]==null){float s0=now?kNow:kOther;float[] sz=now?fitNow:fitOther;
            float[] got=new float[1];cache[j]=fit(of.line[j],s0,Math.min(s0,Math.max(s0*FLOOR,kMin)),face(of.line[j],now?kFaceNow:kFace,now),kW,p,got);sz[j]=got[0];}
        return cache[j];
    }
    /** s whole, w wide: in up to two rows at size, else at a smaller size (by STEP of it) down to floor, at the floor in as many
     *  rows as it takes; the size used goes to used[0]. */
    static String[] fit(String s,float size,float floor,Typeface face,float w,Paint p,float[] used){
        for(float z=size;;z=Math.max(floor,z-size*STEP)){String[] r=rows(s,z,face,w,p,z<=floor?Integer.MAX_VALUE:3);   // above the floor: a third row is enough to know
            if(r.length<=2||z<=floor){used[0]=z;return r;}}
    }
    /** s in rows w wide at size in face, each broken at the last space that fits (else between characters), nothing cut. */
    static String[] rows(String s,float size,Typeface face,float w,Paint p){return rows(s,size,face,w,p,Integer.MAX_VALUE);}
    /** rows, stopping after max of them (the rest not broken). */
    static String[] rows(String s,float size,Typeface face,float w,Paint p,int max){
        p.setTypeface(face);p.setTextSize(size);java.util.List<String> out=new java.util.ArrayList<String>();String rest=s.trim();
        while(!rest.isEmpty()&&out.size()<max){
            int lo=fits(rest,w,p);if(lo>=rest.length()){out.add(rest);break;}
            int cut=rest.lastIndexOf(' ',lo);if(cut<lo/2)cut=lo;
            out.add(rest.substring(0,cut).trim());rest=rest.substring(cut).trim();}
        return out.toArray(new String[0]);
    }

    /** s in at most two lines w wide at size in face: whole when it fits, else broken at the last space that fits (else between
     *  characters), the second line ended in … when it is still too long. */
    static String[] wrap(String s,float size,Typeface face,float w,Paint p){
        p.setTypeface(face);p.setTextSize(size);
        int lo=fits(s,w,p);if(lo>=s.length())return new String[]{s};
        int cut=s.lastIndexOf(' ',lo);if(cut<lo/2)cut=lo;
        String a=s.substring(0,cut).trim(),b=s.substring(cut).trim();
        return b.isEmpty()?new String[]{a}:new String[]{a,cut(b,w,p)};
    }
    /** s, or as much of it as fits in w followed by …, at p's size and face. */
    static String cut(String s,float w,Paint p){
        if(NumText.width(s,p)<=w)return s;
        float room=w-p.measureText("…");int lo=room>0?p.breakText(s,true,room,null):0;
        while(lo>0&&NumText.width(s.substring(0,lo)+"…",p)>w)lo--;
        return lo==0?"…":s.substring(0,lo).trim()+"…";
    }
    /** How many of s's first characters fit in w at p (at least 1): one Paint.breakText (native, one pass), then a step back
     *  while NumText's digit cells make the start wider. 12-19 car: a 7 s stall measuring lyrics in a frame; the binary search
     *  over substrings this replaces measured a 1,600-character line 2,863 times (≈ 1.2 M characters). */
    static int fits(String s,float w,Paint p){
        int n=Math.max(1,p.breakText(s,true,w,null));
        if(NumText.run(s)>0)while(n>1&&NumText.width(s.substring(0,n),p)>w)n--;   // no number at the start: breakText's count is NumText's
        return n;
    }
}
