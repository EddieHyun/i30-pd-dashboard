package com.i30pd.seconddisplay;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

/** 차와 연결 중일 때만 (owner 12-12): a foreground service with one quiet notification (연결됨, 재연결 중 for the minute a
 *  drop may come back in: Recorder.RESUME_MS), so the system keeps the app while another app is in front or the screen is
 *  off; the link and the drive file stay in MainActivity, this holds nothing. Down a minute after the link went, at once
 *  when the display closes. Android 14+: type connectedDevice (FOREGROUND_SERVICE_CONNECTED_DEVICE, and 근처 기기 granted:
 *  the car's link needs it anyway). Android 12+ refuses a start from the background (a link back while another app is in
 *  front, unless the car is a companion device or 배터리 제한 없음): it is tried again when the display shows (onResume). */
public final class LinkService extends android.app.Service {
    static final String CHANNEL="link";static final int NOTE=3;
    /** Started and in the foreground (the main thread sets it). */
    static boolean on;
    @Override public android.os.IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&i.getBooleanExtra("quiet",false)){MainActivity a=MainActivity.live;if(a!=null)a.quiet();if(!on)stopSelf(id);return START_NOT_STICKY;}   // 조용히 (alarm); both on the main thread
        try{Notification n=note(this,i==null?null:i.getStringExtra("t"));
            if(Build.VERSION.SDK_INT>=29)startForeground(NOTE,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);else startForeground(NOTE,n);}
        catch(RuntimeException e){Log.w(MainActivity.TAG,"link service: "+e);on=false;stopSelf();}
        return START_NOT_STICKY;   // killed with the app: nothing to bring back, the link was the app's
    }
    @Override public void onDestroy(){on=false;super.onDestroy();}

    /** Up (or its text changed: the notification again, no new start, which the background could refuse). False when the
     *  system refused it: tried again at the next onResume. */
    static boolean show(Context c,String title){
        if(on){try{nm(c).notify(NOTE,note(c,title));}catch(RuntimeException e){/* none */}return true;}
        if(Build.VERSION.SDK_INT>=34&&c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=android.content.pm.PackageManager.PERMISSION_GRANTED)return false;   // 14+: connectedDevice wants it, startForeground would throw
        Intent i=new Intent(c,LinkService.class).putExtra("t",title);
        try{if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);on=true;Log.i(MainActivity.TAG,"link service up");return true;}
        catch(RuntimeException e){Log.i(MainActivity.TAG,"link service refused: "+e);return false;}   // ForegroundServiceStartNotAllowedException (12+, in the background)
    }
    static void hide(Context c){if(!on)return;on=false;try{c.stopService(new Intent(c,LinkService.class));Log.i(MainActivity.TAG,"link service down");}catch(RuntimeException e){/* gone */}}

    /** 칸 경고음 behind another app (owner 12-23): the same quiet notification names the value, 조용히 on it while it rings. The app
     *  makes the sound, this none. Without the service (a start refused) it goes by itself soon after the last one (8+). */
    static void alarm(Context c,String text,boolean rings){
        Notification.Builder b=builder(c,text).setSmallIcon(android.R.drawable.stat_sys_warning).setOnlyAlertOnce(true);
        if(rings)b.addAction(0,com.veloster.vehicle.PhoneText.tr("조용히"),PendingIntent.getService(c,NOTE,new Intent(c,LinkService.class).putExtra("quiet",true),flags()));
        if(!on&&Build.VERSION.SDK_INT>=26)b.setTimeoutAfter(3000);
        try{nm(c).notify(NOTE,b.build());}catch(RuntimeException e){/* none */}}
    static void cancel(Context c){try{nm(c).cancel(NOTE);}catch(RuntimeException e){/* none */}}

    private static int flags(){return PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);}
    private static NotificationManager nm(Context c){return (NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);}
    /** Low: no sound, no heads-up, in the shade only; the theme's colour; a tap opens the display. */
    static Notification note(Context c,String title){return builder(c,com.veloster.vehicle.PhoneText.tr(title==null?"연결됨":title)).build();}
    @SuppressWarnings("deprecation")
    private static Notification.Builder builder(Context c,String title){
        Notification.Builder b;
        if(Build.VERSION.SDK_INT>=26){android.app.NotificationChannel ch=new android.app.NotificationChannel(CHANNEL,com.veloster.vehicle.PhoneText.tr("연결"),NotificationManager.IMPORTANCE_LOW);   // 연결: its own quiet channel (차 켜지면 자동 실행's rings)
            ch.setShowBadge(false);nm(c).createNotificationChannel(ch);b=new Notification.Builder(c,CHANNEL);}
        else b=new Notification.Builder(c).setPriority(Notification.PRIORITY_LOW);
        PendingIntent pi=PendingIntent.getActivity(c,NOTE,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),flags());
        b.setSmallIcon(android.R.drawable.stat_sys_data_bluetooth).setContentTitle(title)
            .setContentIntent(pi).setOngoing(true).setShowWhen(false);
        if(Build.VERSION.SDK_INT>=21)b.setColor(Sheet.col(Sheet.BLUE)).setCategory(Notification.CATEGORY_SERVICE);
        if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b;
    }
}
