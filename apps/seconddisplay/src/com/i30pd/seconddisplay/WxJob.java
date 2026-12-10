package com.i30pd.seconddisplay;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import java.io.File;
import java.io.IOException;

/** 날씨 미리 받기 (owner 12-10): every 3 hours with a network, the app open or not, the forecast for the car's last cell
 *  (WxFetch), so a phone with Wi-Fi only at home still has the morning's when it reaches the car. Scheduled again at every
 *  start (no boot permission). No network, an error, a 429: quietly nothing, the next turn tries again. */
public final class WxJob extends JobService {
    static final int ID=3071;static final long EVERY_MS=3*3600_000L;
    static final String FILE="wx.json",CELL="wx_cell",GOT_CELL="wx_got_cell",GOT_AT="wx_got_at";
    public boolean onStartJob(final JobParameters p){
        new Thread("wx-job"){public void run(){try{fetch(getApplicationContext());}finally{jobFinished(p,false);}}}.start();return true;}
    public boolean onStopJob(JobParameters p){return false;}

    static void schedule(Context c){
        if(Build.VERSION.SDK_INT<21)return;   // JobScheduler: Android 5+; older phones fetch while the app is open
        try{JobScheduler js=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(js==null)return;
            for(JobInfo j:js.getAllPendingJobs())if(j.getId()==ID&&j.getIntervalMillis()==EVERY_MS)return;   // already set: its turn kept
            js.schedule(new JobInfo.Builder(ID,new ComponentName(c,WxJob.class)).setPeriodic(EVERY_MS).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());}
        catch(RuntimeException e){Log.i(MainActivity.TAG,"WX schedule: "+e);}
    }
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("sd",0);}
    private static final Polite POLITE=new Polite();private static String ua;
    /** A forecast for the car's last cell when one is due (WxFetch.due); true when a new one was kept. Not the UI thread. */
    static synchronized boolean fetch(Context c){
        SharedPreferences p=prefs(c);String cell=p.getString(CELL,null);long now=System.currentTimeMillis();
        if(!WxFetch.due(cell,p.getString(GOT_CELL,null),p.getLong(GOT_AT,0),now))return false;
        try{byte[] b=get(c,WxFetch.url(cell));String json=new String(b,"UTF-8");
            if(WxFetch.carLine(json,cell,now/1000,now/1000)==null){Log.i(MainActivity.TAG,"WX answer not usable ("+b.length+" B)");return false;}
            File f=new File(c.getFilesDir(),FILE),t=new File(c.getFilesDir(),FILE+".new");
            java.io.FileOutputStream o=new java.io.FileOutputStream(t);try{o.write(b);}finally{o.close();}
            if(!t.renameTo(f)){f.delete();if(!t.renameTo(f))throw new IOException("rename");}
            p.edit().putString(GOT_CELL,cell).putLong(GOT_AT,now).apply();
            Log.i(MainActivity.TAG,"WX kept "+b.length+" B");return true;}   // the cell is not logged (weather_probe.md 3장)
        catch(IOException|RuntimeException e){Log.i(MainActivity.TAG,"WX fetch: "+e.getClass().getSimpleName());return false;}   // offline, TLS on an old phone, a timeout: quiet
    }
    /** The kept forecast as the car's line, or null (none, too old, not for the cell the car is in now). */
    static String carLine(Context c){
        SharedPreferences p=prefs(c);long now=System.currentTimeMillis(),at=p.getLong(GOT_AT,0);String g=p.getString(GOT_CELL,null),cell=p.getString(CELL,null);
        if(g==null||!g.equals(cell)||!WxFetch.fresh(at,now))return null;
        try{File f=new File(c.getFilesDir(),FILE);if(f.length()>256*1024)return null;
            java.io.FileInputStream in=new java.io.FileInputStream(f);byte[] b;try{b=new byte[(int)f.length()];int o=0;while(o<b.length){int r=in.read(b,o,b.length-o);if(r<0)break;o+=r;}}finally{in.close();}
            return WxFetch.carLine(new String(b,"UTF-8"),g,at/1000,now/1000);}
        catch(IOException e){return null;}
    }
    private static byte[] get(Context c,String url)throws IOException{
        String host=new java.net.URL(url).getHost();long t=android.os.SystemClock.uptimeMillis();
        if(POLITE.blocked(host,t))throw new IOException("waiting (HTTP 429)");
        if(ua==null){String v="";try{v=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception e){/* none */}ua=Polite.ua(v);}
        java.net.HttpURLConnection h=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
        try{h.setConnectTimeout(15000);h.setReadTimeout(30000);h.setUseCaches(false);h.setRequestProperty("User-Agent",ua);
            int code=h.getResponseCode();
            if(Polite.limited(code)){POLITE.limit(host,android.os.SystemClock.uptimeMillis(),h.getHeaderField("Retry-After"));throw new IOException("HTTP "+code);}
            if(code!=200)throw new IOException("HTTP "+code);
            java.io.InputStream in=h.getInputStream();java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
            try{while((n=in.read(buf))>0){o.write(buf,0,n);if(o.size()>256*1024)throw new IOException("too big");}}finally{in.close();}
            return o.toByteArray();}
        finally{h.disconnect();}
    }
}
