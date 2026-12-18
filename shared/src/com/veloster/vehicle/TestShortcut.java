package com.veloster.vehicle;

/** 시험용 바로가기 (owner 12-18, docs/TEST_SHORTCUTS.md): the plain-Java parts both apps' adb commands share. The commands come
 *  only from adb (a receiver behind the DUMP permission: the shell and the system hold it, no ordinary app). Host-tested. */
public final class TestShortcut {
    private TestShortcut(){}
    public static final String TAG="I30TEST";

    /** "set key value": the value in the type the key has now (none yet: true/false, a whole number, a decimal, else text). */
    public static Object typed(Object old,String v){
        if(old instanceof Boolean||old==null&&(v.equals("true")||v.equals("false")))return Boolean.valueOf(v);
        if(old instanceof Long)return Long.valueOf(v);
        if(old instanceof Integer||old==null&&v.matches("-?\\d+"))return Integer.valueOf(v);
        if(old instanceof Float||old==null&&v.matches("-?\\d*\\.\\d+"))return Float.valueOf(v);
        return v;
    }

    /** "launch": one made-up standing start (드래그 · 기록 · 풀가속 on a K88 or an emulator, where no hscan comes): 1.5 s held on
     *  the brake in D, full throttle through the gears for 12 s (0-100 in about 8 s), then braking to a stop. */
    public static final float LAUNCH_END_S=18;
    /** The Telemetry signals at() gives, in order: rpm, speed, EMS gear, pedal %, brake bar, long G, lever (3 = D), brake switch. */
    public static final int[] LAUNCH_SIGS={0,7,8,9,10,12,Telemetry.GEAR_SELECTOR,Telemetry.BRAKE_SWITCH};
    private static final float HOLD_S=1.5f,PULL_S=12,BRAKE_KMHS=30;
    private static final int[] RPM_PER_KMH={133,80,56,43,35,29,25};   // a 7DCT-like ladder: 1st to 46 km/h at 6,200 rpm
    public static float launchKmh(float t){
        if(t<HOLD_S)return 0;float u=t-HOLD_S;
        if(u<=PULL_S)return (float)(200*(1-Math.exp(-u/11)));
        return Math.max(0,launchKmh(HOLD_S+PULL_S)-(u-PULL_S)*BRAKE_KMHS);
    }
    public static int gear(float kmh){for(int g=0;g<RPM_PER_KMH.length;g++)if(kmh*RPM_PER_KMH[g]<=6200)return g+1;return RPM_PER_KMH.length;}
    /** The values at t s in (LAUNCH_SIGS' order). */
    public static float[] launchAt(float t){
        float v=launchKmh(t);boolean pull=t>=HOLD_S&&t<=HOLD_S+PULL_S;int g=gear(v);
        float rpm=pull?Math.max(2800,v*RPM_PER_KMH[g-1]):Math.max(850,v*RPM_PER_KMH[g-1]);
        float dvdt=pull?(float)(200/11.0*Math.exp(-(t-HOLD_S)/11)):v>0?-BRAKE_KMHS:0;   // km/h per s
        return new float[]{rpm,v,g,pull?100:0,pull?0:t<HOLD_S?15:60,dvdt/3.6f/9.81f,3,pull?0:1};
    }
}
