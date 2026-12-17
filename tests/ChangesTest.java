import com.veloster.vehicle.Changes;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 업데이트 내역 (Changes): the summaries file read per app, what is shown once after an update (not on a first install, not for
 *  the same build again, the builds above the one seen, at most five), the last five for the settings, the summaries out of
 *  an APK, and the repository's own docs/changes.txt through the same reader. */
public final class ChangesTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String ids(List<Changes.Entry> l){StringBuilder b=new StringBuilder();for(Changes.Entry e:l)b.append(e.id).append(' ');return b.toString().trim();}
    static boolean korean(String s){for(char c:s.toCharArray())if(c>=0xac00&&c<=0xd7a3)return true;return false;}

    public static void main(String[] a)throws Exception{
        String text="# a comment\r\n\r\n[car v1.3.0] 2026-12-09\r\n새 화면 | New screen\r\n고침 · 둘 | Fix · two\r\n"
            +"[phone 0.21] 2026-12-09\n폰 줄 | Phone line\n"
            +"[car test-1208b] 2026-12-08\n셋 | Three\n[car test-1208a] 2026-12-08\n넷 | Four\n[car v1.2.9] 2026-12-07\n다섯 | Five\n"
            +"[car v1.2.8] 2026-12-06\n여섯 | Six\n[car v1.2.7] 2026-12-05\n일곱 | Seven\nnot a line\n[broken\n";
        List<Changes.Entry> car=Changes.parse(text,Changes.CAR),phone=Changes.parse(text,Changes.PHONE);
        check(ids(car).equals("v1.3.0 test-1208b test-1208a v1.2.9 v1.2.8 v1.2.7"),"the car's builds, file order: "+ids(car));
        check(ids(phone).equals("0.21")&&phone.get(0).ko.get(0).equals("폰 줄")&&phone.get(0).en.get(0).equals("Phone line"),"the phone's own");
        Changes.Entry top=car.get(0);
        check(top.date.equals("2026-12-09")&&top.ko.size()==2&&top.lines(true).get(1).equals("고침 · 둘")&&top.lines(false).get(1).equals("Fix · two"),"both languages, CRLF trimmed");
        check(car.get(5).ko.size()==1,"a line without the bar and a broken header are skipped");
        check(Changes.parse(null,Changes.CAR).isEmpty()&&Changes.parse("",Changes.CAR).isEmpty()&&Changes.top(Changes.parse("",Changes.CAR))==null,"nothing to read");
        check("v1.3.0".equals(Changes.top(car)),"the newest");

        // once after an update
        check(Changes.fresh(car,null,false).isEmpty(),"a first install shows nothing");
        check(Changes.fresh(car,"v1.3.0",true).isEmpty(),"the same build again shows nothing");
        check(ids(Changes.fresh(car,"test-1208b",true)).equals("v1.3.0"),"one build on");
        check(ids(Changes.fresh(car,"v1.2.9",true)).equals("v1.3.0 test-1208b test-1208a"),"every build above the one seen");
        check(ids(Changes.fresh(car,"v1.2.7",true)).equals("v1.3.0 test-1208b test-1208a v1.2.9 v1.2.8"),"at most five");
        check(ids(Changes.fresh(car,null,true)).equals("v1.3.0"),"an update from an app before 업데이트 내역: the newest only");
        check(ids(Changes.fresh(car,"test-0101a",true)).equals("v1.3.0"),"a build this file does not know (the other channel): the newest only");
        check(ids(Changes.fresh(car,"v1.2.9",false)).equals("v1.3.0 test-1208b test-1208a"),"seen decides, once it is known");
        check(Changes.fresh(Changes.parse("",Changes.CAR),"x",true).isEmpty(),"no summaries, nothing");
        // 설정 → 업데이트 내역
        check(ids(Changes.recent(car)).equals("v1.3.0 test-1208b test-1208a v1.2.9 v1.2.8")&&Changes.recent(phone).size()==1,"the last five");
        check("새 화면 +1".equals(Changes.brief(car,true))&&"Phone line".equals(Changes.brief(phone,false))&&Changes.brief(Changes.parse("",Changes.CAR),true)==null,"one line for a row");

        // out of an APK (the dashboard inside an update bundle)
        File apk=File.createTempFile("changes",".apk");
        try{ZipOutputStream z=new ZipOutputStream(new FileOutputStream(apk));
            z.putNextEntry(new ZipEntry("classes.dex"));z.write(1);z.closeEntry();
            z.putNextEntry(new ZipEntry("assets/"+Changes.ASSET));z.write(text.getBytes(StandardCharsets.UTF_8));z.closeEntry();z.close();
            check(ids(Changes.parse(Changes.fromApk(apk),Changes.CAR)).startsWith("v1.3.0"),"an APK's own summaries");
            z=new ZipOutputStream(new FileOutputStream(apk));z.putNextEntry(new ZipEntry("classes.dex"));z.write(1);z.closeEntry();z.close();
            check(Changes.fromApk(apk)==null&&Changes.fromApk(new File(apk.getPath()+".none"))==null,"a build before 업데이트 내역, a missing file");}
        finally{apk.delete();}
        // past 64 KB: the head, whole builds only (12-17: the whole file was refused, no 업데이트 내역 on any test build)
        StringBuilder huge=new StringBuilder();for(int i=999;huge.length()<Changes.LIMIT+5000;i--)huge.append("[car test-").append(i).append("] 2026-12-17\n긴 줄 ").append(i).append(" | Long line ").append(i).append('\n');
        String head=Changes.read(new ByteArrayInputStream(huge.toString().getBytes(StandardCharsets.UTF_8)));
        List<Changes.Entry> hl=Changes.parse(head,Changes.CAR);
        check(head.getBytes(StandardCharsets.UTF_8).length<=Changes.LIMIT&&hl.size()>100&&hl.get(0).id.equals("test-999")&&head.endsWith("\n")
            &&hl.get(hl.size()-1).ko.size()==1,"a file past 64 KB: its newest builds, the last one whole ("+hl.size()+")");
        check(Changes.read(new ByteArrayInputStream(new byte[70000])).isEmpty(),"past 64 KB without a build line: nothing");

        // the repository's file: every build of both apps has 1..5 lines in both languages, no Korean in the English
        String real=new String(Files.readAllBytes(new File("docs/changes.txt").toPath()),StandardCharsets.UTF_8);int n=0;
        for(String app:new String[]{Changes.CAR,Changes.PHONE}){List<Changes.Entry> l=Changes.parse(real,app);
            check(!l.isEmpty(),"docs/changes.txt has no "+app+" build");
            for(Changes.Entry e:l){n++;
                check(e.date.matches("\\d{4}-\\d{2}-\\d{2}")&&e.ko.size()>=1&&e.ko.size()<=5&&e.ko.size()==e.en.size(),app+" "+e.id+": 1 to 5 lines and a date");
                for(int i=0;i<e.ko.size();i++)check(!e.ko.get(i).isEmpty()&&!e.en.get(i).isEmpty()&&!korean(e.en.get(i)),app+" "+e.id+": "+e.ko.get(i)+" | "+e.en.get(i));}}
        System.out.println("PASS ChangesTest: "+n+" builds in docs/changes.txt");
    }
}
