"""설치 안내 페이지: every local link, anchor and picture of docs/install exists, ids are unique, ko and en have the same parts."""
import importlib.util
import unittest
from html.parser import HTMLParser
from pathlib import Path

DOCS = Path(__file__).resolve().parents[1] / "docs"
SITE = "https://sung9155.github.io/i30-pd-dashboard/"


class Page(HTMLParser):
    def __init__(self, path):
        super().__init__()
        self.ids, self.links = [], []
        self.feed(path.read_text(encoding="utf-8"))

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        assert len(a) == len(attrs), f"an attribute is there twice: <{tag} {attrs}>"
        if a.get("id"):
            self.ids.append(a["id"])
        self.links += [a[k] for k in ("href", "src", "poster", "data-video", "data-poster") if a.get(k)]
        if a.get("content", "").startswith(SITE):
            self.links.append(a["content"])


@unittest.skipUnless((DOCS / "install").is_dir(), "beta has no guide pages")
class InstallPageTests(unittest.TestCase):
    def test_links_and_pairs(self):
        files = [DOCS / "index.html", *sorted((DOCS / "install").glob("*.html"))]
        pages = {f.resolve(): Page(f) for f in files}
        bad = []
        for f, p in pages.items():
            bad += [f"{f.name}: id {i} twice" for i in set(p.ids) if p.ids.count(i) > 1]
            for link in p.links:
                local = link.startswith(SITE)
                if not local and link.split(":")[0] in ("http", "https", "mailto", "data"):
                    continue
                path, _, anchor = link.removeprefix(SITE).partition("#")
                to = ((DOCS if local else f.parent) / path).resolve() if path or local else f
                to = to / "index.html" if to.is_dir() else to
                if not to.is_file() or anchor and to in pages and anchor not in pages[to].ids:
                    bad.append(f"{f.name}: broken {link}")
            en = f.with_name(f.stem + ".en.html")
            if en in pages and pages[en].ids != p.ids:
                bad.append(f"{f.name}: ids differ from {en.name}: {set(p.ids) ^ set(pages[en].ids)}")
        self.assertEqual([], bad)

    @unittest.skipUnless((DOCS / "install/changes.html").is_file(), "no 업데이트 내역 page yet")
    def test_changes_page_is_current(self):
        spec = importlib.util.spec_from_file_location("changes", DOCS.parent / "scripts/changes.py")
        changes = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(changes)
        for lang, t in changes.PAGE.items():
            self.assertEqual(changes.page(changes.load(), lang), (DOCS / "install" / t["file"]).read_text(encoding="utf-8"),
                             "docs/changes.txt changed: run python scripts/changes.py --page")


if __name__ == "__main__":
    unittest.main()
