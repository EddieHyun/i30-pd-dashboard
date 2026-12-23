package com.veloster.carplayhub;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.veloster.i18n.UiText;
import com.veloster.vehicle.DayPhase;
import com.veloster.vehicle.Win;
import java.util.Calendar;
import java.util.Locale;

/** My Apps → 화면 밝기 (from upstream d0a8ce99): 순정 설정 / 상황별 밝기 and the three levels; the state line follows
 *  BrightnessService while the page shows. */
final class BrightnessPanel implements Runnable {
    private static final String[] NAMES={"대낮","낮 · 미등 켬","야간"};
    private final Context context;
    private final TextView stock,custom,status;
    private final LinearLayout[] rows=new LinearLayout[3];
    private AlertDialog confirm;

    BrightnessPanel(Context c,LinearLayout content){
        context=c;
        LinearLayout modes=new LinearLayout(c);content.addView(modes,new LinearLayout.LayoutParams(-1,52));
        stock=mode(modes,new Runnable(){public void run(){if(BrightnessService.changed(context))BrightnessService.choose(context,false);}});
        custom=mode(modes,new Runnable(){public void run(){enable();}});
        custom.setText(UiText.t("상황별 밝기"));
        status=Look.label(c,"",16,Look.MUT,true);status.setGravity(Gravity.CENTER_VERTICAL);status.setPadding(6,0,6,0);
        content.addView(status,new LinearLayout.LayoutParams(-1,44));
        for(int i=0;i<rows.length;i++)level(content,i);
        int month=Calendar.getInstance().get(Calendar.MONTH)+1;
        content.addView(Look.note(c,UiText.t("이달의 낮")+"  "+time(DayPhase.sunrise(month))+" – "+time(DayPhase.sunset(month))+"  ("+UiText.t("서울 기준 추정")+")\n"
            +UiText.t("모든 앱 · 재시작 뒤에도 적용 · 순정 설정에서 밝기 변경 시 자동 꺼짐")));
        BrightnessService.observe(this);
        run();
    }
    private TextView mode(LinearLayout row,final Runnable action){
        TextView v=Look.button(context,"");LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);if(row.getChildCount()>0)p.leftMargin=8;row.addView(v,p);
        v.setOnClickListener(new View.OnClickListener(){public void onClick(View x){action.run();}});return v;
    }
    private void enable(){
        if(BrightnessService.pending(context))return;
        if(BrightnessService.enabled(context)){BrightnessService.restore(context);return;}   // on already: tried again
        confirm=new Win(context).setTitle(UiText.t("상황별 밝기"))
            .setMessage(UiText.t("내비 화면 전체의 밝기 · 순정 수동 밝기로 전환\n\n대낮 · 낮에 미등 켬 · 야간마다 다른 밝기\n끄면 원래 밝기 모드로 되돌림"))
            .setNegativeButton(UiText.t("취소"),null)
            .setPositiveButton(UiText.t("켜기"),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){BrightnessService.choose(context,true);}}).show();
    }
    private void level(LinearLayout content,final int index){
        LinearLayout row=rows[index]=new LinearLayout(context);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(18,0,12,0);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,60);rp.bottomMargin=8;content.addView(row,rp);
        row.addView(Look.label(context,UiText.t(NAMES[index]),18,Look.TXT,true),new LinearLayout.LayoutParams(170,-2));
        final SeekBar bar=new SeekBar(context);
        bar.setMax((BrightnessProfiles.MAX-BrightnessProfiles.MIN)/BrightnessProfiles.STEP);
        bar.setProgress((BrightnessService.value(context,index)-BrightnessProfiles.MIN)/BrightnessProfiles.STEP);
        final TextView number=Look.label(context,shown(bar),22,Look.TXT,true);number.setGravity(Gravity.CENTER);
        TextView less=Look.button(context,"−"),more=Look.button(context,"+");
        less.setContentDescription(UiText.t(NAMES[index])+" −");more.setContentDescription(UiText.t(NAMES[index])+" +");
        row.addView(less,new LinearLayout.LayoutParams(60,48));
        row.addView(bar,new LinearLayout.LayoutParams(0,-2,1));   // its own height: a fixed one lifts the Holo thumb off the line
        row.addView(more,new LinearLayout.LayoutParams(60,48));
        row.addView(number,new LinearLayout.LayoutParams(76,-2));
        less.setOnClickListener(new View.OnClickListener(){public void onClick(View v){bar.incrementProgressBy(-1);}});
        more.setOnClickListener(new View.OnClickListener(){public void onClick(View v){bar.incrementProgressBy(1);}});
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            private boolean dragging;
            public void onStartTrackingTouch(SeekBar b){dragging=true;}
            public void onProgressChanged(SeekBar b,int progress,boolean user){number.setText(shown(b));if(!dragging)BrightnessService.adjust(context,index,raw(b));}
            public void onStopTrackingTouch(SeekBar b){dragging=false;BrightnessService.adjust(context,index,raw(b));}
        });
    }
    private static int raw(SeekBar b){return BrightnessProfiles.MIN+b.getProgress()*BrightnessProfiles.STEP;}
    private static String shown(SeekBar b){return String.valueOf(raw(b)/10);}   // as the stock screens show it
    private static String time(int minute){return String.format(Locale.US,"%02d:%02d",minute/60,minute%60);}
    private static void pick(TextView v,boolean on){v.setTextColor(on?Look.ON_ACC:Look.TXT);v.setBackgroundDrawable(Look.look(on?Look.ACC:Look.S2,0,12));}

    public void run(){
        boolean pending=BrightnessService.pending(context),on=BrightnessService.enabled(context);
        pick(stock,!on&&!pending);pick(custom,on);
        stock.setText(UiText.t(pending?"순정 되돌리기 다시":"순정 설정"));
        int active=on?BrightnessService.profile:-1;
        for(int i=0;i<rows.length;i++)rows[i].setBackgroundDrawable(Look.shape(i==active?Look.S3:Look.CARD,0,12));
        String s="순정 밝기 사용 중";int color=Look.MUT;
        switch(BrightnessService.status){
            case ACTIVE:if(active>=0){color=Look.ON;s=null;}break;
            case UNAVAILABLE:color=Look.RED;s="순정 밝기 신호 없음 · 다시 누르기";break;
            case FAILED:color=Look.RED;s="적용 실패 · 순정 밝기로 되돌림";break;
            case RESTORE_FAILED:color=Look.RED;s="되돌리기 실패 · 다시 누르거나 순정 설정 → 디스플레이";break;
            case OVERRIDDEN:s="순정 설정에서 밝기 변경됨 · 상황별 밝기 꺼짐";break;
            default:
        }
        status.setTextColor(color);
        status.setText(s!=null?UiText.t(s):UiText.t("적용 중")+"  ·  "+UiText.t(NAMES[active])+"  "+BrightnessService.level/10);
    }
    void stop(){BrightnessService.unobserve(this);if(confirm!=null)confirm.dismiss();}
}
