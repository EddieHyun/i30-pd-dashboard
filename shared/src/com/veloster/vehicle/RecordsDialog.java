package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.app.Activity;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

/** 기록실: the kept records (Records) as a list — the three acceleration runs, 100-0 braking, 201 m, 400 m, 다운시프트 맞춤, then each circuit that has a lap.
 *  B (owner 12-20 remnants 5): Win's body face, a heading per section and a face per row (rank · value · date) in Look's inks. */
public final class RecordsDialog {
    private RecordsDialog() {}

    public static void show(final Activity a){
        float dp=a.getResources().getDisplayMetrics().density;
        LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(6*dp);list.setPadding(pad,0,pad,pad);
        for(int i=0;i<DriveStats.RUNS.length;i++)
            section(list,String.format(Locale.US,"%.0f-%.0f km/h",DriveStats.RUNS[i][0],DriveStats.RUNS[i][1]),Records.entries(Records.runKey(i)),false);
        section(list,"100-0 km/h",Records.entries(Records.BRAKE),"%.1f m");
        section(list,"100-0 km/h ("+UiText.t("시간")+")",Records.entries(Records.BRAKE_TIME),"%.2f s");
        section(list,"201 m",Records.entries(Records.EIGHTH),"%.2f s");
        section(list,"400 m",Records.entries(Records.QUARTER),"%.2f s");
        {ShiftCoach co=CarEngine.stats.coach;   // C3: this drive, then the kept drives (average |REV|)
         head(list,UiText.t("다운시프트 맞춤"));
         if(co.downs>0)row(list,"",String.format(Locale.US,"%d/%d · %d%%",co.downsMatched,co.downs,Math.round(100f*co.downsMatched/co.downs)),
             UiText.t("이번 주행")+" · "+UiText.t("평균")+String.format(Locale.US," ±%.0f rpm",co.downAvg()));
         String[] e=Records.entries(Records.DOWN);if(e.length==0&&co.downs==0)row(list,"","—","");
         for(int i=0;i<e.length;i++)row(list,(i+1)+".",String.format(Locale.US,"±%.0f rpm",Records.value(e[i])),Records.date(e[i]));}
        for(int i=0;i<Circuits.count();i++){
            String[] laps=Records.entries(Records.lapKey(Circuits.name(i)));
            if(laps.length>0)section(list,UiText.t(Circuits.name(i)),laps,true);
        }
        ScrollView scroll=new ScrollView(a);scroll.addView(list);
        new Win(a).setTitle(UiText.t("기록실")).setView(scroll)
            .setPositiveButton(UiText.t("닫기"),null)
            .setNeutralButton(UiText.t("기록 지우기"),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                new Win(a).setMessage(UiText.t("저장된 기록을 모두 지울까요?"))
                    .setPositiveButton(UiText.t("지우기"),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d2,int w2){Records.clear();CircuitTrack.NOW.forget();}})
                    .setNegativeButton(UiText.t("취소"),null).show();
            }}).show();
    }
    /** A list shown with its own unit (format of the value). */
    private static void section(LinearLayout l,String title,String[] entries,String format){
        head(l,title);
        if(entries.length==0)row(l,"","—","");
        for(int i=0;i<entries.length;i++)row(l,(i+1)+".",String.format(Locale.US,format,Records.value(entries[i])),Records.date(entries[i]));
    }
    private static void section(LinearLayout l,String title,String[] entries,boolean lap){
        head(l,title);
        if(entries.length==0)row(l,"","—","");
        for(int i=0;i<entries.length;i++){float v=Records.value(entries[i]);
            row(l,(i+1)+".",lap?LapTimer.format(Math.round(v*1000)):String.format(Locale.US,"%.2f s",v),Records.date(entries[i]));}
    }
    private static void head(LinearLayout l,String title){
        float dp=l.getResources().getDisplayMetrics().density;
        TextView t=text(l,title,Look.LABEL,Look.TEXT2);t.setPadding((int)(4*dp),(int)(14*dp),0,(int)(6*dp));l.addView(t);
    }
    /** One record: a Look face, rank (dim) · value · date (right). */
    private static void row(LinearLayout l,String rank,String value,String date){
        float dp=l.getResources().getDisplayMetrics().density;
        LinearLayout r=new LinearLayout(l.getContext());r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackgroundDrawable(Win.round(Look.S2,Look.R_BTN*dp));int p=(int)(14*dp);r.setPadding(p,0,p,0);r.setMinimumHeight((int)(40*dp));
        TextView k=text(l,rank,Look.LABEL,Look.TEXT3);k.setMinWidth((int)(28*dp));r.addView(k);
        r.addView(text(l,value,Look.BODY,Look.TEXT),new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
        r.addView(text(l,date,Look.LABEL,Look.TEXT2));
        LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT);
        q.bottomMargin=(int)(4*dp);l.addView(r,q);
    }
    private static TextView text(LinearLayout l,String s,float size,int color){
        TextView t=new TextView(l.getContext());t.setText(s);t.setTextColor(color);t.setTypeface(Typeface.DEFAULT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,size*l.getResources().getDisplayMetrics().density);t.setSingleLine(true);return t;
    }
}
