package com.veloster.carplayhub;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

/** After boot: the edge button, ☆ and MODE keys come back. Started by the dashboard's BootReceiver
 *  (an alarm at 90 s uptime, so 내 앱 holds no slot of its own in the boot broadcast's one-at-a-time queue: 2.8 s there in the car,
 *  BOOT_TIME.md) whether its floating window is on or off; also run on an update of this app (QuickEntryReceiver).
 *  Exported behind REBOOT, a signature|system permission both platform-signed apps already hold: a permission of our own
 *  defined here would not be granted to a dashboard installed first. */
public final class BootRestore extends Service {
    static void run(Context context){
        QuickEntryService.restore(context);
        StarKey.dashboard(context,false);   // ☆ toggle: a ☆ left on its stock function when the head unit went off is ours again
        ModeKey.start(context);             // MODE 버튼 → 계기판: left on, it listens again after boot
        BrightnessService.restore(context); // 화면 밝기: only when switched on, or a switch-off that did not finish
        StatsReset.cancel(context);         // 배터리 통계 자동 정리 꺼짐 (12-03): only drops an alarm an older build left
        StatsRepair.check(context);         // 손상된 순정 배터리 통계: header read only; a bad one is deleted at the next shutdown
    }
    public IBinder onBind(Intent intent){return null;}
    public int onStartCommand(Intent intent,int flags,int startId){
        try{run(this);}finally{stopSelf(startId);}   // ModeKey's and StatsReset's receivers live on the application context
        return START_NOT_STICKY;
    }
}
