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
        LanguageSettings.init(this);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(new FrameLayout(this));
        VehicleDash.attachStandalone(this);
        naviHud=NaviHud.attach(this);naviOsd=NaviOsd.attach(this);naviHud.follow(naviOsd);   // light views: a receiver and a timer only while on screen
        if(saved==null)VehicleDash.openScreen(this,getIntent().getIntExtra("screen",-1));   // the floating window's 정비 reminder; not again when the activity is made anew from its saved state
    }
    // the car data is held (VehicleDataClient.hold) while on screen; the floating window takes its own hold on the way out
    // (FloatService.startIfOn) before this one goes, so nothing is cleared or asked twice
    static volatile boolean resumed;
    @Override protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);setIntent(i);VehicleDash.openScreen(this,i.getIntExtra("screen",-1));}
    protected void onResume(){super.onResume();resumed=true;android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);/* opened during the boot rush (BootReceiver yields) */VehicleDataClient.hold(this,DashboardActivity.class,true);VehicleDataClient.hold(this,com.veloster.vehicle.CarBtOut.class,false);FloatService.stop(this);LanguageSettings.init(this);VehicleDash.resumeStandalone(this);naviOsd.start();naviHud.start();}
    protected void onPause(){resumed=false;naviOsd.stop();naviHud.stop();VehicleDash.pauseStandalone(this);FloatService.startIfOn(this);if(com.veloster.vehicle.CarBtOut.chosen()!=null)VehicleDataClient.hold(this,com.veloster.vehicle.CarBtOut.class,true);VehicleDataClient.hold(this,DashboardActivity.class,false);super.onPause();}
    // B-1 (music_carplay_probe.md): a phone chosen for the Bluetooth outlet keeps the engine (and the outlet) running behind
    // CarPlay or any other app, the floating window on or off; the dashboard back on screen takes over (onResume). No service:
    // the process stays as long as Android keeps it (the window's foreground service, when on, keeps it surely).
    // Out of sight: with only the floating window up (it draws from FloatPanel, not the screens) the screens' bitmaps are
    // let go; also when Android says our UI is hidden or memory is short. Coming back draws them again once.
    protected void onStop(){VehicleDash.stopStandalone(this);super.onStop();android.util.Log.i("VehicleDash","dashboard stopped, floating "+(FloatService.wanted?"up":"off"));if(FloatService.wanted)VehicleDash.trimStandalone(this);}
    /** The back key closes the settings first (as 완료 does); otherwise the dashboard goes behind (as 돌아가기 does), not away. */
    @Override public void onBackPressed(){if(!VehicleDash.closeSettings(this))moveTaskToBack(true);}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=TRIM_MEMORY_UI_HIDDEN&&!resumed)VehicleDash.trimStandalone(this);}
    protected void onDestroy(){if(!resumed)VehicleDataClient.hold(this,DashboardActivity.class,false);super.onDestroy();}
}
