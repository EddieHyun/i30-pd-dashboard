"""미리듣기 starts, stops and saves nothing, on the real VehicleDash with no sound output (tests/live). Skipped without API 17's android.jar."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
LIVE = ROOT / "tests/live"
CLOCK = """package android.os;
public final class SystemClock{public static long now=100000;public static long elapsedRealtime(){return now;}public static long uptimeMillis(){return now;}
public static long elapsedRealtimeNanos(){return now*1000000;}public static long currentThreadTimeMillis(){return now;}public static void sleep(long n){}}
"""


def android_jar():
    for sdk in (os.environ.get("ANDROID_SDK_ROOT"), os.environ.get("ANDROID_HOME"), "D:/Android/sdk"):
        jar = Path(sdk or "none") / "platforms/android-17/android.jar"
        if jar.exists():
            return jar


class RevPreview(unittest.TestCase):
    def test_preview_on_the_real_view(self):
        jar, javac = android_jar(), shutil.which("javac")
        if not jar or not javac:
            self.skipTest("no android-17 or JDK")
        java, asm = str(Path(javac).parent / "java"), "java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED"
        play = "synchronized void play(int r){"
        src = (ROOT / "shared/src/com/veloster/vehicle/EngineSound.java").read_text(encoding="utf-8")
        self.assertEqual(src.count(play), 1)
        with tempfile.TemporaryDirectory(prefix="vn-live-") as t:
            t = Path(t)
            sound, clock = t / "src/EngineSound.java", t / "src/SystemClock.java"
            sound.parent.mkdir()
            sound.write_text(src.replace(play, play + "RevPreviewLive.asked(r);if(true)return;"), encoding="utf-8")
            clock.write_text(CLOCK, encoding="utf-8")
            run = lambda *a: subprocess.run([str(x) for x in a], check=True, cwd=ROOT)
            run(javac, "-nowarn", "--add-exports", asm, "-d", t / "tool", LIVE / "AndroidZero.java")
            run(java, "--add-exports", asm, "-cp", t / "tool", "AndroidZero", jar, t / "zero.jar")
            run(javac, "-encoding", "UTF-8", "-nowarn", "-proc:none", "-cp", os.pathsep.join(map(str, [jar, *sorted((ROOT / "third_party/dexlib2").glob("*.jar"))])), "-d", t / "out",
                "-sourcepath", os.pathsep.join(str(ROOT / p) for p in ("shared/src", "apps/dashboard/src", "apps/neondrive/src", "compile-stubs/src", "apps/hub/src")), clock, sound, LIVE / "RevPreviewLive.java")
            run(java, "-ea", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", os.pathsep.join((str(t / "out"), str(t / "zero.jar"))),
                "com.veloster.vehicle.RevPreviewLive")

    def test_phone_page_knows_whose_sound_before_its_bar(self):
        """폰 엔진음 opened straight to it with 폰 소리 on: the page is settled before build() asks for the car's bar (it closed the app, null bar)."""
        src = (ROOT / "apps/seconddisplay/src/com/i30pd/seconddisplay/SettingsScreen.java").read_text(encoding="utf-8")
        show = src[src.index("void show(int g){"):]
        self.assertLess(show.index("a.engine.ready()"), show.index("build()"))


if __name__ == "__main__":
    unittest.main()
