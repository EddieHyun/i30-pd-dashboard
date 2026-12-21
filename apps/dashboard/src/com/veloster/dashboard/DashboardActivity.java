package com.veloster.dashboard;

import android.app.Activity;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.veloster.vehicle.VehicleDash;
import com.veloster.i18n.LanguageSettings;

/** Own package, own task and own data subscriptions. Never starts the OEM NMode app. */
public final class DashboardActivity extends Activity {
    /** 설정 → 내비: the navigation's OSDs on the dashboard while it is on screen (patched navigation), the next-turn card. */
    private NaviOsd naviOsd;private NaviHud naviHud;
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);   // BootReceiver lowered the main thread for the boot rush: the set-up below must not run at that
        VehicleDash.startWarm(this);   // 시작 (speed_start): the settings files load and the word table fills beside the steps below
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(new FrameLayout(this));
        fresh=saved==null;
        // 마지막 화면 (LastShot): the page as it was left, without values, read beside the car data's start (onResume)
        if(getIntent().getIntExtra("screen",-1)<0){final Activity me=this;shot=new java.util.concurrent.FutureTask<android.graphics.Bitmap>(new java.util.concurrent.Callable<android.graphics.Bitmap>(){
            public android.graphics.Bitmap call(){return VehicleDash.shotLoad(me);}});new Thread(shot,"last-shot").start();}
    }
    private java.util.concurrent.FutureTask<android.graphics.Bitmap> shot;
    /** First resume: the kept picture as the window's background and the dashboard built after that frame, or (none) built now. */
    private void firstFrame(){
        android.graphics.Bitmap b=null;
        if(shot!=null)try{b=shot.get(200,java.util.concurrent.TimeUnit.MILLISECONDS);}catch(Exception e){shot.cancel(false);}
        shot=null;
        if(b==null){build();return;}
        getWindow().setBackgroundDrawable(new android.graphics.drawable.BitmapDrawable(getResources(),b));
        waiting=true;shownAt=android.os.SystemClock.uptimeMillis();
        main.postDelayed(noFrame,NO_FRAME_MS);   // the picture is never left alone (no values, no buttons)
        if(getWindow().getDecorView().getWindowToken()!=null)watchFrame();   // else from onAttachedToWindow
    }
    /** No frame of the kept picture within this: the dashboard is built anyway, as a start without a picture. */
    static final long NO_FRAME_MS=1000;
    private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable noFrame=new Runnable(){public void run(){afterShot(false);}};
    private boolean waiting,watching,gone;private long shownAt;
    /** The kept picture's first drawn frame, asked of the attached window only. Before that (the first onResume) a view
     *  hands out a floating ViewTreeObserver, and Android below 8.0 (the car: 4.2.2) drops its draw listeners when the window
     *  attaches (ViewTreeObserver.merge keeps the others): set in onResume, the listener never ran in the car and the picture
     *  stayed for good, no values and no buttons (v1.35.0 ~ v1.35.2; the test device is 8.1, where merge keeps them). */
    private void watchFrame(){
        if(!waiting||watching)return;watching=true;
        final android.view.View root=getWindow().getDecorView();
        root.getViewTreeObserver().addOnDrawListener(new android.view.ViewTreeObserver.OnDrawListener(){boolean once;public void onDraw(){   // the first drawn frame (a pre-draw can be cancelled: a new surface)
            if(once)return;once=true;final android.view.ViewTreeObserver.OnDrawListener me=this;
            root.post(new Runnable(){public void run(){root.getViewTreeObserver().removeOnDrawListener(me);afterShot(true);}});}});   // posted in the frame: runs after it is out
    }
    @Override public void onAttachedToWindow(){super.onAttachedToWindow();watchFrame();}
    /** The dashboard after the kept picture, once: its frame is out, or none came in NO_FRAME_MS. */
    private void afterShot(boolean frame){
        main.removeCallbacks(noFrame);if(!waiting)return;waiting=false;
        if(gone||isFinishing())return;
        android.util.Log.i("VehicleDash","SHOT built "+(frame?"after the frame":"without a frame")+", "+(android.os.SystemClock.uptimeMillis()-shownAt)+" ms");
        build();
    }
    private boolean built,fresh,asked;
    /** The dashboard's views: at once, or after the kept picture's frame. */
    private void build(){
        if(built)return;built=true;
        LanguageSettings.init(this);
        VehicleDash.attachStandalone(this);
        naviHud=NaviHud.attach(this);naviOsd=NaviOsd.attach(this);naviHud.follow(naviOsd);   // light views: a receiver and a timer only while on screen
        if(fresh)VehicleDash.openScreen(this,getIntent().getIntExtra("screen",-1));   // the floating window's 정비 reminder; not again when the activity is made anew from its saved state
        if(resumed)resumeViews();
    }
    // the car data is held (VehicleDataClient.hold) while on screen; the floating window takes its own hold on the way out
    // (FloatService.startIfOn) before this one goes, so nothing is cleared or asked twice
    static volatile boolean resumed;
    @Override protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);setIntent(i);VehicleDash.openScreen(this,i.getIntExtra("screen",-1));}
    protected void onResume(){super.onResume();resumed=true;android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);/* opened during the boot rush (BootReceiver yields) */VehicleDataClient.hold(this,DashboardActivity.class,true);VehicleDataClient.hold(this,com.veloster.vehicle.CarBtOut.class,false);FloatService.stop(this);if(built)resumeViews();else if(!asked){asked=true;firstFrame();}}
    private void resumeViews(){LanguageSettings.init(this);VehicleDash.resumeStandalone(this);naviOsd.start();naviHud.start();}
    protected void onPause(){resumed=false;if(built){naviOsd.stop();naviHud.stop();}VehicleDash.pauseStandalone(this);FloatService.startIfOn(this);if(com.veloster.vehicle.CarBtOut.chosen()!=null)VehicleDataClient.hold(this,com.veloster.vehicle.CarBtOut.class,true);VehicleDataClient.hold(this,DashboardActivity.class,false);super.onPause();}
    // B-1 (music_carplay_probe.md): a phone chosen for the Bluetooth outlet keeps the engine (and the outlet) running behind
    // CarPlay or any other app, the floating window on or off; the dashboard back on screen takes over (onResume). No service:
    // the process stays as long as Android keeps it (the window's foreground service, when on, keeps it surely).
    // Out of sight: with only the floating window up (it draws from FloatPanel, not the screens) the screens' bitmaps are
    // let go; also when Android says our UI is hidden or memory is short. Coming back draws them again once.
    protected void onStop(){VehicleDash.shotSave(this);VehicleDash.stopStandalone(this);super.onStop();android.util.Log.i("VehicleDash","dashboard stopped, floating "+(FloatService.wanted?"up":"off"));if(FloatService.wanted)VehicleDash.trimStandalone(this);}
    /** The back key closes the settings first (as 완료 does); otherwise the dashboard goes behind (as 돌아가기 does), not away. */
    @Override public void onBackPressed(){if(!VehicleDash.closeSettings(this))moveTaskToBack(true);}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=TRIM_MEMORY_UI_HIDDEN&&!resumed)VehicleDash.trimStandalone(this);}
    protected void onDestroy(){gone=true;main.removeCallbacks(noFrame);if(!resumed)VehicleDataClient.hold(this,DashboardActivity.class,false);super.onDestroy();}
}
