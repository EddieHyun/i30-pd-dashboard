package com.i30pd.seconddisplay;

/** 폰 엔진음's decisions (PhoneSound): where it may sound and how loud. No Android: host-tested. */
public final class PhoneSoundRule {
    private PhoneSoundRule(){}
    /** AudioDeviceInfo.TYPE_BLUETOOTH_A2DP. */
    static final int A2DP=8;
    /** The phone's sound goes to the car and nowhere else. type, addr: where the track plays now; car: the car's address;
     *  linked: the A2DP devices connected. A hidden address (newer Android) counts only when the car is the one device. */
    static boolean toCar(int type,String addr,String car,java.util.Collection<String> linked){
        if(type!=A2DP||car==null||!linked.contains(car))return false;
        return car.equalsIgnoreCase(addr)||(addr==null||addr.isEmpty()||addr.contains("XX"))&&linked.size()==1;
    }
    /** How old the values are: since the line before the last, so a slow heartbeat of old ones (0.9 s apart) reads as old. */
    static final long FRESH_MS=400,GONE_MS=1000;
    static float fresh(long age){return age<=FRESH_MS?1:age>=GONE_MS?0:(GONE_MS-age)/(float)(GONE_MS-FRESH_MS);}
    /** Under other apps' sound: usages (AudioAttributes.USAGE_*) of what plays now, mode AudioManager.getMode(). */
    static final float DUCK=.25f;
    static float under(int[] usages,int mode){
        if(mode!=0)return 0;   // ringing, a call, a call by an app
        float g=1;for(int u:usages){if(u==2||u==3||u==6||u==4)return 0;   // voice call, its signals, ringtone, alarm
            if(u==11||u==12||u==16)g=DUCK;}   // spoken: accessibility, navigation guidance, assistant
        return g;
    }
    /** Both would sound: an older car app does not answer psound and its own engine sound is on. */
    static boolean both(boolean acked,Object carSound){return !acked&&Boolean.TRUE.equals(carSound);}
    /** PhoneEngine.level after 5 s that took load of the time to make them: a step lighter before it runs dry. */
    public static int lighter(int level,double load){return load>.7&&level<2?level+1:level;}
    /** A gain's next step: the whole way in 120 ms at least. */
    static float step(float now,float want,int frames,int rate){float d=frames/(rate*.12f);return now<want?Math.min(want,now+d):Math.max(want,now-d);}
}
