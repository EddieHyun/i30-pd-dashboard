#!/usr/bin/env python3
"""커스텀 화면 올리기 (owner 12-11): the steps .github/workflows/layout-share.yml runs, also by hand.

  check <discussion.json> <out>   the post (GraphQL answer, untrusted) checked and drawn: out/comment.md, and when it
                                  passes out/preview.png, out/preview.txt (its name), out/u<number>.json
  add <out>                       out/u<number>.json into docs/layout/gallery, index.json and previews made again
                                  (LayoutGalleryTest GALLERY_WRITE=1), then checked once more as CI checks

The post's text is only read by tests/render/LayoutSubmit.java, as data: never passed to a shell or run.
"""
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CATEGORY = "커스텀-화면-custom-screens"   # the category's slug (from its name 커스텀 화면 | Custom screens)
PINNED = ["-Duser.language=en", "-Duser.country=US", "-Dfile.encoding=UTF-8", "-Djava.awt.headless=true", "-ea",
          "-Dpreview.base=" + str(ROOT / "apps/dashboard/assets/fonts/Pretendard-Regular.ttf")]   # as scripts/test.py


def compile_tools(classes):
    """tests/render with the renderers and the preview's Java2D stand-ins, as scripts/test.py builds them."""
    preview = ROOT / "i30pd_port/app/preview"
    javac = shutil.which("javac")
    subprocess.run([javac, "-encoding", "UTF-8", "-proc:none", "-nowarn", "-sourcepath",
                    os.pathsep.join(str(ROOT / p) for p in ("shared/src", "apps/seconddisplay/src", "apps/neondrive/src")),
                    "-d", classes,
                    *map(str, sorted((preview / "android/graphics").glob("*.java")) + sorted((preview / "stubs").glob("*.java"))
                         + [ROOT / "shared/src/com/veloster/vehicle/PitRenderer.java"] + sorted((ROOT / "tests/render").glob("*.java")))], check=True)


def java(classes, cls, *args, env=None):
    return subprocess.run(["java", *PINNED, "-cp", classes, "com.veloster.vehicle." + cls, *args], cwd=ROOT, env=env).returncode


def main():
    if len(sys.argv) < 3 or sys.argv[1] not in ("check", "add"):
        raise SystemExit(__doc__)
    with tempfile.TemporaryDirectory(prefix="layout-share-") as classes:
        compile_tools(classes)
        if sys.argv[1] == "check":
            code = java(classes, "LayoutSubmit", str(Path(sys.argv[2]).resolve()), CATEGORY, str(Path(sys.argv[3]).resolve()))
            raise SystemExit(0 if code in (0, 3) else code)   # 3: not a post of the category, nothing to say
        out = Path(sys.argv[2])
        files = list(out.glob("u*.json"))
        if len(files) != 1:
            raise SystemExit("no checked layout in " + str(out))
        shutil.copy(files[0], ROOT / "docs/layout/gallery" / files[0].name)
        if java(classes, "LayoutGalleryTest", env=dict(os.environ, GALLERY_WRITE="1")) or java(classes, "LayoutGalleryTest"):
            raise SystemExit("LayoutGalleryTest failed")


if __name__ == "__main__":
    main()
