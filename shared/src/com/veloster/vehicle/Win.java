package com.veloster.vehicle;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 앱 창 하나의 모양 (B, owner 12-19): 모든 대화상자가 이걸로 만든다 — 차 앱·내 앱·폰.
 * 순정 4.2 Holo 창(각진 검은 창, 파란 제목 줄·밑줄, 줄 구분선)을 Look 토큰으로 바꾼다:
 * 창 S1 면·모서리 20, 제목 글자 1단계, 목록 줄은 S2 면(모서리 12), 고른 것만 강조색 점, 버튼은 오른쪽 아래 알약(확인 = 강조색).
 * 4.2에는 창 테마 리소스가 없어 보일 때(onShow) 순정 창의 뷰를 찾아 직접 칠한다. 없는 뷰는 건너뜀(8.1·폰도 같은 코드).
 */
public class Win extends AlertDialog.Builder {
    @SuppressWarnings("deprecation")
    public Win(Context c){super(c,AlertDialog.THEME_HOLO_DARK);}

    /** Styled when shown. A caller that sets its own OnShowListener calls {@link #style} in it. */
    @Override public AlertDialog create(){
        final AlertDialog d=super.create();
        d.setOnShowListener(new DialogInterface.OnShowListener(){public void onShow(DialogInterface x){style(d);}});
        return d;
    }

    /** "  ●" in the accent: the current choice in a plain list (setItems). */
    public static CharSequence mark(String text){
        SpannableString s=new SpannableString(text+"  ●");
        s.setSpan(new ForegroundColorSpan(Look.accent()),s.length()-1,s.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);return s;}

    public static void style(Dialog d){
        try{paint(d);}catch(RuntimeException e){android.util.Log.w("Win","style",e);}   // a stock window rather than none
    }

    private static void paint(Dialog d){
        Context c=d.getContext();final float dp=c.getResources().getDisplayMetrics().density;
        View root=d.getWindow().getDecorView();
        d.getWindow().setBackgroundDrawable(round(Look.S1,Look.R_WIN*dp));
        for(String n:new String[]{"parentPanel","topPanel","contentPanel","scrollView","customPanel","custom","buttonPanel"}){
            View v=find(root,n);if(v!=null)v.setBackgroundDrawable(null);}
        View parent=find(root,"parentPanel");int p=(int)(12*dp);
        if(parent!=null)parent.setPadding(p,p,p,p);
        for(String n:new String[]{"titleDivider","titleDividerTop"}){View v=find(root,n);if(v!=null)v.setVisibility(View.GONE);}
        View t=find(root,"alertTitle");
        if(t instanceof TextView){TextView tv=(TextView)t;tv.setTextColor(Look.TEXT);tv.setTextSize(TypedValue.COMPLEX_UNIT_PX,Look.BODY*dp);tv.setTypeface(Typeface.DEFAULT);}
        View icon=find(root,"title_template");if(icon!=null)icon.setPadding(p/2,0,p/2,p/2);
        View m=find(root,"message");
        if(m instanceof TextView){TextView tv=(TextView)m;tv.setTextColor(Look.TEXT2);tv.setTextSize(TypedValue.COMPLEX_UNIT_PX,16*dp);}
        if(d instanceof AlertDialog){
            ListView lv=((AlertDialog)d).getListView();
            if(lv!=null)list(lv,dp);
            buttons((AlertDialog)d,root,dp);
        }
        View custom=find(root,"custom");if(custom!=null)fields(custom,dp);
    }

    private static void list(ListView lv,final float dp){
        lv.setDivider(new ColorDrawable(0));lv.setDividerHeight((int)(6*dp));lv.setSelector(new ColorDrawable(0));lv.setCacheColorHint(0);
        lv.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener(){
            public void onChildViewAdded(View parent,View child){row(child,dp);}
            public void onChildViewRemoved(View parent,View child){}});
        for(int i=0;i<lv.getChildCount();i++)row(lv.getChildAt(i),dp);
    }

    private static void row(View v,float dp){
        if(v.getTag()==Win.class)return;v.setTag(Win.class);   // recycled rows keep their look
        v.setBackgroundDrawable(states(Look.S2,Look.S3,Look.accentBg(),Look.R_BTN*dp));
        if(!(v instanceof TextView))return;
        TextView tv=(TextView)v;tv.setTextColor(Look.TEXT);tv.setTextSize(TypedValue.COMPLEX_UNIT_PX,Look.BODY*dp);
        int p=(int)(16*dp);tv.setPadding(p,0,p,0);tv.setMinHeight((int)(44*dp));
        if(v instanceof CheckedTextView)((CheckedTextView)v).setCheckMarkDrawable(dot(dp));
    }

    private static void buttons(AlertDialog d,View root,float dp){
        View panel=find(root,"buttonPanel");
        if(panel instanceof LinearLayout)((LinearLayout)panel).setShowDividers(LinearLayout.SHOW_DIVIDER_NONE);
        for(String n:new String[]{"leftSpacer","rightSpacer"}){View v=find(root,n);if(v!=null)v.setVisibility(View.GONE);}
        int[] all={AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEUTRAL,AlertDialog.BUTTON_NEGATIVE};int shown=0;
        for(int which:all){Button b=d.getButton(which);if(b!=null&&b.getVisibility()==View.VISIBLE)shown++;}
        boolean share=shown>2;   // three long labels (Export / Import settings (USB)) do not fit side by side: equal widths, two lines, as stock
        for(int which:all){
            Button b=d.getButton(which);if(b==null)continue;
            ViewGroup bar=(ViewGroup)b.getParent();
            if(bar instanceof LinearLayout){LinearLayout l=(LinearLayout)bar;l.setShowDividers(LinearLayout.SHOW_DIVIDER_NONE);l.setMeasureWithLargestChildEnabled(false);
                l.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);l.setBackgroundDrawable(null);l.setPadding(0,(int)(8*dp),0,0);}
            boolean main=which==AlertDialog.BUTTON_POSITIVE;
            pill(b,main?Look.accent():Look.S2,main?Look.onAccent():Look.TEXT,dp);
            if(share){int h=(int)(10*dp);b.setPadding(h,(int)(4*dp),h,(int)(4*dp));}
            ViewGroup.LayoutParams lp=b.getLayoutParams();
            if(lp instanceof LinearLayout.LayoutParams){LinearLayout.LayoutParams q=(LinearLayout.LayoutParams)lp;
                q.width=share?0:ViewGroup.LayoutParams.WRAP_CONTENT;q.weight=share?1:0;q.leftMargin=(int)(8*dp);b.setLayoutParams(q);}
        }
    }

    /** A button as an alpha pill: fill, its pressed shade, text. */
    public static void pill(TextView b,int fill,int text,float dp){
        b.setBackgroundDrawable(states(fill,Look.mix(fill,Look.TEXT,.15f),fill,999));
        b.setTextColor(text);b.setTextSize(TypedValue.COMPLEX_UNIT_PX,16*dp);b.setTypeface(Typeface.DEFAULT);
        int h=(int)(20*dp);b.setPadding(h,0,h,0);b.setMinHeight((int)(40*dp));b.setMinimumHeight((int)(40*dp));b.setAllCaps(false);
    }

    /** A short notice as a B band (S3 face, rounded, light text) in place of the stock grey toast: 내 앱 · 폰 (차 앱 = VehicleDash.say).
     *  Still a Toast, so it shows over other apps. Android 11+ drops a custom one from an app behind: there the stock one. */
    public static void toast(Context c,CharSequence s,boolean lng){
        if(android.os.Build.VERSION.SDK_INT>=30&&!front()){Toast.makeText(c,s,lng?Toast.LENGTH_LONG:Toast.LENGTH_SHORT).show();return;}

        float dp=c.getResources().getDisplayMetrics().density;TextView t=new TextView(c);t.setText(s);t.setGravity(Gravity.CENTER);
        t.setTextColor(Look.TEXT);t.setTextSize(TypedValue.COMPLEX_UNIT_PX,14*dp);t.setBackgroundDrawable(round(Look.S3,18*dp));
        int h=(int)(16*dp),v=(int)(9*dp);t.setPadding(h,v,h,v);t.setMinHeight((int)(36*dp));
        Toast o=new Toast(c);o.setView(t);o.setDuration(lng?Toast.LENGTH_LONG:Toast.LENGTH_SHORT);o.show();
    }

    /** This app is the one in front (Android 11+ shows a custom toast only then). */
    private static boolean front(){
        android.app.ActivityManager.RunningAppProcessInfo i=new android.app.ActivityManager.RunningAppProcessInfo();
        android.app.ActivityManager.getMyMemoryState(i);return i.importance<=android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;}

    /** Typed fields and own buttons inside a window's own view (정비 입력·번호판 등). */
    private static void fields(View v,float dp){
        if(v instanceof EditText){EditText e=(EditText)v;e.setBackgroundDrawable(round(Look.S2,Look.R_BTN*dp));e.setTextColor(Look.TEXT);e.setHintTextColor(Look.TEXT3);
            int p=(int)(12*dp);e.setPadding(p,p*2/3,p,p*2/3);return;}
        if(v instanceof Button&&!(v instanceof android.widget.CompoundButton)){pill((Button)v,Look.S2,Look.TEXT,dp);return;}
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)fields(g.getChildAt(i),dp);}
    }

    private static View find(View root,String name){
        int id=root.getResources().getIdentifier(name,"id","android");return id==0?null:root.findViewById(id);}
    static GradientDrawable round(int fill,float r){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(r);return g;}
    private static StateListDrawable states(int fill,int pressed,int checked,float r){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},round(pressed,r));
        s.addState(new int[]{android.R.attr.state_checked},round(checked,r));
        s.addState(new int[0],round(fill,r));return s;}
    /** The check of a one-choice list: an accent dot when chosen, the same room empty when not. */
    private static Drawable dot(float dp){
        int size=(int)(10*dp);
        GradientDrawable on=new GradientDrawable();on.setShape(GradientDrawable.OVAL);on.setColor(Look.accent());on.setSize(size,size);
        GradientDrawable off=new GradientDrawable();off.setShape(GradientDrawable.OVAL);off.setColor(0);off.setSize(size,size);
        StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_checked},on);s.addState(new int[0],off);return s;}
}
