package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Calendar;
import java.util.Locale;

/** 80s digital dash: teal VFD glass with ghost segments, stepped speed bar, rising tach, TURBO lamp, gear in amber. */
final class VfdCluster extends ClusterKit {
    { b=info=true; }   // B (Look, owner 12-19)
    private static final int ON=0xff4ff3d3,GHOST=0xff0b211d,AMB=0xffffb23e,AMB_GHOST=0xff261b09,RED=0xffff4b3a,DIM=0xff2a8a78,BOX=0xff163a33;
    { tintKey=ON;keep=new int[]{AMB,AMB_GHOST,RED,0xff2a0d0a,0xffb03a2c,0xff1a0e00}; }   // other themes: the teal becomes the accent, amber and red stay

    @Override protected void draw(Canvas c){
        float v=v(7),rpm=v(0),boost=v(Telemetry.BOOST),top=boostTop();
        still(c,key(key(1,prof.redline),top));   // speed_draw 12-20: glass, scales, labels, boxes and every unlit segment once; a frame lights what is on over them
        // stepped speed bar 0..240 km/h
        int n=60,lit=Float.isNaN(v)?0:Math.round(v/240*n);
        p.setStyle(Paint.Style.FILL);
        for(int i=0;i<lit&&i<n;i++){p.setColor(col(i>=50?AMB:ON));c.drawPath(bar(i),p);}
        // big speed
        String sp=Float.isNaN(v)?"---":String.valueOf(Math.round(v));while(sp.length()<3)sp=" "+sp;
        seg7(c,sp,300,184,118,ON,0,false);
        // warning words, lit only while on
        boolean[] on={v(Telemetry.DOOR_DRIVER)>0||v(Telemetry.DOOR_PASSENGER)>0,v(Telemetry.PARK_BRAKE)>0,v(10)>35,shiftNow(),v(Telemetry.MIL)>0};
        for(int i=0;i<WARN.length;i++)if(on[i])mono(c,WARN[i],64+i*60,346,15,AMB,Paint.Align.CENTER);
        // rising tach 0..8000
        for(int i=0;i<40;i++){
            float r=(i+1)*200,x=336+i*11,h=14+i*3.4f;if(Float.isNaN(rpm)||rpm<r-100)break;
            fill(c,x,318-h,x+8,318,r>prof.redline?RED:r>prof.redline-1000?AMB:ON);
        }
        {float f=ColdRpm.at(8000);if(!Float.isNaN(f)){int i=Math.max(0,Math.round(f*40)-1);float x=336+i*11-1.5f;ColdRpm.mark(c,x-1.5f,318-(14+i*3.4f)-6,x+1.5f,321);}}   // 냉간 한계: left of the bar it lights at
        seg7(c,Float.isNaN(rpm)?"----":Fmt.f("%4d",RpmText.step(rpm)),520,198,30,ON,0,false);
        // bottom boxes
        float range=v(Telemetry.RANGE),cool=v(2);
        hbar(c,34,Float.isNaN(range)?0:range/600,3,-1);
        seg7(c,fmt("%.0f",range).replace("—","---"),154,426,24,ON,GHOST,false);
        hbar(c,182,Float.isNaN(cool)?0:(cool-40)/80,-1,13);
        seg7(c,fmt("%.0f",cool).replace("—","--"),302,426,24,ON,GHOST,false);
        String g=gear();boolean m=manualGate(g);if(m)g=g.substring(1);   // manual gate: the digit in segments, a small M beside it
        if(g.length()==0||"—".equals(g))g="-";   // seg7 lights the middle bar for a missing gear (upstream 978f22ef)
        boolean one=g.length()==1&&"0123456789PRND-".indexOf(g.charAt(0))>=0;   // P R N D in segments too, not a letter over the glass
        if(one)seg7(c,g,392,386,64,AMB,0,false);
        if(m)mono(c,"M",398,386,18,AMB,Paint.Align.LEFT);
        else if(!one)bold(c,g,368,446,40,AMB,Paint.Align.CENTER);
        // boost bar: -0.2 .. top (owner 12-16), zero tick, vacuum segments dim, TURBO lamp past 0.4 bar
        float span=top-BoostCluster.LO,bf=Float.isNaN(boost)?0:(boost-BoostCluster.LO)/span;
        for(int i=0,litB=Math.round(bf*20);i<20&&i<litB;i++){float val=BoostCluster.LO+(i+.5f)*span/20;fill(c,434+i*7.5f,388,439.5f+i*7.5f,406,val>top*0.8f?AMB:val<0?DIM:ON);}
        boolean turbo=!Float.isNaN(boost)&&boost>0.4f;
        if(turbo){round(c,434,430,504,452,4,AMB);text(c,"TURBO",469,447,15,0xff1a0e00,Paint.Align.CENTER,android.graphics.Typeface.DEFAULT_BOLD);}
        String bs=Float.isNaN(boost)?"---":Fmt.f("%.1f",boost);   // the minus of the rounded number: -0.04 bar reads " 0.0", not "-0.0"
        seg7(c,bs.charAt(0)=='-'?bs:" "+bs,584,428,24,ON,GHOST,false);
        float odo=v(Telemetry.ODOMETER);
        seg7(c,fmt("%.0f",odo).replace("—","------"),764,388,22,ON,GHOST,false);
        seg7(c,st==null?"---.-":Fmt.f("%.1f",trip()),764,420,22,ON,GHOST,false);
        Calendar k=wallClock();
        seg7(c,Fmt.f("%02d:%02d",k.get(Calendar.HOUR_OF_DAY),k.get(Calendar.MINUTE)),764,364,14,AMB,0,false);   // the clock in the box's title row: under TRIP it crowded the bottom edge
    }
    private static final String[] WARN={"DOOR","PARK","BRAKE","SHIFT","ENGINE"};   // ENGINE = the MIL (engine warning lamp), lit amber like the others
    /** Everything that is the same every frame: the unlit (ghost) steps, cells, words and fixed-width digits too, so a frame
     *  draws only what is lit over them. Key: the redline and the boost scale (with the theme, ClusterKit.still). */
    @Override protected void stillPart(Canvas c){
        float top=boostTop();
        fill(c,0,52,800,480,0xff030405);
        round(c,10,58,790,474,12,0xff010302);outline(c,10,58,790,474,12,1.5f,0xff18302b);
        p.setStyle(Paint.Style.FILL);for(int i=0;i<60;i++){p.setColor(col(i>=50?AMB_GHOST:GHOST));c.drawPath(bar(i),p);}
        for(int k=0;k<=240;k+=20)mono(c,String.valueOf(k),44+k/240f*60*12,152,13,DIM,Paint.Align.CENTER);
        seg7(c,"   ",300,184,118,0,GHOST,false);
        mono(c,"KM/H",300,322,16,DIM,Paint.Align.RIGHT);
        for(int i=0;i<WARN.length;i++)mono(c,WARN[i],64+i*60,346,15,AMB_GHOST,Paint.Align.CENTER);   // ENGINE ends by 331, left of the tach (336): the phone's 세로 cuts the tach from 334 (its "NE" came along, 12-16)
        for(int i=0;i<40;i++){float r=(i+1)*200,x=336+i*11,h=14+i*3.4f;fill(c,x,318-h,x+8,318,r>prof.redline?0xff2a0d0a:GHOST);}
        for(int k=1;k<=8;k++)mono(c,String.valueOf(k),336+(k*5-1)*11+4,336,14,k*1000>prof.redline?0xffb03a2c:DIM,Paint.Align.CENTER);
        mono(c,"RPM",340,190,14,DIM,Paint.Align.LEFT);   // above the low end of the tach, clear of the tall bars
        seg7(c,"    ",520,198,30,0,GHOST,false);
        mono(c,"x1000",776,334+18,12,DIM,Paint.Align.RIGHT);
        box(c,24,140,"FUEL");box(c,172,140,"TEMP");box(c,320,96,"GEAR");box(c,424,170,"BOOST");box(c,602,174,"ODO . TRIP");
        hbarGhost(c,34);mono(c,"E",34,422,12,DIM,Paint.Align.LEFT);mono(c,"F",150,422,12,DIM,Paint.Align.RIGHT);mono(c,"km",38,448,12,DIM,Paint.Align.LEFT);
        hbarGhost(c,182);mono(c,"C",182,422,12,DIM,Paint.Align.LEFT);mono(c,"H",298,422,12,DIM,Paint.Align.RIGHT);mono(c,"°C",186,448,12,DIM,Paint.Align.LEFT);
        seg7(c," ",392,386,64,0,AMB_GHOST,false);
        float span=top-BoostCluster.LO,z=434-BoostCluster.LO/span*150;
        for(int i=0;i<20;i++)fill(c,434+i*7.5f,388,439.5f+i*7.5f,406,GHOST);
        fill(c,z-1,384,z,410,DIM);mono(c,"0",z,422,12,DIM,Paint.Align.CENTER);mono(c,Fmt.f("%.1f",top),584,422,12,DIM,Paint.Align.RIGHT);
        outline(c,434,430,504,452,4,1,AMB_GHOST);text(c,"TURBO",469,447,15,AMB_GHOST,Paint.Align.CENTER,android.graphics.Typeface.DEFAULT_BOLD);
        mono(c,"ODO",612,404,12,DIM,Paint.Align.LEFT);mono(c,"TRIP",612,436,12,DIM,Paint.Align.LEFT);
        seg7(c,"  :  ",764,364,14,0,AMB_GHOST,false);
    }
    /** The speed bar's step i, made once (speed_draw 12-20: was rebuilt and hashed every frame, 60 a frame). */
    private final android.graphics.Path[] BARS=new android.graphics.Path[60];
    private android.graphics.Path bar(int i){
        android.graphics.Path q=BARS[i];if(q!=null)return q;
        float x=44+i*12,h=16+i*0.62f,y=134-h;q=new android.graphics.Path();
        q.moveTo(x+3,y);q.lineTo(x+12,y);q.lineTo(x+9,134);q.lineTo(x,134);q.close();return BARS[i]=q;
    }
    /** This drive's distance: the one TripSummary.driveKm (owner 12-18 all_dup 2A), not a sum of its own. */
    private float trip(){return Example.on()?Example.TRIP_KM:TripSummary.driveKm;}
    private void box(Canvas c,float x,float w,String label){outline(c,x,358,x+w,462,6,1,BOX);mono(c,label,x+10,376,13,DIM,Paint.Align.LEFT);}
    /** 16-cell bar, the lit cells (the unlit ones are in the still); cells below lowWarn or from highWarn up turn amber / red. */
    private void hbar(Canvas c,float x,float frac,int lowWarn,int highWarn){
        int litN=Math.round(clamp(frac,0,1)*16);
        for(int i=0;i<litN;i++){int col=i<lowWarn?AMB:highWarn>=0&&i>=highWarn?RED:ON;fill(c,x+i*7.5f,388,x+5.5f+i*7.5f,406,col);}
    }
    private void hbarGhost(Canvas c,float x){for(int i=0;i<16;i++)fill(c,x+i*7.5f,388,x+5.5f+i*7.5f,406,GHOST);}
}
