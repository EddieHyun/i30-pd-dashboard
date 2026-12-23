package com.veloster.carplayhub;

import android.content.Context;
import com.hkmc.setup.VideoSetupListener;
import com.hkmc.setup.VideoSetupManager;

/** The stock display service (from upstream d0a8ce99); optional automotive classes stay out of the other classes. On the PD
 *  setDim / setManualBrightness change what getDim / getLast... answer at once (VideoSetupService), illuminate true = day. */
final class OemDisplay implements BrightnessProfiles.Display {
    private final VideoSetupManager manager;
    private final VideoSetupListener listener;

    OemDisplay(Context context,final Runnable changed){
        manager=new VideoSetupManager(context);
        listener=new VideoSetupListener(){
            public void onDimChanged(int mode){changed.run();}
            public void onIlluminateStatusChanged(boolean day){changed.run();}
        };
        manager.addListener(listener);
    }

    public int mode(){return manager.getDim();}
    public int minimum(){return manager.getMinManualBrightLevel();}
    public int level(){return manager.getLastManualBrightLevel();}
    public boolean daylight(){return manager.getIlluminateStatus();}
    public void setMode(int mode){manager.setDim(mode);}
    public void setLevel(int level){manager.setManualBrightness(level);}
    public void close(){manager.removeListener(listener);}
}
