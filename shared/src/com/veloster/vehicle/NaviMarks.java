package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * 회전 화살표 말고 다른 안내의 표시(owner 12-16, 시안 navi_marks에서 고름): 회전교차로(원 · 줄기 · 출구 모두 밝게),
 * 출구 · 진출(흐린 본선 곧게, 밝은 길이 본선 가운데서 빠짐), 갈림길(Y자, 가는 쪽만 밝게), 목적지(지도 핀),
 * 고가(다리 상판 · 교각) · 지하차도(터널 입구 ∩), 페리(배 + 물결). 차로 칸에는 하이패스(파란 H 칩)와 고가(Π) ·
 * 지하차도(∩) 작은 기호. 어떤 안내인지는 Tbt.mark / NaviTurn.mark (안드로이드 없이 시험).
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
    /** 반원 아치(∩, 아래로 열림)와 다리 legs: 한 윤곽. */
    static void arch(Path q,float cx,float cy,float r,float w,float legs){
        float ro=r+w/2,ri=r-w/2;int n=10;
        q.moveTo(cx-ro,cy+legs);
        for(int i=0;i<=n;i++){double a=Math.PI*i/n;q.lineTo(cx-ro*(float)Math.cos(a),cy-ro*(float)Math.sin(a));}
        q.lineTo(cx+ro,cy+legs);q.lineTo(cx+ri,cy+legs);
        for(int i=n;i>=0;i--){double a=Math.PI*i/n;q.lineTo(cx-ri*(float)Math.cos(a),cy-ri*(float)Math.sin(a));}
        q.lineTo(cx-ri,cy+legs);q.close();
    }
    static void fill(Canvas c,Paint p,Path q,int color){p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawPath(q instanceof KeyPath?((KeyPath)q).kept():q,p);}

    /** 회전교차로: 고리 · 들어오는 줄기 · 나가는 화살표를 한 경로로. 출구가 들어온 쪽(±30°)이면 그 옆(215°, 시계 방향
     *  교차로는 145°)으로 나가게 해서 줄기와 겹치지 않는다. */
    static void roundabout(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,float deg,boolean cw,int ink){
        float d=((deg%360)+360)%360,cy=y-.12f*k,rr=.38f*k,w=.2f*k;
        if(Math.abs(d-180)<30)d=cw?145:215;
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
    /** 고가: 화살표 밑에 흐린 다리(상판 + 교각 둘). 지하차도: 화살표 머리를 감싸는 흐린 터널 입구(∩). 화살표는 그쪽으로 조금. */
    static void pass(Canvas c,Paint p,Path q,float[] v,float x,float y,float k,float sg,boolean over,int ink,int dim){
        float w=.26f*k,ax=x+sg*.22f*k;
        q.reset();
        if(over){float dy=y+.15f*k;rect(q,x-k,dy-.09f*k,x+k,dy+.09f*k);rect(q,x-.75f*k,dy,x-.58f*k,y+k);rect(q,x+.58f*k,dy,x+.75f*k,y+k);}
        else arch(q,ax,y-.15f*k,.62f*k,.16f*k,.95f*k);
        fill(c,p,q,dim);
        q.reset();v[0]=ax;v[1]=y+k;v[2]=ax;v[3]=over?y-.4f*k:y-.25f*k;
        if(over)PitRenderer.arrowOutline(q,v,2,w,.55f*k,.42f*k);else PitRenderer.arrowOutline(q,v,2,w*.9f,.45f*k,.32f*k);
        fill(c,p,q,ink);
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
     *  같은 높이에선 꺾인 화살표 머리와 붙어 '7'로 읽혔다(owner 12-16). */
    static void lane(Canvas c,Paint p,Path q,NaviLanes ln,int i,float l,float r,float top,float s,int ink){
        float cx=(l+r)/2,w=r-l;
        if(ln.has(ln.hipass,i)){float hw=Math.min(w-4,11*s),hh=9*s,hx=cx-hw/2,hy=top+s;
            q.reset();rect(q,hx,hy,hx+hw,hy+hh);fill(c,p,q,HI_BLUE);
            float sw=Math.max(1.4f,hw*.17f),il=hx+hw*.22f,ir=hx+hw*.78f,it=hy+1.6f*s,ib=hy+hh-1.6f*s;   // H: 기둥 둘 + 가로대
            q.reset();rect(q,il,it,il+sw,ib);rect(q,ir-sw,it,ir,ib);rect(q,il,(it+ib)/2-sw/2,ir,(it+ib)/2+sw/2);fill(c,p,q,0xffffffff);
            return;}   // 하이패스 칸은 칩 하나만(고가 · 지하 기호와 겹치지 않게)
        boolean ov=ln.has(ln.overpass,i),un=ln.has(ln.underpass,i);if(!ov&&!un)return;
        float aw=Math.min(w-5,10*s);q.reset();
        if(un)arch(q,cx,top+7*s,aw/2-.8f*s,1.8f*s,3*s);   // 터널 ∩ (시안 그대로)
        else{float ay=top-2.5f*s;rect(q,cx-aw/2-s,ay,cx+aw/2+s,ay+1.8f*s);rect(q,cx-aw/2,ay+1.5f*s,cx-aw/2+1.6f*s,ay+5*s);rect(q,cx+aw/2-1.6f*s,ay+1.5f*s,cx+aw/2,ay+5*s);}
        fill(c,p,q,ink);
    }
}
