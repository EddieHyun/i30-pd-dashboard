package com.i30pd.seconddisplay;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 충전하면 자동 실행 (설정, off by default): the charger in brings the display up. targetSdk 25 (scripts/build.py) keeps
 *  this manifest receiver getting POWER_CONNECTED. ponytail: Android 10+ may refuse an activity start from the
 *  background; on the Mi A1 (13) check it on the car, a full-screen notification is the way if it is refused. */
public final class PowerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(!Intent.ACTION_POWER_CONNECTED.equals(i.getAction())||!c.getSharedPreferences("sd",0).getBoolean("autostart",false))return;
        try{c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
        catch(RuntimeException e){android.util.Log.w(MainActivity.TAG,"autostart: "+e);}
    }
}
