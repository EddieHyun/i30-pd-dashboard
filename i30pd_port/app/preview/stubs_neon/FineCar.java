package com.veloster.neondrive;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Preview stub: the phone's fine car, never set here (the dashboard draws the sprite). */
public final class FineCar {
    static final float SCALE=1,SHADOW_W=0;
    static final int LAMP_LX=0,LAMP_LY=0,LAMP_RX=0,LAMP_RY=0,STOP_X=0,STOP_Y=0,PIPE_LX=0,PIPE_LY=0,PIPE_RX=0,PIPE_RY=0,TAIL=0,BRAKE=0,TURN=0;
    boolean ready(){return false;}
    void pick(float a){}
    float x(int i){return 0;} float y(int i){return 0;} float top(){return 0;} float bottom(){return 0;}
    void drawReflection(Canvas c,Paint p,float x,float y,float a){}
    void drawBody(Canvas c,Paint p,float x,float y){}
    void drawPlate(Canvas c,Paint p,float x,float y){}
    void drawLight(Canvas c,Paint p,float x,float y,int k,float a,int s){}
    void drawSheen(Canvas c,Paint p,float x,float y,float t,float b,int color,float a,int k){}
}
