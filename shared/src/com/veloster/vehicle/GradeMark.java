package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;

/** 경사's sign as a picture: a road line over its level line, rising to the right uphill, falling downhill, flat on the flat;
 *  steeper with the slope, up to the bar's end (Tiles.GRADE_SPAN). Lines only: two draw calls, nothing kept. */
public final class GradeMark {
    private GradeMark(){}
    /** The test's picture without it. */
    static boolean on=true;
    /** right, base: the mark's bottom right corner; w its width (at most .55 w tall). shown: as shown (% or °), NaN draws nothing. */
    public static void draw(Canvas c,Paint p,float right,float base,float w,float shown,int color){
        if(!on||Float.isNaN(shown))return;
        float l=right-w,t=Math.max(1.2f,w*.11f),h=shown==0?0:w*(.18f+.37f*Math.min(1,Tiles.fraction(Telemetry.GRADE,shown)));
        p.setStyle(Paint.Style.STROKE);p.setColor(color);
        if(h>0){p.setStrokeWidth(1);c.drawLine(l,base,right,base,p);}
        p.setStrokeWidth(t);c.drawLine(l,shown<0?base-h:base,right,shown<0?base:base-h,p);
        p.setStyle(Paint.Style.FILL);
    }
}
