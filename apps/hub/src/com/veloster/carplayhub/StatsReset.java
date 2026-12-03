package com.veloster.carplayhub;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;

/**
 * 배터리 통계 자동 정리 (always on; My Apps shows the last run read-only, an old "on" pref from the 1.21–1.25 switch is ignored). The head unit never resets the stock battery statistics (it is always
 * "on battery"), so /data/system/batterystats.bin grows to 1.2 MB and system_server runs out of memory writing it when the
 * ignition goes off: all 14 system_server crashes in the car's dropbox are that (BatteryStatsImpl.commitPendingDataToDisk).
 * Once a boot, 10 minutes in and only when the file is over 256 KB (StatsResetPolicy: the reset itself makes system_server
 * free ~44 MB and take it back in ~40 stop-the-world GCs), this does what `dumpsys batteryinfo --reset --write` did in the car on 11-30 (1.2 MB → 1.7 KB):
 * the service's own dump call with those arguments, which needs android.permission.DUMP (granted to the platform-signed build).
 */
public final class StatsReset extends BroadcastReceiver {
    private static final String TAG="VNStatsReset",PREFS="stats_reset",ACTION="com.veloster.carplayhub.STATS_RESET";
    private static final File FILE=new File("/data/system/batterystats.bin");
    private static volatile boolean shuttingDown;
    private static boolean listening;

    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    static String status(Context c){
        SharedPreferences p=prefs(c);long at=p.getLong("at",0);
        String when=at==0?null:new java.text.SimpleDateFormat("MM-dd HH:mm",java.util.Locale.US).format(new java.util.Date(at));
        return StatsResetPolicy.status(when,p.getString("why",""),p.getLong("before",-1),p.getLong("after",-1));
    }

    /** From the boot receiver: one alarm, AT_MS after boot. */
    static void schedule(Context context){
        Context app=context.getApplicationContext();
        if(!StatsResetPolicy.ENABLED){cancel(app);return;}
        synchronized(StatsReset.class){   // ponytail: only while this process lives; a restarted process relies on sys.shutdown.requested
            if(!listening)try{
                app.registerReceiver(new BroadcastReceiver(){public void onReceive(Context c,Intent i){shuttingDown=true;}},new IntentFilter(Intent.ACTION_SHUTDOWN));
                listening=true;
            }catch(RuntimeException e){Log.w(TAG,"shutdown signal unavailable",e);}
        }
        try{
            AlarmManager alarms=(AlarmManager)app.getSystemService(Context.ALARM_SERVICE);
            PendingIntent run=PendingIntent.getBroadcast(app,0,new Intent(app,StatsReset.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT);
            long now=SystemClock.elapsedRealtime();
            alarms.set(AlarmManager.ELAPSED_REALTIME,now+StatsResetPolicy.delay(now),run);
        }catch(RuntimeException e){Log.w(TAG,"not scheduled",e);}
    }

    /** Off: drop an alarm an older build set before this update (alarms outlive an app update). */
    static void cancel(Context context){
        Context app=context.getApplicationContext();
        try{((AlarmManager)app.getSystemService(Context.ALARM_SERVICE)).cancel(PendingIntent.getBroadcast(app,0,new Intent(app,StatsReset.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT));}
        catch(RuntimeException e){Log.w(TAG,"not cancelled",e);}
    }

    public void onReceive(Context context,Intent intent){
        if(!StatsResetPolicy.ENABLED)return;   // off (StatsResetPolicy.ENABLED): never --reset --write, nor the check
        if(intent==null||!ACTION.equals(intent.getAction()))return;
        final Context app=context.getApplicationContext();final PendingResult pending=goAsync();
        new Thread(new Runnable(){public void run(){
            try{reset(app);}catch(Throwable e){Log.w(TAG,"failed",e);}finally{pending.finish();}
        }},"vn-stats-reset").start();
    }

    private static synchronized void reset(Context c){   // one at a time: two resets would mean two GC bursts
        SharedPreferences p=prefs(c);String boot=bootId();
        boolean shutting=shuttingDown||property("sys.shutdown.requested").length()>0;
        if(!StatsResetPolicy.due(boot,p.getString("boot",""),shutting)){Log.i(TAG,"skipped (done this boot or shutting down)");return;}
        long before=size();String why;
        if(!StatsResetPolicy.big(before))why=StatsResetPolicy.SMALL;   // the reset itself costs system_server ~40 GC pauses
        else try{why=StatsResetPolicy.outcome(dump(c));}catch(Throwable e){Log.w(TAG,"dump failed",e);why="응답 없음";}
        long after=size();
        p.edit().putString("boot",boot).putLong("at",System.currentTimeMillis()).putString("why",why).putLong("before",before).putLong("after",after).commit();
        Log.i(TAG,(why.length()==0?"reset":StatsResetPolicy.SMALL.equals(why)?"small, left alone":"not reset: "+why)+", batterystats.bin "+before+" -> "+after+" B");
    }

    /** batteryinfo (Android 4.2's name, the car's) or batterystats (4.4+): dump with --reset --write; its reply, or null. */
    private static String dump(Context c)throws Exception{
        java.lang.reflect.Method get=Class.forName("android.os.ServiceManager").getMethod("getService",String.class);
        IBinder service=(IBinder)get.invoke(null,"batteryinfo");
        if(service==null)service=(IBinder)get.invoke(null,"batterystats");
        if(service==null)return null;
        File out=new File(c.getCacheDir(),"stats_reset.txt");
        FileOutputStream o=new FileOutputStream(out);
        try{service.dump(o.getFD(),new String[]{"--reset","--write"});}finally{o.close();}
        byte[] reply=new byte[(int)Math.min(out.length(),4096)];
        FileInputStream in=new FileInputStream(out);
        try{int n=in.read(reply);return n<=0?"":new String(reply,0,n,"UTF-8");}finally{in.close();out.delete();}
    }

    private static long size(){return FILE.exists()?FILE.length():-1;}   // /data/system is searchable: the size, not the contents
    private static String bootId(){
        try{BufferedReader r=new BufferedReader(new FileReader("/proc/sys/kernel/random/boot_id"));try{String s=r.readLine();return s==null?"":s.trim();}finally{r.close();}}
        catch(Exception e){return "";}
    }
    private static String property(String key){
        try{Object v=Class.forName("android.os.SystemProperties").getMethod("get",String.class).invoke(null,key);return v==null?"":v.toString();}
        catch(Exception e){return "";}
    }
}
