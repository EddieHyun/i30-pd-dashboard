package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * 회전 화살표 말고 다른 안내의 표시(owner 12-16, 시안 navi_marks에서 고름): 회전교차로(원 · 줄기 · 출구 모두 밝게),
 * 출구 · 진출(흐린 본선 곧게, 밝은 길이 본선 가운데서 빠짐), 갈림길(Y자, 가는 쪽만 밝게), 목적지(지도 핀),
 * 고가(다리 상판 · 교각) · 지하차도 옆길(흐린 지하차도 ∩와 그 밑으로 꺼지는 길 옆으로 밝은 화살표가 비켜 감, 12-17), 페리(배 + 물결).
 * 차로 칸에는 하이패스(파란 H 칩)와 고가(Π) · 지하차도 작은 기호. 어떤 안내인지는 Tbt.mark / NaviTurn.mark (안드로이드 없이 시험).
 * 같은 색은 한 경로에 모아 한 번에 칠한다(PitRenderer.arrowOutline처럼): 반투명이어도 겹친 곳이 진해지지 않는다.
 * 윤곽은 모두 화면에서 시계 방향(arrowOutline과 같은 쪽), 구멍만 반시계라 한 경로 안에서 합집합으로 칠해진다.
 * 그리는 중 할당 없음: q(KeyPath면 kept로 그림)와 v(ARROW_PTS)는 부르는 쪽의 것.
 */
final class NaviMarks {
    private NaviMarks(){}

    /** 안내 표시를 ±size 상자에 그린다. false = 회전 화살표로 그릴 안내(부르는 쪽이 turnArrow). mark = Tbt.mark,
     *  deg = 화살표 각도(위에서 시계 방향). ink: 밝은 색, dim: 흐린 색(본선 · 다리 · 물결). */
    static boolean draw(Canvas c,Paint p,Path q,float[] v,float x,float y,float size,int mark,float deg,int ink,int dim){
        int kind=Tbt.markKind(mark);float sg=Tbt.markSide(mark),k=size;
        switch(kind){
            case Tbt.MARK_ROUND:roundabout(c,p,q,v,x,y,k,deg,Tbt.markClockwise(mark),ink);return true;
            case Tbt.MARK_EXIT:exit(c,p,q,v,x,y,k,sg==0?1:sg,ink,dim);return true;
            case Tbt.MARK_FORK:fork(c,p,q,v,x,y,k,sg,ink,dim);return true;
            case Tbt.MARK_DEST:dest(c,p,q,v,x,y,k,sg,ink,dim);return true;
            case Tbt.MARK_OVER:case Tbt.MARK_UNDER:pass(c,p,q,v,x,y,k,sg,kind==Tbt.MARK_OVER,ink,dim);return true;
            case Tbt.MARK_FERRY:ferry(c,p,q,v,x,y,k,ink,dim);return true;
        }
        return false;
    }

    // ---- 도형 조각 (q에 윤곽을 더할 뿐) ----
    /** 원 (시계 방향 = 채움, ccw = 구멍). */
    static void circle(Path q,float cx,float cy,float r,boolean ccw){
        int n=Math.max(12,Math.min(32,(int)(r*1.6f)));
        for(int i=0;i<n;i++){double a=2*Math.PI*(ccw?n-i:i)/n;float px=cx+r*(float)Math.sin(a),py=cy-r*(float)Math.cos(a);if(i==0)q.moveTo(px,py);else q.lineTo(px,py);}
        q.close();
    }
    /** 고리: 바깥 원 + 안쪽 구멍. */
    static void ring(Path q,float cx,float cy,float r,float w){circle(q,cx,cy,r+w/2,false);circle(q,cx,cy,r-w/2,true);}
    static void rect(Path q,float l,float t,float r,float b){q.moveTo(l,t);q.lineTo(r,t);q.lineTo(r,b);q.lineTo(l,b);q.close();}
    /** 머리 없는 굵은 선(끝이 평평). */
    static void bar(Path q,float[] v,float x0,float y0,float x1,float y1,float w){v[0]=x0;v[1]=y0;v[2]=x1;v[3]=y1;PitRenderer.arrowOutline(q,v,2,w,0,w/2);}
    static void fill(Canvas c,Paint p,Path q,int color){p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawPath(q instanceof KeyPath?((KeyPath)q).kept():q,p);}

    /** 회전교차로: 고리 · 들어오는 줄기 · 나가는 화살표를 한 경로로. 출구는 아래쪽 줄기 옆(120°~240° 사이)으로 오지 않게
     *  120° · 240°까지만 둔다: 150°(시계 방향 0xc5)는 화살표 머리가 줄기에 붙어 Q처럼 보였다(12-17 에뮬레이터). 들어온 쪽은
     *  반시계 교차로 240°, 시계 방향 교차로 120°. */
    static void roundabout(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,float deg,boolean cw,int ink){
        float d=((deg%360)+360)%360,cy=y-.12f*k,rr=.38f*k,w=.2f*k;
        if(Math.abs(d-180)<1)d=cw?120:240;else if(d>120&&d<180)d=120;else if(d>180&&d<240)d=240;
        double ex=Math.toRadians(d);float sx=(float)Math.sin(ex),sy=-(float)Math.cos(ex);
        q.reset();ring(q,x,cy,rr,.16f*k);bar(q,v,x,y+k,x,cy+rr,w);
        v[0]=x+sx*rr;v[1]=cy+sy*rr;v[2]=x+sx*(rr+.12f*k);v[3]=cy+sy*(rr+.12f*k);PitRenderer.arrowOutline(q,v,2,w,.42f*k,.36f*k);
        fill(c,p,q,ink);
    }
    /** 출구 · 진출: 흐린 본선이 곧게 위로, 밝은 길이 본선 가운데서 빠져나감(밝은 줄기 없음: '오른쪽 방향'과 다름). */
    static void exit(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,float sg,int ink,int dim){
        float w=.26f*k,mx=x-sg*.28f*k;
        q.reset();bar(q,v,mx,y+k,mx,y-k,w);fill(c,p,q,dim);
        v[0]=mx;v[1]=y+.35f*k;v[2]=mx+sg*.28f*k;v[3]=y-.05f*k;v[4]=mx+sg*.62f*k;v[5]=y-.42f*k;
        q.reset();PitRenderer.arrowOutline(q,v,3,w,.5f*k,.4f*k);fill(c,p,q,ink);
    }
    /** 갈림길: Y자. 밝은 줄기와 가는 쪽 가지, 다른 쪽 가지는 흐리게(머리도). 가운데(sg 0)는 두 가지 다 밝게. */
    static void fork(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,float sg,int ink,int dim){
        float w=.24f*k,jy=y+.2f*k,s=sg==0?1:sg;
        if(sg!=0){q.reset();v[0]=x;v[1]=jy;v[2]=x-sg*.55f*k;v[3]=y-.5f*k;PitRenderer.arrowOutline(q,v,2,w,.42f*k,.34f*k);fill(c,p,q,dim);}
        q.reset();v[0]=x;v[1]=y+k;v[2]=x;v[3]=jy;v[4]=x+s*.55f*k;v[5]=y-.5f*k;PitRenderer.arrowOutline(q,v,3,w,.42f*k,.34f*k);
        if(sg==0){v[0]=x;v[1]=jy;v[2]=x-.55f*k;v[3]=y-.5f*k;PitRenderer.arrowOutline(q,v,2,w,.42f*k,.34f*k);}
        fill(c,p,q,ink);
    }
    /** 목적지: 지도 핀(가운데 구멍). 오른쪽 · 왼쪽 목적지는 흐린 길 옆에. */
    static void dest(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,float sg,int ink,int dim){
        float mx=x+sg*.25f*k;
        if(sg!=0){q.reset();bar(q,v,x-sg*.45f*k,y+k,x-sg*.45f*k,y-k,.22f*k);fill(c,p,q,dim);}
        float r=.48f*k,cy=y-.35f*k;q.reset();int n=14;
        for(int i=0;i<=n;i++){double a=Math.toRadians(-140+280.0*i/n);float px=mx+r*(float)Math.sin(a),py=cy-r*(float)Math.cos(a);if(i==0)q.moveTo(px,py);else q.lineTo(px,py);}
        q.lineTo(mx,y+.95f*k);q.close();circle(q,mx,cy,.2f*k,true);fill(c,p,q,ink);
    }
    /** 고가: 화살표 밑에 흐린 다리(상판 + 교각 둘), 화살표는 그쪽으로 조금 — OVERPASS LEFT / RIGHT는 실차에서 아직 못 봄(확인 전).
     *  지하차도: UNDERPASS LEFT는 지하차도로 들어가는 게 아니라 지하차도(왼쪽) 옆 오른쪽 길로 빠지는 안내(owner 12-17 실차,
     *  11-27 84 진출 · 12-17 차로 칸: 지하차도 차로는 경로 밖, 오른쪽 포켓이 추천). 흐린 지하차도 그림은 sg 쪽, 밝은 화살표는 반대쪽으로 비켜 올라감.
     *  sg 0 = 지하차도로 곧장 들어감(91): into(owner 12-21 스케치). */
    static void pass(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,float sg,boolean over,int ink,int dim){
        float w=.26f*k,ax=x+sg*.22f*k;
        q.reset();
        if(over){float dy=y+.15f*k;rect(q,x-k,dy-.09f*k,x+k,dy+.09f*k);rect(q,x-.75f*k,dy,x-.58f*k,y+k);rect(q,x+.58f*k,dy,x+.75f*k,y+k);
            fill(c,p,q,dim);q.reset();v[0]=ax;v[1]=y+k;v[2]=ax;v[3]=y-.4f*k;PitRenderer.arrowOutline(q,v,2,w,.55f*k,.42f*k);fill(c,p,q,ink);return;}
        if(sg==0){into(c,p,q,x,y,k,ink);return;}   // straight in (91): owner 12-21 sketch
        float ux=x+sg*.5f*k,ox=x-sg*.42f*k,sx=x-sg*.08f*k;
        if(SIDE_ARCH)into(c,p,q,ux,y+.42f*k,.58f*k,dim);
        else{sunk(q,ux,y+.02f*k,.34f*k,y+k,false);fill(c,p,q,dim);sunk(q,ux,y+.02f*k,.34f*k,y+k,true);fill(c,p,q,(dim&0x00ffffff)|(dim>>>25)<<24);}
        q.reset();v[0]=sx;v[1]=y+k;v[2]=sx;v[3]=y+.5f*k;v[4]=ox;v[5]=y+.05f*k;v[6]=ox;v[7]=y-.38f*k;PitRenderer.arrowOutline(q,v,4,w*.9f,.5f*k,.38f*k);
        fill(c,p,q,ink);
    }
    /** 지하차도 진입(owner 12-21 스케치, 시안 underpass_icon): 위가 둥근 터널 입구(아래 열림) 안으로 직진 화살표. 몸통은
     *  아래가 넓고 아치 입구 높이에서 어깨처럼 좁아져 화살촉까지; 좁아진 윗부분(아치 안)은 어두운 톤 면(IN_TONE)이라 밑으로
     *  꺼져 들어가 보인다. 아치 · 아래 몸통은 한 경로(ink), 윗부분은 따로(겹치지 않게 어깨 선에서 나눔). ±k 상자 안. */
    static float IN_TONE=.32f,IN_ARCH=.18f;   // 윗부분 밝기(ink 알파 배율) · 아치 두께(k 배율) — 시안 B(owner 12-21 고름)
    static boolean SIDE_ARCH=false;           // 옆길의 흐린 지하차도도 이 모양으로 (시안, 기본 끔)
    static void into(Canvas c,Paint p,Path q,float x,float y,float k,int ink){
        float aw=IN_ARCH*k,ro=.62f*k,ys=Math.round(y+.1f*k),yw=y+.4f*k,hb=.27f*k,hn=.14f*k,hh=.31f*k,hy=y-.3f*k,tip=y-.64f*k,m=(ys+yw)/2;
        q.reset();arch(q,x,y-k+ro,ro-aw/2,aw,ys-(y-k+ro));
        q.moveTo(x-hb,y+k);q.lineTo(x-hb,yw);
        for(int i=1;i<=6;i++){float t=i/6f,u=1-t,b1=3*u*u*t,b2=3*u*t*t,b3=t*t*t;q.lineTo(x-(u*u*u*hb+b1*hb+b2*hn+b3*hn),u*u*u*yw+b1*m+b2*m+b3*ys);}   // 어깨: 넓은 몸통 → 목
        for(int i=0;i<=6;i++){float t=1-i/6f,u=1-t,b1=3*u*u*t,b2=3*u*t*t,b3=t*t*t;q.lineTo(x+(u*u*u*hb+b1*hb+b2*hn+b3*hn),u*u*u*yw+b1*m+b2*m+b3*ys);}
        q.lineTo(x+hb,y+k);q.close();fill(c,p,q,ink);
        q.reset();q.moveTo(x-hn,ys);q.lineTo(x-hn,hy);q.lineTo(x-hh,hy);q.lineTo(x,tip);q.lineTo(x+hh,hy);q.lineTo(x+hn,hy);q.lineTo(x+hn,ys);q.close();
        fill(c,p,q,(ink&0x00ffffff)|Math.round((ink>>>24)*IN_TONE)<<24);
    }
    /** 지하차도(owner 12-17): 터널 입구 ∩는 그대로 두고, 들어가는 길이 땅 선 gy 밑으로 꺼진다 — 입구는 땅에 반쯤 묻혀 다리가 선
     *  아래로 내려가고, 길(화살표)은 위로 갈수록 좁아지다(내리막 원근) 머리가 땅 선에 걸린다: 선 아래는 그대로, 선 위로 나온
     *  끝(tip=true)은 반쯤 투명하게(땅 밑). 평평하게 지나가는 터널 알림 아치와 다르게 '밑으로 들어감'. 반지름 r, 길은 yb에서.
     *  q를 비우고 채운다. */
    static void sunk(Path q,float cx,float gy,float r,float yb,boolean tipOnly){
        float t=.16f*r,hb=gy+.5f*r,hw=.7f*r,tip=hb-1.1f*r,ct=gy+t+.12f*r,wc=hw*(ct-tip)/(hb-tip),sb=.3f*r,st=.13f*r;
        q.reset();
        if(tipOnly){float g=gy-.12f*r,wg=hw*(g-tip)/(hb-tip);q.moveTo(cx-wg,g);q.lineTo(cx,tip);q.lineTo(cx+wg,g);q.close();return;}   // 시계 방향
        arch(q,cx,gy-.25f*r,r,.3f*r,.9f*r);rect(q,cx-1.55f*r,gy,cx+1.55f*r,gy+t);
        q.moveTo(cx-sb,yb);q.lineTo(cx-st,hb);q.lineTo(cx-hw,hb);q.lineTo(cx-wc,ct);q.lineTo(cx+wc,ct);q.lineTo(cx+hw,hb);q.lineTo(cx+st,hb);q.lineTo(cx+sb,yb);q.close();
    }
    /** 반원 아치(∩, 아래로 열림)와 다리 legs: 한 윤곽. */
    static void arch(Path q,float cx,float cy,float r,float w,float legs){
        float ro=r+w/2,ri=r-w/2;int n=Math.max(10,Math.min(32,(int)(ro*.5f)));   // 크게 보기에서 각지지 않게
        q.moveTo(cx-ro,cy+legs);
        for(int i=0;i<=n;i++){double a=Math.PI*i/n;q.lineTo(cx-ro*(float)Math.cos(a),cy-ro*(float)Math.sin(a));}
        q.lineTo(cx+ro,cy+legs);q.lineTo(cx+ri,cy+legs);
        for(int i=n;i>=0;i--){double a=Math.PI*i/n;q.lineTo(cx-ri*(float)Math.cos(a),cy-ri*(float)Math.sin(a));}
        q.lineTo(cx-ri,cy+legs);q.close();
    }
    /** 페리: 배 한 척(선체 · 선실 · 굴뚝 한 경로) + 흐린 물결 두 줄. */
    static void ferry(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,int ink,int dim){
        q.reset();float hy=y+.05f*k;
        q.moveTo(x-k,hy);q.lineTo(x+k,hy);q.lineTo(x+.7f*k,y+.45f*k);q.lineTo(x-.7f*k,y+.45f*k);q.close();
        rect(q,x-.5f*k,y-.35f*k,x+.4f*k,hy+.01f*k);rect(q,x-.1f*k,y-.75f*k,x+.15f*k,y-.34f*k);
        fill(c,p,q,ink);
        q.reset();for(int r=0;r<2;r++){int n=0;float wy=y+.66f*k+r*.26f*k;for(int i=0;i<=6;i++){v[n++]=x-k+i*k/3;v[n++]=wy+(i%2==0?0:-.1f*k);}
            PitRenderer.arrowOutline(q,v,n/2,.09f*k,0,.045f*k);}
        fill(c,p,q,dim);
    }

    // ---- 차로 칸 ----
    /** 하이패스 칩의 파랑(테마와 상관없이, 버스 · 추천 차로처럼 고정색). */
    static final int HI_BLUE=0xff1f6bff;
    /** 차로 하나(l..r)의 위쪽 top부터 하이패스 · 고가 · 지하차도 표시. 화살표 다음에 그린다. s: 크기 배율(칩 1).
     *  하이패스: 파란 칩에 흰 H. 지하차도: 화살표 머리 위 ∩. 고가: 상판 + 다리 둘(Π)을 화살표보다 4 px 위에 —
     *  같은 높이에선 꺾인 화살표 머리와 붙어 '7'로 읽혔다(owner 12-16). 지하차도: 작은 ∩, 차로 화살표 머리가 아치 안으로
     *  들어가 보이게(owner 12-17, 12-21 땅 선 없이) — bg(차로 칸 바탕색)를 알면 아치 안 머리를 그 색으로 반쯤 덮어 어둡게, 0이면 안 덮음(기호가 화살표 위 따로인 카드). */
    static void lane(Canvas c,Paint p,Path q,NaviLanes ln,int i,float l,float r,float top,float s,int ink,int bg){
        float cx=(l+r)/2,w=r-l;
        if(ln.has(ln.hipass,i)){float hw=Math.min(w-4,11*s),hh=9*s,hx=cx-hw/2,hy=top+s;
            q.reset();rect(q,hx,hy,hx+hw,hy+hh);fill(c,p,q,HI_BLUE);
            float sw=Math.max(1.4f,hw*.17f),il=hx+hw*.22f,ir=hx+hw*.78f,it=hy+1.6f*s,ib=hy+hh-1.6f*s;   // H: 기둥 둘 + 가로대
            q.reset();rect(q,il,it,il+sw,ib);rect(q,ir-sw,it,ir,ib);rect(q,il,(it+ib)/2-sw/2,ir,(it+ib)/2+sw/2);fill(c,p,q,0xffffffff);
            return;}   // 하이패스 칸은 칩 하나만(고가 · 지하 기호와 겹치지 않게)
        boolean ov=ln.has(ln.overpass,i),un=ln.has(ln.underpass,i);if(!ov&&!un)return;
        float aw=Math.min(w-5,10*s);q.reset();
        if(un){float ar=aw/2-.6f*s,gy=top+7.5f*s;   // 12-21: 땅 선 없이, 아치 안 화살표 머리를 바탕색으로 반쯤 덮어 어둡게(진입 아이콘과 같은 뜻)
            if(bg!=0){q.reset();rect(q,cx-ar,top-3*s,cx+ar,gy+2.4f*s);fill(c,p,q,(bg&0x00ffffff)|Math.round(255*(1-IN_TONE))<<24);q.reset();}
            arch(q,cx,gy-1.2f*s,ar,1.6f*s,3.6f*s);}
        else{float ay=top-2.5f*s;rect(q,cx-aw/2-s,ay,cx+aw/2+s,ay+1.8f*s);rect(q,cx-aw/2,ay+1.5f*s,cx-aw/2+1.6f*s,ay+5*s);rect(q,cx+aw/2-1.6f*s,ay+1.5f*s,cx+aw/2,ay+5*s);}
        fill(c,p,q,ink);
    }
}
