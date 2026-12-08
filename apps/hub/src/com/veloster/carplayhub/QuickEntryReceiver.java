package com.veloster.carplayhub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restores the opt-in shortcut and keys after an update of this app; never opens an Activity. After boot the dashboard's
 *  BootReceiver starts BootRestore instead (no boot-broadcast slot here). */
public final class QuickEntryReceiver extends BroadcastReceiver {
    public void onReceive(Context context,Intent intent){
        if(intent!=null&&"android.intent.action.MY_PACKAGE_REPLACED".equals(intent.getAction())){BootRestore.run(context);StarKey.askWayBack(context);}   // 돌아갈 길 after an update (installer, USB, self)
        // consent skip hidden: ConsentSkip.onWake not sent (did not work in the car)
    }
}
