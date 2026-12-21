import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/** Dashboard bugs found 2026-12-08 (the phone app review's kinds, looked for in the dashboard), checked in the sources. */
public final class DashBugSweepTest {
    public static void main(String[] args) throws Exception {
        List<Path> files;
        try (Stream<Path> s = Stream.concat(Files.walk(Paths.get("shared/src")), Files.walk(Paths.get("apps")))) {
            files = s.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
        }
        // 1. A "too soon, skip" throttle on a time that starts at Long.MIN_VALUE: now-MIN_VALUE wraps negative, so "now-x<gap"
        //    holds for ever and the work never runs (VehicleDash.powerAt: the power learning never ran). /2 or a MIN_VALUE guard.
        Pattern field = Pattern.compile("\\b(\\w+)=Long\\.MIN_VALUE[,;]");
        List<String> bad = new ArrayList<>();
        for (Path f : files) {
            List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
            Set<String> names = new HashSet<>();
            for (String l : lines) { Matcher m = field.matcher(l); while (m.find()) names.add(m.group(1)); }
            for (int i = 0; i < lines.size(); i++) for (String n : names) {
                String l = lines.get(i).replace(" ", "");
                if (l.contains("now-" + n + "<") && !l.contains("MIN_VALUE")) bad.add(f + ":" + (i + 1) + " " + n);
            }
        }
        if (!bad.isEmpty()) throw new AssertionError("throttle on Long.MIN_VALUE never passes: " + bad);
        // 2. The dashboard's start reads of redline / shift_target: a ClassCastException there (another type from a USB import
        //    for a key never saved) ended every start. They sit in try like every other start read.
        for (String l : Files.readAllLines(Paths.get("shared/src/com/veloster/vehicle/VehicleDash.java"), StandardCharsets.UTF_8)) {
            String t = l.trim();
            if (t.startsWith("shiftTarget=a.getSharedPreferences") || t.startsWith("redline=a.getSharedPreferences"))
                throw new AssertionError("start read outside try: " + t);
        }
        // 3. Issue #14 (v1.35.2): the kept picture (LastShot) stayed and the dashboard was never built. The first onResume comes
        //    before the window is attached, and Android 4.2 drops an OnDrawListener added to a floating ViewTreeObserver. The
        //    listener goes on at the attach, a timer builds it anyway, and a resume before the picture's frame builds at once.
        String act = new String(Files.readAllBytes(Paths.get("apps/dashboard/src/com/veloster/dashboard/DashboardActivity.java")), StandardCharsets.UTF_8).replace(" ", "");
        int add = act.indexOf(".addOnDrawListener(");
        if (add < 0 || !act.substring(0, add).contains("if(root.getWindowToken()!=null)root.getViewTreeObserver()"))
            throw new AssertionError("issue #14: the OnDrawListener is added before the window is attached (lost on 4.2)");
        if (!act.contains("onViewAttachedToWindow(android.view.Viewv){v.removeOnAttachStateChangeListener(this);v.getViewTreeObserver().addOnDrawListener("))
            throw new AssertionError("issue #14: no OnDrawListener at the window's attach");
        if (!act.contains("if(!built&&!isFinishing())") || !act.contains("elseif(!asked){asked=true;firstFrame();}elsebuild();"))
            throw new AssertionError("issue #14: no build when the picture's frame never comes (timer, the next resume)");
        System.out.println("DashBugSweepTest PASS");
    }
}
