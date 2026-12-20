package com.veloster.vehicle;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.SystemClock;

/**
 * Plays EngineSynth from the shared Telemetry. On this head unit an app's PCM reaches the amplifier only after the
 * micom opens a path for it (MicomAudioService.startAudio; AudioService never asks), which is why the first version,
 * a plain media-stream AudioTrack, was silent in the car. ROUTES (firmware analysis; tried in the car 2026-11-03): the
 * navi mix channel (Android STREAM_NAVI 12, plays over radio and music) as a system alarm, the only one that sounds
 * (front speakers, no bass), or as a navi sound effect; the main channel as a music source; and the plain media
 * stream without the micom. The last three were silent. Silent in reverse and without fresh rpm.
 */
final class EngineSound implements Runnable {
    /** Android stream and micom stream type per route (SettingsLayout.SOUND_ROUTES names them). */
    private static final int STREAM_NAVI=12;   // android.media.AudioSystem.STREAM_NAVI on this firmware
    private static final int[] ROUTE_STREAM={STREAM_NAVI,STREAM_NAVI,AudioManager.STREAM_MUSIC,AudioManager.STREAM_MUSIC};
    private static final int[] ROUTE_MICOM={0x41,0x40,0x31,-1};   // SYSTEM_ALARM, NAVI_SOUNDEFFECT, MY_MUSIC, none
    /** 음악과 섞기 (EngineAudioRoute, from upstream 6095b96b): the 5th route, its own channel at the same priority as the music.
     *  Not usable (another firmware, the channel's identity or settings not as expected, no micom listener): route 0. */
    static final int MIX=4;
    private static final int BLOCK=512;   // about 46 ms at 11.025 kHz on top of the 40..80 ms hscan rate
    /** MIX writes blocks of 256 and asks for 4 of them (2048 B, from upstream 9ae46ddd · 67d589cf): its notification output
     *  takes buffers smaller than the music output's 4096 B that getMinBufferSize reports (1024 B starved in the Veloster);
     *  refused, the minimum. About 116 ms ahead instead of 232. Only on MIX: route 0 is the navi output. */
    private static final int MIX_BUFFER=BLOCK/2*2*4;
    /** 소리 반응 속도 "빠름": blocks of 256 (23 ms) and a buffer of 2 blocks instead of 512 and 4, so the sound is written about
     *  70 ms instead of 139 ms ahead. The risk is a gap when the UI thread stalls (the draw takes 40..130 ms here), which is why
     *  it is a switch; read when the thread starts, so changing it restarts the thread. */
    static volatile boolean fast;
    /** 안내·통화 양보 (SoundYield.OFF / DUCK / STOP) and 속도 따라 키우기 level (0..3). The mode is read when the thread
     *  starts (OFF keeps the old path: startAudio once, endAudio at the end), so changing it restarts the thread. */
    static volatile int yieldMode,boostLevel;
    /** 소리 위치 (SettingsLayout.SOUND_PLACES: 앞 · 전체 · 뒤, owner 12-20, default 전체). Route 0 at 앞 is the alarm channel as before
     *  (the firmware's front); 전체 and 뒤 play on our own channel (MIX) with that speaker position, back to route 0 when it is not
     *  usable. Read when the thread starts, so changing it restarts the thread. */
    static final int PLACE_FRONT=0,PLACE_ALL=1,PLACE_REAR=2;
    static volatile int place=PLACE_ALL;
    private static final int[] PLACE_POSITION={EngineAudioRoute.FRONT,EngineAudioRoute.ALL,EngineAudioRoute.REAR};
    private final Context context;
    private final Telemetry data;
    private volatile Thread thread;
    private volatile float volume=.7f;
    private int route=-1;
    /** A one-shot beep (ShiftBeep.pcmMix, already at EngineSynth.RATE, mono) mixed into the stream so a shift beep is
     *  heard over the engine sound: the car's single alarm path carries only one AudioTrack, so a second one is masked
     *  by this stream. One object per beep: a new beep can never be continued or cleared with the old one's position. */
    private static final class Beep{final short[] pcm;final float gain;int pos;Beep(short[] p,float g){pcm=p;gain=g;}}   // pos: the audio thread's alone
    private final java.util.concurrent.atomic.AtomicReference<Beep> beep=new java.util.concurrent.atomic.AtomicReference<Beep>();
    /** The thread ended by itself (AudioTrack refused, a write error): route() says off, so a beep takes its own track,
     *  and play() tries again RETRY_MS on (soundTick calls it 20 times a second). */
    private volatile boolean dead;private volatile long diedAt;private static final long RETRY_MS=3000;
    /** The micom path this stream holds open (-1 = none): ShiftBeep's own track must not close it under us when its beep ends. */
    static volatile int pathType=-1;
    EngineSound(Context context,Telemetry data){this.context=context;this.data=data;}
    /** One per process (2026-11-30): the dashboard view and the floating window drive the same synth, so 엔진 사운드 = 항상
     *  plays without the view and the two never play at once (play() is idempotent per route). Cheap until play() starts its thread. */
    private static EngineSound one;
    static synchronized EngineSound shared(Context c,Telemetry data){if(one==null)one=new EngineSound(c.getApplicationContext(),data);return one;}
    /** The route playing (-1 = off). */
    synchronized int route(){return dead||thread==null?-1:route;}   // no thread (a recording without its pack): off, so a beep takes its own track
    void volume(int percent){volume=Math.max(0,Math.min(200,percent))/100f;}   // up to 200 %: EngineSynth drives the extra into the soft clip
    /** Queue a beep to ride on the next blocks of the engine stream at gain g (0..2, above 1 clips harder). A new beep replaces one still playing. */
    void mixBeep(short[] pcm,float g){beep.set(new Beep(pcm,Math.max(0,Math.min(ShiftGuide.Beep.MAX_VOL/100f,g))));}
    /** Engine and exhaust (EngineSynth tables), pop rate / turbo whistle / blow-off in percent of the voice's own, and
     *  the latency compensation in ms. Picked up by the audio thread on its next block. */
    private volatile EngineSynth.Voice voice=EngineSynth.voice(0,0);
    private volatile double popRate=1,turboVol=1,bovVol=1,lead=.08;
    void voice(int engine,int exhaust){voice=EngineSynth.voice(engine,exhaust);rec=engine-EngineSynth.engines()==RecordedEngine.IDS.length?LOOPS:recorded(engine);}   // SettingsLayout.SOUND_LOOPS
    /** 녹음 엔진음 (from upstream 1662568e, RecordedEngine): the engines after the synth's in SettingsLayout.SOUND_ENGINES are the
     *  NEMESIS recordings (-1: the synth). A recording plays only from the pack the phone brought (EnginePackIn); without it,
     *  nothing (never the synth instead). Changing it or a new pack restarts the thread (play). */
    private volatile int rec=-1;private int startedRec=-1,startedGen;
    /** rec for 4기통 터보 · 물리 모델: the synth (engine 0's voice) with LoopEngine's built-in pack from the APK's assets. */
    static final int LOOPS=-2;
    static int recorded(int engine){int k=engine-EngineSynth.engines();return k>=0&&k<RecordedEngine.IDS.length?k:-1;}
    private volatile double engineMix=1;
    /** 엔진음 in percent: the engine itself against the turbo whistle and blow-off (0 = only those). */
    void engineMix(int percent){engineMix=Math.max(0,Math.min(100,percent))/100.0;}
    /** 시험 effects in percent (0 = off): limiter, upshift crack, downshift bubble; the pop window in percent (100 = as before). */
    private volatile double limiterVol,crackVol,bubbleVol,popLen=1;
    void trialFx(int limiterPercent,int crackPercent,int bubblePercent,int popLenPercent){limiterVol=limiterPercent/100.0;crackVol=crackPercent/100.0;bubbleVol=bubblePercent/100.0;popLen=popLenPercent/100.0;}
    /** True while REV 미리 듣기 drives the sound (the settings dim nothing on it; for the log and tests). */
    static volatile boolean revActive;
    void trims(int popPercent,int turboPercent,int bovPercent,int leadMs){popRate=popPercent/100.0;turboVol=turboPercent/100.0;bovVol=bovPercent/100.0;lead=leadMs/1000.0;}

    /** Idempotent. route -1 stops. A new route stops the old thread first, so its endAudio never closes the new path. */
    synchronized void play(int r){
        if(dead){if(r>=0&&SystemClock.uptimeMillis()-diedAt<RETRY_MS)return;dead=false;thread=null;route=-1;}
        int k=rec,g=EnginePackIn.gen;
        if(r==route&&(r<0||k==startedRec&&g==startedGen))return;
        Thread old=thread;thread=null;
        if(old!=null){old.interrupt();try{old.join(500);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
        route=r;startedRec=k;startedGen=g;
        if(k>=0&&r>=0&&!EngineSamplePack.installed(EngineSamplePack.folder(context.getFilesDir())))return;   // no pack: silent until one comes (gen)
        if(r>=0&&r<=MIX){thread=new Thread(this,"engine-sound");thread.start();}
    }

    public void run(){
        // Default, not THREAD_PRIORITY_AUDIO: on this head unit the audio band (-16) preempted the cluster's own
        // drawing and the whole UI stuttered. The stream buffer below is large enough to ride out the lower priority.
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);
        int r=route,mode=yieldMode,pl=Math.max(0,Math.min(PLACE_POSITION.length-1,place));
        if(r==0&&pl!=PLACE_FRONT)r=MIX;   // 전체 · 뒤: our own channel with the speaker position
        Object router=null;AudioTrack track=null;EngineAudioRoute mix=null;
        SoundYield yield=null;MicomListener ears=null;boolean open=false;double lastGain=0;int micom=-1;
        try{
            RecordedEngine recorded=null;int chosen=rec;
            if(chosen>=0){recorded=EngineSamplePack.open(EngineSamplePack.folder(context.getFilesDir()),chosen);   // every PCM by its SHA-256
                android.util.Log.i("VehicleDash","Engine recording: "+RecordedEngine.NAMES[chosen]);}
            LoopEngine loops=null;
            if(chosen==LOOPS){long t0=SystemClock.uptimeMillis();final android.content.res.AssetManager am=context.getAssets();
                loops=LoopEngine.open(new EngineSamplePack.Files(){public java.io.InputStream open(String name)throws java.io.IOException{return am.open(LoopEngine.ASSETS+"/"+name);}});   // every PCM by its SHA-256
                android.util.Log.i("VehicleDash","Engine loops: "+LoopEngine.ID+" read in "+(SystemClock.uptimeMillis()-t0)+" ms");}
            if(r==MIX){   // its own channel needs the micom's ownership events (opened on ACT_OPEN, given up when another takes it)
                mix=EngineAudioRoute.prepare(context,PLACE_POSITION[pl]);
                if(mix!=null){yield=new SoundYield(mode);ears=MicomListener.register(yield,mix.type());if(ears==null){mix=null;yield=null;}}
                if(mix==null){r=0;android.util.Log.w("VehicleDash","Engine sound: the music mix is not usable here, route 0 instead");}}
            micom=mix!=null?mix.type():ROUTE_MICOM[r];int stream=mix!=null?EngineAudioRoute.PCM_STREAM:ROUTE_STREAM[r];
            if(mix==null)yield=mode==SoundYield.OFF?null:new SoundYield(mode);
            int min=AudioTrack.getMinBufferSize(EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
            final int blk=mix!=null||fast?BLOCK/2:BLOCK;
            int bytes=mix!=null?MIX_BUFFER:Math.max(min,blk*2*(fast?2:4));
            track=new AudioTrack(stream,EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,bytes,AudioTrack.MODE_STREAM);
            if(track.getState()!=AudioTrack.STATE_INITIALIZED&&bytes<min){   // a firmware that refuses the smaller buffer: the minimum
                track.release();bytes=min;track=new AudioTrack(stream,EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,bytes,AudioTrack.MODE_STREAM);}
            if(track.getState()!=AudioTrack.STATE_INITIALIZED){android.util.Log.w("VehicleDash","Engine sound: AudioTrack not initialised, stream "+stream);return;}
            long aheadMs=(bytes/2+blk)*1000L/EngineSynth.RATE;   // write blocks on a full buffer: this far ahead
            if(mix!=null)router=mix.router();
            else{
                if(yield!=null){ears=MicomListener.register(yield,micom);if(ears==null)yield=null;}   // no listener: as with 양보 off
                if(yield==null){if(micom>=0){router=startMicom(context,micom);if(router!=null)pathType=micom;}}
                else{router=micom>=0?newRouter(context):null;if(router==null)open=true;}}   // no path to manage: only the gain follows the voices
            track.play();
            android.util.Log.i("VehicleDash","Engine sound on: route "+r+" stream "+stream+" micom 0x"+Integer.toHexString(micom)+" min buffer "+min+" block "+blk+" buffer "+bytes+" B ahead "+aheadMs+" ms"
                +(mix!=null?" position "+PLACE_POSITION[pl]+" 0x207 mode "+EngineAudioRoute.mode(PLACE_POSITION[pl]):micom==0x41?" position 3 (firmware) 0x207 mode 3":""));
            EngineSynth.Voice playing=voice;EngineSynth synth=new EngineSynth(EngineSynth.RATE,playing);synth.loops=loops;float[] f=new float[blk];short[] pcm=new short[blk];int flames=0;
            RevPreview rev=new RevPreview();boolean revOn=false;
            long cost=0;int made=0;   // the synth's own CPU time (this thread's, not the wait behind the drawing), logged every 30 s of sound: the head unit's figure, which a PC cannot give
            while(thread==Thread.currentThread()){
                long now=SystemClock.elapsedRealtime();EngineSynth.voiced=volume>0;
                Telemetry.Sample rpm=data.sample(0,now),pedal=data.sample(9,now),boost=data.sample(Telemetry.BOOST,now),
                    selector=data.sample(Telemetry.GEAR_SELECTOR,now);
                Telemetry.Sample gear=data.sample(8,now);
                boolean reverse=selector.valid&&(int)selector.value==1||gear.valid&&(int)gear.value==14;   // DCT lever R, or 6MT reverse
                boolean live=rpm.valid&&rpm.ageMs<=1000&&!reverse;
                Telemetry.Sample speed=data.sample(7,now);
                VehicleProfile prof=data.profile();
                // REV 미리 듣기: only standing still on the car's own speed (the dashboard's, never the navi's); moving, or the
                // button let go and the virtual engine back at idle, hands straight back to the real values.
                boolean still=speed.valid&&speed.ageMs<=2000&&speed.value<0.5;
                if(!still)RevPreview.held=false;
                boolean revHeld=RevPreview.held&&volume>0;
                if(revHeld&&!revOn){rev.reset();rev.rpm=live?Math.max(RevPreview.IDLE,rpm.value):RevPreview.IDLE;revOn=true;}
                if(revOn){rev.step(blk/(double)EngineSynth.RATE,revHeld,prof.redline);if(!still||!revHeld&&rev.gear==1&&rev.rpm<RevPreview.IDLE+150)revOn=false;}
                revActive=revOn;
                float vol=volume*(float)SoundYield.speedBoost(boostLevel,speed.valid?speed.value:Double.NaN);
                long t0=android.os.Debug.threadCpuTimeNanos();
                synth.limiterVol=limiterVol;synth.crackVol=crackVol;synth.bubbleVol=bubbleVol;synth.popLen=popLen;synth.redline=prof.redline;
                if(revOn)synth.set(rev.rpm,rev.pedal,rev.boost,rev.gear,true);
                else{boolean dct=prof.trans==VehicleProfile.Trans.DCT;
                    synth.set(live?rpm.value:Double.NaN,pedal.valid?pedal.value/100.0:0,boost.valid?boost.value:0,gear.valid?(int)gear.value:-1,dct);}
                if(recorded!=null)recorded.render(f,0,blk,revOn?rev.rpm:live?rpm.value:Double.NaN,revOn?rev.pedal:pedal.valid?pedal.value/100.0:0,vol);   // pitch = the real rpm
                else{
                    if(voice!=playing){playing=voice;synth.use(playing);}
                    synth.popRate=popRate;synth.turboVol=turboVol;synth.bovVol=bovVol;synth.lead=lead;synth.engineVol=engineMix;
                    synth.render(f,0,blk,vol);}
                cost+=android.os.Debug.threadCpuTimeNanos()-t0;
                if(yield!=null){   // the path follows the head unit's voices (SoundYield): open, closed, taken back
                    long up=SystemClock.uptimeMillis();
                    if(router!=null){int act=yield.tick(up,(live||revOn)&&volume>0||beep.get()!=null,lastGain);
                        if(act==SoundYield.ACT_OPEN||act==SoundYield.ACT_REGRAB){yield.ownStartCalled(up);boolean ok=mix!=null?mix.start():micomStart(router,micom);
                            if(act==SoundYield.ACT_OPEN)yield.openResult(ok,up);else yield.regrabResult(ok,up);open=ok;if(ok)pathType=micom;
                            android.util.Log.i("VehicleDash","Engine sound: "+(act==SoundYield.ACT_OPEN?"open":"regrab")+" "+ok);}
                        else if(act==SoundYield.ACT_CLOSE){
                            pathType=-1;if(open&&!yield.skipEnd(up)){yield.ownEndCalled(up);if(mix!=null)mix.close();else endMicom(router,micom);}
                            if(open)android.util.Log.i("VehicleDash","Engine sound: closed, voices "+yield.activeSources(up));
                            open=false;}}
                    double g=open?yield.gain(up):0,g0=lastGain;lastGain=g;   // closed: silent, so nothing leaks into a voice's channel
                    if(g<1||g0<1)for(int i=0;i<blk;i++)f[i]*=(float)(g0+(g-g0)*(i+1)/blk);   // ramp across the block: no zipper
                }
                if((made+=blk)>=30*EngineSynth.RATE){android.util.Log.i("VehicleDash","Engine sound: "+cost/1000000*EngineSynth.RATE/made+" ms of CPU per s of sound, rpm "+(rpm.valid?(int)rpm.value:-1));cost=0;made=0;}
                if(synth.flames!=flames){flames=synth.flames;if(volume>0)EngineSynth.flameAt=now+aheadMs;}
                Beep bm=beep.get();   // with 양보 on, a beep waits for the path (opened for it on the next block) and is dropped while a voice speaks
                if(bm!=null&&yield!=null&&!open){if(yield.yielding(SystemClock.uptimeMillis()))beep.compareAndSet(bm,null);bm=null;}
                if(bm!=null){int bp=bm.pos;float bg=bm.gain;short[] bq=bm.pcm;
                    for(int i=0;i<blk&&bp<bq.length;i++,bp++){f[i]=ShiftGuide.Beep.soft(f[i]+(bq[bp]/32000f)*bg);}
                    bm.pos=bp;if(bp>=bq.length)beep.compareAndSet(bm,null);}
                for(int i=0;i<blk;i++)pcm[i]=(short)Math.round(f[i]*32000);
                // MODE_STREAM write blocks on a full buffer and paces the loop; a negative return is an error, not
                // back-pressure, so stop rather than spin the CPU rewriting a dead track.
                int w=track.write(pcm,0,blk);
                if(w<0){android.util.Log.w("VehicleDash","Engine sound: AudioTrack.write "+w+", stopping");break;}
            }
        }catch(RuntimeException|java.io.IOException e){android.util.Log.e("VehicleDash","Engine sound stopped",e);}
        finally{
            EngineSynth.voiced=false;pathType=-1;
            if(thread==Thread.currentThread()){diedAt=SystemClock.uptimeMillis();dead=true;android.util.Log.w("VehicleDash","Engine sound: the thread ended by itself, again in "+RETRY_MS+" ms");}
            if(track!=null){try{track.stop();}catch(IllegalStateException ignored){/* never started */}track.release();}
            if(ears!=null)ears.unregister();
            if(router!=null&&(yield==null||open&&!yield.skipEnd(SystemClock.uptimeMillis()))){if(mix!=null)mix.close();else endMicom(router,micom);}
        }
    }

    /** MicomAudioManager lives in the head unit's automotive library; anywhere else this logs and plays unrouted. */
    static Object startMicom(Context context,int type){
        Object m=newRouter(context);
        if(m!=null)micomStart(m,type);
        return m;
    }
    static Object newRouter(Context context){
        try{return new com.hkmc.media.MicomAudioManager(context);}
        catch(LinkageError|RuntimeException e){android.util.Log.w("VehicleDash","Engine sound: no micom audio router",e);return null;}
    }
    static boolean micomStart(Object router,int type){
        try{boolean ok=((com.hkmc.media.MicomAudioManager)router).startAudio(type);
            android.util.Log.i("VehicleDash","Engine sound: micom startAudio(0x"+Integer.toHexString(type)+") = "+ok);return ok;}
        catch(LinkageError|RuntimeException e){android.util.Log.w("VehicleDash","Engine sound: startAudio failed",e);return false;}
    }

    /**
     * IMicomAudioStateChangeListener by hand (raw binder to com.hkmc.micom.audiosetup, registerListener 3 /
     * unregisterListener 4, V141): the head unit's voices start and end, and AudioStart / AudioEnd per stream type,
     * fed to SoundYield. Every event is logged ("Engine sound: micom ...") so a drive shows what this firmware
     * really sends. Calls arrive oneway on binder threads.
     */
    static final class MicomListener extends android.os.Binder {
        private static final String SVC="com.hkmc.micom.audiosetup",DESC="com.hkmc.media.IMicomAudioService",LDESC="com.hkmc.media.IMicomAudioStateChangeListener";
        private final SoundYield yield;private final int ownType;private android.os.IBinder svc;
        private MicomListener(SoundYield y,int own){yield=y;ownType=own;attachInterface(null,LDESC);}
        /** null when the service is missing (not this head unit) or refuses: the sound then plays as with 양보 off */
        static MicomListener register(SoundYield y,int ownType){
            MicomListener l=new MicomListener(y,ownType);
            try{l.svc=(android.os.IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,SVC);
                if(l.svc==null||!l.call(3))return null;
                android.util.Log.i("VehicleDash","Engine sound: micom listener registered, own type 0x"+Integer.toHexString(ownType));return l;}
            catch(Exception|LinkageError e){android.util.Log.w("VehicleDash","Engine sound: no micom listener",e);return null;}
        }
        void unregister(){call(4);}
        private boolean call(int code){
            android.os.Parcel d=android.os.Parcel.obtain(),r=android.os.Parcel.obtain();
            try{d.writeInterfaceToken(DESC);d.writeStrongBinder(this);svc.transact(code,d,r,0);r.readException();return true;}
            catch(Exception e){android.util.Log.w("VehicleDash","Engine sound: micom listener call "+code,e);return false;}
            finally{d.recycle();r.recycle();}
        }
        @Override protected boolean onTransact(int code,android.os.Parcel data,android.os.Parcel reply,int flags){
            if(code==INTERFACE_TRANSACTION){if(reply!=null)reply.writeString(LDESC);return true;}
            try{data.enforceInterface(LDESC);}catch(RuntimeException e){return false;}
            long now=SystemClock.uptimeMillis();String what;
            try{
                String src=SoundYield.source(code);
                if(src!=null){boolean start=SoundYield.isStart(code);yield.source(src,start,now);what=(start?"start ":"end ")+src;}
                else if(code==SoundYield.CB_AUDIO_START||code==SoundYield.CB_AUDIO_END){
                    int t=data.readInt();boolean start=code==SoundYield.CB_AUDIO_START;String ev=(start?"AudioStart 0x":"AudioEnd 0x")+Integer.toHexString(t);
                    if(t==ownType){int who=yield.ownType(start,now);what=ev+" own "+(who==SoundYield.OURS?"ours":who==SoundYield.RESTORE?"restore":"foreign");}
                    else if(SoundYield.yieldsFor(t)){yield.source("a"+t,start,now);what=ev;}
                    else what=ev+" ignored";}
                else what="cb 0x"+Integer.toHexString(code);
            }catch(RuntimeException e){what="cb 0x"+Integer.toHexString(code)+" "+e;}
            android.util.Log.i("VehicleDash","Engine sound: micom "+what+" gain "+Math.round(yield.gain(now)*100)+"%");
            return true;
        }
    }
    static void endMicom(Object router,int type){
        try{boolean ok=((com.hkmc.media.MicomAudioManager)router).endAudio(type);android.util.Log.i("VehicleDash","Engine sound: micom endAudio(0x"+Integer.toHexString(type)+") = "+ok);}
        catch(LinkageError|RuntimeException e){android.util.Log.w("VehicleDash","Engine sound: endAudio failed",e);}
    }
}
