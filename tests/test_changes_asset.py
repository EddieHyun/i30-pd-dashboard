"""업데이트 내역 in the APKs (scripts/changes.asset, build.py): under Changes.LIMIT (64 KB) whatever docs/changes.txt grows to,
each app's newest builds kept in order, a small file (main's) unchanged. 12-17: beta's 78 KB file went in whole and the
apps refused it, so no test build showed any 업데이트 내역."""
import importlib.util
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("changes", ROOT / "scripts/changes.py")
changes = importlib.util.module_from_spec(spec); spec.loader.exec_module(changes)


def java_limit():
    src = (ROOT / "shared/src/com/veloster/vehicle/Changes.java").read_text(encoding="utf-8")
    return int(re.search(r"LIMIT=(\d+)", src)[1]), int(re.search(r"RECENT=(\d+)", src)[1])


class ChangesAssetTests(unittest.TestCase):
    def test_repo_file_fits(self):
        text = changes.FILE.read_text(encoding="utf-8")
        data = changes.asset(text)
        limit, recent = java_limit()
        self.assertEqual(limit, changes.LIMIT)
        self.assertGreaterEqual(changes.KEEP, recent)
        self.assertLess(len(data), limit, "the APK's 업데이트 내역 must stay under Changes.LIMIT")
        self.assertNotIn(b"\r", data)
        full, cut = changes.parse(text), changes.parse(data.decode("utf-8"))
        for app in changes.APPS:
            self.assertEqual(cut[app], full[app][:changes.KEEP], app + ": the newest builds, in order, whole")

    def test_trim(self):
        text = "# head\r\n\r\n" + "".join(f"[car test-{i:03d}] 2026-12-17\n줄 {i} | Line {i}\n" for i in range(50, 0, -1)) \
            + "".join(f"[phone 0.{i:02d}] 2026-12-17\n폰 {i} | Phone {i}\n" for i in range(40, 0, -1))
        cut = changes.parse(changes.asset(text, keep=3).decode("utf-8"))
        self.assertEqual([e[0] for e in cut["car"]], ["test-050", "test-049", "test-048"])
        self.assertEqual([e[0] for e in cut["phone"]], ["0.40", "0.39", "0.38"])
        self.assertEqual(cut["phone"][0][2], [("폰 40", "Phone 40")])

    def test_small_file_whole(self):
        text = "[car v1.34.4] 2026-12-17\n고침 | Fix\n[phone 1.43] 2026-12-17\n음성 | Voice\n[car v1.34.3] 2026-12-17\n둘 | Two\n"
        self.assertEqual(changes.parse(changes.asset(text).decode("utf-8")), changes.parse(text))


if __name__ == "__main__":
    unittest.main()
