package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

/**
 * 커스텀 화면 (screen 35, owner 2026-12-11): the tiles of a CustomLayout on the body (800 x 428 under the header), 12 x 6 cells.
 * A number tile: caption, unit, the value right-aligned as large as the tile takes; a bar tile the same with a bar along
 * its foot, or (2단계, its style) a 240° ring or a 180° arc with the number inside, or a bar standing at its right side;
 * the gear tile one large gear. Drawn in two layers like 클래식 (PitRenderer still page 4): panels, captions,
 * units and empty tracks (the gauges' arcs too) once into the still bitmap (STILL), each frame only the values, the bars' fill and the warning
 * rings (LIVE). A value's text is made again only when its digits change (Tiles.textKey), its size fitted then: no
 * String.format or measureText in a frame that changes nothing. Reads only the frame's samples (CarEngine.state's).
 */
final class CustomCluster extends ClusterKit {
    /** The layout on show: VehicleDash (main thread) from the saved custom_layout, DEFAULT until one is sent. */
    static volatile CustomLayout layout=CustomLayout.DEFAULT;
    /** The layer PitRenderer asks for (RaceRenderer.ALL / STILL / LIVE). */
    int layer;
    {themed=true;}
    // N palette (Theme.map remaps it)
    private static final int PANEL=0xff101315,LINE=0xff303638,TRACK=0xff1d2326,WHITE=0xffe1edf2,MUTED=0xff91a5ae,BLUE=0xffa4d9ef,AMBER=0xffffb84d,GREEN=0xff3ddc84;
    static final float L=8,T=56,W=784,H=420;
    private static final float CW=W/CustomLayout.COLS,CH=H/CustomLayout.ROWS,GAP=2;
    static float left(CustomLayout c,int i){return L+c.x[i]*CW+GAP;}
    static float top(CustomLayout c,int i){return T+c.y[i]*CH+GAP;}
    static float right(CustomLayout c,int i){return L+(c.x[i]+c.w[i])*CW-GAP;}
    static float bottom(CustomLayout c,int i){return T+(c.y[i]+c.h[i])*CH-GAP;}

    // per tile, made when the layout changes (not in a frame that keeps it): the text shown, its key and size
    private CustomLayout made;
    private long[] key;private String[] shown;private float[] size;
    private final StringBuilder sb=new StringBuilder();
    private void use(CustomLayout c){
        made=c;key=new long[c.n];shown=new String[c.n];size=new float[c.n];
        java.util.Arrays.fill(key,Long.MAX_VALUE);
    }
    /** What the still layer depends on besides the theme (PitRenderer's key): the layout, each tile's caption and unit (the
     *  torque unit, the language of none), whether this car has the value, the face. No allocation: asked every frame. */
    int stillKey(VehicleProfile p){
        CustomLayout c=layout;int k=c.hash;k=k*31+System.identityHashCode(Typeface.DEFAULT_BOLD);
        for(int i=0;i<c.n;i++){int s=c.sig[i];k=k*31+caption(c,i).hashCode();k=k*31+unit(c,i).hashCode();k=k*31+(s>=0&&Tiles.available(s,p)?1:0);}
        int[] cs={PANEL,LINE,TRACK,MUTED};for(int x:cs)k=k*31+col(x);   // themed, as drawn
        return k;
    }
    private boolean sp(){return layer!=RaceRenderer.LIVE;}
    private boolean lp(){return layer!=RaceRenderer.STILL;}
    private static String caption(CustomLayout c,int i){
        if(c.label[i]!=null)return c.label[i];
        if(c.kind[i]==CustomLayout.GEAR)return "GEAR";
        return c.sig[i]<0?"":Tiles.caption(c.sig[i]);   // a later kind (a graph) still says what it would show
    }
    private static String unit(CustomLayout c,int i){int s=c.sig[i];return c.kind[i]==CustomLayout.GEAR||c.kind[i]==CustomLayout.OTHER||s<0?"":s==Tiles.DPF?"":Tiles.unit(s);}

    @Override protected void draw(Canvas c){
        CustomLayout lay=layout;
        if(made!=lay)use(lay);
        for(int i=0;i<lay.n;i++)tile(c,lay,i);
    }
    private void tile(Canvas c,CustomLayout lay,int i){
        float l=left(lay,i),t=top(lay,i),r=right(lay,i),b=bottom(lay,i),th=b-t;
        int kind=lay.kind[i],s=lay.sig[i];
        boolean bar=kind==CustomLayout.BAR,has=kind!=CustomLayout.OTHER&&(kind==CustomLayout.GEAR||s>=0&&Tiles.available(s,prof));
        int style=lay.style[i];boolean flat=bar&&style==CustomLayout.PLAIN,gauge=bar&&(style==CustomLayout.RING||style==CustomLayout.ARC);
        float cap=Math.min(12,Math.max(9,th*0.17f)),track=flat?Math.max(5,Math.min(14,th*0.07f)):0;
        if(sp()){
            if(!ThemeShapes.cell(c,p,path,r2,l,t,r,b,col(PANEL),col(LINE))){fill(c,l,t,r,b,PANEL);outline(c,l,t,r,b,0,1,LINE);}
            String n=caption(lay,i),u=unit(lay,i);
            float room=r-l-16,nw=n.isEmpty()?0:width(n,cap,Typeface.DEFAULT_BOLD),uw=u.isEmpty()?0:width(u,cap-1,Typeface.DEFAULT_BOLD);   // still layer only: measured once into the bitmap
            if(nw+uw+6>room)u="";   // a narrow tile: the name, not the unit
            float cs=nw>room?Math.max(7,cap*room/nw):cap;
            if(!n.isEmpty())text(c,n,l+8,t+cap+6,cs,MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            if(!u.isEmpty())text(c,u,r-8,t+cap+6,cap-1,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT_BOLD);
            if(flat)fill(c,l+8,b-8-track,r-8,b-8,TRACK);
            else if(gauge){gauge(lay,i,l,t,r,b,cap);arc(c,style==CustomLayout.RING?150:180,style==CustomLayout.RING?240:180,TRACK);}
            else if(style==CustomLayout.VBAR){float tw=vbarW(l,r);fill(c,r-8-tw,t+cap+10,r-8,b-8,TRACK);}
        }
        if(!lp())return;
        if(!has){value(c,i,"—",Long.MIN_VALUE+1,l,t,r,b,cap,track,MUTED,true,40);return;}   // nothing to show (a later kind, a value this car lacks): a modest dash in the middle
        if(kind==CustomLayout.GEAR){
            String g=gear();value(c,i,g,g.hashCode(),l,t,r,b,cap,0,role(lay,i,BLUE),true,150);return;}
        float v;int lv;long k;
        if(s==Tiles.TIRES){v=Float.NaN;lv=0;k=0;for(int w=0;w<4;w++){float x=v(Telemetry.TPMS_FL+w);lv=Math.max(lv,Tiles.level(Telemetry.TPMS_FL+w,x));k=k*1009+(Float.isNaN(x)?1008:Math.round(x));}}
        else if(s==Tiles.CLUTCH){float o=v(Telemetry.CLUTCH_ODD),e=v(Telemetry.CLUTCH_EVEN);v=Float.NaN;lv=Math.max(Telemetry.clutchLevel(o),Telemetry.clutchLevel(e));k=pair(o,e);}
        else if(s==Tiles.EXHAUST){v=Float.NaN;lv=0;k=pair(v(Telemetry.DPF_TEMP),v(Telemetry.EGT_CAT));}
        else if(s==Tiles.DPF){int d=Tiles.dpfLead(v(Telemetry.DPF_SOOT),v(Telemetry.DPF_TRIGGER),v(Telemetry.DPF_DP));v=v(d);lv=v(Telemetry.DPF_REGEN)>0?1:0;k=Tiles.textKey(d,v)*97+d;s=d;}
        else{v=Tiles.value(s,this.s,st);lv=Tiles.level(s,v);k=Tiles.textKey(s,v);}
        float hi=lay.hi[i],lo=lay.lo[i];
        if(!Float.isNaN(v)&&(!Float.isNaN(hi)||!Float.isNaN(lo)))lv=!Float.isNaN(hi)&&v>=hi?2:!Float.isNaN(lo)&&v<=lo?1:0;   // the file's own warnings over the value's
        int warn=lv==2?danger():lv==1?AMBER:0;
        String str=key[i]!=k?text(lay.sig[i],s,v):shown[i];int fg=warn!=0?warn:bar?WHITE:role(lay,i,WHITE);
        if(gauge){gauge(lay,i,l,t,r,b,cap);boolean ring=style==CustomLayout.RING;   // the number inside the arc
            centred(c,i,str,k,gx,ring?gy:gy-gr*0.1f,gr*(ring?1.45f:1.5f),gr*(ring?0.8f:0.62f),fg,ring?0.36f:0);}
        else if(style==CustomLayout.VBAR)value(c,i,str,k,l,t,r-vbarW(l,r)-6,b,cap,0,fg,false,150);
        else value(c,i,str,k,l,t,r,b,cap,track,fg,false,150);
        if(bar){float g=s<Tiles.TIRES?Glide.bar(s,v):v,f;   // the bar glides (speed, boost, pedal), the number does not
            if(!Float.isNaN(lay.min[i]))f=(g-lay.min[i])/(lay.max[i]-lay.min[i]);
            else f=s==Telemetry.BOOST?g/boostTop():Tiles.fraction(s,g);
            int fc=warn!=0?warn:role(lay,i,BLUE);
            if(!Float.isNaN(f)&&f>0){f=Math.min(1,f);
                if(gauge)arc(c,style==CustomLayout.RING?150:180,KeyPath.arc((style==CustomLayout.RING?240:180)*f),fc);   // half degrees: few distinct arcs (KeyPath)
                else if(style==CustomLayout.VBAR){float tw=vbarW(l,r),a=t+cap+10;fill(c,r-8-tw,b-8-(b-8-a)*f,r-8,b-8,fc);}
                else fill(c,l+8,b-8-track,l+8+(r-l-16)*f,b-8,fc);}
            if(s==0&&(Float.isNaN(lay.min[i])||lay.min[i]==0)){float mx=Float.isNaN(lay.min[i])?8000:lay.max[i];   // 냉간 한계 on an rpm tile (a scale from 0)
                if(gauge){boolean ring=style==CustomLayout.RING;oval.set(gx-gr,gy-gr,gx+gr,gy+gr);ColdRpm.arc(c,oval,ring?150:180,ring?240:180,mx,mx,gw,2);}
                else if(style==CustomLayout.VBAR){float tw=vbarW(l,r);ColdRpm.vbar(c,r-8-tw,t+cap+10,r-8,b-8,mx,3);}
                else ColdRpm.hbar(c,l+8,b-8-track,r-8,b-8,mx,3);}}
        if(lv==2)ThemeShapes.ring(c,p,l,t,r,b);
    }
    // ---- gauges (원형 240°, 반원 180°) and 세로 막대: their geometry from the tile, no allocation
    private float gx,gy,gr,gw;
    /** The arc's centre gx, gy, radius gr and stroke gw in the tile under its caption, as large as it fits, centred. */
    private void gauge(CustomLayout lay,int i,float l,float t,float r,float b,float cap){
        float a=t+cap+8,bt=b-6,w=r-l-12,h=bt-a;gw=Math.max(3,Math.min(12,Math.min(w,h)*0.09f));
        boolean ring=lay.style[i]==CustomLayout.RING;float tall=ring?1.5f:1f;   // a 240° arc reaches half its radius below the centre, a 180° one none
        gr=Math.max(4,Math.min(w/2-gw/2,(h-gw)/tall));gx=(l+r)/2;gy=a+gw/2+gr+Math.max(0,(h-gw-gr*tall)/2);
    }
    private final android.graphics.RectF oval=new android.graphics.RectF();
    private void arc(Canvas c,float from,float sweep,int color){
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(gw);p.setStrokeCap(Paint.Cap.BUTT);p.setColor(col(color));
        oval.set(gx-gr,gy-gr,gx+gr,gy+gr);c.drawArc(oval,from,sweep,false,p);p.setStyle(Paint.Style.FILL);
    }
    private static float vbarW(float l,float r){return Math.max(6,Math.min(16,(r-l)*0.14f));}
    /** The value centred on x within w x h, its baseline at y + size × drop: sized when the key changes, as value(). */
    private void centred(Canvas c,int i,String str,long k,float x,float y,float w,float h,int color,float drop){
        if(key[i]!=k){key[i]=k;shown[i]=str;float sz=Math.max(9,Math.min(h*1.3f,150));float tw=width(str,sz,Typeface.DEFAULT_BOLD);
            if(tw>w)sz=Math.max(8,sz*w/tw);size[i]=sz;}
        bold(c,shown[i],x,y+size[i]*drop,size[i],color,Paint.Align.CENTER);
    }
    private static long pair(float a,float b){return (Float.isNaN(a)?100003L:Math.round(a))*100019L+(Float.isNaN(b)?100003L:Math.round(b));}
    /** The tile's text for a new key: one value, or a several-value tile's numbers in a line. */
    private String text(int tile,int s,float v){
        if(tile==Tiles.TIRES){sb.setLength(0);for(int w=0;w<4;w++)sb.append(w>0?" ":"").append(fmt("%.0f",v(Telemetry.TPMS_FL+w)));return sb.toString();}
        if(tile==Tiles.CLUTCH)return fmt("%.0f",v(Telemetry.CLUTCH_ODD))+"/"+fmt("%.0f",v(Telemetry.CLUTCH_EVEN));
        if(tile==Tiles.EXHAUST)return fmt("%.0f",v(Telemetry.DPF_TEMP))+"/"+fmt("%.0f",v(Telemetry.EGT_CAT));
        return Tiles.text(s,v);
    }
    /** The value as large as the tile takes, smaller when it is too wide: a bar's right-aligned over its bar, a number's
     *  right-aligned in the middle of the tile, the gear (and a gear tile's "—") centred. The size is fitted when the key
     *  changes, not every frame. */
    private void value(Canvas c,int i,String str,long k,float l,float t,float r,float b,float cap,float track,int color,boolean centre,float most){
        float top=t+cap+10,base=b-(track>0?track+14:8),room=r-l-16;
        if(key[i]!=k){key[i]=k;shown[i]=str;
            float sz=Math.max(10,Math.min((track>0?base-top:b-top-8)*(centre?1.05f:1.3f),most));float w=width(str,sz,Typeface.DEFAULT_BOLD);
            if(w>room)sz=Math.max(9,sz*room/w);size[i]=sz;}
        float sz=size[i];str=shown[i];
        if(centre)bold(c,str,(l+r)/2,(top+b)/2+sz*0.36f,sz,color,Paint.Align.CENTER);
        else bold(c,str,r-8,track>0?base:Math.min(b-8,(top+b)/2+sz*0.36f),sz,color,Paint.Align.RIGHT);
    }
    private static int role(CustomLayout c,int i,int def){
        switch(c.color[i]){case CustomLayout.ACCENT:return BLUE;case CustomLayout.TEXT:return WHITE;case CustomLayout.MUTED:return MUTED;
            case CustomLayout.AMBER:return AMBER;case CustomLayout.GREEN:return GREEN;case CustomLayout.DANGER:return danger();default:return def;}
    }
    private final android.graphics.RectF r2=new android.graphics.RectF();
    @Override void trim(){super.trim();made=null;}
}
