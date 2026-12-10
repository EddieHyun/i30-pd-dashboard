package com.i30pd.seconddisplay;

import android.content.DialogInterface;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.veloster.vehicle.Theme;
import com.veloster.vehicle.ThemeSample;

/** 테마 고르기 with its preview (owner 12-10): ThemeSample over the list (beside it when the phone lies), each row the theme's
 *  name and swatch as the dashboard's list. A tap shows that theme in the preview only; [ok] takes it, 취소 or a tap outside
 *  leaves every setting as it was. Both 이 폰 테마 and 설정 → 차 화면's 테마 (that one still a draft for [차에 적용]). */
final class ThemePick {
    /** --es themepick ID (the test path, MainActivity.open): the row tapped already, for the previews. */
    static String test;
    private ThemePick(){}
    static int index(String id){for(int i=0;i<Theme.IDS.length;i++)if(Theme.IDS[i].equals(id))return i;return 0;}

    static void show(MainActivity a,String title,final String now,String ok,final MainActivity.Pick done){
        final String[] ids=Theme.IDS;final int[] at={index(test!=null?test:now)};test=null;
        final Sheet s=a.dlg(title);final android.util.DisplayMetrics m=a.getResources().getDisplayMetrics();
        boolean wide=m.widthPixels>m.heightPixels;
        final Preview pv=new Preview(a,at,s.px(1));
        final LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        final ScrollView sv=new ScrollView(a);sv.addView(list);
        final Runnable[] fill={null};
        fill[0]=new Runnable(){public void run(){list.removeAllViews();
            for(int i=0;i<ids.length;i++){final int k=i;
                LinearLayout r=(LinearLayout)s.row((i==at[0]?"▶ ":"")+CarScreen.themeName(ids[i])+(ids[i].equals(now)?" — 지금":""),new View.OnClickListener(){public void onClick(View v){at[0]=k;fill[0].run();}},i==0);
                View sw=new View(r.getContext());sw.setBackgroundColor(Theme.of(ids[i]).accent);   // the car list's swatch
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(s.px(16),s.px(16));lp.rightMargin=s.px(12);r.addView(sw,0,lp);
                list.addView(r);}
            pv.setContentDescription(com.veloster.vehicle.PhoneText.tr("미리보기")+": "+com.veloster.vehicle.PhoneText.tr(CarScreen.themeName(ids[at[0]])));pv.invalidate();}};
        fill[0].run();
        LinearLayout pane=new LinearLayout(a);pane.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);pane.setPadding(0,s.px(8),0,0);
        if(wide){pane.addView(pv,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.leftMargin=s.px(12);pane.addView(sv,lp);}
        else{pane.addView(pv,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.topMargin=s.px(10);pane.addView(sv,lp);}
        s.setPane(pane).setNegativeButton("취소",null).setPositiveButton(ok,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){done.picked(at[0]);}}).show();
        sv.post(new Runnable(){public void run(){View r=list.getChildAt(at[0]);if(r!=null)sv.scrollTo(0,Math.max(0,r.getTop()-s.px(8)));}});   // the chosen row in sight
    }

    /** The sample at ThemeSample's shape, as wide as it is given, lower when the height runs out (it then centres). */
    private static final class Preview extends View {
        final int[] at;final int edge;final ThemeSample sample=new ThemeSample();final android.graphics.Paint p=new android.graphics.Paint();
        Preview(android.content.Context c,int[] at,int edge){super(c);this.at=at;this.edge=edge;}
        @Override protected void onMeasure(int ws,int hs){
            int w=MeasureSpec.getSize(ws),h=Math.round(w*ThemeSample.H/ThemeSample.W);
            if(MeasureSpec.getMode(hs)!=MeasureSpec.UNSPECIFIED)h=Math.min(h,MeasureSpec.getSize(hs));
            setMeasuredDimension(w,h);
        }
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();
            sample.draw(c,edge,edge,w-edge,h-edge,Theme.of(Theme.IDS[at[0]]));
            p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(edge);p.setColor(Sheet.col(Sheet.LINE));c.drawRect(edge/2f,edge/2f,w-edge/2f,h-edge/2f,p);   // the sheet's 1 dp edge
        }
    }
}
