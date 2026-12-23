package com.i30pd.seconddisplay;

import android.media.AudioManager;
import com.veloster.vehicle.PhoneEngine;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.VehicleProfile;
import java.util.Map;

/** 재생 엔진음 (owner 12-10): the phone's own engine (폰 엔진음, PhoneVoice, owner 12-23; never the car's) driven by the recording's rpm, pedal, boost and gear while one plays; 재생 바's button, off by default, the
 *  choice kept (prefs replay_sound). Quiet while paused or dragged; stops when the app goes behind or the replay ends. The
 *  media volume; other apps' sound ducks under it while it plays, and it goes quiet when one takes the sound (a call, the
 *  navigation). The rpm is the recording's at any speed (2×, 4×: the same pitch, only sooner). The demo drive too (owner
 *  12-10: its rpm, pedal, boost and gear, the same choice). */
final class ReplaySound implements AudioManager.OnAudioFocusChangeListener {
    private final MainActivity a;private volatile Thread player;private volatile float duck=1;
    ReplaySound(MainActivity a){this.a=a;}
    boolean on(){return a.prefs.getBoolean("replay_sound",false);}
    void toggle(){a.prefs.edit().putBoolean("replay_sound",!on()).apply();sync();}
    /** The thread to match: on, a recording or the demo playing, the app in front. Any thread (the line thread stops a replay). */
    synchronized void sync(){
        java.io.File f=a.replayFile;boolean want=on()&&f!=null&&a.front;
        if(want&&player==null){final Thread t=new Thread("replay-sound"){public void run(){play(this);}};player=t;t.start();}
        else if(!want&&player!=null)player=null;
    }
    @Override public void onAudioFocusChange(int c){
        duck=c==AudioManager.AUDIOFOCUS_GAIN?1:c==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK?.3f:0;}
    private void play(final Thread me){
        AudioManager am=(AudioManager)a.getSystemService(android.content.Context.AUDIO_SERVICE);a.phoneSound.settings();
        duck=am.requestAudioFocus(this,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED?1:0;
        final double vol=com.veloster.vehicle.SettingsLayout.SOUND_DEFAULT[0]/100.0;   // the default: the phone's own volume does the rest
        try{new EnginePlay(){
            boolean on(){return player==me;}
            Map<String,Object> voice(){return a.phoneSound.voice();}
            private double val(Map<String,Double> v,int i,double none){Double d=v.get(Telemetry.LABELS[i]);return d==null?none:d;}
            void render(PhoneEngine en,Map<String,Object> voice,short[] pcm){
                VehicleProfile prof=a.remote.model.profile();Map<String,Double> v=a.values;en.volume=vol*duck;
                boolean quiet=a.replayPaused||a.replayHold||!a.fresh()||a.phoneSound.previewing();   // paused, dragged or 미리듣기: the engine off
                en.render(voice,quiet?Double.NaN:val(v,0,Double.NaN),val(v,9,0)/100,val(v,Telemetry.BOOST,Double.NaN),val(v,7,0),(int)Math.round(val(v,8,-1)),prof.redline,prof.trans==VehicleProfile.Trans.DCT,pcm);}
        }.run(a);}finally{am.abandonAudioFocus(this);}
    }
}
