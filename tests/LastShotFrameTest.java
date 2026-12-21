import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** 마지막 화면 (LastShot), the start after the kept picture: the dashboard is built after the picture's first frame, and that
 *  frame is asked of the attached window only. A draw listener set before the window attaches (the first onResume) is on
 *  a floating ViewTreeObserver, whose draw listeners Android below 8.0 drops at the attach (ViewTreeObserver.merge): in
 *  the car (4.2.2) the dashboard was never built and the picture stayed, no values and no buttons (v1.35.0 ~ v1.35.2; the
 *  test device is 8.1). With no frame at all the dashboard is built anyway. */
public final class LastShotFrameTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static String body(String src,String from,String to){int a=src.indexOf(from);check(a>=0,from);int b=src.indexOf(to,a+from.length());check(b>a,to);return src.substring(a,b);}
    public static void main(String[] args)throws Exception{
        String act=new String(Files.readAllBytes(Paths.get("apps/dashboard/src/com/veloster/dashboard/DashboardActivity.java")),StandardCharsets.UTF_8);
        String first=body(act,"private void firstFrame(){","\n    }"),watch=body(act,"private void watchFrame(){","\n    }");
        String attach=body(act,"public void onAttachedToWindow(){","}"),after=body(act,"private void afterShot(boolean frame){","\n    }");
        String destroy=act.substring(act.indexOf("protected void onDestroy(){"));
        int add=act.indexOf("addOnDrawListener(");
        check(add>=0&&act.indexOf("addOnDrawListener(",add+1)<0&&watch.contains("addOnDrawListener("),"the frame is asked in one place: watchFrame");
        check(!first.contains("getViewTreeObserver()"),"not from the first onResume: the window is not attached yet");
        check(attach.contains("watchFrame()"),"asked when the window attaches");
        check(first.contains("getWindowToken()!=null)watchFrame()"),"at once only with the window attached already");
        check(first.indexOf("waiting=true")>=0&&first.indexOf("waiting=true")<first.indexOf("watchFrame()")&&watch.contains("if(!waiting||watching)return;"),"asked once, and only for a picture");
        check(first.contains("main.postDelayed(noFrame,NO_FRAME_MS)")&&act.contains("public void run(){afterShot(false);}"),"no frame: the dashboard is built anyway");
        check(after.contains("if(!waiting)return;waiting=false;")&&after.contains("main.removeCallbacks(noFrame)")&&after.contains("build();"),"built once, by the frame or the wait");
        check(after.indexOf("if(gone||isFinishing())return;")>=0&&after.indexOf("if(gone||isFinishing())return;")<after.indexOf("build();"),"not for an activity that is going");
        check(destroy.contains("gone=true;main.removeCallbacks(noFrame);"),"the wait ends with the activity");
        check(body(act,"private void build(){","\n    }").contains("if(built)return;built=true;"),"build runs once");
        System.out.println("PASS: LastShotFrameTest");
    }
}
