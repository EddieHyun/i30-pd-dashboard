package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Locale;

/** Draws six or twelve cards below the shared navigation. */
public final class GaugeRenderer {
    /** Every colour as before B (Look.info, owner 12-19 item 356): B's shapes, the old colours. */
    private static int T(int c){return Look.info(c);}
    private static int D(){return Theme.current().danger;}
    private final Paint p=new Paint(3);private final RectF rr=new RectF();   // reused each frame (ENGINE_UI_RULES 3-4)
    private static final int BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff8299a4,LINE=0xff293943;
    private void text(Canvas c,String s,float x,float y,float size,int color){p.setStyle(Paint.Style.FILL);p.setColor(T(color));p.setTypeface(Typeface.DEFAULT);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);NumText.draw(c,s,x,y,p);}
    /** Centered numeric readout with a fixed digit cell, so a narrow 1 does not make the whole value jitter as it changes. */
    private final RaceRenderer.Digits digitW=new RaceRenderer.Digits();
    private void number(Canvas c,String s,float cx,float y,float size,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(T(color));p.setTextAlign(Paint.Align.LEFT);
        float[] d=digitW.of(p,size,ThemeShapes.num(size,Typeface.DEFAULT));float dw=d[10];   // ~84 measureText a frame on 12 gauges before the cache
        float total=0;for(int k=0;k<s.length();k++){char ch=s.charAt(k);total+=ch>='0'&&ch<='9'?dw:NumText.advance(p,ch);}
        float x=cx-total/2;
        for(int k=0;k<s.length();k++){char ch=s.charAt(k);String g=NumText.str(ch);
            if(ch>='0'&&ch<='9'){c.drawText(g,x+(dw-d[ch-'0'])/2,y,p);x+=dw;}else{float gw=NumText.advance(p,ch);c.drawText(g,x,y,p);x+=gw;}}
        p.setTextAlign(Paint.Align.CENTER);
    }
    private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){p.setColor(T(color));p.setStrokeWidth(width);c.drawLine(x,y,xx,yy,p);}
    static float min(int i,String u){return i==Telemetry.GRADE||i==Telemetry.BAT_CURRENT?-max(i,u):i==Telemetry.BAT_TEMP?-20:"G".equals(u)?-2:i==Telemetry.CAT_TEMP?0:"°C".equals(u)?-40:i==Telemetry.STEERING?-540:i==Telemetry.SPARK?-20:i==Telemetry.STEER_TORQUE?-5:i==Telemetry.YAW?-50:i==Telemetry.SHIFT_HINT?-7:0;}
    static float max(int i,String u){
        if(i>=Telemetry.TCS&&i<=Telemetry.ABS)return 1;
        if(i==Telemetry.ELSD)return 6553.5f;if(i==Telemetry.GRADE)return Telemetry.gradeUnit==1?Tiles.GRADE_SPAN_DEG:Tiles.GRADE_SPAN;
        if(i==Telemetry.BAT_VOLTAGE)return 18;if(i==Telemetry.BAT_CURRENT)return Tiles.BAT_SPAN;if(i==Telemetry.BAT_TEMP)return 60;if(i==Telemetry.STEERING_SPEED)return 1020;
        if("psi".equals(u))return 60;
        if("rpm".equals(u))return 8000;if("km/h".equals(u))return 300;if("%".equals(u))return 100;
        if(i==Telemetry.CLUTCH_ODD||i==Telemetry.CLUTCH_EVEN)return 250;if(i==Telemetry.CAT_TEMP)return 1000;if("°C".equals(u))return 160;if("G".equals(u))return 2;if("PS".equals(u)||"hp".equals(u))return 350;
        if(i==Telemetry.TORQUE)return Telemetry.displayValue(i,500);if(i!=Telemetry.STEER_TORQUE&&("Nm".equals(u)||"N·m".equals(u)))return 500;if("kPa".equals(u))return 250;
        if("bar".equals(u))return i==10?100:2.5f;if(i==Telemetry.STEERING)return 540;
        if(i==Telemetry.RANGE)return 800;if(i==Telemetry.SPARK)return 50;if(i==Telemetry.STEER_TORQUE)return 5;if(i==Telemetry.BRAKE_SWITCH||i>=Telemetry.DOOR_DRIVER)return i==Telemetry.WIPER?2:1;if("L/h".equals(u))return 40;if("km/L".equals(u))return 30;
        if(i==Telemetry.DPF_SINCE_KM||i==Telemetry.DPF_AVG_KM)return 1000;if(i==Telemetry.YAW)return 50;if(i==Telemetry.SHIFT_HINT)return 7;if(i==Telemetry.ODOMETER)return 999999;
        return i==8?7:100;   // gear: the 7DCT has 7 forward gears
    }
    private static String axis(float value){return Fmt.f(value==(int)value?"%.0f":"%.1f",value);}
    public void draw(Canvas c,Telemetry data,long now,GaugeLayout layout){
        int save=c.save();c.clipRect(0,52,800,480);p.setColor(T(0xff070b0e));c.drawRect(0,52,800,480,p);
        text(c,UiText.t("게이지를 길게 눌러 항목 · 모양 · 위치 편집"),300,78,13,MUTED);
        p.setColor(T(0xff233b46));rr.set(650,GRID_T,788,GRID_B);c.drawRoundRect(rr,(GRID_B-GRID_T)/2,(GRID_B-GRID_T)/2,p);   // B: a pill   // 40 tall (M8)
        text(c,layout.dense()?UiText.t("3 × 2 보기"):UiText.t("4 × 3 보기"),719,79,15,BLUE);
        CarEngine.CarState st=CarEngine.fresh(now)?CarEngine.state:null;Telemetry.Sample[] samples=st!=null?st.samples.clone():data.snapshot(now);Glide.rpm(samples,st!=null?st.at:now,now);   // the tick's snapshot (a copy: Glide changes the rpm)
        for(int slot=0;slot<layout.count();slot++){
            float t=layout.top(slot),cx=layout.left(slot)+layout.width()/2;
            // Scale the same card design uniformly; dense cards remain centered in their wider cell.
            int cardSave=c.save();float scale=layout.height()/CARD_H;
            c.translate(cx-126*scale,t);c.scale(scale,scale);
            card(c,layout.signal(slot),layout.style(slot),samples[layout.signal(slot)]);
            c.restoreToCount(cardSave);
        }
        c.restoreToCount(save);
    }
    /** One card at the origin, CARD_W x CARD_H: the page above places and scales it, and so does the phone's 게이지 page
     *  (PhoneCards: its own grid of the same card). */
    static final float CARD_W=252,CARD_H=190;
    /** The 보기 (grid) button's top and bottom, 40 tall: VehicleDash taps it. */
    public static final float GRID_T=53,GRID_B=93;
    void card(Canvas c,int i,int style,Telemetry.Sample s){
        {
            String u=Telemetry.UNITS[i];float l=0,t=0,cx=126;
            p.setStyle(Paint.Style.FILL);p.setColor(T(0xff101920));rr.set(l,t,l+252,t+190);c.drawRoundRect(rr,Look.R_CARD,Look.R_CARD,p);   // B: a face, no frame
            text(c,UiText.t(Telemetry.name(i)),cx,t+25,17,BLUE);
            boolean ok=s.valid&&!Float.isNaN(s.value)&&!Float.isInfinite(s.value);
            float displayed=Telemetry.displayValue(i,s.value);
            String named=ok?Telemetry.label(i,s.value):null;
            String value=ok?(named!=null?named:i==Telemetry.GRADE||i==Telemetry.BAT_SOC||i==Telemetry.BAT_CURRENT||i==Telemetry.BAT_TEMP?Tiles.text(i,displayed):Telemetry.format("rpm".equals(u)||"km/h".equals(u)||"km".equals(u)?"%.0f":"G".equals(u)?"%+.2f":i==Telemetry.STEERING?"%+.1f":"%.1f",i==0?RpmText.step(displayed):displayed)):"—";
            float lo=min(i,u),hi=max(i,u),f=ok?Math.max(0,Math.min(1,(Glide.bar(i,displayed)-lo)/(hi-lo))):0;   // the needle / bar glides (PitRenderer.draw ran Glide.bars), the number does not
            if(style==0){
                float cy=t+107,r=63;
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Look.GAUGE);p.setColor(T(LINE));RectF arc=rr;arc.set(cx-r,cy-r,cx+r,cy+r);c.drawArc(arc,150,240,false,p);
                if(ok){p.setColor(T(BLUE));DialArt.sweep(c,cx,cy,r,150,240*f,Look.GAUGE,p);}   // lines (from upstream 760eed8f)
                if(i==0)ColdRpm.arc(c,arc,150,240,hi,hi,5,2);   // 냉간 한계 (the rpm card)
                for(int tick=0;tick<=8;tick++){double a=Math.toRadians(150+30*tick);line(c,cx+(float)Math.cos(a)*54,cy+(float)Math.sin(a)*54,cx+(float)Math.cos(a)*60,cy+(float)Math.sin(a)*60,MUTED,1);}
                if(ok){double a=Math.toRadians(150+240*f);line(c,cx,cy,cx+(float)Math.cos(a)*48,cy+(float)Math.sin(a)*48,WHITE,2);p.setStyle(Paint.Style.FILL);p.setColor(T(BLUE));c.drawCircle(cx,cy,4,p);}
                text(c,axis(lo),cx-69,t+155,10,MUTED);text(c,axis(hi),cx+69,t+155,10,MUTED);
                Telemetry.Peak pk=Telemetry.peak(i);String mx=pk==null?null:pk.text(true,true);   // power / torque: the unit line carries this drive's peak, unit included
                number(c,value,cx,t+163,29,WHITE);if(mx!=null)text(c,mx,cx,t+181,11,MUTED);else text(c,u,cx,t+181,12,MUTED);
            }else{
                number(c,value,cx,t+103,48,WHITE);text(c,u,cx,t+129,17,MUTED);
                Telemetry.Peak pk=Telemetry.peak(i);String mx=pk==null?null:pk.text(false,true);   // power / torque: this drive's peak under the name
                if(mx!=null)text(c,mx,cx,t+45,12,MUTED);
                if(style==1){p.setColor(T(LINE));c.drawRect(l+20,t+147,l+232,t+159,p);if(ok){p.setColor(T(BLUE));c.drawRect(l+20,t+147,l+20+212*f,t+159,p);}if(i==0)ColdRpm.hbar(c,l+20,t+147,l+232,t+159,hi,3);text(c,axis(lo),l+25,t+178,11,MUTED);text(c,axis(hi),l+226,t+178,11,MUTED);}
            }
        }
    }
}
