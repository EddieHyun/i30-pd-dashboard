package com.veloster.vehicle;

import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Synced lyrics laid out round the line sung now, for the 음악 screen (MusicCluster) and the floating 가사 shape (FloatMusic):
 * the line now large and centred in the room, the lines before and after it smaller above and below for as many as fit. A
 * long line breaks onto a second line (at the last space that fits, else between characters) and only a third line's worth
 * is cut with …: the same rule in both places. The lines' breaks are kept per track and the placing per line sung, so a frame
 * that changes nothing measures and allocates nothing (ENGINE_UI_RULES 3-4). One per renderer, UI thread only.
 */
final class LyricLayout {
    static final int MAX=24;
    /** The placed lines: text, baseline y, size, tier (0 the line now, 1 the lines next to it, 2 further). */
    final String[] text=new String[MAX];final float[] y=new float[MAX],size=new float[MAX];final int[] tier=new int[MAX];int n;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Lrc of;private String[][] wrapNow,wrapOther;
    private int at=Integer.MIN_VALUE;private float kTop,kBot,kW,kNow,kOther;private Typeface kFaceNow,kFace;

    /** Lays out lyrics l with line i sung (-1 before the first) between top and bottom, w wide: the line now at sizeNow in
     *  faceNow, the rest at size in face. The same arguments as last time: nothing done. */
    void place(Lrc l,int i,float top,float bottom,float w,float sizeNow,float size,Typeface faceNow,Typeface face){
        if(l!=of||w!=kW||sizeNow!=kNow||size!=kOther||faceNow!=kFaceNow||face!=kFace){
            of=l;kW=w;kNow=sizeNow;kOther=size;kFaceNow=faceNow;kFace=face;
            wrapNow=new String[l.line.length][];wrapOther=new String[l.line.length][];at=Integer.MIN_VALUE;}
        if(i==at&&top==kTop&&bottom==kBot)return;
        at=i;kTop=top;kBot=bottom;n=0;
        String[] now=i<0||l.line[i].isEmpty()?NOTE:lines(i,true);
        float lhNow=sizeNow*1.22f,lh=size*1.25f,gap=size*.4f,gapNow=sizeNow*.4f,hNow=now.length*lhNow,cy=(top+bottom)/2,t0=cy-hNow/2;
        for(int k=0;k<now.length;k++)put(now[k],t0+k*lhNow+sizeNow*.95f,sizeNow,0);
        float up=t0-gapNow;int tierUp=1;   // above: the lines before, nearest first
        for(int j=i-1;j>=0&&n<MAX;j--){if(l.line[j].isEmpty())continue;String[] s=lines(j,false);float h=s.length*lh;
            if(up-h<top)break;for(int k=s.length-1;k>=0&&n<MAX;k--)put(s[k],up-h+k*lh+size*.95f,size,tierUp);up-=h+gap;tierUp=2;}
        float down=t0+hNow+gapNow;int tierDown=1;   // below: the lines after
        for(int j=Math.max(0,i+1);j<l.line.length&&n<MAX;j++){if(l.line[j].isEmpty())continue;String[] s=lines(j,false);float h=s.length*lh;
            if(down+h>bottom)break;for(int k=0;k<s.length&&n<MAX;k++)put(s[k],down+k*lh+size*.95f,size,tierDown);down+=h+gap;tierDown=2;}
    }
    private static final String[] NOTE={"♪"};
    private void put(String s,float yy,float sz,int t){text[n]=s;y[n]=yy;size[n]=sz;tier[n]=t;n++;}
    /** Lines shown: the placed lines that are lyrics (♪ alone for a gap or before the first line counts 0). */
    int lyricLines(){int c=0;for(int k=0;k<n;k++)if(!"♪".equals(text[k]))c++;return c;}
    private String[] lines(int j,boolean now){
        String[][] cache=now?wrapNow:wrapOther;
        if(cache[j]==null)cache[j]=wrap(of.line[j],now?kNow:kOther,now?kFaceNow:kFace,kW,p);
        return cache[j];
    }

    /** s in at most two lines w wide at size in face: whole when it fits, else broken at the last space that fits (else between
     *  characters), the second line ended in … when it is still too long. */
    static String[] wrap(String s,float size,Typeface face,float w,Paint p){
        p.setTypeface(face);p.setTextSize(size);
        if(NumText.width(s,p)<=w)return new String[]{s};
        int lo=1,hi=s.length();while(lo<hi){int m=(lo+hi+1)/2;if(NumText.width(s.substring(0,m),p)<=w)lo=m;else hi=m-1;}
        int cut=s.lastIndexOf(' ',lo);if(cut<lo/2)cut=lo;
        String a=s.substring(0,cut).trim(),b=s.substring(cut).trim();
        return b.isEmpty()?new String[]{a}:new String[]{a,cut(b,w,p)};
    }
    /** s, or as much of it as fits in w followed by …, at p's size and face. */
    static String cut(String s,float w,Paint p){
        if(NumText.width(s,p)<=w)return s;
        int lo=0,hi=s.length();while(lo<hi){int m=(lo+hi+1)/2;if(NumText.width(s.substring(0,m)+"…",p)<=w)lo=m;else hi=m-1;}
        return lo==0?"…":s.substring(0,lo).trim()+"…";
    }
}
