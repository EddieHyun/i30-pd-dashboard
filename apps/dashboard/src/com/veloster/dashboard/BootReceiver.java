package com.veloster.dashboard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After boot: the floating window (if switched on) comes back without opening the dashboard first. */
public final class BootReceiver extends BroadcastReceiver {
    /** Brings the floating window back (if it is switched on) without opening the dashboard: after an update over adb while driving,
     *  `adb shell am broadcast -a com.veloster.dashboard.FLOAT_START`. Starts nothing that the setting has not already switched on. */
    static final String FLOAT_START="com.veloster.dashboard.FLOAT_START";
    /** 설정 → 진단 → 시동 때 USB 디버깅 켜기 (default off: debugging takes the port from the CarPlay dongle). */
    public static final String USB_AT_BOOT="usb_debug_at_boot";
    private static final String QUICKBOOT="android.intent.action.QUICKBOOT_POWERON",REPLACED="android.intent.action.MY_PACKAGE_REPLACED";
    public void onReceive(Context context,Intent intent){
        if(intent!=null&&com.veloster.vehicle.UsbDebugControl.AT_BOOT_QUERY.equals(intent.getAction())){
            if(isOrderedBroadcast())setResultCode(context.getSharedPreferences("pit_vehicle_ui",0).getBoolean(USB_AT_BOOT,false)?1:0);
            return;}
        if(intent!=null&&FLOAT_START.equals(intent.getAction())&&intent.getBooleanExtra("reset_cells",false)){   // --ez reset_cells true: every cell back to 자동
            android.content.SharedPreferences.Editor e=context.getSharedPreferences("pit_vehicle_ui",0).edit();
            for(int k=0;k<com.veloster.vehicle.FloatPanel.MAX_CELLS;k++)e.putInt("float_cell_"+k,-1);e.commit();}
        String a=intent==null?null:intent.getAction();
        final boolean boot=Intent.ACTION_BOOT_COMPLETED.equals(a)||QUICKBOOT.equals(a),floatOn=Intent.ACTION_BOOT_COMPLETED.equals(a)||FLOAT_START.equals(a)||REPLACED.equals(a);   // an update kills the window and nothing else brought it back (QUICKBOOT keeps the process)
        final boolean cold=Intent.ACTION_BOOT_COMPLETED.equals(a);
        if(boot||floatOn){   // returns at once: the boot broadcast goes to one receiver at a time, and the stock SYSTEM_READY, navi start,
            final Context app=context.getApplicationContext();   // Bluetooth (BTCM_INIT_COMPLETED, CarPlay's too) wait behind it (BOOT_TIME.md)
            new android.os.Handler().post(new Runnable(){public void run(){   // after this slot is handed back; VehicleDash's class set-up was 3.1 s of it
                // SYSTEM_READY, Bluetooth and navi start right behind this queue: our set-up yields the CPU to them (the emulator: in step with stock receivers it doubled their time)
                if(BootQuiet.holdMs(android.os.SystemClock.elapsedRealtime())>0)android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                if(floatOn)FloatService.startIfOn(app);   // FloatService puts the priority back when the rush is over
                if(boot)wakeHub(app);
                // 내비 패치: a cold boot's package scan drops it (same versionCode as the factory copy); one delayed reinstall.
                // Not on QUICKBOOT: that start does not scan, the patch is still there.
                if(cold)com.veloster.navipatch.NaviPatchService.scheduleRestore(app);}});}
        if((Intent.ACTION_BOOT_COMPLETED.equals(a)||QUICKBOOT.equals(a))&&context.getSharedPreferences("pit_vehicle_ui",0).getBoolean(USB_AT_BOOT,false)){
            final Context app=context.getApplicationContext();final PendingResult done=goAsync();   // the Factory Test lines take ~2.4 s
            new Thread(new Runnable(){public void run(){
                try{com.veloster.vehicle.UsbDebugControl.request(app,true);}   // already on: the same lines again change nothing
                catch(Exception e){android.util.Log.w("VehicleDash","USB debugging at start-up failed: "+e);}
                catch(LinkageError e){android.util.Log.w("VehicleDash","USB debugging at start-up failed: "+e);}
                finally{done.finish();}}},"usb-at-boot").start();}
    }
    /** 내 앱's boot work (edge button, ☆ / MODE keys, battery stats alarm), whether the floating window is on or off: 내 앱 has no
     *  boot receiver of its own, so its process is no longer made inside the boot queue, and it is started when the boot rush is
     *  over (BootQuiet; it came at 73-94 s before), by an alarm so that it comes even if this process is gone by then. */
    static void wakeHub(Context c){
        try{android.app.PendingIntent pi=android.app.PendingIntent.getService(c,0,new Intent().setClassName(FloatService.HUB,FloatService.HUB+".BootRestore"),0);
            long now=android.os.SystemClock.elapsedRealtime();
            ((android.app.AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).set(android.app.AlarmManager.ELAPSED_REALTIME,now+BootQuiet.holdMs(now),pi);}
        catch(RuntimeException e){android.util.Log.w("VehicleDash","내 앱 not woken after boot",e);}   // 내 앱 not installed, or older: nothing happens when it fires
    }
}
