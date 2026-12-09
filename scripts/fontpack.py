#!/usr/bin/env python3
"""The font pack: i30pd-fonts.zip from fontpack/fonts (BundledFonts.pack, owner 2026-12-09).

  python scripts/fontpack.py --out DIR      # writes DIR/i30pd-fonts.zip, prints its size and sha256

Unzipped to the root of a USB stick (or the head unit storage) it leaves the fonts in i30dashboard/fonts/ (PACK_DIR), where
설정 → 글꼴 finds them. SHA256SUMS lists every file; the app checks the same hashes (BundledFonts) before installing.
The same files give the same ZIP (fixed dates, sorted), so a release can skip uploading an unchanged pack.
"""
import argparse, hashlib, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "fontpack/fonts"
NAME = "i30pd-fonts.zip"
DIR = "i30dashboard/fonts/"
README = """i30 PD 계기판 글꼴 팩

1. 이 ZIP을 USB 메모리 맨 위(루트)에 풀기 → i30dashboard/fonts 폴더가 생김
2. USB를 차에 꽂고 계기판 → 설정 → 글꼴
3. 글꼴 고르고 [적용] → 재부팅

한 번 적용한 글꼴은 USB를 빼도 그대로 씁니다.
라이선스: 같은 폴더의 OFL-*.txt, LICENSE-*.txt

Font pack for the i30 PD dashboard: unzip to the root of a USB stick, plug it in, then Settings → Font.
"""


def build(out):
    files = sorted(p for p in SRC.iterdir() if p.is_file())
    sums = "".join(f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n" for p in files)
    dst = Path(out) / NAME
    with zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        def put(name, data):
            zi = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
            zi.compress_type, zi.external_attr = zipfile.ZIP_DEFLATED, 0o100644 << 16
            z.writestr(zi, data)
        put("글꼴팩_설치.txt", README.encode("utf-8"))
        for p in files:
            put(DIR + p.name, p.read_bytes())
        put(DIR + "SHA256SUMS", sums.encode("utf-8"))
    return dst


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--out", default=".")
    p = build(ap.parse_args().out)
    print(f"{p.name}: {p.stat().st_size:,} B  sha256 {hashlib.sha256(p.read_bytes()).hexdigest()}")


if __name__ == "__main__":
    main()
