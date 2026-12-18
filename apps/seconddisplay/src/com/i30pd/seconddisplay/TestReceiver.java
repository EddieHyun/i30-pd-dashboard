package com.i30pd.seconddisplay;

/** 시험용 바로가기 (docs/TEST_SHORTCUTS.md): adb shell am broadcast -a com.i30pd.seconddisplay.TEST --ei page 3 · --es c dump. The
 *  manifest asks the sender for DUMP (adb's shell, the system: no ordinary app); the extras go where `am start`'s go
 *  (MainActivity.test) on the display that is up. */
public final class TestReceiver extends android.content.BroadcastReceiver {
    @Override public void onReceive(android.content.Context c,final android.content.Intent i){
        final MainActivity a=MainActivity.live;
        if(a==null){android.util.Log.i(com.veloster.vehicle.TestShortcut.TAG,"TEST: no display (adb shell am start -n com.i30pd.seconddisplay/.MainActivity first)");return;}
        a.runOnUiThread(new Runnable(){public void run(){a.test(i);}});
    }
}
