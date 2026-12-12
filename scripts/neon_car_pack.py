"""Packs scripts/neon_car_render.py's Blender passes into the phone's 네온 드라이브 car (apps/seconddisplay/neoncar, FineCar).

    python scripts/neon_car_pack.py <render dir> [out dir]

Per view angle NN (0, 4 .. 24 deg, the left flank; rNN -4 .. -24, the right) at the render's 3 px a logical px, cropped to the car:
  NN_paint.webp  the paint lit white (FineCar tints it with CarPaint)
  NN_rest.webp   everything else plus the paint's clear-coat gloss, added over the tinted paint
  NN_tail/brake/turn.webp  the lamps' light at half size, alpha = brightness (drawn over the body)
  NN_sheen.webp  where a passing street lamp glints (glossy, facing up) at half size, alpha = strength
car.txt: one line per angle: the crop box, the lamp boxes, then the points (logical px from the ground under the rear axle).
"""
import json, os, sys
import numpy as np
from PIL import Image

LAMPS = ('tail', 'brake', 'turn')


def load(d, a, n):
    return np.asarray(Image.open(f'{d}/{tag(a)}_{n}.png').convert('RGBA')).astype(np.float32) / 255


def box(alpha, thr=2 / 255, pad=2):
    ys, xs = np.nonzero(alpha > thr)
    h, w = alpha.shape
    return max(0, xs.min() - pad), max(0, ys.min() - pad), min(w, xs.max() + 1 + pad), min(h, ys.max() + 1 + pad)


def tag(a):
    return '%02d' % a if a >= 0 else 'r%02d' % -a


def save(rgba, path, q=90):
    Image.fromarray((np.clip(rgba, 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA').save(path, 'WEBP', quality=q, method=6)


def main():
    src = sys.argv[1]
    out = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(__file__), '..', 'apps', 'seconddisplay', 'neoncar')
    os.makedirs(out, exist_ok=True)
    meta = json.load(open(os.path.join(src, 'points.json')))
    res, (ax, ay) = meta['res'], meta['anchor']
    lg = lambda x, y: ((x - ax) / res, (y - ay) / res)   # render px -> logical px from the anchor
    lines = []
    for fr in meta['frames']:
        a = fr['angle']
        A, B, C = load(src, a, 'diffuse'), load(src, a, 'gloss'), load(src, a, 'rest')
        l, t, r, b = box(np.maximum(A[..., 3], C[..., 3]))
        paint = A[t:b, l:r]
        # rest = C + B, premultiplied, then back to straight alpha (B covers the paint, where C is held out).
        pm = C[t:b, l:r, :3] * C[t:b, l:r, 3:] + B[t:b, l:r, :3] * B[t:b, l:r, 3:]
        al = np.clip(C[t:b, l:r, 3:] + B[t:b, l:r, 3:], 0, 1)
        rest = np.concatenate([np.where(al > 0, pm / np.maximum(al, 1e-6), 0), al], -1)
        save(paint, f'{out}/{tag(a)}_paint.webp'); save(rest, f'{out}/{tag(a)}_rest.webp')
        # Where a passing street lamp glints (FineCar.drawSheen's band): linear brightness as alpha, half size, the body's box.
        sh = load(src, a, 'sheen')[t:b, l:r, 0] ** 2.2
        sh = np.asarray(Image.fromarray((sh * 255).astype(np.uint8)).resize(((r - l) // 2, (b - t) // 2), Image.LANCZOS)).astype(np.float32) / 255
        save(np.dstack([np.ones_like(sh), np.ones_like(sh), np.ones_like(sh), sh]), f'{out}/{tag(a)}_sheen.webp')
        x0, y0 = lg(l, t); x1, y1 = lg(r, b)
        row = [a, x0, y0, x1, y1]
        for n in LAMPS:   # over black: brightness becomes alpha, the colour its hue at full strength
            E = load(src, a, n)[..., :3]
            E = np.asarray(Image.fromarray((E * 255).astype(np.uint8)).resize((E.shape[1] // 2, E.shape[0] // 2), Image.LANCZOS)).astype(np.float32) / 255
            m = E.max(-1)
            el, et, er, eb = box(m, thr=4 / 255)
            E, m = E[et:eb, el:er], m[et:eb, el:er, None]
            save(np.concatenate([np.where(m > 0, E / np.maximum(m, 1e-6), 0), m], -1), f'{out}/{tag(a)}_{n}.webp')
            ex0, ey0 = lg(el * 2, et * 2); ex1, ey1 = lg(er * 2, eb * 2)
            row += [ex0, ey0, ex1, ey1]
        p = fr['points']
        for k in ('lampL', 'lampR', 'pipeL', 'pipeR', 'stop'):
            row += lg(*p[k])
        for c in p['plate']:   # top left, top right, bottom left, bottom right
            row += lg(*c)
        row += [lg(*p['mid'])[0]]
        lines.append(' '.join('%d' % v if i == 0 else '%.2f' % v for i, v in enumerate(row)))
    open(f'{out}/car.txt', 'w', newline='\n').write('\n'.join(lines) + '\n')
    total = sum(os.path.getsize(os.path.join(out, f)) for f in os.listdir(out))
    print('packed', len(lines), 'angles,', total // 1024, 'KB')


if __name__ == '__main__':
    main()
