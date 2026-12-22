"""Every symbol the car apps draw exists in the head unit's fonts (Android 4.2.2): a missing one is an empty box in the car,
though a newer Android shows it (12-22: the clutch row's U+25B8 looked right on the tablet).

OK is what the sources use, looked up in the V141 firmware's Mobis-Regular + the fonts of /system/etc/fallback_fonts.xml, which
back every font the app offers. The firmware's fonts cannot be in this repo, so a new symbol is looked up there (or on the
firmware emulator) before it is added here. Not in them: U+25B8, U+25B4, U+25BE (small triangles), U+2298.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
OK = set("©°±·½×÷ΔΛΠ–—•…‹›₩Ⅱ←↑→↔−∞∩ⓘ▲▶▷▼◀◁○●★☆♪✓✕❚＋")
SOURCES = ("shared/src", "apps/dashboard", "apps/hub", "translations")   # the phone app has the phone's fonts


def symbols(text):
    """Non-ASCII, non-Hangul characters outside comments, \\uXXXX escapes included."""
    text = re.sub(r"/\*.*?\*/|<!--.*?-->", "", text, flags=re.S)
    text = re.sub(r"(?m)(^|[;{}\s])//.*", "", text)
    text = re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m[1], 16)), text)
    return {c for c in text if ord(c) > 0xa0 and not 0xac00 <= ord(c) <= 0xd7a3}


class CarGlyphsTest(unittest.TestCase):
    def test_reader(self):
        self.assertEqual(symbols('a("가 \\u25b8 ›"); // ▾\n/* ⊘ */ b("http://x ▴");'), set("▸›▴"))

    def test_car_sources(self):
        files = [p for s in SOURCES for e in ("java", "xml", "json") for p in (ROOT / s).rglob("*." + e)]
        self.assertGreater(len(files), 100)
        bad = [f"{p.relative_to(ROOT).as_posix()}: {c} U+{ord(c):04X}" for p in files for c in sorted(symbols(p.read_text(encoding="utf-8")) - OK)]
        self.assertEqual(bad, [], "not known to be in the head unit's fonts (see the top of this file)")


if __name__ == "__main__":
    unittest.main()
