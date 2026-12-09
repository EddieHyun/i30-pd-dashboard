package com.veloster.vehicle;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Which of two dashboard builds is the later one (폰으로 차 앱 업데이트, owner 12-09). The phone asks before it sends
 *  (CarUpdate.refuse) and the car before it takes and before it installs (BtInstall.offer): one rule, here. Plain Java,
 *  host-tested (BuildOrderTest).
 *
 *  versionCode stays the same between builds (the head unit refuses a lower one on reinstall), so the order is in the build's
 *  name (v1.29.6, test-1209-2d37e430) and in its commit time: assets/built in the APK (scripts/build.py, seconds since 1970),
 *  whose sha256 the signed manifest names. The manifest itself cannot carry it: the My Apps and dashboards already installed
 *  take exactly its lines and fields (UsbBundle.verify). Builds before 12-09 have no time: 0, then the names decide.
 *
 *  The rule (the file onto the car), under one versionCode:
 *  - the same name: refused;
 *  - 정식 onto 정식: only a later version;
 *  - test onto 정식: never held back (trying the test channel is the owner's choice);
 *  - test onto test, 정식 onto test: by commit time when both have one, an older one refused; without it two test names by
 *    their MMDD (no year: read as within half a year of each other, so 1230 → 0102 is later), the same day or a 정식 name:
 *    cannot tell, let through as before. */
public final class BuildOrder {
    private BuildOrder(){}
    public static final String BUILT="assets/built";

    /** v1.20.3 (or 1.20.3) as one number; -1 for any other name (a test build). */
    public static long release(String n){
        if(n==null||!n.matches("v?[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}"))return -1;
        String[] p=(n.startsWith("v")?n.substring(1):n).split("\\.");return Long.parseLong(p[0])*1000000+Long.parseLong(p[1])*1000+Long.parseLong(p[2]);}
    private static final int[] BEFORE={0,31,60,91,121,152,182,213,244,274,305,335};   // days before each month, February with 29
    /** test-MMDD-hash: the day of a 366-day year, 1..366; -1 for any other name. */
    static int day(String n){
        if(n==null||!n.matches("test-[0-9]{4}-[0-9a-f]{4,40}"))return -1;
        int m=Integer.parseInt(n.substring(5,7)),d=Integer.parseInt(n.substring(7,9));
        return m<1||m>12||d<1||d>31?-1:BEFORE[m-1]+d;}

    /** The file against the car's build: -1 older, 1 later (or let through by the rule), 0 cannot tell. */
    public static int order(String car,long carBuilt,String file,long fileBuilt){
        long c=release(car),f=release(file);
        if(c>=0&&f>=0)return f>c?1:f<c?-1:0;
        if(c>=0)return 1;
        if(carBuilt>0&&fileBuilt>0)return fileBuilt<carBuilt?-1:1;
        int a=day(car),b=day(file);
        // ponytail: no year in the name, so half a year each way; builds since 12-09 carry their commit time and stop above
        if(a>0&&b>0&&a!=b)return ((b-a)%366+366)%366<183?1:-1;
        return 0;
    }
    /** Why this file does not go onto this car (the phone's and the car's screens show it), or null: it may. */
    public static String refuse(String car,int carCode,long carBuilt,String file,int fileCode,long fileBuilt){
        if(fileCode<carCode)return "낮은 버전";
        if(fileCode>carCode)return null;
        if(file!=null&&file.equals(car))return "이미 같은 버전 "+file;
        return order(car,carBuilt,file,fileBuilt)<0?"차보다 이전 버전":null;
    }
    /** An APK's commit time (assets/built), seconds; 0 when it has none (a build before 12-09) or cannot be read. */
    public static long built(File apk){
        try{ZipFile z=new ZipFile(apk);
            try{ZipEntry e=z.getEntry(BUILT);if(e==null)return 0;
                InputStream in=z.getInputStream(e);byte[] b=new byte[24];int n=0;
                try{for(int k;n<b.length&&(k=in.read(b,n,b.length-n))>0;)n+=k;}finally{in.close();}
                return Math.max(0,Long.parseLong(new String(b,0,n,"US-ASCII").trim()));}
            finally{z.close();}}
        catch(IOException e){return 0;}catch(RuntimeException e){return 0;}
    }
}
