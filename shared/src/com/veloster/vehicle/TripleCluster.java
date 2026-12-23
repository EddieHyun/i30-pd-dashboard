package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * 트리플 게이지 (ClusterPicker.TRIPLE, owner 2026-12-23): three round needle gauges side by side, the reading in large figures and
 * this drive's 최고값 (Peaks) under each. All of it is drawn by code (no maker's art, name or logo). The dials are ClusterKit's
 * still layer; a frame draws the needles, the peak marks, the warning lamps and the figures. Hold a gauge to give it another
 * value (Tiles.TRIPLE, TilePicker.dials). No figure above y 106, where the guidance band comes. The needle sweeps the scale once
 * on arriving (entryPhase, 화면 전환 효과), the figures and lamps stay live meanwhile.
 */
final class TripleCluster extends ClusterKit {
    /** The dials' colour (화면 옵션, pit_vehicle_ui triple_look): the theme's, or the gauge's own. */
    static final int THEME=0,WHITE=1,RED=2,BLUE=3,COLOURS=4;
    static int style;
    static int validStyle(int s){return s>=0&&s<COLOURS?s:THEME;}
    /** Dial centres and radius (Pages.ownPort cuts the phone's upright pieces between them). */
    static final float[] X={136,400,664};static final float Y=238,R0=120;
    private static final float CARD=128;   // half a card's width
    private static final int BG=0xff06080a,CELL=0xff0c1216,EDGE=0xff1f2a31,   // the 부스트 page's ground and cards (owner 12-23: one app with its neighbours)
        PEAK=0xffffd23f,HOT=0xffff3020,WARM=0xffffa628,INK=0xfff2f5f7,HUB=0xff16181a,HUB_RIM=0xff555b61,HUB_IN=0xff2c3033;
    private static final float FACE=.945f;      // the face inside the housing, of the radius
    /** The scale's outer edge and the needle's reach, px of R0: the figures stand GAP outside it and inside the peak mark (PEAK_IN), so
     *  neither covers one at any value (owner 12-23). Smaller where the figures are wide (촉매's 1000, a wide font). */
    private static final float RING=68,GAP=4,PEAK_IN=112;
    private final float[] ring={RING,RING,RING};
    float ring(int s){
        for(float g=RING;;g-=1){boolean in=true;
            for(int k=first(s);k<=last(s)&&in;k++){float[] b=labelBox(s,k,g);in=Math.hypot(Math.max(-b[0],b[2]),Math.max(-b[1],b[3]))<PEAK_IN-.5f;}
            if(in||g<=40)return g;}
    }
    private static final float A0=180,SW=270;   // clockwise from 12 o'clock: 6 o'clock round to 3 o'clock
    private static final int MINORS=10;         // marks to a numbered one, the fifth of them a middle size

    @Override boolean showsMusic(){return true;}   // no track-change card over the dials (owner)

    private int ink,glow,nee;
    private void pick(){
        themeLook();
        switch(validStyle(style)){
            case WHITE:ink=0xfff1f6fd;glow=0xff6ea6f0;nee=0xffff4a2a;break;
            case RED:ink=0xffff8a76;glow=0xffff2414;nee=0xfff6f7f8;break;
            case BLUE:ink=0xff9be4ff;glow=0xff0a8cff;nee=0xffff4a2a;break;
            default:{ink=mix(0xffffffff,thAcc,.55f);glow=thAcc;int r=thAcc>>16&255,g=thAcc>>8&255,b=thAcc&255;
                nee=r>190&&g<130&&b<150?0xfff6f7f8:0xffff4a2a;}   // a red theme: a white needle, so it leaves the scale
        }
    }

    // ---- scales (Tiles.DIALS' signals) ----
    private float lo(int s){return s==Telemetry.BOOST?BoostCluster.LO:s==1?50:s==2?20:s==Telemetry.BAT_VOLTAGE?10:0;}
    private float hi(int s){return s==Telemetry.BOOST?boostTop():s==1?150:s==2?120:s==Telemetry.BAT_VOLTAGE?16:s==Tiles.CLUTCH?250:s==Telemetry.CAT_TEMP?1000:s==0?(prof.maxRpm>0?prof.maxRpm:8000)/1000f:100;}
    static float major(int s){return s==Telemetry.BOOST?.5f:s==Telemetry.BAT_VOLTAGE||s==0?1:s==Tiles.CLUTCH?50:s==Telemetry.CAT_TEMP?200:20;}
    /** Where the scale turns red: Tiles.level's red, the redline; NaN for none. */
    private float red(int s){return s==1?130:s==2?110:s==Telemetry.INTAKE?80:s==Tiles.CLUTCH?Telemetry.CLUTCH_HOT:s==0?prof.redline/1000f:Float.NaN;}
    private int level(int s,float v){return s==Tiles.CLUTCH?Telemetry.clutchLevel(v):s==0?(v*1000>=prof.redline?2:0):Tiles.level(s,v);}
    private static String name(int s){return s==Telemetry.BOOST?t("부스트"):s==1?t("유온"):s==2?t("냉각수"):s==Tiles.CLUTCH?t("클러치"):s==Telemetry.INTAKE?t("흡기"):s==Telemetry.CAT_TEMP?t("촉매"):s==Telemetry.BAT_VOLTAGE?t("전압"):s==Telemetry.ENGINE_LOAD?t("부하"):"RPM";}
    private static String unit(int s){return s==0?"×1000":Tiles.unit(s);}
    /** The reading; 0 in thousands, as the scale counts; the clutches' hotter one. */
    private float val(int s){
        if(s==Tiles.CLUTCH){float a=v(Telemetry.CLUTCH_ODD),b=v(Telemetry.CLUTCH_EVEN);return Float.isNaN(a)?b:Float.isNaN(b)?a:Math.max(a,b);}
        float x=v(s);return s==0?x/1000:x;
    }
    private static float peak(int s){return Peaks.value(s==Tiles.CLUTCH?Peaks.DCT2:s);}
    private static String num(int s,float x){return s==0?fmt("%.0f",RpmText.step(x)):s==Telemetry.BOOST?fmt("%.2f",Math.abs(x)<.005f?0:x):fmt(s==Telemetry.BAT_VOLTAGE?"%.1f":"%.0f",x);}
    private float frac(int s,float x){return clamp((x-lo(s))/(hi(s)-lo(s)),0,1);}
    private static Typeface face(){Typeface f=LambdaCluster.FACE_BOLD;return f!=null?f:Typeface.DEFAULT_BOLD;}

    @Override protected void draw(Canvas c){
        pick();long k=key(key(key(key(0x3d,ink),glow),boostTop()),prof.redline+prof.maxRpm);
        for(int i=0;i<3;i++){int s=Tiles.signal(Tiles.TRIPLE,i,prof);k=key(key(key(k,s),name(s).hashCode()),Math.round(width("1000",17.2f,face())*64));}
        if(k!=shKey){shKey=k;shN=0;for(int i=0;i<3;i++)ring[i]=ring(Tiles.signal(Tiles.TRIPLE,i,prof));}
        still(c,k);
        for(int i=0;i<3;i++)live(c,X[i],Y,R0,i,Tiles.signal(Tiles.TRIPLE,i,prof));
    }
    @Override void trim(){super.trim();shN=0;java.util.Arrays.fill(sh,null);}

    // ---- the still dial ----
    /** The faces' gradients in drawing order, kept until the dials change: the upright phone draws the dials every frame. */
    private final Shader[] sh=new Shader[32];private int shN,shAt;private long shKey;
    private boolean had(){return shAt<shN;}
    private Shader keep(Shader s){sh[shAt]=s;shN=++shAt;return s;}
    private void disc(Canvas c,float x,float y,float r,Shader s){p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);p.setShader(s);c.drawCircle(x,y,r,p);p.setShader(null);}
    private void grad(Canvas c,float x,float y,float r,int top,int bot){
        disc(c,x,y,r,had()?sh[shAt++]:keep(new LinearGradient(x-r*.35f,y-r,x+r*.35f,y+r,top,bot,Shader.TileMode.CLAMP)));}
    @Override protected void stillPart(Canvas c){
        fill(c,0,52,800,480,BG);shAt=0;
        for(int i=0;i<3;i++){float l=X[i]-CARD,rr=X[i]+CARD,top=overlay?106:60;round(c,l,top,rr,472,10,CELL);outline(c,l,top,rr,472,10,1,EDGE);}
        for(int i=0;i<3;i++)dial(c,X[i],Y,R0,ring[i],Tiles.signal(Tiles.TRIPLE,i,prof));
    }
    private void dial(Canvas c,float x,float y,float r,float ring,int s){
        // the housing: a black rolled ring, a lit lip, a deep recess, a face lit from its rim
        grad(c,x,y,r,0xff4b5056,0xff0c0e10);grad(c,x,y,r*.985f,0xff1d2023,0xff08090a);grad(c,x,y,r*.965f,0xff040505,0xff3a3f45);grad(c,x,y,r*.955f,0xff000000,0xff101316);
        float R=r*FACE,u=r/R0,rg=ring*u;
        disc(c,x,y,R,had()?sh[shAt++]:keep(new RadialGradient(x,y,R,new int[]{0xff050607,0xff030405,mix(glow,0xff020303,.10f),mix(glow,0xff020303,.30f)},new float[]{0,.70f,.93f,1},Shader.TileMode.CLAMP)));
        float rz=red(s);
        if(!Float.isNaN(rz)&&rz<hi(s)){float a=A0+SW*frac(s,rz)-90,n=A0+SW-90-a;p.setStyle(Paint.Style.STROKE);float ar=rg-1.5f*u;super.r.set(x-ar,y-ar,x+ar,y+ar);
            p.setStrokeWidth(8*u);p.setColor(0x38ff3020);c.drawArc(super.r,a,n,false,p);p.setStrokeWidth(3.5f*u);p.setColor(0xffff3a26);c.drawArc(super.r,a,n,false,p);p.setStyle(Paint.Style.FILL);}
        // the scale, three widths of mark (size 0 the numbered, 1 the middle, 2 the fine ones), its red part apart
        for(int size=2;size>=0;size--)for(int hot=0;hot<2;hot++)marks(c,x,y,u,rg,s,size,hot==1,rz);
        float mj=major(s);
        for(int k=(int)Math.ceil(lo(s)/mj-1e-3);k<=(int)Math.floor(hi(s)/mj+1e-3);k++){
            float v=k*mj,a=A0+SW*frac(s,v);boolean hot=v>=rz-1e-3;
            String l=label(s,k);float[] b=labelBox(s,k,ring);float z=labelSize(s,l)*u;
            lit(c,l,x+(b[0]+b[2])/2*u,y+(b[1]+b[3])/2*u+z*.36f,z,hot?0xffff6a58:ink,hot?0xff2414:glow);
        }
        float z=Math.max(15,r*.122f);   // name and unit in the open quarter
        lit(c,name(s),x+r*.41f,y+r*.345f,z,ink,glow);text(c,unit(s),x+r*.41f,y+r*.49f,Math.max(13,r*.1f),mix(ink,0xff000000,.62f),Paint.Align.CENTER,face());
        // the glass: one faint crescent of light, top left
        disc(c,x,y,R*.985f,had()?sh[shAt++]:keep(new LinearGradient(x-R*.6f,y-R,x+R*.1f,y+R*.15f,new int[]{0x20ffffff,0x0bffffff,0x00ffffff,0x00ffffff},new float[]{0,.42f,.43f,1},Shader.TileMode.CLAMP)));
    }
    // ---- the scale's figures, px of R0 from the dial's centre (the test puts the needle on each) ----
    float lowest(int s){return lo(s);}
    float highest(int s){return hi(s);}
    int first(int s){return (int)Math.ceil(lo(s)/major(s)-1e-3);}
    int last(int s){return (int)Math.floor(hi(s)/major(s)+1e-3);}
    private static String label(int s,int k){float v=k*major(s);return s==Telemetry.BOOST?(k==0?"0":Telemetry.format("%.1f",v)):String.valueOf(Math.round(v));}
    private static float labelSize(int s,String l){return l.length()>2&&s!=Telemetry.BOOST?17.2f:18.7f;}
    /** {l,t,r,b} of the k-th figure: moved out along its angle until it clears the scale by GAP. */
    float[] labelBox(int s,int k,float ring){
        String l=label(s,k);float z=labelSize(s,l),hw=width(l,z,face())/2,hh=z*.36f,a=A0+SW*frac(s,k*major(s)),dx=px(0,1,a),dy=py(0,1,a),g=ring+GAP,d=g;
        for(;;d+=.5f){float ex=Math.max(0,Math.abs(d*dx)-hw),ey=Math.max(0,Math.abs(d*dy)-hh);if(ex*ex+ey*ey>=g*g)break;}
        return new float[]{d*dx-hw,d*dy-hh,d*dx+hw,d*dy+hh};
    }
    private float[] seg=new float[4*128];
    /** One size of mark on one part of the scale as a single batch per stroke: the soft light under them, then the marks. */
    private void marks(Canvas c,float x,float y,float u,float r2,int s,int size,boolean hot,float rz){
        float st=major(s)/MINORS,r1=r2-u*(size==0?15:size==1?10:6.2f),w=u*(size==0?2.9f:size==1?1.8f:1);int n=0;
        for(int k=(int)Math.ceil(lo(s)/st-1e-2);k<=(int)Math.floor(hi(s)/st+1e-2);k++){
            int m=Math.abs(k%MINORS);if((m==0?0:m==MINORS/2?1:2)!=size)continue;
            float v=k*st;if(v>=rz-st*.01f!=hot)continue;   // rz NaN: never hot
            if(n+4>seg.length)seg=java.util.Arrays.copyOf(seg,seg.length*2);
            float a=A0+SW*frac(s,v);seg[n++]=px(x,r1,a);seg[n++]=py(y,r1,a);seg[n++]=px(x,r2,a);seg[n++]=py(y,r2,a);
        }
        if(n==0)return;
        int col=hot?0xffff6a58:ink,g=(hot?0xff2414:glow)&0xffffff;p.setStyle(Paint.Style.STROKE);
        if(size==0)strokes(c,n,w*4.2f,g|0x16000000);
        if(size<2)strokes(c,n,w*2.6f,g|0x30000000);
        strokes(c,n,w,size==0?col:mix(col,0xff000000,size==1?.86f:.66f));
        p.setStyle(Paint.Style.FILL);
    }
    private void strokes(Canvas c,int n,float w,int col){p.setStrokeWidth(w);p.setColor(col);c.drawLines(seg,0,n,p);}
    private void lit(Canvas c,String s,float x,float y,float z,int col,int g){
        Typeface f=s.charAt(0)>0x7f?Typeface.DEFAULT_BOLD:face();
        p.setTypeface(f);p.setTextSize(z);p.setTextAlign(Paint.Align.CENTER);p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(z*.50f);p.setColor(g&0xffffff|0x12000000);c.drawText(s,x,y,p);p.setStrokeWidth(z*.24f);p.setColor(g&0xffffff|0x26000000);c.drawText(s,x,y,p);
        p.setStrokeJoin(Paint.Join.MITER);p.setStyle(Paint.Style.FILL);text(c,s,x,y,z,col,Paint.Align.CENTER,f);
    }

    // ---- a frame ----
    private final Path needle=new Path(),mark=new Path();   // the needle for RING; a smaller scale draws it shorter
    private Shader beam;private int beamCol;
    {   // both on the axis from the dial's centre, for R0: the same Path objects every frame (4.2 keeps their textures)
        float w=2.6f;
        needle.moveTo(-18,-w);needle.lineTo(RING*.62f,-w*.66f);needle.lineTo(RING,-w*.30f);needle.lineTo(RING,w*.30f);needle.lineTo(RING*.62f,w*.66f);needle.lineTo(-18,w);needle.close();
        mark.moveTo(PEAK_IN,0);mark.lineTo(124,-8);mark.lineTo(124,8);mark.close();   // the peak: on the housing, outside the figures
    }
    private void needle(Canvas c,float x,float y,float reach,float f){
        float w=5.4f;
        if(beam==null||beamCol!=nee){int g=nee&0xffffff;beamCol=nee;beam=new LinearGradient(0,-w,0,w,new int[]{g,g|0x3c000000,g|0x90000000,g|0x3c000000,g},new float[]{0,.32f,.5f,.68f,1},Shader.TileMode.CLAMP);}
        c.save();c.translate(x,y);c.rotate(A0+SW*f-90);if(reach!=RING)c.scale(reach/RING,1);p.setStyle(Paint.Style.FILL);
        p.setColor(0xffffffff);p.setShader(beam);c.drawRect(0,-w,RING,w,p);p.setShader(null);
        p.setColor(nee);c.drawPath(needle,p);c.restore();
    }
    private static float ease(float x){x=clamp(x,0,1);return x*x*(3-2*x);}
    /** A dial's figures as text, made again only when the shown digits change. */
    private final String[] txt=new String[6];private final long[] txtKey=new long[6];
    private String memo(int at,int s,float x,String head){
        long k=(Float.isNaN(x)?Long.MIN_VALUE:Math.round((double)(s==0?RpmText.step(x):x)*1000))*31+s*7L+head.hashCode();
        if(txt[at]==null||txtKey[at]!=k){txt[at]=head+num(s,x);txtKey[at]=k;}
        return txt[at];
    }
    private void live(Canvas c,float x,float y,float r,int i,int s){
        float R=r*FACE,v=val(s),pk=peak(s),f=Float.isNaN(v)?Float.NaN:frac(s,s==0?v:Glide.bar(s,v));int lv=Float.isNaN(v)?0:level(s,v);
        if(entryPhase<1){   // the dials light up, the needle runs to the end of the scale and back to the reading
            float t=entryPhase*DashMotion.DRAG_ENTRY_MS/1000f,dark=1-ease(t/.35f);if(dark>0)dot(c,x,y,R,Math.round(dark*237)<<24|0x020303);
            f=t<.7f?ease(t/.6f):1+((Float.isNaN(f)?0:f)-1)*ease((t-.7f)/.7f);
        }
        if(!Float.isNaN(pk)){c.save();c.translate(x,y);c.rotate(A0+SW*frac(s,s==0?pk/1000:pk)-90);p.setStyle(Paint.Style.FILL);p.setColor(PEAK);c.drawPath(mark,p);c.restore();}
        if(lv>0){int w=lv==2?HOT:WARM,g=w&0xffffff;float lx=x+r*.41f,ly=y+r*.68f,q=r*.045f;dot(c,lx,ly,q*2.7f,g|0x20000000);dot(c,lx,ly,q*1.75f,g|0x50000000);dot(c,lx,ly,q,w);dot(c,lx,ly,q*.5f,0xfffff0e0);}
        if(!Float.isNaN(f))needle(c,x,y,ring[i],f);
        dot(c,x,y,R*.085f,HUB);ring(c,x,y,R*.085f,1.4f,HUB_RIM);if(!Float.isNaN(f))dot(c,x,y,R*.034f,HUB_IN);
        text(c,memo(i,s,s==0?v*1000:v,""),x,y+r+59,54,lv==2?0xffff5a48:lv==1?WARM:Look.map(INK),Paint.Align.CENTER,face());
        if(!Float.isNaN(pk))text(c,memo(3+i,s,pk,t("최고 ")),x,y+r+88,20,PEAK,Paint.Align.CENTER,face());
    }
}
