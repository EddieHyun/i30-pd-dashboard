package com.veloster.carplayhub;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** My Apps' look, shared by its pages: B (owner 12-19) as the dashboard's vehicle.Look — faces without frames in warm greys,
 *  round corners, alpha buttons, one accent (the dashboard's N accent: this app does not see the car's theme).
 *  Sizes in px for the 800 x 480 head unit. */
final class Look {
    // vehicle.Look's day values (S1 · S2 · S3 · text 1 · 2), its N accent; ON green and RED keep their meaning
    static final int BG=0xff0b0b0c,CARD=0xff161618,S2=0xff202023,S3=0xff2b2b2f,LINE=0xff2c2c30,TXT=0xfff3f1ec,MUT=0xffa8a59e,
        ACC=0xffa4d9ef,ON_ACC=0xff000000,ON=0xff46c86e,RED=0xffdc463c;
    private Look(){}

    /** B: a face, never a frame; fill 0 (was an outline button) = the button grey S2. stroke is kept for the callers, unused. */
    static GradientDrawable shape(int fill,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill==0?S2:fill);d.setCornerRadius(radius);return d;}
    /** Card background with a pressed state, so a tap shows. */
    static StateListDrawable look(int fill,int stroke,int radius){
        StateListDrawable s=new StateListDrawable();int f=fill==0?S2:fill;
        s.addState(new int[]{android.R.attr.state_pressed},shape(f==ACC?0xff8cc4dc:f==CARD?S2:S3,0,radius));s.addState(new int[0],shape(f,0,radius));return s;}
    /** The car settings' switch (PitRenderer.drawSwitch in B): an accent pill with a dark knob; off a grey track, light knob. w x h px. */
    static android.graphics.drawable.Drawable toggle(boolean on,int w,int h){
        GradientDrawable track=shape(on?ACC:S3,0,h/2),knob=new GradientDrawable();knob.setShape(GradientDrawable.OVAL);knob.setColor(on?BG:MUT);
        android.graphics.drawable.LayerDrawable l=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{track,knob});
        int k=4;l.setLayerInset(1,on?w-h+k:k,k,on?k:w-h+k,k);return l;}
    static TextView label(Context context,String text,float size,int color,boolean bold){
        TextView v=new TextView(context);v.setText(text);v.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);v.setTextColor(color);
        if(bold)v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);return v;}
    /** A list button of the other pages (기본앱, 블루투스, 라디오): a grey face with its title centred. */
    static TextView button(Context context,String title){
        TextView v=label(context,title,17,TXT,false);v.setGravity(Gravity.CENTER);v.setBackgroundDrawable(look(S2,0,12));v.setClickable(true);
        v.setSingleLine(true);v.setEllipsize(android.text.TextUtils.TruncateAt.END);return v;}
    /** A line of explanation or status under the buttons. */
    static TextView note(Context context,String text){
        TextView v=label(context,text,16,MUT,false);v.setPadding(6,8,6,8);v.setLineSpacing(4,1);return v;}
}
