#!/usr/bin/env python3
"""업데이트 내역: docs/changes.txt, the per-build summaries both apps carry (shared/.../Changes.java reads the same file from
assets/changes.txt). build.py checks the format on every build and, for the phone app, that the manifest's versionName has
its entry on top; release.py stops a stable or test release whose dashboard has no new entry.

  python scripts/changes.py          # check the file and print the newest build of each app
"""
import re
import sys
import zipfile
from pathlib import Path

FILE = Path(__file__).resolve().parents[1] / "docs/changes.txt"
ASSET = "assets/changes.txt"
APPS = ("car", "phone")
MAX_LINES, MAX_CHARS = 5, 60
HOW = ("  docs/changes.txt: add a block on top of that app's builds,\n"
       "    [{app} {id}] YYYY-MM-DD\n"
       "    한국어 짧은 명사구 | Short English phrase        (1~5 lines; what the user sees, [원작] for upstream features)")


def parse(text):
    """{app: [(id, date, [(ko, en), ...]), ...]} in file order (newest first). ValueError names the first bad line."""
    out = {a: [] for a in APPS}
    cur = None
    for n, raw in enumerate(text.splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("["):
            m = re.fullmatch(r"\[(car|phone) (\S+)\] (\d{4}-\d{2}-\d{2})", line)
            if not m:
                raise ValueError(f"line {n}: not '[car|phone <build>] YYYY-MM-DD': {line}")
            if any(e[0] == m[2] for e in out[m[1]]):
                raise ValueError(f"line {n}: [{m[1]} {m[2]}] is there twice")
            cur = (m[2], m[3], [])
            out[m[1]].append(cur)
            continue
        ko, bar, en = (p.strip() for p in line.partition(" | "))
        if cur is None or not bar or not ko or not en:
            raise ValueError(f"line {n}: not '한국어 | English' under a [build] line: {line}")
        if re.search(r"[가-힣]", en):
            raise ValueError(f"line {n}: Korean in the English half: {en}")
        for part in (ko, en):
            if len(part) > MAX_CHARS or part.endswith("."):
                raise ValueError(f"line {n}: a short phrase, at most {MAX_CHARS} characters, no full stop: {part}")
        cur[2].append((ko, en))
    for app, entries in out.items():
        for build, _, lines in entries:
            if not 1 <= len(lines) <= MAX_LINES:
                raise ValueError(f"[{app} {build}]: {len(lines)} lines, 1 to {MAX_LINES} wanted")
    return out


def load(path=FILE):
    try:
        return parse(Path(path).read_text(encoding="utf-8"))
    except (OSError, ValueError) as e:
        sys.exit(f"{path}: {e}")


def top(path, app):
    """The newest build's name of an app, or None."""
    entries = load(path)[app]
    return entries[0][0] if entries else None


def need(path, app, build):
    """Stop unless the app's newest entry is this build's."""
    have = top(path, app)
    if have != build:
        sys.exit(f"업데이트 내역: no summary for {app} {build} (the newest {app} entry is {have}).\n" + HOW.format(app=app, id=build))


def apk_top(apk, app="car"):
    """The newest entry inside a built APK; None when it carries none (a build before 업데이트 내역)."""
    with zipfile.ZipFile(apk) as z:
        if ASSET not in z.namelist():
            return None
        entries = parse(z.read(ASSET).decode("utf-8"))[app]
    return entries[0][0] if entries else None


# What goes into the APKs: each app's newest KEEP builds (12-17: beta's whole file grew past Changes.LIMIT, 64 KB, and the
# apps showed no 업데이트 내역 at all). The apps show 5 (Changes.RECENT) and, once after an update, the builds above the one
# seen; main's file (each app's stable builds, 9 and 7 on 12-17) stays whole.
KEEP = 30
LIMIT = 65536   # Changes.LIMIT


def asset(text, keep=KEEP):
    """docs/changes.txt as the APKs carry it: LF, no comments or blank lines, each app's newest `keep` builds in file order."""
    seen = {a: 0 for a in APPS}
    out, take = [], False
    for raw in text.splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        m = re.match(r"\[(car|phone) ", line)
        if m:
            seen[m[1]] += 1
            take = seen[m[1]] <= keep
        if take:
            out.append(line)
    data = ("\n".join(out) + "\n").encode("utf-8")
    if len(data) > LIMIT:
        sys.exit(f"업데이트 내역: the APK's copy is {len(data)} B, over {LIMIT} B (Changes.LIMIT); lower changes.KEEP")
    return data


if __name__ == "__main__":
    for a, es in load().items():
        print(a, f"{len(es)} builds, newest", es[0][0] if es else None)
