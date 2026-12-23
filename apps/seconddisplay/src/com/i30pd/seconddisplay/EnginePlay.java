package com.i30pd.seconddisplay;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import com.veloster.vehicle.PhoneEngine;
import java.util.Map;

/** PhoneEngine on the phone's own output, at the media volume: 재생 엔진음 (ReplaySound) and 미리듣기 (SoundSheet). */
abstract class EnginePlay {
    abstract boolean on();
    /** The sound's settings; another map: changed. */
    abstract Map<String,Object> voice();
    /** The next block into pcm. */
    abstract void render(PhoneEngine en,Map<String,Object> voice,short[] pcm);
    /** Until on() is false. The calling thread's; its writes keep the pace. */
    @SuppressWarnings("deprecation")
    final void run(MainActivity a){
        PhoneEngine en=null;AudioTrack t=null;short[] pcm=null;int loud=0,made=0;
        try{while(on()){Map<String,Object> v=voice();
            if(en==null||en.other(v)){if(en!=null)en.close();stop(t);t=null;en=PhoneEngine.open(v);pcm=new short[en.block*en.channels];
                int mask=en.channels==2?AudioFormat.CHANNEL_OUT_STEREO:AudioFormat.CHANNEL_OUT_MONO,min=AudioTrack.getMinBufferSize(en.rate,mask,AudioFormat.ENCODING_PCM_16BIT);
                t=new AudioTrack(AudioManager.STREAM_MUSIC,en.rate,mask,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,pcm.length*2*4),AudioTrack.MODE_STREAM);
                if(t.getState()!=AudioTrack.STATE_INITIALIZED){a.toast("소리 재생 실패");return;}
                t.play();}
            render(en,v,pcm);
            if(a.phoneSound.fake||a.phoneSound.silent){   // a test: made, never heard
                for(short x:pcm)loud=Math.max(loud,Math.abs(x));java.util.Arrays.fill(pcm,(short)0);
                if((made+=en.block)>=2*en.rate){android.util.Log.i(MainActivity.TAG,"engine play: "+(en.synth()?"synthesizer":"old sound")+" "+en.rate+" Hz, peak "+loud+", not heard (test)");made=loud=0;}}
            if(t.write(pcm,0,pcm.length)<0)return;
        }}catch(RuntimeException e){android.util.Log.w(MainActivity.TAG,"engine play",e);}
        finally{stop(t);if(en!=null)en.close();}
    }
    private static void stop(AudioTrack t){if(t!=null){try{t.stop();}catch(IllegalStateException e){/* never started */}t.release();}}
}
