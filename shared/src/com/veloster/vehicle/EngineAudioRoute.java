package com.veloster.vehicle;

import android.content.Context;
import com.hkmc.media.MicomAudioManager;
import com.hkmc.media.StreamTypeParameter;

/** 음악과 섞기 (from upstream 6095b96b · 9ae46ddd · 67d589cf): an app-owned alert channel (createStreamType) mixed beside the
 *  music source at the same priority, so a continuous engine sound does not take the alarm or navi path over the music.
 *  Upstream checked it on the Veloster's V141. Ours (HYUNDAIA V141 automotive.odex, 2026-12-19): StreamTypeParameter
 *  CHANNEL_TTS 4, CREATESTREAM_TYPE_TTS_BEEP_NAVI_PRIORITY 1000, TYPE_TTS_BEEP 0x3c, TYPE_GROUP_NAVI 0x32,
 *  VolumeGroup.VOLUMEGROUP_VOICE_GUIDANCE 0x26, SoundPriorityOption.SAME_MIX_AV_NAVI 3: the same. The allocated id (from
 *  0x44) and the mix itself are not tried in our car yet; anything different and EngineSound goes back to route 0. */
final class EngineAudioRoute {
    static final int PCM_STREAM=5; // STREAM_NOTIFICATION, independent of the selected music source
    private static final int CHANNEL=4,REQUEST_TYPE=1000,TYPE=0x3c,GROUP=0x32;
    private static final int VOICE_VOLUME=0x26,PRIORITY_SAME=3; // V141; Gen5W's voice volume group differs
    private final MicomAudioManager manager;
    private final String owner;
    private final int type;
    private boolean refused;

    private EngineAudioRoute(Context context){
        manager=new MicomAudioManager(context);
        owner=context.getPackageName()+".engine";
        type=manager.createStreamType(owner,CHANNEL,REQUEST_TYPE);
        // Allocated IDs start at 0x44. Never configure or close a built-in music/navigation source.
        if(type<0x44||type>0x43+1000)throw new IllegalStateException("No private audio channel");
        StreamTypeParameter p=parameters();
        p.setSoundPriority(PRIORITY_SAME);
        p.setMuteMain(false);
        manager.setStreamTypeParameter(type,p);
        if(!manager.setStreamTypeVolumeGroup(type,VOICE_VOLUME)||!configured(parameters()))
            throw new IllegalStateException("Audio mix settings were not accepted");
        // Keep the firmware's speaker position and every global/source volume unchanged.
    }

    static EngineAudioRoute prepare(Context context){
        try{return new EngineAudioRoute(context);}
        catch(RuntimeException|LinkageError e){
            android.util.Log.w("VehicleDash","Engine sound: private mix unavailable",e);return null;
        }
    }
    int type(){return type;}
    Object router(){return manager;}

    private StreamTypeParameter parameters(){
        StreamTypeParameter p=manager.getStreamTypeParameter(type);
        if(p==null||!owner.equals(p.getName())||p.getChannel()!=CHANNEL||p.getType()!=TYPE||p.getTypeGroup()!=GROUP)
            throw new IllegalStateException("Engine channel identity changed");
        return p;
    }
    private boolean configured(StreamTypeParameter p){
        return p.getSoundPriority()==PRIORITY_SAME&&!p.isMuteMain()&&p.getVolumeGroup()==VOICE_VOLUME;
    }
    boolean start(){
        if(refused)return false;
        boolean started=false;
        try{
            if(!configured(parameters()))throw new IllegalStateException("Engine mix changed");
            started=manager.startAudio(type);
            if(!started){refused=true;return false;}
            if(!configured(parameters()))throw new IllegalStateException("Engine mix changed during start");
            return true;
        }catch(RuntimeException|LinkageError e){
            // A confirmed start belongs to us; a false/ambiguous start must never end another route.
            if(started)close();
            refused=true;android.util.Log.w("VehicleDash","Engine sound: mix start refused",e);return false;
        }
    }
    void close(){
        if(refused)return;
        try{parameters();manager.endAudio(type);}
        catch(RuntimeException|LinkageError e){
            refused=true;android.util.Log.w("VehicleDash","Engine sound: mix close refused",e);
        }
    }
}
