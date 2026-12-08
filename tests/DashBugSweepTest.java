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
        System.out.println("DashBugSweepTest PASS");
    }
}
