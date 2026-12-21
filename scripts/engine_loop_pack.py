#!/usr/bin/env python3
"""Bakes the built-in 4기통 터보 · 물리 모델 loop pack (apps/dashboard/assets/engineloops) for LoopEngine.

Input: a loop grid rendered by de22ev-ves tools/render (https://github.com/jihoon-seo/de22ev-ves, MIT, its Java port of
DasEtwas/enginesound, MIT), e.g. `java -cp <classes> ves.render.Grid engines/i4t.txt <dir> 44100 1`: one WAV per rpm x
load (on / off), every loop whole engine cycles starting at crank phase 0 (`aligned yes`). The rendered sound is CC0.

Each loop is resampled to 11.025 kHz on the PC (the car plays it as is: no resampling at run time) by FFT, as one period
of a periodic signal, so the seam stays seamless and the loop keeps whole cycles: M = round(cycles x 120 x 11025 / rpm)
samples. Band-limited to 4.6..5.4 kHz (raised cosine). Every loop is brought to the same RMS (LoopEngine shapes the
loudness with load and rpm), at most 16x, and the whole pack is scaled so no loop clips. Written in EngineSamplePack's
format: 16-bit little-endian mono .pcm and bank.properties with each file's SHA-256.

Then the tone (item 385, 2026-12-21; the car's door speakers play nothing low and the model's wind sat in the middle):
below 150 Hz cut (8th-order high-pass, zero phase), the cycle-locked part (the FFT bins on whole engine cycles: the loop
holds exactly `cycles` of them) +6 dB in 300..2500 Hz, everything not locked to the cycle -10 dB. Every loop keeps its
RMS from before the tone; the pack is scaled down only if a loop would clip.

    python -I scripts/engine_loop_pack.py <grid dir> apps/dashboard/assets/engineloops
    python -I scripts/engine_loop_pack.py --tone apps/dashboard/assets/engineloops   # once, on a pack baked before the tone
"""
import hashlib, sys, wave
from pathlib import Path
import numpy as np

RATE = 11025
ID = "i4t"


def read_wav(path):
    with wave.open(str(path)) as w:
        assert w.getsampwidth() == 2 and w.getnchannels() == 1, path
        return w.getframerate(), np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64) / 32768


def resample_loop(x, sr, rpm):
    spc = 120.0 * sr / rpm
    cycles = max(1, round(len(x) / spc))
    m = round(cycles * 120.0 * RATE / rpm)
    spec = np.fft.rfft(x)
    f = np.arange(len(spec)) * sr / len(x)
    taper = np.clip((5400 - f) / 800, 0, 1)
    taper = 0.5 - 0.5 * np.cos(np.pi * taper)
    keep = m // 2 + 1
    y = np.fft.irfft((spec * taper)[:keep], m) * (m / len(x))
    return y - y.mean()


TONED = "tone: 150 Hz HPF, locked 300-2500 Hz +6 dB, unlocked -10 dB"


def tone(y, rpm):
    """The tone above on one loop (whole engine cycles, seamless: the FFT treats it as one period)."""
    m = len(y)
    cycles = max(1, round(m / (120.0 * RATE / rpm)))
    spec = np.fft.rfft(y)
    f = np.arange(len(spec)) * RATE / m
    hp = 1 / np.sqrt(1 + (150 / np.maximum(f, 1e-3)) ** 16)
    locked = np.arange(len(spec)) % cycles == 0
    band = np.clip(np.minimum((f - 250) / 100, (2700 - f) / 400), 0, 1)
    band = 0.5 - 0.5 * np.cos(np.pi * band)   # 300..2500 Hz with soft edges
    g = np.where(locked, 10 ** (6 / 20 * band), 10 ** (-10 / 20))
    out = np.fft.irfft(spec * hp * g, m)
    out -= out.mean()
    return out * np.sqrt(np.mean(y * y) / np.mean(out * out))


def write(dst, loops, header):
    over = max(np.max(np.abs(y)) for _, _, y in loops)
    scale = min(1, 0.97 / over)
    dst.mkdir(parents=True, exist_ok=True)
    for old in dst.glob("*.pcm"):
        old.unlink()
    props = [header, "version=1", f"rate={RATE}"]
    layers = {"on": [], "off": []}
    for rpm, load, y in sorted(loops):
        name = f"{ID}_{rpm}_{load}.pcm"
        data = np.round(np.clip(y * scale, -1, 1) * 32767).astype("<i2").tobytes()
        (dst / name).write_bytes(data)
        props.append(f"{name}.sha256={hashlib.sha256(data).hexdigest()}")
        layers[load].append(f"{name}:{rpm}:{rpm}")
    props += [f"{ID}.on=" + ",".join(layers["on"]), f"{ID}.off=" + ",".join(layers["off"])]
    (dst / "bank.properties").write_text("\n".join(props) + "\n", encoding="utf-8", newline="\n")
    return scale


def retone(dst):
    dst = Path(dst)
    head = (dst / "bank.properties").read_text(encoding="utf-8").splitlines()[0]
    assert "tone:" not in head, "already toned"
    loops = []
    for f in dst.glob(f"{ID}_*.pcm"):
        _, rpm, load = f.stem.split("_")
        y = np.frombuffer(f.read_bytes(), dtype="<i2").astype(np.float64) / 32767
        loops.append((int(rpm), load, tone(y, int(rpm))))
    scale = write(dst, loops, head + "; " + TONED)
    print(f"{len(loops)} loops toned, scale {scale:.3f}")


def main(src, dst):
    src, dst = Path(src), Path(dst)
    loops = []
    for line in (src / "pack.txt").read_text(encoding="utf-8").splitlines():
        p = line.split()
        if p and p[0] == "loop":
            kv = dict(a.split("=") for a in p[2:])
            sr, x = read_wav(src / p[1])
            x = x[int(kv.get("start", 0)):int(kv.get("end", len(x)))]
            loops.append((int(kv["rpm"]), kv["load"], resample_loop(x, sr, int(kv["rpm"]))))
    target = 0.2
    loops = [(r, l, y * min(16, target / np.sqrt(np.mean(y * y)))) for r, l, y in loops]
    loops = [(r, l, tone(y, r)) for r, l, y in loops]
    scale = write(dst, loops, "# LoopEngine built-in pack (scripts/engine_loop_pack.py): de22ev-ves tools/render i4t (DasEtwas/enginesound model), CC0; " + TONED)
    rms = 20 * np.log10(target * scale)
    print(f"{len(loops)} loops, {sum(len(y) for _, _, y in loops)} samples at {RATE} Hz, loop RMS {rms:.1f} dBFS, scale {scale:.3f}")


if __name__ == "__main__":
    if sys.argv[1] == "--tone":
        retone(sys.argv[2])
    else:
        main(*sys.argv[1:3])
