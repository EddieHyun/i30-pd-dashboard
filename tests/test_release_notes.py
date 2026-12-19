"""release.py notes: the test notes draft keeps what a person wrote, drops sections whose builds are in stable, shortens
sections over a week old to their title, puts new changes.txt entries on top and follows the stable version. No network."""
import datetime
import importlib.util
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("release", ROOT / "scripts/release.py")
release = importlib.util.module_from_spec(spec); spec.loader.exec_module(release)

BODY = """> 포크입니다.

**테스트 버전** — 정식(최신 릴리스 v1.34.4)은 그대로입니다.

## 지금 테스트에만 있는 것

- **새 것** (2026-12-18, test-1218-aaaa = test-1218b · 실차 미확인)

  - 자세히 하나

- **정식에 든 것** (2026-12-17, test-1217-bbbb = test-1217a)
  - 이미 정식

- **오래된 것** (2026-12-01, test-1201-cccc = test-1201a)
  - 줄어들 줄

그 밖은 [v1.34.4 정식](https://x)과 같음.
"""
ENTRIES = [("test-1219a", "2026-12-19", [("맨 위 새 항목", "Top"), ("둘째 줄", "Second")]),
           ("test-1218b", "2026-12-18", [("새 것", "New")]),
           ("test-1210z", "2026-12-10", [("빠진 것", "Gone")])]


class ReleaseNotesTests(unittest.TestCase):
    def test_draft(self):
        d = release.notes_draft(BODY, ENTRIES, {"test-1217a"}, "v1.34.5", datetime.date(2026, 12, 19))
        self.assertIn("정식(최신 릴리스 v1.34.5)", d)
        self.assertTrue(d.rstrip().endswith("그 밖은 [v1.34.5 정식](https://github.com/sung9155/i30-pd-dashboard/releases/tag/v1.34.5)과 같음."))
        self.assertNotIn("정식에 든 것", d)                       # its build is in stable
        self.assertIn("- **오래된 것**", d)
        self.assertNotIn("줄어들 줄", d)                          # over a week: title only
        self.assertIn("  - 자세히 하나", d)                       # a person's text stays
        self.assertLess(d.index("맨 위 새 항목"), d.index("새 것"))  # a new entry on top
        self.assertIn("  - 둘째 줄", d)
        self.assertNotIn("빠진 것", d)                            # below the newest named build: taken out by hand
        self.assertNotIn("\n\n\n", d)

    def test_same_twice(self):
        d = release.notes_draft(BODY, ENTRIES, {"test-1217a"}, "v1.34.5", datetime.date(2026, 12, 19))
        self.assertEqual(d, release.notes_draft(d, ENTRIES, {"test-1217a"}, "v1.34.5", datetime.date(2026, 12, 19)))


if __name__ == "__main__":
    unittest.main()
