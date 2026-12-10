package com.i30pd.seconddisplay;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import com.veloster.vehicle.EngineSynth;
import com.veloster.vehicle.SoundSettings;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.VehicleProfile;
import java.util.Map;

/** 재생 엔진음 (owner 12-10): the car's engine sound (EngineSynth, the engine and exhaust the car last sent, else the
 *  defaults; the car's 엔진 사운드 끔 or 엔진음 0 % never silences it here: SoundSettings.voice) driven by the recording's rpm, pedal, boost and gear while one plays; 재생 바's button, off by default, the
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
    @SuppressWarnings("deprecation")
    private void play(Thread me){
        final int blk=512;AudioTrack tr=null;AudioManager am=(AudioManager)a.getSystemService(android.content.Context.AUDIO_SERVICE);
        duck=am.requestAudioFocus(this,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED?1:0;
        try{
            int min=AudioTrack.getMinBufferSize(EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
            tr=new AudioTrack(AudioManager.STREAM_MUSIC,EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,blk*2*3),AudioTrack.MODE_STREAM);
            if(tr.getState()!=AudioTrack.STATE_INITIALIZED){a.toast("소리 재생 실패");return;}
            tr.play();
            EngineSynth s=new EngineSynth();SoundSettings.voice(a.sound.draftMap(),s);   // the car's engine, exhaust and effects, never its off or 0 % (owner 12-10); its volume is the car speaker's, so the default here (the phone's own volume does the rest)
            double vol=com.veloster.vehicle.SettingsLayout.SOUND_DEFAULT[0]/100.0;float[] f=new float[blk];short[] pcm=new short[blk];
            String rpmK=Telemetry.LABELS[0],gearK=Telemetry.LABELS[8],pedalK=Telemetry.LABELS[9],boostK=Telemetry.LABELS[Telemetry.BOOST];
            while(player==me){
                VehicleProfile prof=a.remote.model.profile();s.redline=prof.redline;
                if(a.replayPaused||a.replayHold||duck<=0||!a.fresh())java.util.Arrays.fill(f,0);   // paused, dragged, or the sound taken: quiet
                else{Map<String,Double> v=a.values;Double rpm=v.get(rpmK),ped=v.get(pedalK),bst=v.get(boostK),g=v.get(gearK);
                    s.set(rpm!=null?rpm:Double.NaN,ped!=null?ped/100.0:0,bst!=null?bst:0,g!=null?(int)Math.round(g):-1,prof.trans==VehicleProfile.Trans.DCT);
                    s.render(f,0,blk,vol*duck);}
                for(int i=0;i<blk;i++)pcm[i]=(short)Math.round(Math.max(-1,Math.min(1,f[i]))*32767);
                tr.write(pcm,0,blk);   // blocks: the track's pace
            }
        }catch(RuntimeException e){android.util.Log.w(MainActivity.TAG,"replay sound",e);}
        finally{if(tr!=null){try{tr.stop();}catch(IllegalStateException e){/* never started */}tr.release();}am.abandonAudioFocus(this);}
    }
}
