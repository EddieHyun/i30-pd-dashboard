package com.veloster.dashboard;

/** 시험용 바로가기 (docs/TEST_SHORTCUTS.md): adb shell am broadcast -a com.veloster.dashboard.TEST --es c "screen 32 3". The
 *  manifest asks the sender for DUMP: the shell (adb) and the system have it, no ordinary app; theirs never get here. */
public final class TestReceiver extends android.content.BroadcastReceiver {
    @Override public void onReceive(android.content.Context c,android.content.Intent i){com.veloster.vehicle.VehicleDash.test(c,i.getStringExtra("c"));}
}
