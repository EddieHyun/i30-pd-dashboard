#!/usr/bin/env python3
"""Cut a real-car hscan recording into a small replay file for tests/DriveReplayTest (실차 기록 회귀 시험, E1).

Input: the Pi's HscanDump bin ("HSCB1\\n", u32 ms BE, u8 n, n x (u8 func, u8 size, bytes)) or an old text log of
"RAW ff 0b 8e 01 8b c7 01 00 ..." frames (hscandump raw, 2026-10-29: no times, spread evenly between PC_START and PC_END).
Output: the same HSCB1 records, gzip, from START to END seconds (times from 0), only the slots the engine reads.

  python scripts/drive_cut.py <recording> <start s> <end s> tests/drive/<name>.hscb.gz
"""
import datetime
import gzip
import struct
import sys

# Telemetry.hscanPd's slots that feed the engine's judging: speed, EMS11/12, baro (boost), intake, spark, boost, the 6MT gear, ESP12,
# ambient, TCS13 braking, the lever, the gear, fuel. Doors, lamps, TPMS, the odometer are left out.
KEEP = {0x02, 0x08, 0x09, 0x0a, 0x0b, 0x0c, 0x0e, 0x10, 0x13, 0x14, 0x1b, 0x1d, 0x1f, 0x21}
HEADER = bytes([255, 11, 142, 1, 139, 199, 1, 0])


def read_bin(b):
    i, out = 6, []
    while i + 5 <= len(b):
        t, n = struct.unpack(">I", b[i:i + 4])[0], b[i + 4]
        i += 5
        recs = []
        for _ in range(n):
            if i + 2 > len(b):
                return out
            f, s = b[i], b[i + 1]
            if i + 2 + s > len(b):
                return out
            recs.append((f, b[i + 2:i + 2 + s]))
            i += 2 + s
        out.append((t, recs))
    return out


def read_raw(text):
    def stamp(key):
        for line in text.splitlines():
            if line.startswith("# " + key + "=") or (" " + key + "=") in line:
                v = line.split(key + "=")[1].split("  ")[0].strip()
                return datetime.datetime.strptime(v, "%Y-%m-%d %H:%M:%S.%f")
        return None
    frames = []
    for line in text.splitlines():
        if not line.startswith("RAW "):
            continue
        b = bytes(int(x, 16) for x in line[4:].split())
        if len(b) < 264 or b[:8] != HEADER or b[8] != 0xc7:
            continue
        n, o, recs = b[9] | b[10] << 8, 11, []
        for _ in range(n):
            f, s = b[o], b[o + 1]
            recs.append((f, b[o + 2:o + 2 + s]))
            o += 2 + s
        frames.append(recs)
    a, z = stamp("PC_START"), stamp("PC_END")
    step = (z - a).total_seconds() * 1000 / max(1, len(frames))
    return [(round(k * step), r) for k, r in enumerate(frames)]


def main():
    src, start, end, dst = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), sys.argv[4]
    data = open(src, "rb").read()
    frames = read_bin(data) if data[:6] == b"HSCB1\n" else read_raw(data.decode("utf-8", "replace"))
    out = bytearray(b"HSCB1\n")
    t0, n = None, 0
    for t, recs in frames:
        if t < start * 1000 or t > end * 1000:
            continue
        keep = [(f, d) for f, d in recs if f in KEEP]
        if not keep:
            continue
        t0 = t if t0 is None else t0
        out += struct.pack(">IB", t - t0, len(keep))
        for f, d in keep:
            out += bytes([f, len(d)]) + d
        n += 1
    with gzip.GzipFile(dst, "wb", mtime=0) as g:   # mtime 0: the same cut gives the same bytes
        g.write(out)
    print(f"{dst}: {n} frames, {len(out)} B, gzip {len(open(dst, 'rb').read())} B")


if __name__ == "__main__":
    main()
