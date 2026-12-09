import com.veloster.vehicle.BuildOrder;
import java.io.File;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 폰으로 차 앱 업데이트: which build is the later one (BuildOrder, the phone's and the car's one rule). The same build, an
 *  older and a newer test, over the new year, 정식 ↔ test, with and without the commit time, the versionCode first, and the
 *  commit time read out of an APK. */
public final class BuildOrderTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String no(String car,long carBuilt,String file,long fileBuilt){return BuildOrder.refuse(car,6,carBuilt,file,6,fileBuilt);}
    static final long T=1796774400L;   // 2026-12-09 00:00 UTC
    static final long H=3600,D=86400;

    public static void main(String[] a)throws Exception{
        // the same build
        check("이미 같은 버전 test-1209-2d37e430".equals(no("test-1209-2d37e430",T,"test-1209-2d37e430",T)),"the same test build");
        check("이미 같은 버전 v1.29.6".equals(no("v1.29.6",0,"v1.29.6",0)),"the same release");
        // versionCode before any name
        check("낮은 버전".equals(BuildOrder.refuse("test-1209-aaaa1111",6,T,"test-1210-bbbb2222",5,T+D)),"a lower versionCode, whatever the names");
        check(BuildOrder.refuse("test-1210-bbbb2222",6,T+D,"test-1209-aaaa1111",7,T)==null,"a higher versionCode goes");

        // test onto test, both with their commit time: the same day decided by the hour
        check("차보다 이전 버전".equals(no("test-1209-2d37e430",T+15*H,"test-1209-8669809d",T+9*H)),"an older test of the same day");
        check(no("test-1209-8669809d",T+9*H,"test-1209-2d37e430",T+15*H)==null,"a newer test of the same day");
        check("차보다 이전 버전".equals(no("test-1209-2d37e430",T,"test-1201-0123abcd",T-8*D)),"an older test");
        // the time wins over a name that says otherwise (a commit of 12-08 built as a test on 12-09 does not exist, but the name is not asked)
        check(no("test-1209-2d37e430",T,"test-1208-0123abcd",T+H)==null,"commit time, not the name's day");

        // test onto test without a commit time (a car or a file from before 12-09): the names' days
        check("차보다 이전 버전".equals(no("test-1209-2d37e430",0,"test-1205-0123abcd",0)),"older by its day");
        check(no("test-1205-0123abcd",0,"test-1209-2d37e430",T)==null,"newer by its day (the car has no time)");
        check("차보다 이전 버전".equals(no("test-1209-2d37e430",T,"test-1205-0123abcd",0)),"older by its day (the file has no time)");
        check(no("test-1209-8669809d",0,"test-1209-2d37e430",T)==null&&BuildOrder.order("test-1209-8669809d",0,"test-1209-2d37e430",T)==0,"the same day, no time on one side: cannot tell, goes");

        // over the new year: the names have no year
        check(no("test-1230-0123abcd",0,"test-0102-89abcdef",0)==null,"December → January is later");
        check("차보다 이전 버전".equals(no("test-0102-89abcdef",0,"test-1230-0123abcd",0)),"January → December is older");
        check(no("test-0228-0123abcd",0,"test-0301-89abcdef",0)==null&&"차보다 이전 버전".equals(no("test-0301-89abcdef",0,"test-0229-0123abcd",0)),"around the leap day");
        check(no("test-1230-0123abcd",T+21*D,"test-0102-89abcdef",T+24*D)==null&&"차보다 이전 버전".equals(no("test-0102-89abcdef",T+24*D,"test-1230-0123abcd",T+21*D)),"over the new year by commit time");
        check("차보다 이전 버전".equals(no("test-0102-89abcdef",T+389*D,"test-1230-0123abcd",T+21*D)),"a year apart: only the commit time knows (the names alone would say later)");

        // 정식 ↔ 정식
        check(no("v1.29.5",0,"v1.29.6",0)==null&&"차보다 이전 버전".equals(no("v1.29.6",0,"v1.29.5",0))&&no("v1.9.9",0,"v1.10.0",0)==null,"releases by their numbers");
        check("차보다 이전 버전".equals(no("v1.29.6",T,"v1.29.5",T+D)),"releases by their numbers even against the time");
        // 정식 car ← test: never held back
        check(no("v1.29.6",0,"test-1209-2d37e430",T)==null&&no("v1.29.6",T,"test-1201-0123abcd",T-8*D)==null,"a test build onto a release: goes");
        // test car ← 정식: by commit time; without it, let through as before
        check(no("test-1209-2d37e430",T,"v1.30.0",T+D)==null,"a later release onto a test build");
        check("차보다 이전 버전".equals(no("test-1209-2d37e430",T,"v1.29.6",T-D)),"an older release onto a test build");
        check(no("test-1209-2d37e430",0,"v1.29.6",0)==null&&no("test-1209-2d37e430",T,"v1.29.6",0)==null,"a release without a commit time onto a test build: cannot tell, goes");

        // names that are neither: cannot tell
        check(no("1.5-i18n",0,"ci",0)==null&&BuildOrder.order("ci",0,"test-1209-2d37e430",0)==0&&no(null,0,"v1.29.6",0)==null,"other names");
        check(BuildOrder.order("test-1340-0123abcd",0,"test-1209-2d37e430",0)==0,"not a date");

        // the commit time out of an APK
        File dir=java.nio.file.Files.createTempDirectory("buildorder").toFile(),with=new File(dir,"with.apk"),without=new File(dir,"without.apk"),junk=new File(dir,"junk.apk");
        zip(with,"1796828400\n");zip(without,null);zip(junk,"soon");
        check(BuildOrder.built(with)==1796828400L&&BuildOrder.built(without)==0&&BuildOrder.built(junk)==0&&BuildOrder.built(new File(dir,"none.apk"))==0,"assets/built read; none, junk, no file: 0");
        System.out.println("PASS: BuildOrderTest");
    }
    static void zip(File f,String built)throws Exception{
        ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f));
        try{z.putNextEntry(new ZipEntry("classes.dex"));z.write(1);
            if(built!=null){z.putNextEntry(new ZipEntry(BuildOrder.BUILT));z.write(built.getBytes("US-ASCII"));}}
        finally{z.close();}
    }
}
