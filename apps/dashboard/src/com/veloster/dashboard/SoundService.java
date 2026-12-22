package com.veloster.dashboard;

/** The :sound process (AndroidManifest android:process=":sound"): 엔진 사운드 with engine_sound_process 1. All of it is in
 *  com.veloster.vehicle.SoundLink; this only starts it. The app binds it (SoundLink.androidDial) so :sound runs in the app's cpu group. */
public final class SoundService extends android.app.Service {
    @Override public void onCreate(){super.onCreate();com.veloster.vehicle.SoundLinkStart.start(this);}
    @Override public int onStartCommand(android.content.Intent i,int flags,int id){return START_NOT_STICKY;}
    @Override public android.os.IBinder onBind(android.content.Intent i){return new android.os.Binder();}
}
