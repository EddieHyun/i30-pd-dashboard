package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Locale;

/** Actual receipt history; missing and invalid intervals are never filled with held values. */
public final class GraphRenderer {
    /** Every colour as B (Look, owner 12-19). */
    private static int T(int c){return Look.map(c);}
    private static final int DIM=0xff566068;   // B: the scale's numbers in the third text step
    private static int D(){return Theme.current().danger;}
    private final Paint p=new Paint(3);
    private float[] seg=new float[1024];   // drawLines pairs, grown as needed
    private final RectF card=new RectF();
    private static final int BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff8299a4,LINE=0xff293943;
    private void text(Canvas c,String s,float x,float y,float size,int color){p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.DEFAULT);p.setTextAlign(Paint.Align.LEFT);p.setTextSize(size);p.setColor(T(color));NumText.draw(c,s,x,y,p);}
    private void line(Canvas c,float x,float y,float xx,float yy,int color){p.setStyle(Paint.Style.STROKE);p.setColor(T(color));p.setStrokeWidth(1);c.drawLine(x,y,xx,yy,p);p.setStyle(Paint.Style.FILL);}
    private final GraphSpan[] spans=new GraphSpan[GraphLayout.SLOTS];
    private static String number(int i,float value){return GraphSpan.number(i,value);}
    private static float span(int signal){return signal==0?100:signal==11||signal==12?0.1f:signal==17?0.1f:signal==13?10:2;}
    public void draw(Canvas c,Telemetry model,long now,GraphLayout layout){
        text(c,UiText.t("그래프를 길게 눌러 항목 변경"),22,78,13,MUTED);
        for(int i=0;i<2;i++){
            float x=628+80*i;boolean selected=layout.window()==(i==0?60000:300000);
            p.setStyle(Paint.Style.FILL);p.setColor(T(selected?0xff294653:0xff142129));card.set(x,GaugeRenderer.GRID_T,x+74,GaugeRenderer.GRID_B);c.drawRoundRect(card,20,20,p);   // B: pill tabs   // 40 tall (M8)
            text(c,i==0?UiText.t("1분"):UiText.t("5분"),x+24,79,15,selected?BLUE:MUTED);
        }
        for(int slot=0;slot<GraphLayout.SLOTS;slot++){
            if(spans[slot]==null)spans[slot]=new GraphSpan();
            card(c,model,now,layout.signal(slot),layout.window(),18,GraphLayout.top(slot),764,spans[slot]);}
    }
    /** One graph card, CARD_H tall, its left edge at x and w wide: the page above draws three 764 wide, the phone's 그래프
     *  page (PhoneCards) as many as its screen takes, as wide as the screen. Only the plot grows with w: the text keeps its size. */
    static final float CARD_H=124;
    void card(Canvas c,Telemetry model,long now,int signal,long window,float x,float top,float w,GraphSpan span){
        final float end=x+w;
        p.setStyle(Paint.Style.FILL);p.setColor(T(0xff101920));card.set(x,top,end,top+124);c.drawRoundRect(card,Look.R_CARD,Look.R_CARD,p);
        text(c,UiText.t(Telemetry.LABELS[signal]),x+12,top+20,15,BLUE);
        Telemetry.Sample current=model.sample(signal,now);
        String value=current.valid?number(signal,Telemetry.displayValue(signal,current.value)):"—";
        text(c,value+" "+Telemetry.UNITS[signal],end-160,top+20,16,WHITE);
        Telemetry.Series series=model.history(signal,now,window);
        float lo=Float.POSITIVE_INFINITY,hi=Float.NEGATIVE_INFINITY;
        for(int i=0;i<series.size();i++)if(series.valid[i]){float v=Telemetry.displayValue(signal,series.values[i]);lo=Math.min(lo,v);hi=Math.max(hi,v);}
        if(lo!=Float.POSITIVE_INFINITY){   // the window's own lowest and highest, before the plot is padded: small, right-aligned against the value, clear of the plot
            String mm=span.text(signal,lo,hi,Telemetry.UNITS[signal]);p.setTypeface(Typeface.DEFAULT);p.setTextSize(12);
            text(c,mm,end-178-NumText.width(mm,p),top+19,12,MUTED);
        }
        if(lo==Float.POSITIVE_INFINITY){lo=GaugeRenderer.min(signal,Telemetry.UNITS[signal]);hi=GaugeRenderer.max(signal,Telemetry.UNITS[signal]);}
        else{if(signal==Telemetry.STEERING||signal==11||signal==12){lo=Math.min(lo,0);hi=Math.max(hi,0);}float pad=Math.max(span(signal)/2,(hi-lo)*0.12f);lo-=pad;hi+=pad;}
        final float left=x+64,right=end-16,plotTop=top+30,bottom=top+103;
        for(int row=0;row<=2;row++){float y=plotTop+(bottom-plotTop)*row/2;line(c,left,y,right,y,LINE);text(c,number(signal,hi-(hi-lo)*row/2),x+9,y+4,10,DIM);}
        text(c,window==60000?UiText.t("−1분"):UiText.t("−5분"),left,top+117,10,DIM);text(c,window==60000?UiText.t("−30초"):UiText.t("−2분30초"),(left+right)/2-32,top+117,10,DIM);text(c,UiText.t("지금"),right-26,top+117,10,DIM);
        if(lo<0&&hi>0)line(c,left,bottom-(0-lo)/(hi-lo)*(bottom-plotTop),right,bottom-(0-lo)/(hi-lo)*(bottom-plotTop),0xff49616c);
        // segments with drawLines, not a Path: the line moves every frame, and 4.2 rasterised the path into a new texture each time
        int segs=0;boolean connected=false;long previous=0;float px=0,py=0;
        int saved=c.save();c.clipRect(left,plotTop,right,bottom);
        for(int i=0;i<series.size();i++){
            if(!series.valid[i]){connected=false;continue;}
            float v=Telemetry.displayValue(signal,series.values[i]);
            float px2=right-(now-series.times[i])*(right-left)/window,y=bottom-(v-lo)/(hi-lo)*(bottom-plotTop);
            // a dot only where a stretch starts (a lone sample has no line): one per sample was about 720 circles a frame
            if(!connected||series.breakBefore[i]||series.times[i]-previous>2000){p.setStyle(Paint.Style.FILL);p.setColor(T(BLUE));c.drawCircle(px2,y,1.4f,p);}
            else{if(segs*4+4>seg.length)seg=java.util.Arrays.copyOf(seg,seg.length*2);
                seg[segs*4]=px;seg[segs*4+1]=py;seg[segs*4+2]=px2;seg[segs*4+3]=y;segs++;}
            px=px2;py=y;connected=true;previous=series.times[i];
        }
        p.setStyle(Paint.Style.STROKE);p.setColor(T(BLUE));p.setStrokeWidth(2);p.setStrokeCap(Paint.Cap.ROUND);   // round ends join the segments
        if(segs>0)c.drawLines(seg,0,segs*4,p);
        p.setStrokeCap(Paint.Cap.BUTT);p.setStyle(Paint.Style.FILL);c.restoreToCount(saved);
    }
}
