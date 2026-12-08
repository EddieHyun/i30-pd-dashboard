package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** 세컨드 디스플레이 1·2·3페이지 (주행 · 성능 · 상태), made for the phone: the dashboard's look (the N palette remapped by the
 *  theme, its bold numbers, seven-segment digits, segmented bars, the RPM screen's 270° dial and shift dots, the race screen's
 *  G circle, MAX lines from Telemetry.Peak and DriveStats) laid out for the phone's own shape, any ratio, edge to edge: drawn
 *  in units where the short side is 480. Draws the published state only (CarEngine.state, CarEngine.stats). */
public final class PhonePage extends ClusterKit {
    public static final int DRIVE=0,PERF=1,STATUS=2,REPORT=3;   // REPORT: ReportPage (Board draws it)
    public static final String[] NAMES={"주행","성능","상태","리포트"};
    /** The car's 변속 목표 rpm (RemoteConfig), 0: the redline. */
    public static int shiftTarget;
    private static final PhonePage P=new PhonePage();
    private int kind;private float W,H;
    { themed=true; }

    /** One page into w x h pixels. */
    public static void draw(Canvas c,int kind,int w,int h,Telemetry.Sample[] s,Telemetry m,VehicleProfile prof,long now){
        if(s==null||s.length<Telemetry.LABELS.length)return;
        float k=Math.min(w,h)/480f;
        CarEngine.CarState st=CarEngine.state;long at=st!=null&&st.samples==s?st.at:now;   // the samples' ages count from the state's time
        synchronized(P){Glide.bars(s,at,now);float g=Glide.rpm(s[0],at,now);P.rpmBar=Float.isNaN(g)?Float.NaN:Telemetry.displayValue(0,g);   // needles and bars glide (~12 lines a second, 30 fps), numbers do not
            P.kind=kind;P.W=w/k;P.H=h/k;P.s=s;P.model=m;P.st=CarEngine.stats;if(prof!=null)P.prof=prof;P.now=now;
            c.save();c.scale(k,k);P.draw(c);c.restore();}
    }

    // the dashboard's N palette (PitRenderer, RaceRenderer; Theme remaps it); green and amber are the semantic ok / caution
    // colours, never remapped. PANEL2 / ACC_DIM: Theme's PANEL and ACCENT_DIM roles (the car body, its glass).
    static final int BG=PitRenderer.BG,PANEL=PitRenderer.PANEL,PANEL2=0xff142129,LINE=PitRenderer.LINE,TRACK=RaceRenderer.TRACK,TEXT=PitRenderer.WHITE,
        MUTED=PitRenderer.MUTED,ACC=PitRenderer.BLUE,ACC_DIM=0xff233b46,RED=PitRenderer.RED,OK=RaceRenderer.GREEN,AMBER=PitRenderer.AMBER;
    static final float G=8;    // the gutter between panels
    private boolean land(){return W>=H;}
    private float rpmBar;

    @Override protected void draw(Canvas c){
        fill(c,0,0,W,H,BG);
        switch(kind){case DRIVE:driveDial(c);break;case PERF:perfGauges(c);break;default:statusCar(c);break;}
    }

    // ---- 주행 ----
    /** The RPM screen's dial (shift dots, red zone, the gear inside), speed big beside it, pedals and boost. */
    private void driveDial(Canvas c){
        float side;
        if(land()){side=H;dial(c,G,G,side-G,side-G);driveSide(c,side,G,W-G,H-G);}
        else{side=W;dial(c,G,G,side-G,side-G);driveSide(c,G,side,W-G,H-G);}
    }
    private void driveSide(Canvas c,float l,float t,float r,float b){
        float h=b-t,y1=t+h*0.46f,y2=y1+h*0.27f;
        speedPanel(c,l,t,r,y1-G);
        pedals(c,l,y1,r,y2-G);
        boostPanel(c,l,y2,r,b);
    }
    // ---- 성능 ----
    /** Boost dial with MAX, the G circle with its max, 출력 and 토크 with their MAX lines. */
    private void perfGauges(Canvas c){
        if(land()){float cw=(W-4*G)/3;
            boostDial(c,G,G,G+cw,H-G);gPanel(c,2*G+cw,G,2*G+2*cw,H-G);
            float x=3*G+2*cw,m=(H-G)/2;peakPanel(c,x,G,W-G,m,Telemetry.POWER,"출력");peakPanel(c,x,m+G,W-G,H-G,Telemetry.TORQUE,"토크");}
        else{float rh=(H-4*G)/3;
            boostDial(c,G,G,W-G,G+rh);
            gPanel(c,G,2*G+rh,W-G,2*G+2*rh);
            float y=3*G+2*rh,m=(W-G)/2;peakPanel(c,G,y,m,H-G,Telemetry.POWER,"출력");peakPanel(c,m+G,y,W-G,H-G,Telemetry.TORQUE,"토크");}
    }
    // ---- 상태 ----
    /** The car from above with the tyres' pressure and temperature, the temperatures, battery, fuel, the clutches around. */
    private void statusCar(Canvas c){
        if(land()){float cw=(W-4*G)*0.3f,mw=(W-4*G)*0.4f;
            temps(c,G,G,G+cw,H-G);tpms(c,2*G+cw,G,2*G+cw+mw,H-G);misc(c,3*G+cw+mw,G,W-G,H-G);}
        else{float ch=(H-4*G)*0.4f,rest=H-4*G-ch;
            tpms(c,G,G,W-G,G+ch);float y=2*G+ch,m=(W-G)/2;
            temps(c,G,y,m,H-G);misc(c,m+G,y,W-G,H-G);}
    }
    // ---- pieces ----
    private void panel(Canvas c,float l,float t,float r,float b,String label,int warn){
        SpareCell.panel(c,p,path,this.r,l,t,r,b,col(PANEL),warn==2?danger():col(warn==1?AMBER:LINE),warn==2?3:warn==1?2:1);   // the dashboard's cell, the theme's shape
        if(label!=null)text(c,t(label),l+16,t+30,20,warn==2?danger():MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
    }
    /** The largest size template fits in w x h (the template, not the value: the size never jumps). */
    private float fit(String template,float w,float h){return Math.max(8,Math.min(h,w/Math.max(.01f,width(template,1,Typeface.DEFAULT_BOLD))));}
    private void number(Canvas c,String txt,String template,String unit,float l,float t,float r,float b,int color){
        float us=unit==null?0:Math.max(16,Math.min(26,(b-t)*0.3f)),uw=unit==null?0:width(unit,us,Typeface.DEFAULT)+8;
        float size=fit(template,r-l-uw,b-t);
        bold(c,txt,r-uw,b-size*0.1f,size,color,Paint.Align.RIGHT);
        if(unit!=null)text(c,unit,r,b-size*0.1f,us,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);
    }
    private void segbar(Canvas c,float l,float t,float r,float b,float frac,int n,int on){
        float w=(r-l)/n;frac=clamp(frac,0,1);
        for(int i=0;i<n;i++){float x=l+i*w;fill(c,x+1,t,x+w-2,b,i<frac*n-.001f?on:TRACK);}
    }
    private int warn(int sig,float v){
        if(Float.isNaN(v))return 0;
        switch(sig){
            case 2:return v>=110?2:v>=105?1:0;
            case Telemetry.OIL_ECU:return v>=130?2:v>=120?1:0;
            case Telemetry.BAT_VOLTAGE:return v<11.8f?2:v<12.3f?1:0;
            case Telemetry.CLUTCH_ODD:case Telemetry.CLUTCH_EVEN:return v>=200?2:v>=170?1:0;
            case Telemetry.TPMS_FL:case Telemetry.TPMS_FR:case Telemetry.TPMS_RL:case Telemetry.TPMS_RR:return v<28?2:v<30?1:0;
            case Telemetry.FUEL_LEVEL:return v<8?2:v<15?1:0;
            default:return 0;}
    }
    private int warnCol(int w,int normal){return w==2?(blink(now,800)?danger():TEXT):w==1?AMBER:normal;}

    /** The RPM screen's dial: 270°, ticks every 1000, the red zone, the fill turning amber then red near the shift point,
     *  12 shift dots that flash at it, the gear in the middle. */
    private void dial(Canvas c,float l,float t,float r,float b){
        panel(c,l,t,r,b,null,0);
        float cx=(l+r)/2,cy=(t+b)/2+(b-t)*0.03f,R=Math.min(r-l,b-t)*0.42f;
        float max=prof.maxRpm,red=prof.redline,rpm=v(0),tgt=shiftTarget>0?shiftTarget:red;
        float ring=R*0.86f,wid=R*0.1f;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(wid);
        this.r.set(cx-ring,cy-ring,cx+ring,cy+ring);
        p.setColor(col(TRACK));c.drawArc(this.r,135,270,false,p);
        p.setColor(col(0xff5a1a22));c.drawArc(this.r,135+270*red/max,270-270*red/max,false,p);
        float rg=Float.isNaN(rpm)?rpm:rpmBar;   // the arc glides, the number below does not
        if(!Float.isNaN(rg)){float f=clamp(rg/max,0,1);p.setColor(col(rg>=tgt?RED:rg>=tgt-1000?AMBER:ACC));c.drawArc(this.r,135,270*f,false,p);}
        p.setStyle(Paint.Style.FILL);
        for(int k=0;k<=max;k+=500){float d=-135+270*k/max;boolean major=k%1000==0;
            line(c,px(cx,R*(major?0.66f:0.71f),d),py(cy,R*(major?0.66f:0.71f),d),px(cx,R*0.77f,d),py(cy,R*0.77f,d),major?3:1.5f,k>=red?RED:MUTED);
            if(major)bold(c,String.valueOf(k/1000),px(cx,R*0.54f,d),py(cy,R*0.54f,d)+R*0.05f,R*0.13f,k>=red?RED:TEXT,Paint.Align.CENTER);}
        // shift dots: green, amber, red as the rpm nears the shift point; all flash blue over it
        float from=tgt-1500;boolean over=!Float.isNaN(rpm)&&rpm>=tgt,on=blink(now,160);
        for(int i=0;i<12;i++){float d=-60+120*(i+.5f)/12;boolean lit=!Float.isNaN(rpm)&&rpm>=from+1500*(i+1)/12f;
            int col=over?(on?ACC:ACC_DIM):lit?(i<5?OK:i<9?AMBER:RED):TRACK;dot(c,px(cx,R*1.08f,d),py(cy,R*1.08f,d),R*0.04f,col);}
        String g=gear();
        bold(c,g,cx,cy+R*0.2f,R*0.62f,manualGate(g)||g.length()==1&&Character.isDigit(g.charAt(0))?ACC:TEXT,Paint.Align.CENTER);
        text(c,fmt("%.0f",rpm),cx,cy+R*0.5f,R*0.15f,MUTED,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
        text(c,"rpm",cx,cy+R*0.66f,R*0.09f,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);
        float mx=st!=null?st.maxRpm:Float.NaN;
        if(!Float.isNaN(mx))text(c,"MAX "+Math.round(mx),cx,b-16,18,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);
    }
    private void speedPanel(Canvas c,float l,float t,float r,float b){
        panel(c,l,t,r,b,"속도",0);
        number(c,fmt("%.0f",v(7)),"888","km/h",l+16,t+40,r-16,b-8,TEXT);
    }
    private void pedals(Canvas c,float l,float t,float r,float b){
        panel(c,l,t,r,b,null,0);
        float m=(t+b)/2,x=l+16,w=r-16-x;
        float th=v(9),br=v(10);
        pedal(c,t("가속"),fmt("%.0f",th)+" %",x,w,r,t,m-4,Float.isNaN(th)?0:Glide.bar(9,th)/100,OK);
        pedal(c,t("브레이크"),fmt("%.1f",br)+" bar",x,w,r,m,b-8,Float.isNaN(br)?0:br/80,RED);
    }
    /** One pedal in t..b: the name and value on a line, the bar under it (a short panel shrinks the text, never overlaps it). */
    private void pedal(Canvas c,String name,String value,float x,float w,float r,float t,float b,float f,int color){
        float h=b-t,s=Math.max(11,Math.min(20,h*0.42f)),base=t+6+s,bt=Math.min(b-4,base+Math.max(4,h*0.1f));
        text(c,name,x,base,s,MUTED,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
        text(c,value,r-16,base,s*1.1f,TEXT,Paint.Align.RIGHT,Typeface.DEFAULT_BOLD);
        segbar(c,x,bt,x+w,b,f,30,color);
    }
    private void boostPanel(Canvas c,float l,float t,float r,float b){
        panel(c,l,t,r,b,"부스트",0);
        float v=v(Telemetry.BOOST),top=boostTop(),mx=st!=null?st.maxBoost:Float.NaN;
        if(!Float.isNaN(mx))text(c,"MAX "+fmt("%.2f",mx),r-16,t+30,18,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);
        float bh=Math.min(16,(b-t)*0.12f);
        number(c,fmt("%.2f",v),"-0.00","bar",l+16,t+40,r-16,b-bh-20,TEXT);
        float x0=l+16,x1=r-16,z=x0+(x1-x0)/(top+1);   // -1 .. top, the zero marked
        fill(c,x0,b-bh-10,x1,b-10,TRACK);
        if(!Float.isNaN(v)){float gv=Glide.bar(Telemetry.BOOST,v),x=x0+(x1-x0)*clamp((gv+1)/(top+1),0,1);fill(c,Math.min(z,x),b-bh-10,Math.max(z,x),b-10,v>0?ACC:MUTED);}
        line(c,z,b-bh-16,z,b-4,2,TEXT);
        if(!Float.isNaN(mx)){float x=x0+(x1-x0)*clamp((mx+1)/(top+1),0,1);line(c,x,b-bh-16,x,b-4,3,RED);}
    }
    /** The race screen's G circle: rings at 0.5 and 1 G, the dot, the max so far. */
    private void gPanel(Canvas c,float l,float t,float r,float b){
        panel(c,l,t,r,b,"G",0);
        float lat=v(11),lon=v(12),cx=(l+r)/2,cy=(t+b)/2+14,R=Math.min(r-l,b-t-40)*0.42f;
        ring(c,cx,cy,R,2,LINE);ring(c,cx,cy,R*0.5f,1.5f,LINE);line(c,cx-R,cy,cx+R,cy,1,LINE);line(c,cx,cy-R,cx,cy+R,1,LINE);
        float mg=st!=null?st.maxG:Float.NaN;
        if(!Float.isNaN(mg))ring(c,cx,cy,R*clamp(mg,0,1.2f)/1.2f*1.2f,2,AMBER);
        if(!Float.isNaN(lat)&&!Float.isNaN(lon))dot(c,cx+R*clamp(lat,-1.2f,1.2f)/1.2f*1.2f,cy-R*clamp(lon,-1.2f,1.2f)/1.2f*1.2f,R*0.08f,RED);
        float g=Float.isNaN(lat)||Float.isNaN(lon)?Float.NaN:(float)Math.hypot(lat,lon);
        bold(c,fmt("%.2f",g),r-16,t+34,26,TEXT,Paint.Align.RIGHT);
        if(!Float.isNaN(mg))text(c,"MAX "+fmt("%.2f",mg),r-16,b-14,18,AMBER,Paint.Align.RIGHT,Typeface.DEFAULT);
        text(c,t("횡")+" "+fmt("%+.2f",lat)+"   "+t("종")+" "+fmt("%+.2f",lon),l+16,b-14,18,MUTED,Paint.Align.LEFT,Typeface.DEFAULT);
    }
    /** A 240° boost dial, -1 .. the scale's top, the zero and the MAX marked. */
    private void boostDial(Canvas c,float l,float t,float r,float b){
        panel(c,l,t,r,b,"부스트",0);
        float v=v(Telemetry.BOOST),top=boostTop(),mx=st!=null?st.maxBoost:Float.NaN;
        float cx=(l+r)/2,cy=(t+b)/2+(b-t)*0.08f,R=Math.min((r-l)*0.42f,(b-t-40)*0.45f),span=top+1;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(R*0.12f);this.r.set(cx-R,cy-R,cx+R,cy+R);
        p.setColor(col(TRACK));c.drawArc(this.r,150,240,false,p);
        if(!Float.isNaN(v)){float z=150+240*(1/span),a=150+240*clamp((Glide.bar(Telemetry.BOOST,v)+1)/span,0,1);p.setColor(col(v>0?ACC:MUTED));c.drawArc(this.r,Math.min(z,a),Math.abs(a-z),false,p);}
        p.setStyle(Paint.Style.FILL);
        for(float k=-1;k<=top+.001f;k+=0.5f){float d=-120+240*(k+1)/span;boolean whole=Math.abs(k-Math.round(k))<.01f;
            line(c,px(cx,R*0.72f,d),py(cy,R*0.72f,d),px(cx,R*0.82f,d),py(cy,R*0.82f,d),whole?3:1.5f,MUTED);
            if(whole)text(c,String.valueOf(Math.round(k)),px(cx,R*0.58f,d),py(cy,R*0.58f,d)+R*0.05f,R*0.13f,TEXT,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);}
        if(!Float.isNaN(mx)){float d=-120+240*clamp((mx+1)/span,0,1);line(c,px(cx,R*0.86f,d),py(cy,R*0.86f,d),px(cx,R*1.14f,d),py(cy,R*1.14f,d),4,RED);
            text(c,"MAX "+fmt("%.2f",mx),r-16,t+30,18,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);}
        bold(c,fmt("%.2f",v),cx,cy+R*0.18f,R*0.30f,TEXT,Paint.Align.CENTER);
        text(c,"bar",cx,cy+R*0.42f,R*0.14f,MUTED,Paint.Align.CENTER,Typeface.DEFAULT);
    }
    /** 출력 / 토크: the value now, big, and its MAX line (Telemetry.Peak: "MAX 207 PS @5820"). */
    private void peakPanel(Canvas c,float l,float t,float r,float b,int sig,String label){
        panel(c,l,t,r,b,label,0);
        String ln=PowerBand.learning(prof.redline);if(ln!=null)text(c,ln,r-16,t+30,18,MUTED,Paint.Align.RIGHT,Typeface.DEFAULT);   // under 100 %: how far the car's curve is (the dashboard's 출력·토크 screen too)
        String mx=Telemetry.peak(sig).text(true,true);
        String ml=mx!=null?mx:"MAX —";float ms=Math.min(Math.min(24,(b-t)*0.12f),(r-l-32)/Math.max(.01f,width(ml,1,Typeface.DEFAULT_BOLD)));
        number(c,fmt("%.0f",v(sig)),"888",Telemetry.UNITS[sig],l+16,t+40,r-16,b-ms-22,TEXT);
        text(c,ml,r-16,b-14,ms,ACC,Paint.Align.RIGHT,Typeface.DEFAULT_BOLD);
    }
    private void temps(Canvas c,float l,float t,float r,float b){
        int[] sig={2,Telemetry.OIL_ECU,Telemetry.INTAKE,Telemetry.AMBIENT};String[] lab={"냉각수","유온","흡기","외기"};
        float rh=(b-t-3*G)/4;
        for(int i=0;i<4;i++){float y=t+i*(rh+G);float v=v(sig[i]);int w=warn(sig[i],v);
            panel(c,l,y,r,y+rh,lab[i],w);number(c,fmt("%.0f",v),"-88","°C",l+16,y+36,r-16,y+rh-8,warnCol(w,TEXT));}
    }
    private void misc(Canvas c,float l,float t,float r,float b){
        float rh=(b-t-3*G)/4;
        float bv=v(Telemetry.BAT_VOLTAGE);int bw=warn(Telemetry.BAT_VOLTAGE,bv);
        panel(c,l,t,r,t+rh,"배터리",bw);number(c,fmt("%.1f",bv),"88.8","V",l+16,t+36,r-16,t+rh-8,warnCol(bw,TEXT));
        float y=t+rh+G,fl=v(Telemetry.FUEL_LEVEL);int fw=warn(Telemetry.FUEL_LEVEL,fl);
        panel(c,l,y,r,y+rh,"연료",fw);number(c,fmt("%.0f",fl),"888","%",l+16,y+36,r-16,y+rh-8,warnCol(fw,TEXT));
        y+=rh+G;panel(c,l,y,r,y+rh,"주행 가능 · 평균",0);
        number(c,fmt("%.0f",v(Telemetry.RANGE))+" km · "+fmt("%.1f",v(Telemetry.AVG_FUEL)),"888 km · 88.8","km/L",l+16,y+36,r-16,y+rh-8,TEXT);
        y+=rh+G;float co=v(Telemetry.CLUTCH_ODD),ce=v(Telemetry.CLUTCH_EVEN);int cw=Math.max(warn(Telemetry.CLUTCH_ODD,co),warn(Telemetry.CLUTCH_EVEN,ce));
        panel(c,l,y,r,b,"DCT 클러치 홀 · 짝",cw);number(c,fmt("%.0f",co)+" · "+fmt("%.0f",ce),"888 · 888","°C",l+16,y+36,r-16,b-8,warnCol(cw,TEXT));
    }
    /** The car from above, a tyre at each corner with its pressure (and temperature when the car sends it). */
    private void tpms(Canvas c,float l,float t,float r,float b){
        int[] ps={Telemetry.TPMS_FL,Telemetry.TPMS_FR,Telemetry.TPMS_RL,Telemetry.TPMS_RR},ts={Telemetry.TIRE_TEMP_FL,Telemetry.TIRE_TEMP_FR,Telemetry.TIRE_TEMP_RL,Telemetry.TIRE_TEMP_RR};
        int worst=0;for(int i:ps)worst=Math.max(worst,warn(i,v(i)));
        panel(c,l,t,r,b,t("타이어")+" · "+Telemetry.UNITS[Telemetry.TPMS_FL],worst);   // the name alone: "타이어 · psi" is no key
        float cx=(l+r)/2,cy=(t+b)/2+12,ch=Math.min(b-t-80,(r-l)*0.9f),cw=ch*0.42f;
        round(c,cx-cw/2,cy-ch/2,cx+cw/2,cy+ch/2,cw*0.3f,PANEL2);outline(c,cx-cw/2,cy-ch/2,cx+cw/2,cy+ch/2,cw*0.3f,2,LINE);
        round(c,cx-cw*0.36f,cy-ch*0.24f,cx+cw*0.36f,cy-ch*0.06f,8,ACC_DIM);   // windscreen
        round(c,cx-cw*0.36f,cy+ch*0.22f,cx+cw*0.36f,cy+ch*0.34f,8,ACC_DIM);   // rear glass
        float vs=Math.min(64,Math.min((r-l)/2-cw/2-60,ch*0.2f)*0.9f);
        for(int i=0;i<4;i++){boolean right=i%2==1,rear=i>=2;float ty=cy+(rear?ch*0.28f:-ch*0.28f),tx=cx+(right?1:-1)*cw/2;
            float v=v(ps[i]);int w=warn(ps[i],v);
            round(c,tx-10,ty-ch*0.1f,tx+10,ty+ch*0.1f,6,w>0?warnCol(w,TEXT):MUTED);
            float x=right?tx+28:tx-28;Paint.Align al=right?Paint.Align.LEFT:Paint.Align.RIGHT;
            bold(c,fmt("%.0f",v),x,ty+vs*0.3f,vs,warnCol(w,TEXT),al);
            float tt=v(ts[i]);if(!Float.isNaN(tt))text(c,fmt("%.0f",tt)+" °C",x,ty+vs*0.3f+vs*0.55f,vs*0.38f,MUTED,al,Typeface.DEFAULT);}
    }

}
