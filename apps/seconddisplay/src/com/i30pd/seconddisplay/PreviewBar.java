package com.i30pd.seconddisplay;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.veloster.vehicle.PhoneText;
import java.util.Locale;

/** 미리듣기 (owner 12-23): 직접 (the pedal, brake and gears by hand), 시연 주행 (a synthesizer's own page's demo; 폰 엔진음 only) and
 *  내 차 주행; the lit one plays, again: it stops. Beside them rpm, gear and pedal while one plays. Under 폰 엔진음's rows, always in
 *  view, so that the engines can be changed while it plays; a row on the car's 소리 page. Nothing starts by itself (SoundSheet.demo). */
final class PreviewBar extends LinearLayout {
    private final SoundSheet src;private final Sheet look;private final TextView read;private final LinearLayout btns;private final boolean lap;
    private int shown=-1;
    PreviewBar(MainActivity a,SoundSheet src,boolean bar){super(a);this.src=src;lap=bar;look=new Sheet(a,null);setOrientation(VERTICAL);
        if(bar){setBackgroundColor(Sheet.col(0xff090b0c));setPadding(look.px(12),look.px(9),look.px(12),look.px(12));}
        else{LayoutParams l=new LayoutParams(-1,-2);l.bottomMargin=look.px(6);setLayoutParams(l);}
        read=look.label("",14,Sheet.MUTED,true);read.setSingleLine(true);read.setPadding(look.px(2),0,0,look.px(6));addView(read);
        btns=new LinearLayout(a);btns.setOrientation(HORIZONTAL);addView(btns,new LayoutParams(-1,look.px(44)));sync();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();post(tick);}
    @Override protected void onDetachedFromWindow(){removeCallbacks(tick);super.onDetachedFromWindow();}
    private final Runnable tick=new Runnable(){public void run(){sync();postDelayed(this,150);}};
    private static String tr(String s){return PhoneText.tr(s);}
    private void sync(){
        int m=src.demoing();double[] n=src.now;boolean brake=n[2]>.05;
        String s=m==0?tr("미리듣기"):(n[3]<1?"N":tr("기어")+" "+(int)n[3])+" · "+String.format(Locale.US,"%,d",Math.round(n[0]/10)*10)+" rpm · "+tr(brake?"브레이크":"액셀")+" "+Math.round(n[brake?2:1]*100)+" %";
        if(!s.contentEquals(read.getText())){read.setText(s);read.setTextColor(Sheet.col(m==0?Sheet.MUTED:Sheet.WHITE));}
        if(m==shown)return;shown=m;btns.removeAllViews();
        button("직접",0,m);if(lap)button("시연 주행",SoundSheet.LAP,m);button("내 차 주행",SoundSheet.CAR,m);
    }
    private void button(String t,final int k,int m){boolean on=k!=0&&k==m;
        TextView b=look.label(on?"■ "+tr(t):t,14,on?Sheet.DARK_INK:Sheet.WHITE,true);b.setGravity(Gravity.CENTER);b.setSingleLine(true);
        b.setBackgroundDrawable(Sheet.press(look.new Box(Sheet.col(on?Sheet.BLUE:Sheet.PANEL),on?Sheet.col(Sheet.BLUE):0,false,false),look.new Box(Sheet.col(Sheet.PANEL_ON),Sheet.col(Sheet.BLUE),false,false)));
        b.setOnClickListener(new OnClickListener(){public void onClick(View v){if(k==0)src.preview();else src.demo(k);sync();}});
        LayoutParams l=new LayoutParams(0,-1,1);if(btns.getChildCount()>0)l.leftMargin=look.px(6);btns.addView(b,l);}
}
