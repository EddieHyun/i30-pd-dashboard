"""My Apps' 화면 밝기 service (from upstream d0a8ce99) against a small stock display stand-in: nothing written until it is
switched on, the stock mode and level back when it is off, a change in the stock settings wins, an unfinished restore is retried."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import ROOT, STUBS, java_tools

EXTRA = {
"android/os/Handler.java": '''package android.os;
public class Handler {
 public static Runnable task;public static long delay;
 public boolean postDelayed(Runnable r,long ms){assert task==null;task=r;delay=ms;return true;}
 public void removeCallbacks(Runnable r){if(task==r)task=null;}
 public static void fire(){Runnable r=task;task=null;r.run();}
}''',
"android/os/SystemClock.java": '''package android.os;public class SystemClock {public static void sleep(long ms){}}''',
"com/hkmc/setup/VideoSetupManager.java": '''package com.hkmc.setup;
public class VideoSetupManager {
 public static VideoSetupListener listener;public static int mode,level=500,writes;public static boolean missing,reject;
 public VideoSetupManager(android.content.Context c){if(missing)throw new NoClassDefFoundError();}
 public void addListener(VideoSetupListener l){assert listener==null;listener=l;}
 public void removeListener(VideoSetupListener l){assert listener==l;listener=null;}
 public int getDim(){return mode;}public int getLastManualBrightLevel(){return level;}public int getMinManualBrightLevel(){return 10;}
 public boolean getIlluminateStatus(){return true;}
 public void setDim(int value){if(!reject){mode=value;listener.onDimChanged(value);}}
 public void setManualBrightness(int value){level=value;writes++;}
}''',
}
HARNESS = '''package com.veloster.carplayhub;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import com.hkmc.setup.VideoSetupManager;
import static com.veloster.carplayhub.BrightnessService.*;

public final class BrightnessRuntimeHarness {
    private static final Context app=new Context();
    private static BrightnessService service;
    private static void dispatch(int expected){
        Intent intent=Context.env.lastStarted;
        assert intent.component==BrightnessService.class;
        if(service==null){
            service=new BrightnessService();
            service.onCreate();
        }
        assert service.onStartCommand(intent,0,Context.env.starts)==expected;
        if(expected==Service.START_NOT_STICKY)destroy();
    }
    private static void destroy(){
        service.onDestroy();
        service=null;
        assert VideoSetupManager.listener==null&&Handler.task==null;
        assert Context.env.receiver==null;
    }
    private static void boot(){
        BrightnessService.restore(app);   // BootRestore.run: after boot and an update of this app
    }

    public static void main(String[] args){
        boot();
        for(int i=0;i<3;i++)adjust(app,i,650);
        assert Context.env.starts==0&&VideoSetupManager.writes==0;
        VideoSetupManager.missing=true;
        choose(app,true);
        dispatch(Service.START_NOT_STICKY);
        assert status==Status.UNAVAILABLE&&!enabled(app)&&!pending(app);
        VideoSetupManager.missing=false;
        choose(app,true);
        dispatch(Service.START_STICKY);
        assert enabled(app)&&status==Status.ACTIVE&&VideoSetupManager.mode==3&&VideoSetupManager.level==650;
        int starts=Context.env.starts;
        adjust(app,(profile+1)%3,500);
        assert Context.env.starts==starts;
        adjust(app,profile,740);
        dispatch(Service.START_STICKY);
        adjust(app,profile,750);
        dispatch(Service.START_STICKY);
        assert VideoSetupManager.writes==1;
        Handler.fire();
        assert VideoSetupManager.level==750&&VideoSetupManager.writes==2;
        for(int i=0;i<10;i++)VideoSetupManager.listener.onIlluminateStatusChanged(true);
        Handler.fire();
        assert VideoSetupManager.writes==2;
        destroy();

        // Reconnect after late OEM startup without replacing the saved pre-control mode.
        VideoSetupManager.missing=true;
        boot();
        dispatch(Service.START_STICKY);
        assert Handler.delay==1500;
        Handler.fire();
        assert Handler.delay==3000;
        VideoSetupManager.missing=false;
        Handler.fire();
        assert enabled(app)&&VideoSetupManager.listener!=null&&VideoSetupManager.writes==2;
        VideoSetupManager.reject=true;
        choose(app,false);
        dispatch(Service.START_NOT_STICKY);
        assert status==Status.RESTORE_FAILED&&pending(app)&&!enabled(app);
        VideoSetupManager.reject=false;
        boot();
        dispatch(Service.START_NOT_STICKY);
        assert status==Status.STOCK&&VideoSetupManager.mode==0&&!pending(app);
        assert VideoSetupManager.level==500&&VideoSetupManager.writes==3;   // the stock level is back
        starts=Context.env.starts;
        boot();
        assert Context.env.starts==starts;

        // An external mode change must never be followed by a write back to MANUAL.
        choose(app,true);
        dispatch(Service.START_STICKY);
        VideoSetupManager.mode=2;
        VideoSetupManager.listener.onDimChanged(2);
        Handler.fire();
        assert status==Status.OVERRIDDEN&&!enabled(app)&&VideoSetupManager.mode==2;
        destroy();
        System.out.println("PASS: My Apps brightness lifecycle, coalescing, retry, interrupted restore, user override");
    }
}
'''


class BrightnessRuntimeTests(unittest.TestCase):
    def test_service_lifecycle(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder)
            keep = ("android/content/", "android/app/", "android/util/", "android/view/", "android/graphics/", "android/os/", "android/widget/", "com/veloster/vehicle/")
            files = {k: v for k, v in STUBS.items() if k.startswith(keep)}
            files.update(EXTRA)
            files["com/veloster/carplayhub/BrightnessRuntimeHarness.java"] = HARNESS
            sources = []
            for relative, contents in files.items():
                path = base / relative
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(contents, encoding="utf-8")
                sources.append(path)
            sources += [ROOT / "compile-stubs/src/com/hkmc/setup/VideoSetupListener.java", ROOT / "shared/src/com/veloster/vehicle/DayPhase.java"]
            sources += [ROOT / "apps/hub/src/com/veloster/carplayhub" / (n + ".java") for n in ("BrightnessService", "BrightnessProfiles", "OemDisplay")]
            compiled = subprocess.run([javac, "-encoding", "UTF-8", "--release", "8", "-Xlint:-options", "-d", folder, *map(str, sources)],
                                      capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            subprocess.run([java, "-ea", "-cp", folder, "com.veloster.carplayhub.BrightnessRuntimeHarness"], check=True, timeout=60)


if __name__ == "__main__":
    unittest.main()
