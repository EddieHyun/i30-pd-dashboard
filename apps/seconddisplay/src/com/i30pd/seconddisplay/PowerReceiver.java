package com.i30pd.seconddisplay;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 충전하면 자동 실행 (설정, off by default): the charger in brings the display up. Android 7 and older only: from
 *  targetSdk 26 Android 8+ no longer sends POWER_CONNECTED to a manifest receiver (the row is hidden there, MainActivity).
 *  ponytail: a job with a charging constraint is the way on 8 and 9 if someone asks for it. */
public final class PowerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(!Intent.ACTION_POWER_CONNECTED.equals(i.getAction())||!c.getSharedPreferences("sd",0).getBoolean("autostart",false))return;
        try{c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
        catch(RuntimeException e){android.util.Log.w(MainActivity.TAG,"autostart: "+e);}
    }
}
