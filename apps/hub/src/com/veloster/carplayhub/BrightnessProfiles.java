package com.veloster.carplayhub;

import com.veloster.vehicle.DayPhase;
import java.util.Calendar;

/** 화면 밝기 (from upstream d0a8ce99): the head unit's own manual brightness set by daylight, day with lights and night.
 *  Levels are the PD stock units: 0..1000, a tenth shown (the stock video app: its screen shows get / 10, steps 10, stops at
 *  1000). The Veloster's 10..100 sent here would be 1..10 %. No Android: host-tested. */
final class BrightnessProfiles {
    static final int DAY=0, LIGHTS=1, NIGHT=2, MANUAL=3;
    static final int MIN=100, MAX=1000, STEP=10;
    static final int[] DEFAULTS={800,550,300};

    /** A level the stock screens could have set. */
    private static boolean stock(int level,int minimum){return level>0&&level>=minimum&&level<=MAX;}
    static int clamp(int level){return Math.max(MIN,Math.min(MAX,level));}

    static int select(int month,int minute,boolean daylightSignal){
        if(minute<DayPhase.sunrise(month)||minute>=DayPhase.sunset(month))return NIGHT;
        // The stock illumination setup selects its day setting when the signal is true.
        return daylightSignal?DAY:LIGHTS;
    }

    /** Schedule one transition, including tomorrow's possibly different month. */
    static long nextChange(Calendar now){
        Calendar next=(Calendar)now.clone();
        int month=now.get(Calendar.MONTH)+1,minute=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
        int target;
        if(minute<DayPhase.sunrise(month))target=DayPhase.sunrise(month);
        else if(minute<DayPhase.sunset(month))target=DayPhase.sunset(month);
        else{
            next.add(Calendar.DATE,1);
            target=DayPhase.sunrise(next.get(Calendar.MONTH)+1);
        }
        next.set(Calendar.HOUR_OF_DAY,target/60);
        next.set(Calendar.MINUTE,target%60);
        next.set(Calendar.SECOND,0);
        next.set(Calendar.MILLISECOND,0);
        return next.getTimeInMillis()-now.getTimeInMillis();
    }

    interface Display {
        int mode();
        int minimum();
        int level();
        boolean daylight();
        void setMode(int mode);
        void setLevel(int value);
        void close();
    }

    interface Backup {
        boolean save(int mode,int level);
    }

    enum Result { APPLIED, OVERRIDDEN, UNAVAILABLE, FAILED }
    private int lastApplied=-1;
    int active=-1;

    Result apply(Display display,Backup backup,Calendar now,int[] levels){
        int mode=display.mode(),minimum=display.minimum(),current=display.level();
        if(mode<0||mode>MANUAL||minimum<0||minimum>=MAX||current<0)return Result.UNAVAILABLE;
        // A change made in the stock settings takes precedence over a running profile.
        if(lastApplied>=0&&(mode!=MANUAL||current!=lastApplied))return Result.OVERRIDDEN;
        int profile=select(now.get(Calendar.MONTH)+1,now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE),
                           display.daylight());
        int target=Math.max(minimum,clamp(levels[profile]));
        if(backup!=null){
            boolean valid=stock(current,minimum);   // the stock level may be under our MIN: kept as it is
            if(mode==MANUAL&&!valid)return Result.UNAVAILABLE;
            if(!backup.save(mode,valid?current:-1))return Result.FAILED;
        }
        if(mode!=MANUAL){
            display.setMode(MANUAL);
            if(display.mode()!=MANUAL)return Result.FAILED;
        }
        if(mode!=MANUAL||current!=target){
            // A rejected/partial write is not an external override. Allow rollback to the backup.
            lastApplied=-1;
            display.setLevel(target);
        }
        if(display.mode()!=MANUAL||display.level()!=target)return Result.FAILED;
        active=profile;
        lastApplied=target;
        return Result.APPLIED;
    }

    /** Leave the OEM day/night adjustments untouched. A different stock mode wins even on exit. */
    boolean restore(Display display,int originalMode,int originalLevel){
        int mode=display.mode();
        if(mode<0||mode>MANUAL||originalMode<0||originalMode>MANUAL)return false;
        if(mode!=MANUAL)return true;
        int current=display.level();
        if(lastApplied>=0&&stock(current,0)&&current!=lastApplied)return true;
        try{
            if(current!=originalLevel&&stock(originalLevel,display.minimum()))display.setLevel(originalLevel);
        }finally{
            // Returning to an automatic mode matters even if manual-level restoration failed.
            if(originalMode!=MANUAL)display.setMode(originalMode);
        }
        if(originalMode==MANUAL)return stock(originalLevel,0)&&display.level()==originalLevel;
        return display.mode()==originalMode;
    }

    int level(){return lastApplied;}
}
