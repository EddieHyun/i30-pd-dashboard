package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** Trouble-code list: reads every ECU once when opened (read only, never clears), then lists codes with their meaning. */
public final class DtcDialog {
    private DtcDialog() {}

    public static void show(final Activity a){
        final LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(16*a.getResources().getDisplayMetrics().density);list.setPadding(pad,pad/2,pad,pad);
        ScrollView scroll=new ScrollView(a);scroll.addView(list);
        final AlertDialog dialog=new AlertDialog.Builder(a).setTitle(UiText.t("고장코드 조회")).setView(scroll)
            .setPositiveButton(UiText.t("다시 조회"),null).setNegativeButton(UiText.t("닫기"),null).create();
        final Runnable[] read=new Runnable[1];
        read[0]=new Runnable(){public void run(){
            list.removeAllViews();
            final TextView progress=line(a,list,UiText.t("조회 중…"),16,0xffcfd8dc,false);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            new Thread(new Runnable(){public void run(){
                List<Dtc.Ecu> results=null;String error=null;
                try{results=DtcReader.readAll(new DtcReader.Progress(){public void step(final String ecu){
                    a.runOnUiThread(new Runnable(){public void run(){progress.setText(UiText.t("조회 중…")+" "+UiText.t(ecu));}});
                }});}
                catch(Exception e){android.util.Log.e("DtcDialog","read failed",e);error=String.valueOf(e.getMessage());}
                final List<Dtc.Ecu> done=results;final String failed=error;
                a.runOnUiThread(new Runnable(){public void run(){
                    if(!dialog.isShowing())return;
                    list.removeAllViews();
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    if(done==null){line(a,list,UiText.t("진단 서비스 연결 실패")+"\n"+failed,15,0xffff8a80,false);return;}
                    render(a,list,done);
                }});
            }},"DtcRead").start();
        }};
        dialog.setOnShowListener(new android.content.DialogInterface.OnShowListener(){public void onShow(android.content.DialogInterface d){
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener(){public void onClick(View v){read[0].run();}});
            read[0].run();
        }});
        dialog.show();
    }

    private static void render(Activity a,LinearLayout list,List<Dtc.Ecu> results){
        int total=0;boolean answered=false;
        for(Dtc.Ecu r:results)if(r.codes!=null){total+=r.codes.size();answered=true;}
        if(answered)VehicleDash.maintDtc(total);   // 정비's 상태 tab shows the last read
        for(Dtc.Row r:Dtc.report(results))line(a,list,r.text,r.sp,r.color,r.bold).setPadding(0,dp(a,r.gap),0,0);
    }
    private static int dp(Activity a,int v){return (int)(v*a.getResources().getDisplayMetrics().density);}
    private static TextView line(Activity a,LinearLayout list,String text,int sp,int color,boolean bold){
        TextView t=new TextView(a);t.setText(text);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        list.addView(t);return t;
    }
}
