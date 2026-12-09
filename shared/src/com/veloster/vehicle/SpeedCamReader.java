package com.veloster.vehicle;

import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * Follows the stock navigation's log for its speed-camera lines (SpeedCam) while anyone holds the car data
 * (VehicleDash.engine): `logcat -v time Navi:I *:S`, so logcat itself drops every other tag. READ_LOGS is granted to the
 * platform-signed app. Off with NAVI_ON (정식) or the file /sdcard/i30pd_nocam (실차 A/B). A daemon thread of its own.
 */
final class SpeedCamReader {
    private static volatile Thread thread;private static volatile Process proc;
    private SpeedCamReader(){}

    static synchronized void set(boolean on){
        if(!on){thread=null;Process p=proc;proc=null;if(p!=null)p.destroy();SpeedCam.set(SpeedCam.NONE,0);return;}
        if(!SettingsLayout.NAVI_ON||thread!=null)return;
        if(new java.io.File(android.os.Environment.getExternalStorageDirectory(),"i30pd_nocam").exists())return;
        Thread t=new Thread("speedcam"){public void run(){
            int fails=0;
            while(thread==this){
                Process p=null;
                try{p=new ProcessBuilder("logcat","-v","time","Navi:I","*:S").redirectErrorStream(true).start();proc=p;
                    if(thread!=this)break;
                    BufferedReader in=new BufferedReader(new InputStreamReader(p.getInputStream(),"UTF-8"));
                    long since=System.currentTimeMillis()-2000;java.util.Calendar cal=java.util.Calendar.getInstance();boolean logged=false;
                    String line;
                    while(thread==this&&(line=in.readLine())!=null){
                        if(line.indexOf("[Camera][")<0)continue;
                        cal.setTimeInMillis(System.currentTimeMillis());if(SpeedCam.stamp(line,cal)<since)continue;   // the buffer's old lines
                        SpeedCam.State s=SpeedCam.parse(line);if(s==null)continue;
                        SpeedCam.set(s,SystemClock.elapsedRealtime());
                        if(!logged){logged=true;android.util.Log.i("VehicleDash","CAM first "+s.limit+" km/h "+(s.section()?"section":"camera"));}
                    }
                }catch(Throwable e){if(fails++<3)android.util.Log.w("VehicleDash","CAM logcat: "+e);}
                finally{if(p!=null)p.destroy();}
                if(thread==this)SystemClock.sleep(5000);   // logcat ended (killed, buffer reset): again in a while
            }
        }};
        t.setDaemon(true);thread=t;t.start();
    }
}
