"""The second display's legacy launcher PNGs (Android before 8: no adaptive icon), the same shapes as
apps/seconddisplay/res/drawable/ic_launcher_fg.xml on a round navy face. Run once after changing the drawing:
    python scripts/seconddisplay_icon.py [preview.png]
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

RES = Path(__file__).resolve().parent.parent / "apps" / "seconddisplay" / "res"
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
NAVY, RING, FACE, EDGE, WHITE, ORANGE = "#0B2340", "#4FA3E8", "#061626", "#A4D9EF", "#E8EEF0", "#FF7A2F"


def draw(px):
    k = 8 * px / 72.0  # 108-unit canvas, the 72 units in the middle shown, drawn 8x and shrunk
    s = lambda v: (v - 18) * k
    im = Image.new("RGBA", (8 * px, 8 * px), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.ellipse([s(19), s(19), s(89), s(89)], fill=NAVY)
    d.ellipse([s(23) - 2 * k, s(23) - 2 * k, s(85) + 2 * k, s(85) + 2 * k], outline=RING, width=round(4 * k))
    d.rounded_rectangle([s(31), s(43), s(77), s(69)], radius=4 * k, fill=FACE, outline=EDGE, width=round(2.6 * k))
    box = [s(54 - 13), s(63 - 13), s(54 + 13), s(63 + 13)]
    d.arc(box, 200, 315, fill=WHITE, width=round(2.4 * k))
    d.arc(box, 315, 340, fill=ORANGE, width=round(2.4 * k))
    a = math.radians(300)
    d.line([s(54), s(63), s(54 + 11 * math.cos(a)), s(63 + 11 * math.sin(a))], fill=ORANGE, width=round(2.2 * k))
    d.ellipse([s(51.6), s(60.6), s(56.4), s(65.4)], fill=WHITE)
    return im.resize((px, px), Image.LANCZOS)


if __name__ == "__main__":
    for dpi, px in SIZES.items():
        out = RES / ("mipmap-" + dpi) / "ic_launcher.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        draw(px).save(out)
    if len(sys.argv) > 1:
        draw(512).save(sys.argv[1])
