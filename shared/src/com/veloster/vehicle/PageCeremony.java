package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import static com.veloster.vehicle.DashMotion.sweep;

/**
 * One short lighting sequence on the incoming instruments (from upstream af19dfe3 · 4236b2ea · f67af01f PageCeremony, its 드래그 ·
 * 카세트 · 레트로 8종 parts; screens are ClusterPicker numbers). Works in the same 800 x 480 coordinates as their faces. Only the
 * rim, glass and trim animate here. Needles, warnings and values stay live.
 */
final class PageCeremony {
    private static final int WHITE=0xfff4fbff, ICE=0xff86dcff, MINT=0xff57f8cf, GOLD=0xffffbf57;
    private static final int DRAG=ClusterPicker.DRAG,CASSETTE=ClusterPicker.CASSETTE,RETRO=ClusterPicker.RETRO8;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    // One small batch of trailing dashes. No per-frame bitmap, path or blur-mask allocations.
    private final float[] ticks=new float[24*4];
    private int accent;
    private float fade;

    void finish(Canvas c,int screen,float t,int retro){
        accent=Theme.current().accent;
        fade=clamp((1-t)*5);
        c.save();
        c.clipRect(0,52,800,480);
        // Low ambient light rises as the face seats. Do not blank out the live instruments.
        if(t<.3f&&screen!=DRAG)box(c,0,52,800,480,0xff03080c,.37f*(1-t/.3f));
        switch(screen){
            case DRAG:
                // A pair of cool streaks runs along the guardrails, never across a signal lens.
                for(int side=-1;side<=1;side+=2){
                    trace(c,134+side*71,333,134+side*134,351,t,ICE);
                    trace(c,134+side*75,349,134+side*134,389,delay(t,.07f),ICE);
                }
                trace(c,268,480,268,52,t,accent);
                rail(c,286,782,193,delay(t,.12f),ICE);
                rail(c,286,782,343,delay(t,.23f),accent);
                break;
            case CASSETTE:
                if(t>.49f)glint(c,38,70,509,344,delay(t,.49f));
                rim(c,662,168,90,207,126,delay(t,.12f),GOLD);
                rim(c,662,294,90,207,126,delay(t,.18f),GOLD);
                rail(c,562,762,357,delay(t,.34f),MINT);
                break;
            case RETRO:
                RetroFascia.align(c,retro);
                retro(c,retro,t);
                break;
        }
        c.restore();
    }

    private void retro(Canvas c,int style,float t){
        RetroFascia.Screen screen=RetroFascia.screen(style);
        if(screen!=null)powerOn(c,screen,t);
        // Use only the native trim and unnumbered edges of the scales. Indicators keep their real values.
        switch(style){
            case 0: // Two banks start at the centre divider and run out towards the pods.
                for(int i=0;i<14;i++){
                    float a=trail(delay(t,.34f),13-i,14);
                    if(a>0){
                        float x=38+i*4;
                        line(c,x,249,x+18,135,6,0xff47ffb3,.21f*a);
                        line(c,x,249,x+18,135,2,0xff7affe2,a);
                    }
                }
                for(int i=0;i<40;i++){
                    float a=trail(t,39-i,40);
                    if(a>0)cap(c,47+i*8,293,6,4,0xff50ff98,a);
                }
                for(int i=0;i<48;i++){
                    float a=trail(t,i,48);
                    if(a>0)cap(c,RetroCluster.podBarX(i)+2,239-RetroCluster.podBarH(i),5,5,0xff50ff98,a);
                }
                break;
            case 1: // The four small bezels follow the main pair.
                for(int side=0;side<2;side++){
                    rim(c,252+side*296,278,144,145,250,t,0xff43f6c1);
                    for(int row=0;row<2;row++)
                        rim(c,62+side*676,148+row*247,69,side==0?115:-65,130,delay(t,.1f+row*.13f),0xff43f6c1);
                }
                break;
            case 2: // Pick up the curve from the left bank, then chase down the boost bank.
                for(int i=0;i<12;i++){
                    float y=393-(i+1)*14.5f;
                    cap(c,138-i*5.5f,y,5,9,MINT,trail(t,i,12));
                    cap(c,662+i*5.5f,y,5,9,MINT,trail(delay(t,.25f),11-i,12));
                }
                for(int i=0;i<64;i++){
                    float a=trail(t,i,64);
                    if(a>0)cap(c,RetroCluster.zx(i)+2.5f,381-RetroCluster.zh(i),5,6,0xff57ffb4,a);
                }
                break;
            case 3: // The same 5x7 dot pitch as the amber and ice-blue displays.
                matrix(c,236,84,13,3,t,0xffff9028);
                matrix(c,230,370,5,11,delay(t,.17f),ICE);
                matrix(c,230,416,5,11,delay(t,.26f),ICE);
                break;
            case 5: // Two pairs of lights accelerate down the edges of the perspective road.
                for(int j=0;j<2;j++){
                    float u=(t-.32f-j*.13f)/.53f;
                    if(u<=0||u>=1)continue;
                    for(int side=-1;side<=1;side+=2){
                        float x=301+side*(50+186*u*u),y=145+178*u*u;
                        float span=4+24*u*u;
                        line(c,x-side*span,y-span,x,y,4+u*7,0xff4fffa7,.24f);
                        line(c,x-side*span,y-span,x,y,1+u*3,0xffadffdc,.96f);
                    }
                }
                break;
            case 6: // Stagger the side mouldings of the three amber modules.
                amberFrame(c,22,252,t);
                amberFrame(c,264,536,delay(t,.13f));
                amberFrame(c,548,778,delay(t,.26f));
                for(int i=0;i<RetroCluster.T_N;i++){
                    float a=trail(delay(t,.25f),i,RetroCluster.T_N);
                    if(a>0)cap(c,RetroCluster.tcx(i)-7,RetroCluster.tcy(i)-9,4,5,GOLD,a);
                }
                break;
            case 7: // The brass rings close towards one another.
                rim(c,205,282,169,135,270,t,0xffdef94d);
                c.save();c.translate(800,0);c.scale(-1,1);
                rim(c,205,282,169,135,270,t,0xffdef94d);
                c.restore();
                break;
        }
    }


    // A pinprick, one white-hot bloom and a decaying green phosphor tail. No repeating flash.
    private void powerOn(Canvas c,RetroFascia.Screen screen,float t){
        if(t>=.65f)return;
        float fire=RetroFascia.Screen.ease(t,0,.17f);
        float decay=1-RetroFascia.Screen.ease(t,.17f,.48f);
        float core=RetroFascia.Screen.ease(t,.075f,.13f);
        float open=RetroFascia.Screen.ease(t,.12f,.16f);
        c.save();screen.clip(c);
        c.translate(screen.x,screen.y);
        // Reach zero alpha before the edge of the lens, including at maximum expansion.
        c.scale((8+(screen.rx-8)*(.62f*core+.38f*open))/100,(8+(screen.ry-8)*(.42f*core+.58f*open))/100);
        p.setStyle(Paint.Style.FILL);
        p.setShader(TubeLight.BLOOM);
        p.setColor(color(WHITE,(.26f+.74f*fire)*decay*decay));
        c.drawCircle(0,0,100,p);
        p.setShader(null);
        c.restore();
    }

    private static final class TubeLight {
        static final Shader BLOOM=new RadialGradient(0,0,100,
            new int[]{0xffffffff,0xf4e9fff8,0xba99ffdf,0x5366fadd,0x0013c7c7},
            new float[]{0,.14f,.40f,.68f,1},Shader.TileMode.CLAMP);
    }

    private static float trail(float t,int i,int count){
        if(t<=0||t>=1)return 0;
        float behind=t*1.24f-i/(count-1f);
        return behind<0?0:clamp(1-behind/.24f);
    }

    private void cap(Canvas c,float x,float y,float w,float h,int ink,float a){
        if(a<=0)return;
        box(c,x-w,y-h,x+w,y+h,ink,.21f*a);
        box(c,x-w*.5f,y-h*.5f,x+w*.5f,y+h*.5f,ink,a);
        if(a>.82f)box(c,x-1.5f,y-1.5f,x+1.5f,y+1.5f,WHITE,a);
    }

    private void matrix(Canvas c,float x,float y,float pitch,int digits,float t,int ink){
        if(t<=0||t>=1)return;
        float head=t*(digits*6+10)-6;
        for(int row=0;row<7;row++){
            int first=Math.round(head+row);
            for(int i=first-4;i<=first;i++){
                if(i<0||i>=digits*6||i%6==5)continue;
                float cx=x+i*pitch,cy=y+row*pitch;
                box(c,cx,cy,cx+.77f*pitch,cy+.77f*pitch,ink,.52f-.1f*(first-i));
            }
        }
    }

    private void amberFrame(Canvas c,float l,float r,float t){
        if(t<=0||t>=1)return;
        for(int side=-1;side<=1;side+=2){
            float x=side<0?l:r;
            for(int dir=-1;dir<=1;dir+=2){
                trace(c,x,241,x,241+dir*141,t,GOLD);
                if(t>.55f)trace(c,x,241+dir*141,x-side*29,241+dir*141,delay(t,.55f),GOLD);
            }
        }
    }

    private static float clamp(float f){return Math.max(0,Math.min(1,f));}
    private static float delay(float t,float start){return clamp((t-start)/(1-start));}
    private int color(int ink,float strength){return (ink&0xffffff)|(Math.round(255*clamp(strength*fade))<<24);}
    private void box(Canvas c,float l,float y,float r,float b,int ink,float strength){
        p.setStyle(Paint.Style.FILL);p.setColor(color(ink,strength));c.drawRect(l,y,r,b,p);
    }
    private void line(Canvas c,float x,float y,float ex,float ey,float w,int ink,float strength){
        p.setStyle(Paint.Style.STROKE);p.setColor(color(ink,strength));p.setStrokeWidth(w);
        c.drawLine(x,y,ex,ey,p);
    }
    private void arc(Canvas c,float x,float y,float r,float a,float length,float w,int ink,float strength){
        if(Math.abs(length)<.5f)return;
        p.setStyle(Paint.Style.STROKE);p.setColor(color(ink,strength));p.setStrokeWidth(w);
        rect.set(x-r,y-r,x+r,y+r);
        c.drawArc(rect,KeyPath.arc(a),KeyPath.arc(length),false,p);
    }

    /** Tapered light on the outer bezel, then a cooler, shorter return stroke. */
    private void rim(Canvas c,float x,float y,float r,float start,float angle,float t,int ink){
        if(t<=0||t>=1)return;
        float end=sweep(t)*angle,head=start+end;
        int dir=t<.54f?1:-1;
        float trail=Math.min(dir>0?end:angle-end,dir>0?88:55);
        float w=r<75?2.5f:4;
        arc(c,x,y,r,start,end,1.5f,ink,.6f);
        // Rotate the canvas so Android 4.2 can reuse the fixed-length trail arcs as the head moves.
        c.save();c.translate(x,y);c.rotate(head);
        if(r>=90&&trail>5){
            double step=Math.toRadians(-dir*trail/24f);
            float dx=1,dy=0,cs=(float)Math.cos(step),sn=(float)Math.sin(step);
            int n=0;
            for(int j=0;j<24;j++){
                float inner=r-(10-j*.29f);
                ticks[n++]=dx*(r-2);
                ticks[n++]=dy*(r-2);
                ticks[n++]=dx*inner;
                ticks[n++]=dy*inner;
                float nextX=dx*cs-dy*sn;
                dy=dx*sn+dy*cs;
                dx=nextX;
            }
            p.setStyle(Paint.Style.STROKE);p.setColor(color(ink,.74f));p.setStrokeWidth(2);
            c.drawLines(ticks,0,n,p);
        }
        arc(c,0,0,r,-dir*trail,dir*trail,w+9,ink,.12f);
        arc(c,0,0,r,-dir*trail,dir*trail,w,ink,.42f);
        arc(c,0,0,r,-dir*trail*.60f,dir*trail*.60f,w,ink,.96f);
        arc(c,0,0,r,-dir*trail*.22f,dir*trail*.22f,w,WHITE,.94f);
        line(c,r-w*2,0,r+w*1.5f,0,3,WHITE,1);
        c.restore();
    }

    private void rail(Canvas c,float l,float r,float y,float t,int ink){trace(c,l,y,r,y,t,ink);}
    private void trace(Canvas c,float x,float y,float ex,float ey,float t,int ink){
        if(t<=0||t>=1)return;
        float head=clamp(t*1.36f),tail=clamp(t*1.36f-.36f);
        float dx=ex-x,dy=ey-y;
        line(c,x,y,x+dx*head,y+dy*head,1,ink,.40f);
        line(c,x+dx*tail,y+dy*tail,x+dx*head,y+dy*head,10,ink,.14f);
        line(c,x+dx*tail,y+dy*tail,x+dx*head,y+dy*head,3,ink,.91f);
        float core=.72f*head+.28f*tail;
        line(c,x+dx*core,y+dy*core,x+dx*head,y+dy*head,2,WHITE,1);
    }
    private void glint(Canvas c,float l,float top,float r,float bottom,float t){
        if(t<=0||t>=1)return;
        float x=l-160+(r-l+320)*t;
        c.save();c.clipRect(l,top,r,bottom);
        line(c,x+98,top,x-98,bottom,62,WHITE,.14f);
        line(c,x+149,top,x-47,bottom,13,WHITE,.27f);
        c.restore();
    }
}
