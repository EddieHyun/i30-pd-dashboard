package com.veloster.vehicle;

/** Entry motion of the 드래그 · 카세트 · 레트로 9종 screens (from upstream af19dfe3 DashMotion, its entry part only): the clock
 *  of one short entrance after the screen changes, and two easing helpers. Never interpolates a displayed number or warning. */
final class DashMotion {
    static final long ENTRY_MS=1080, DRAG_ENTRY_MS=1440;
    private int entering=-1;
    private long entryStart=-1;
    private float phase=1;

    void enter(int screen){entering=screen;entryStart=-1;phase=0;}
    void cancelEntry(){entering=-1;entryStart=-1;phase=1;}
    boolean entering(int screen){return entering>=0&&entering==screen;}
    float phase(){return phase;}
    /** Start on the first drawn frame. False (and done) once the entrance is over. */
    boolean advance(int screen,long now){
        if(!entering(screen))return false;
        if(entryStart<0)entryStart=now;
        long age=now-entryStart;
        long duration=screen==ClusterPicker.DRAG||screen==ClusterPicker.TRIPLE?DRAG_ENTRY_MS:ENTRY_MS;
        if(age>=duration||age<0){cancelEntry();return false;}
        phase=age/(float)duration;
        return true;
    }
    /** Fraction of travel left in a staggered reveal. Clamped so the rest pose is exact. */
    static float remaining(float t,float delay,float length){
        float u=1-Math.min(1,Math.max(0,(t-delay)/length));
        return u*u*u;
    }
    /** A light traverses the bezel and returns, without moving a sensor needle. */
    static float sweep(float t){
        float f=Math.max(0,Math.min(1,t));
        f=f<.54f?f/.54f:(1-f)/.46f;
        return f*f*(3-2*f);
    }
}
