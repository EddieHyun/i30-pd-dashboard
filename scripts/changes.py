#!/usr/bin/env python3
"""업데이트 내역: docs/changes.txt, the per-build summaries both apps carry (shared/.../Changes.java reads the same file from
assets/changes.txt). build.py checks the format on every build and, for the phone app, that the manifest's versionName has
its entry on top; release.py stops a stable or test release whose dashboard has no new entry.

  python scripts/changes.py          # check the file and print the newest build of each app
  python scripts/changes.py --page   # main only: write docs/install/changes.html and changes.en.html (the guide's 업데이트 내역)
"""
import html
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


# The install guide's 업데이트 내역 page. Same words as the apps, so nothing is written twice; tests/test_install_page.py fails
# when changes.txt moved on without `--page`.
SITE = "https://sung9155.github.io/i30-pd-dashboard/install/"
REPO = "https://github.com/sung9155/i30-pd-dashboard/releases"
PAGE = {
    "ko": dict(file="changes.html", other='<a href="changes.en.html" hreflang="en">English</a>', index="index.html", back="← 설치 안내", h="업데이트 내역",
               sub="정식 버전만, 새것이 위입니다. 테스트 버전에 먼저 들어간 것은 여기에 없습니다.", car="계기판 (차)", phone="i30 보조화면 (폰 앱)", now="최신",
               old="그 전 버전은 GitHub의 <a href=\"%s\">모든 릴리스</a>에 있습니다.", how="업데이트하는 법", desc="정식 버전마다 바뀐 것", site="i30 PD 계기판", locale="ko_KR", og="og.png", alt="i30 PD 순정 내비에 나온 계기판 화면 세 가지"),
    "en": dict(file="changes.en.html", other='<a href="changes.html" hreflang="ko">한국어</a>', index="index.en.html", back="← Install guide", h="What's new",
               sub="Stable versions only, newest first. Things still in the test version are not listed.", car="Dashboard (car)", phone="i30 Second Display (phone app)", now="latest",
               old="Older versions are under <a href=\"%s\">All releases</a> on GitHub.", how="How to update", desc="What changed in each stable version", site="i30 PD dashboard", locale="en_US", og="og.en.png", alt="Three dashboard screens on the i30 PD stock head unit"),
}
STYLE = """:root{color-scheme:light dark;--bg:light-dark(#fff,#0e131b);--ink:light-dark(#121721,#e8edf4);--mute:light-dark(#566173,#9aa6b8);--line:light-dark(#dfe4ec,#243042);--panel:light-dark(#f3f6fa,#151d29);--blue2:light-dark(#1d5fd0,#7fb0ff)}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:17px/1.65 system-ui,"Apple SD Gothic Neo","Malgun Gothic",sans-serif}
main{max-width:760px;margin:0 auto;padding:clamp(20px,5vw,48px) 16px}
a{color:var(--blue2)}h1{font-size:clamp(28px,5vw,40px);line-height:1.2;margin:8px 0}h2{font-size:24px;margin:36px 0 10px}
.top{font-size:15px;color:var(--mute)}
section{border:1px solid var(--line);border-radius:10px;background:var(--panel);margin:10px 0;padding:12px 16px}
h3{font-size:18px;margin:0;display:flex;flex-wrap:wrap;gap:2px 12px;align-items:baseline}time{font-size:14px;font-weight:400;color:var(--mute)}
h3 b{font-size:13px;color:var(--blue2)}ul{margin:6px 0 0;padding-left:20px;font-size:16px}li{margin:3px 0;overflow-wrap:anywhere}"""


def page(entries, lang):
    """The guide's 업데이트 내역 page of one language: every stable build of docs/changes.txt."""
    t, k = PAGE[lang], ("ko", "en").index(lang)
    out = []
    for app in APPS:
        out.append(f'<h2 id="{app}">{t[app]}</h2>')
        # engine sound is not described on the guide pages (owner 12-22)
        builds = [(b, d, [x for x in lines if "엔진음" not in x[0] and "엔진 사운드" not in x[0]]) for b, d, lines in entries[app] if not b.startswith("test")]
        for i, (build, date, lines) in enumerate(builds):
            name = f'<a href="{REPO}/tag/{build}">{build}</a>' if app == "car" else build
            out.append(f'<section id="{app}-{build}"><h3>{name}{f"<b>{t['now']}</b>" if i == 0 else ""}<time datetime="{date}">{date}</time></h3>\n<ul>'
                       + "".join(f"<li>{html.escape(x[k], quote=False)}</li>" for x in lines) + "</ul></section>")
        if app == "car":
            out.append(f'<p class="top">{t["old"] % REPO}</p>')
    return f"""<!doctype html>
<html lang="{lang}">
<!-- scripts/changes.py --page: docs/changes.txt에서 만든 파일. 직접 고치지 않는다 -->
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{t['h']}</title>
<link rel="alternate" hreflang="ko" href="changes.html">
<link rel="alternate" hreflang="en" href="changes.en.html">
<link rel="icon" href="img/icon.png" type="image/png" sizes="96x96">
<link rel="apple-touch-icon" href="img/icon180.png">
<meta property="og:type" content="website">
<meta property="og:site_name" content="{t['site']}">
<meta property="og:locale" content="{t['locale']}">
<meta property="og:url" content="{SITE}{t['file']}">
<meta property="og:title" content="{t['site']} · {t['h']}">
<meta property="og:description" content="{t['desc']}">
<meta property="og:image" content="{SITE}img/{t['og']}">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="{t['alt']}">
<meta name="twitter:card" content="summary_large_image">
<style>
{STYLE}
</style>
</head>
<body><main>
<p class="top"><a href="{t['index']}">{t['back']}</a> · {t['other']}</p>
<h1>{t['h']}</h1>
<p class="top">{t['sub']} <a href="{t['index']}#update">{t['how']}</a></p>
""" + "\n".join(out) + "\n</main></body>\n</html>\n"


if __name__ == "__main__":
    if "--page" in sys.argv:
        for lang, t in PAGE.items():
            (FILE.parent / "install" / t["file"]).write_text(page(load(), lang), encoding="utf-8", newline="\n")
    for a, es in load().items():
        print(a, f"{len(es)} builds, newest", es[0][0] if es else None)
