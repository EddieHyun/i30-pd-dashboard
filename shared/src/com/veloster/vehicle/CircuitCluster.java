package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Locale;

/**
 * Circuit: at a known circuit (Circuits, from OpenStreetMap) the track is a minimap, north up, with the car on it and
 * the start / finish line; laps count by themselves from the first crossing (CircuitLap). On the right: the lap clock,
 * the live gap to the best lap at the same point of the track (with a bar), best / last / predicted lap, speed, gear
 * and an rpm bar, top speed this lap and last, and coolant / DCT clutch temperatures. Every fix is taken as it comes (CircuitTrack, from
 * Gps.fix), so timing and 기록실 go on while another page, the settings or only the floating window is up. Laps live until 초기화 (two taps) or the app closes (not saved).
 * Which circuit: 자동 takes the one the car is at (Circuits.pick), else the nearest, so a driver on the way sees where
 * they are headed; a tap on the name opens the list (자동, then the circuits nearest first) to fix one. The choice is
 * not saved: the app starts on 자동.
 */
final class CircuitCluster extends ClusterKit {
    private final PowerBand.Strip strip=new PowerBand.Strip();   // RPM 바에 토크 농담
    private static final int TX=0xffe6f1f6,MU=0xff91a5ae,LN=0xff1d2326,TRACK=0xff3a4246,ACC=0xffa4d9ef,PANEL=0xff101315,EDGE=0xff303638,
        GOOD=0xff2fe06a,BAD=0xffff4059,AMBER=0xffffb84d;
    private static final float ML=14,MT=60,MR=470,MB=470,L=486,R=786;
    /** The laps, the circuit and its track live in CircuitTrack (fed by every GPS fix); this screen only shows them. */
    private final CircuitTrack run=CircuitTrack.NOW;
    private final CircuitLap lap=run.lap;
    /** 초기화 asks for a second tap within 3 s. */
    private long resetAsk;
    private boolean listing;
    private static final float ROW=44,LIST_T=MT+58;
    { themed=true; b=info=true; }   // B (Look, owner 12-19)

    /**
     * Where to draw the car now: moved on from the last fix at the speed between the last two, for up to LEAD_MS, along
     * the track (it keeps to the corners); off a circuit in a straight line. A slower car shows a small step back when
     * the next fix comes.
     */
    private double[] dot(){
        double x=lap.x(),y=lap.y(),qx=lap.prevX(),qy=lap.prevY();long gap=lap.gapMs();
        long e=Math.min(LEAD_MS,System.nanoTime()/1000000-run.fixNano);
        if(Double.isNaN(qx)||gap<=0||gap>3000||e<=0)return new double[]{x,y};
        if(run.trackPath!=null){
            double s1=run.trackPath.along(x,y),v=run.trackPath.delta(run.trackPath.along(qx,qy),s1)/gap;
            if(Math.abs(v)*1000>100)return new double[]{x,y};   // a jump, not driving
            double[] on=run.trackPath.at(s1),a=run.trackPath.at(s1+v*e);   // keep the fix's offset from the track line
            return new double[]{a[0]+x-on[0],a[1]+y-on[1]};
        }
        return new double[]{x+(x-qx)*e/gap,y+(y-qy)*e/gap};
    }
    private static final long LEAD_MS=1200;
    /** The circuits nearest first (list order before a fix). */
    private int[] order(){
        Integer[] o=new Integer[run.dist.length];for(int i=0;i<o.length;i++)o[i]=i;
        if(GpsFix.any())java.util.Arrays.sort(o,new java.util.Comparator<Integer>(){public int compare(Integer a,Integer b){return Double.compare(run.dist[a],run.dist[b]);}});
        int[] r=new int[o.length];for(int i=0;i<r.length;i++)r[i]=o[i];return r;
    }
    private String km(double m){return m<1000?Fmt.f("%.0f m",m):Fmt.f("%.0f km",m/1000);}

    @Override protected void draw(Canvas c){
        fill(c,0,52,800,480,0xff040506);
        round(c,ML,MT,MR,MB,10,PANEL);outline(c,ML,MT,MR,MB,10,1.5f,EDGE);
        // the name is the button for the list
        String name=run.circuit>=0?t(Circuits.name(run.circuit)):t("서킷 선택");
        bold(c,name,ML+14,MT+24,15,TX,Paint.Align.LEFT);
        float tx=ML+14+width(name,15,Typeface.DEFAULT_BOLD)+10;   // a drawn ▾: the head unit's font has no such glyph
        path.reset();path.moveTo(tx,MT+14);path.lineTo(tx+10,MT+14);path.lineTo(tx+5,MT+20);path.close();poly(c,TX);
        if(run.circuit>=0)text(c,Fmt.f("%.2f km",Circuits.lengthM(run.circuit)/1000f),MR-14,MT+24,13,MU,Paint.Align.RIGHT,Typeface.DEFAULT);
        String sub=run.chosen<0?t("자동 · 가장 가까운 서킷"):t("직접 선택");
        if(run.circuit>=0&&Circuits.lineEstimated(run.circuit))sub+=" · "+t("출발선 위치는 추정");
        text(c,sub,ML+14,MT+44,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        if(listing)list(c);
        else if(run.circuit>=0){
            map(c);sectors(c);
            if(GpsFix.any()&&!GpsFix.fresh())hint(c,t("GPS 끊김"),HINT_Y,BAD);   // the lap in progress was given up (CircuitTrack.expire)
            else if(GpsFix.any()&&run.dist[run.circuit]>1000)hint(c,String.format(Locale.US,t("서킷까지 %s"),km(run.dist[run.circuit])),HINT_Y,MU);
            else if(lap.state()==CircuitLap.WAIT)hint(c,GpsFix.any()?t("출발선 지나면 1랩 시작"):t("GPS 신호를 기다리는 중"),HINT_Y,MU);
        }else hint(c,t("GPS 신호를 기다리는 중"),(MT+MB)/2,MU);
        side(c);
    }
    /** The right column: lap clock, live gap, laps, speed / gear / rpm, top speeds, temperatures, 초기화. */
    private void side(Canvas c){
        boolean timing=lap.state()==CircuitLap.TIMING;
        bold(c,timing?"LAP "+(lap.laps+1):"LAP —",L,84,16,ACC,Paint.Align.LEFT);
        String gps=!GpsFix.any()?t("GPS 없음"):!GpsFix.fresh()?t("GPS 끊김"):Float.isNaN(GpsFix.accuracy)?"GPS":Fmt.f("GPS ±%.0f m",GpsFix.accuracy);
        text(c,gps,R,84,12,GpsFix.fresh()?MU:BAD,Paint.Align.RIGHT,Typeface.DEFAULT);
        bold(c,LapTimer.format(run.current()),L,136,44,timing?TX:MU,Paint.Align.LEFT);
        // live gap to the best lap: the number, and a bar from the middle (a full side = 2 s), green ahead / red behind
        long g=timing?lap.gap:Long.MIN_VALUE;boolean has=g!=Long.MIN_VALUE;int gc=!has?MU:g<=0?GOOD:BAD;
        round(c,L,150,R,196,6,0xff0b0d0e);
        bold(c,has?LapTimer.formatDelta(g):"±—",L+12,184,26,gc,Paint.Align.LEFT);
        float bx0=L+132,bx1=R-12,mid=(bx0+bx1)/2,half=(bx1-bx0)/2;
        fill(c,bx0,171,bx1,175,LN);fill(c,mid-1,162,mid+1,184,MU);
        if(has){float f=clamp(g/2000f,-1,1)*half;fill(c,Math.min(mid,mid+f),165,Math.max(mid,mid+f),181,gc);}
        text(c,t("최고 랩 대비"),bx0,160,10,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        String[] k={"BEST","LAST",t("예상")};
        long pred=has&&lap.best>0?lap.best+g:-1;
        String[] val={LapTimer.format(lap.best),LapTimer.format(lap.last),LapTimer.format(pred)};
        for(int i=0;i<3;i++){float y=224+i*28;
            text(c,k[i],L,y,12,MU,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            bold(c,val[i],R,y,20,i==0?ACC:TX,Paint.Align.RIGHT);}
        line(c,L,290,R,290,1,LN);
        // speed and gear, then rpm against the redline
        float v=v(7),rpm=v(0);
        bold(c,fmt("%.0f",v),L,340,40,TX,Paint.Align.LEFT);
        text(c,"km/h",L+86,340,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        bold(c,gear(),R,340,38,ACC,Paint.Align.RIGHT);
        float top=prof.maxRpm,red=prof.redline,w=R-L;
        PowerCurve.Shade sh=PowerBand.active(red);
        if(sh!=null&&!(rpm>=red))strip.draw(c,sh,L,352,R,362,top,rpm,red,col(ACC),col(LN),col(BAD),col(0xff3a1a1e));   // RPM 바에 토크 농담
        else{fill(c,L,352,R,362,LN);fill(c,L+w*red/top,352,R,362,0xff3a1a1e);
            if(!Float.isNaN(rpm))fill(c,L,352,L+w*clamp(rpm/top,0,1),362,rpm>=red?BAD:ACC);}
        ColdRpm.hbar(c,L,352,R,362,top,4);   // 냉간 한계
        {String ln=PowerBand.barsNote(red);if(ln!=null)text(c,ln,L,378,10,MU,Paint.Align.LEFT,Typeface.DEFAULT);}
        // top speed, this lap and the last
        text(c,t("최고 속도 이번 / 직전"),L,394,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        bold(c,fmt("%.0f",run.vmax)+" / "+fmt("%.0f",run.lastVmax)+" km/h",R,394,15,TX,Paint.Align.RIGHT);
        // 코너별 최대 횡G (from upstream 61c961de): the corner just driven, this lap's peak and the change from the last lap's
        CornerPeaks cp=run.corners;int ci=cp==null?-1:cp.latest();
        text(c,ci<0?t("코너 최대 G"):t("코너 최대 G")+Fmt.f(" · C%02d",cp.number(ci)),L,416,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        String gv=ci<0||cp.now(ci)<0?"— G":Fmt.f("%.2f G",cp.now(ci)/100f);
        bold(c,gv,R,416,15,TX,Paint.Align.RIGHT);
        if(ci>=0&&cp.now(ci)>=0&&cp.before(ci)>=0)
            text(c,Fmt.f("%+.2f",(cp.now(ci)-cp.before(ci))/100f),R-width(gv,15,Typeface.DEFAULT_BOLD)-8,416,12,MU,Paint.Align.RIGHT,Typeface.DEFAULT);
        // temperatures: coolant, and the DCT clutches where there are any
        float cool=v(2),odd=v(Telemetry.CLUTCH_ODD),even=v(Telemetry.CLUTCH_EVEN);
        int cl=Tiles.level(2,cool);
        text(c,t("냉각수"),L,436,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        bold(c,fmt("%.0f",cool)+"°",L+56,436,15,cl==2?BAD:cl==1?AMBER:TX,Paint.Align.LEFT);
        if(!Float.isNaN(odd)||!Float.isNaN(even)){int lv=Math.max(Telemetry.clutchLevel(odd),Telemetry.clutchLevel(even));
            text(c,t("클러치"),L+112,436,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
            bold(c,fmt("%.0f",odd)+" / "+fmt("%.0f",even)+"°",L+160,436,15,lv==2?BAD:lv==1?AMBER:TX,Paint.Align.LEFT);}
        boolean ask=now-resetAsk<3000&&resetAsk>0;
        round(c,R-104,448,R,472,6,ask?0xff3a1a1e:0xff1a1d20);
        bold(c,ask?t("한 번 더 누르면 초기화"):t("초기화"),R-52,465,ask?10:12,ask?BAD:MU,Paint.Align.CENTER);
    }
    /** 자동, then every circuit nearest first with its distance; the one in use is marked. */
    private void list(Canvas c){
        int[] o=order();
        for(int r=0;r<=o.length;r++){
            float y=LIST_T+r*ROW;boolean on=r==0?run.chosen<0:run.chosen==o[r-1];
            round(c,ML+10,y,MR-10,y+ROW-6,6,on?0xff1d2a30:0xff15181a);
            if(on)fill(c,ML+10,y,ML+14,y+ROW-6,ACC);
            String a=r==0?t("자동 · 가장 가까운 서킷"):t(Circuits.name(o[r-1]));
            bold(c,a,ML+24,y+27,15,on?TX:MU,Paint.Align.LEFT);
            if(r>0&&GpsFix.any())text(c,km(run.dist[o[r-1]]),MR-22,y+27,13,MU,Paint.Align.RIGHT,Typeface.DEFAULT);
        }
    }
    private void hint(Canvas c,String s,float y,int color){
        float size=15;while(size>11&&width(s,size,Typeface.DEFAULT_BOLD)>MR-ML-24)size--;
        bold(c,s,(ML+MR)/2,y,size,color,Paint.Align.CENTER);
    }
    /** The sector table under the map (from upstream 61c961de): S1 · S2 · S3 of this lap, the last lap and the session's best. */
    private static final float TABLE=66,HINT_Y=MB-TABLE-12;
    private void sectors(Canvas c){
        float top=MB-TABLE,x0=ML+84,cw=(MR-14-x0)/3;
        line(c,ML+12,top,MR-12,top,1,LN);
        String[] rows={t("이번 랩"),t("직전 랩"),t("베스트")};
        for(int k=0;k<3;k++)bold(c,"S"+(k+1),x0+cw*(k+1)-8,top+15,11,MU,Paint.Align.RIGHT);
        for(int r=0;r<3;r++){float y=top+31+r*15;
            text(c,rows[r],ML+16,y,11,MU,Paint.Align.LEFT,Typeface.DEFAULT);
            for(int k=0;k<3;k++){
                long ms=r==0?run.sectorNow(k):r==1?(lap.laps>0?lap.finishedSectors[k]:-1):run.sectorBest[k];
                boolean best=r==0&&ms>0&&run.sectorBest[k]>0&&ms<run.sectorBest[k];   // this lap beats the best so far
                bold(c,LapTimer.format(ms),x0+cw*(k+1)-8,y,13,ms<0?MU:best?GOOD:r==2?ACC:TX,Paint.Align.RIGHT);
            }
        }
    }
    /** The circuit's track and line (a stamped bitmap), the lap so far over it, and the car. */
    private void map(Canvas c){
        if(trackBmp==null||bmpFor!=run.gen||bmpTheme!=Theme.current()||bmpRev!=lap.reverse())drawTrack();
        blit(c,trackBmp,0,0,(int)(MR-ML),(int)(MB-MT),ML,MT,MR,MB);
        float[] b=lap.curPath();int bn=lap.curPoints();
        for(int i=1;i<bn;i++)line(c,sx(b[i*2-2]),sy(b[i*2-1]),sx(b[i*2]),sy(b[i*2+1]),3,ACC);
        double[] d=Double.isNaN(lap.x())||run.dist[run.circuit]>1000||!GpsFix.fresh()?null:dot();   // far off (on the way there) or GPS lost: no dot
        if(d==null)return;
        if(bn>0)line(c,sx(b[bn*2-2]),sy(b[bn*2-1]),sx(d[0]),sy(d[1]),3,ACC);   // the lap's line runs on to the dot
        float px=clamp(sx(d[0]),ML+10,MR-10),py=clamp(sy(d[1]),MT+34,MB-30);   // off the map (paddock, the road in): pinned to its edge
        dot(c,px,py,10,0xff040506);dot(c,px,py,7,BAD);ring(c,px,py,10,2,TX);
    }
    /** The track and its start / finish line, drawn once per circuit and theme into trackBmp: the outline alone is a few
     *  hundred strokes (KIC about 550), too many to repeat every frame on the head unit. */
    private Bitmap trackBmp;
    private int bmpFor=-1;
    private Theme bmpTheme;
    private boolean bmpRev;
    /** The circuit's fixed view: its centre in metres, pixels per metre, and where the centre sits on screen. */
    private double vx,vy;
    private float vk,vox,voy;
    private float sx(double x){return vox+(float)(x-vx)*vk;}
    private float sy(double y){return voy-(float)(y-vy)*vk;}
    @Override void trim(){super.trim();trackBmp=recycle(trackBmp);bmpFor=-1;}
    private void drawTrack(){
        float[] a=run.track;int an=a.length/2;
        double x0=Double.MAX_VALUE,x1=-Double.MAX_VALUE,y0=Double.MAX_VALUE,y1=-Double.MAX_VALUE;
        for(int i=0;i<an;i++){x0=Math.min(x0,a[i*2]);x1=Math.max(x1,a[i*2]);y0=Math.min(y0,a[i*2+1]);y1=Math.max(y1,a[i*2+1]);}
        vx=(x0+x1)/2;vy=(y0+y1)/2;float w=MR-ML-48,h=MB-MT-96-TABLE;
        vk=(float)Math.min(Math.min(w/Math.max(1,x1-x0),h/Math.max(1,y1-y0)),Math.min(w,h)/300);vox=(ML+MR)/2;voy=(MT+36+MB-TABLE-36)/2;
        recycle(trackBmp);trackBmp=bitmap((int)(MR-ML),(int)(MB-MT));Canvas bc=new Canvas(trackBmp);bc.translate(-ML,-MT);   // screen coordinates
        for(int i=0;i<an;i++){   // the track: thick, joints rounded with a dot
            int j=(i+1)%an;line(bc,sx(a[i*2]),sy(a[i*2+1]),sx(a[j*2]),sy(a[j*2+1]),10,TRACK);dot(bc,sx(a[i*2]),sy(a[i*2+1]),5,TRACK);
        }
        // the line across the track, 30 m each side (at least 14 px), chequered; either crossing direction draws the same
        float lx=sx(lap.lineX()),ly=sy(lap.lineY()),half=Math.max(14,(float)CircuitLap.HALF_M*vk),nx=(float)-lap.dirY(),ny=(float)lap.dirX();
        line(bc,lx-nx*half,ly+ny*half,lx+nx*half,ly-ny*half,6,0xfff2f2f4);
        for(int s=-2;s<2;s+=2){float f0=s/2f,f1=(s+1)/2f;line(bc,lx+nx*half*f0,ly-ny*half*f0,lx+nx*half*f1,ly-ny*half*f1,6,0xff111111);}
        // S1 · S2 ends: a short bar across the track and its name (the timing's lines, in the driving direction once known)
        TrackPath tp=run.trackPath;
        if(tp!=null)for(int k=0;k<2;k++){double at=lap.gate(k)*tp.length;if(lap.reverse())at=tp.length-at;
            double[] p0=tp.at(at-4),p1=tp.at(at+4);double dx=p1[0]-p0[0],dy=p1[1]-p0[1],n=Math.max(1e-6,Math.hypot(dx,dy));
            float gx=sx((p0[0]+p1[0])/2),gy=sy((p0[1]+p1[1])/2),ux=(float)(-dy/n),uy=(float)(-dx/n);   // across the track, screen y down
            line(bc,gx-ux*9,gy-uy*9,gx+ux*9,gy+uy*9,3,ACC);
            bold(bc,"S"+(k+1),gx+ux*20,gy+uy*20+4,11,ACC,Paint.Align.CENTER);}
        bmpFor=run.gen;bmpTheme=Theme.current();bmpRev=lap.reverse();
    }
    /** What a tap at x, y takes: NAME, a row of the open list (ROW0 + r, r 0 = the nearest), OUTSIDE (the list open: closes
     *  it), RESET (the corner: twice in 3 s), or -1. */
    private int place(float x,float y){
        if(x>=ML&&x<=MR&&y>=MT&&y<MT+48)return NAME;
        if(listing){int r=(int)((y-LIST_T)/ROW);return x<ML||x>MR||y<LIST_T||r>order().length?OUTSIDE:ROW0+r;}
        return x<R-104||y<448?-1:RESET;
    }
    private static final int NAME=0,OUTSIDE=1,RESET=2,ROW0=10;
    @Override void taps(Taps t){
        for(java.util.Map.Entry<Integer,float[]> e:Taps.boxes(new Taps.Hit(){public int at(float x,float y){int p=place(x,y);return p==OUTSIDE?-1:p;}},0,52,800,480,4).entrySet()){int k=e.getKey();
            add(t,k==NAME?"circuit.list":k==RESET?"circuit.reset":"circuit.row."+(k-ROW0),k==NAME?"circuit list":k==RESET?"reset (twice in 3 s)":k==ROW0?"nearest":"circuit "+(k-ROW0),k==NAME&&listing?"open":"",e.getValue());}}
    @Override boolean tap(float x,float y){
        int p=place(x,y);
        if(p==NAME){listing=!listing;return true;}   // the name: open / close the list
        if(listing){
            listing=false;
            if(p<ROW0)return true;   // outside the rows: just close
            int r=p-ROW0;int[] o=order();
            run.choose(r==0?-1:o[r-1],false);
            return true;
        }
        if(p!=RESET)return false;
        if(now-resetAsk<3000&&resetAsk>0){resetAsk=0;run.choose(run.chosen,true);}   // and the last fix again
        else resetAsk=now;
        return true;
    }
}
