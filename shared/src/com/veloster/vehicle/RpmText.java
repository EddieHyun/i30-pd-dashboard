package com.veloster.vehicle;

/**
 * 설정 → 언어 · 단위 → RPM 숫자 단위 (owner 12-06): every rpm number a screen prints is rounded to the nearest multiple of
 * one step, 1 / 5 / 10 / 50 (default 10), the same on every screen and the floating window. Only the printed digits: needles,
 * bars, graphs, shift alerts and stored records keep the raw rpm, and fixed scale labels (7000, x1000) stay as they are.
 * Saved as "rpm_step"; anything else read back is 10. No Android: host-tested (RpmTextTest).
 */
public final class RpmText {
    private RpmText(){}
    public static final int[] STEPS={1,5,10,50};
    public static final int DEFAULT=10;
    public static volatile int step=DEFAULT;
    /** s when it is one of STEPS, else DEFAULT. */
    public static int valid(int s){for(int x:STEPS)if(x==s)return s;return DEFAULT;}
    public static void set(int s){step=valid(s);}
    /** The step after the current one (the settings row cycles). */
    public static int next(){for(int i=0;i<STEPS.length;i++)if(STEPS[i]==step)return STEPS[(i+1)%STEPS.length];return DEFAULT;}
    /** rpm rounded to the nearest multiple of the step (halves up); NaN stays NaN. */
    public static float step(float rpm){
        if(Float.isNaN(rpm))return rpm;int s=step;
        return (float)(Math.floor(rpm/(double)s+0.5)*s);
    }
}
