"""Second display fill audit on offscreen captures (MainActivity --es shot W x H@density; files/shots/{land|port}_{i}_{W}x{H}.png).

Empty space shows as runs of repeated columns or rows (the stretched background fill, or a plain panel). For each capture:
the run touching each edge (an edge band) and the longest inner run (a gap between pieces), as % of the width or height.
An edge band over 2 % or an inner gap over GAP % fails. The fixed 상단바 at the top (its height, or --top-dp) and the page dots at the
bottom centre are left out. Prints a table (markdown) and exits 1 when something fails.

    python scripts/seconddisplay_fill_audit.py DIR [--top-dp 26] [--gap 8] [--names land=주행,...]
"""
import argparse, re, sys
from pathlib import Path
from PIL import Image
import numpy as np

DENSITY = {"1080x1920": 2.625, "1080x2160": 2.75, "1080x2340": 2.625, "1080x2400": 2.625, "720x1280": 2.0,
           "1440x3200": 3.5, "1600x2560": 2.0}
TOL = 6          # colour difference still counted as the same
SAME = 0.995     # share of pixels that must match for two columns / rows to be the same


def density(w, h):
    return DENSITY.get(f"{min(w, h)}x{max(w, h)}", 2.625)


def runs(same):
    """same[i]: line i repeats line i-1. Returns (lead, tail, inner): the run at the start, at the end, the longest
    one inside (lengths in lines, the first line of a run counted)."""
    n = len(same) + 1
    lead = 1
    while lead < n and same[lead - 1]:
        lead += 1
    tail = 1
    while tail < n and same[n - 1 - tail]:
        tail += 1
    inner, cur = 0, 1
    for i in range(lead, n - tail):
        cur = cur + 1 if same[i - 1] else 1
        inner = max(inner, cur)
    return (lead if lead > 1 else 0), (tail if tail > 1 else 0), (inner if inner > 1 else 0)


def audit(path, top_dp, gap):
    im = np.asarray(Image.open(path).convert("RGB")).astype(np.int16)
    h, w, _ = im.shape
    d = density(w, h)
    short_dp = min(w, h) / d
    top = int(round((top_dp if top_dp >= 0 else max(48, min(64, short_dp * 52 / 480))) * d))   # the fixed 상단바 (Pages.barDp)
    body = im[top:]
    bh = body.shape[0]
    # the page dots: the bottom 16 dp, the middle 200 dp
    mask = np.ones((bh, w), bool)
    y0, x0, x1 = max(0, bh - int(16 * d)), max(0, w // 2 - int(100 * d)), min(w, w // 2 + int(100 * d))
    mask[y0:, x0:x1] = False
    dcol = (np.abs(body[:, 1:] - body[:, :-1]).max(axis=2) <= TOL) | ~mask[:, 1:]
    drow = (np.abs(body[1:] - body[:-1]).max(axis=2) <= TOL) | ~mask[1:]
    same_col = dcol.mean(axis=0) >= SAME
    same_row = drow.mean(axis=1) >= SAME
    l, r, ic = runs(same_col)
    t, b, ir = runs(same_row)
    res = {"L": 100 * l / w, "R": 100 * r / w, "T": 100 * t / bh, "B": 100 * b / bh, "gapX": 100 * ic / w, "gapY": 100 * ir / bh}
    bad = [k for k in ("L", "R", "T", "B") if res[k] > 2] + [k for k in ("gapX", "gapY") if res[k] > gap]
    return w, h, res, bad


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("dir")
    ap.add_argument("--top-dp", type=float, default=-1)   # -1: the 상단바's own height
    ap.add_argument("--gap", type=float, default=8)
    ap.add_argument("--names", default="")
    a = ap.parse_args()
    names = dict(kv.split("=", 1) for kv in a.names.split(",") if "=" in kv)
    rows, fails = [], 0
    for p in sorted(Path(a.dir).glob("*.png"), key=lambda p: (p.name.split("_")[0], int(p.name.split("_")[1]), p.name)):
        m = re.match(r"(land|port)_(\d+)_(\d+)x(\d+)\.png", p.name)
        if not m:
            continue
        w, h, res, bad = audit(p, a.top_dp, a.gap)
        fails += bool(bad)
        page = names.get(f"{m[1]}{m[2]}", f"{m[1]} {m[2]}")
        rows.append(f"| {page} | {w}x{h} | " + " | ".join(f"{res[k]:.1f}" for k in ("L", "R", "T", "B", "gapX", "gapY"))
                    + f" | {'실패 ' + ','.join(bad) if bad else '통과'} |")
    print("| 화면 | 해상도 | 왼 % | 오른 % | 위 % | 아래 % | 가로 틈 % | 세로 틈 % | 결과 |")
    print("|---|---|---|---|---|---|---|---|---|")
    print("\n".join(rows))
    print(f"\n{len(rows) - fails}/{len(rows)} 통과")
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main())
