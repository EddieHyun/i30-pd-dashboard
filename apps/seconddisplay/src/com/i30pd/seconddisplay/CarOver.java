package com.i30pd.seconddisplay;

import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** 내 차's layer over its 3D view (Board.syncCar; 12-17 폰만 확인: on this page alone the pages did not turn and the 재생 바
 *  never showed, the 3D view took every touch and covered the board's drawing). As on every other page: the 재생 바 drawn and
 *  touched here, and a sideways drag from either side edge turns the page (the board's own gesture). Every other touch goes
 *  through to the 3D view (turning the car, its buttons): a touch is not taken on its down unless it is the bar's or an
 *  edge's, and an edge touch that turns out a tap or an up-down drag is handed to the 3D view from its down (its ◀ 좌 · 우 ▶
 *  buttons reach the edge). Same size and place as the board (the activity's root), so its coordinates are the board's. */
final class CarOver extends View {
    /** The edge a page-turning drag starts in, dp (the board's pages turn from anywhere; here the middle turns the car). */
    static final float EDGE_DP=24;
    private final MainActivity a;private final Board b;
    /** The touch under way: 0 not ours, 1 an edge down not yet decided, 2 the board's (turning the page), 3 the 3D view's. */
    private int mode;private MotionEvent down;

    CarOver(MainActivity a,Board b){super(a);this.a=a;this.b=b;}

    @Override protected void onDraw(Canvas c){
        if(a.replayFile==null)return;
        long now=SystemClock.uptimeMillis();b.replayBar.draw(c,getWidth(),getHeight(),b.dpx(),now);
        if(b.replayBar.busy(now))postInvalidateDelayed(50);   // its time moving, then its fade
    }

    @Override public boolean onTouchEvent(MotionEvent e){
        int act=e.getActionMasked();
        if(a.replayFile!=null){boolean took=b.replayBar.touch(e,SystemClock.uptimeMillis());if(took||act==MotionEvent.ACTION_DOWN)invalidate();if(took)return true;}   // any touch brings the bar up
        if(act==MotionEvent.ACTION_DOWN){
            float edge=EDGE_DP*b.dpx();View car=b.carView();
            if(car==null||e.getY()<car.getTop()||e.getX()>=edge&&e.getX()<=getWidth()-edge){mode=0;return false;}   // the 3D view's (or the board's status line)
            mode=1;down=MotionEvent.obtain(e);return true;}
        if(mode==1){float dx=e.getX()-down.getX(),dy=e.getY()-down.getY(),slop=10*b.dpx();
            if(act==MotionEvent.ACTION_MOVE&&Math.abs(dx)>slop&&Math.abs(dx)>=Math.abs(dy)){mode=2;b.dispatchTouchEvent(down);}
            else if(act!=MotionEvent.ACTION_MOVE||Math.abs(dy)>slop){mode=3;car(down);}}
        if(mode==2)b.dispatchTouchEvent(e);else if(mode==3)car(e);
        if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){mode=0;if(down!=null){down.recycle();down=null;}}
        return mode!=0||act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL;
    }
    /** e to the 3D view, in its own coordinates (it starts under the status line). */
    private void car(MotionEvent e){
        View v=b.carView();if(v==null)return;
        MotionEvent c=MotionEvent.obtain(e);c.offsetLocation(-v.getLeft(),-v.getTop());v.dispatchTouchEvent(c);c.recycle();
    }
}
