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
    private VehicleDataClient client;
    /** 설정 → 내비: the navigation's OSDs on the dashboard while it is on screen (patched navigation), the next-turn card. */
    private NaviOsd naviOsd;private NaviHud naviHud;
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        LanguageSettings.init(this);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(new FrameLayout(this));
        VehicleDash.attachStandalone(this);
        naviHud=NaviHud.attach(this);naviOsd=NaviOsd.attach(this);naviHud.follow(naviOsd);   // light views: a receiver and a timer only while on screen
        VehicleDash.openScreen(this,getIntent().getIntExtra("screen",-1));   // the floating window's 정비 reminder
        client=VehicleDataClient.shared(this);
    }
    // one car data client for the app (VehicleDataClient.shared): the floating window (FloatService) keeps it running while
    // the dashboard is not on screen, so nothing is cleared or asked twice on the way in or out
    static volatile boolean resumed;
    @Override protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);setIntent(i);VehicleDash.openScreen(this,i.getIntExtra("screen",-1));}
    protected void onResume(){super.onResume();resumed=true;android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);/* opened during the boot rush (BootReceiver yields) */FloatService.stop(this);LanguageSettings.init(this);VehicleDash.resumeStandalone(this);client.start();naviOsd.start();naviHud.start();}
    protected void onPause(){resumed=false;naviOsd.stop();naviHud.stop();VehicleDash.pauseStandalone(this);FloatService.startIfOn(this);if(!FloatService.wanted)client.stop();super.onPause();}
    // Out of sight: with only the floating window up (it draws from FloatPanel, not the screens) the screens' bitmaps are
    // let go; also when Android says our UI is hidden or memory is short. Coming back draws them again once.
    protected void onStop(){super.onStop();android.util.Log.i("VehicleDash","dashboard stopped, floating "+(FloatService.wanted?"up":"off"));if(FloatService.wanted)VehicleDash.trimStandalone(this);}
    /** The back key closes the settings first (as 완료 does); otherwise the dashboard goes behind (as 돌아가기 does), not away. */
    @Override public void onBackPressed(){if(!VehicleDash.closeSettings(this))moveTaskToBack(true);}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=TRIM_MEMORY_UI_HIDDEN&&!resumed)VehicleDash.trimStandalone(this);}
    protected void onDestroy(){if(client!=null&&!FloatService.wanted&&!resumed)client.stop();super.onDestroy();}
}
