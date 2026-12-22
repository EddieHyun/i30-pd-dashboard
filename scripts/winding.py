#!/usr/bin/env python3
"""Generate shared/src/com/veloster/vehicle/WindingData.java: six Korean mountain roads for the circuit screen's 와인딩 view.

Road lines come from OpenStreetMap (© OpenStreetMap contributors, ODbL 1.0; the generated file is under the ODbL).
Fetch the ways below with an Overpass query and pass the JSON (python scripts/winding.py --query prints the query):

    [out:json];way(id:<all ids in ROADS>);out body geom;

    python scripts/winding.py winding.json

The roads, their ends, the way lists (tunnels past the passes and short cuts left out) and the sector points are from
upstream reikop/veloster-n-dashboard scripts/drives.py (MIT, 85e7f16); the coordinates are read from OpenStreetMap here.
The line is the shortest way along those ways from A to B.
"""
import heapq
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from circuits import polyline

ROOT = Path(__file__).resolve().parents[1]
TARGET = ROOT / "shared/src/com/veloster/vehicle/WindingData.java"
# id, name, region, A, B, road, A and B (lat, lon), sector points from A to B, way ids
ROADS = [
    ("jungmi", "중미산", "경기 가평·양평", "유명산길 입구", "중미산삼거리", "유명로", (37.601397, 127.493013), (37.579264, 127.45795),
     [(37.59514, 127.48567), (37.60169, 127.48613), (37.58753, 127.46589)],
     [527834940]),
    ("hangye", "한계령", "강원 양양", "오색 대청봉길 입구", "한계령휴게소", "설악로", (38.08485, 128.449449), (38.097387, 128.406548),
     [(38.08804, 128.43715), (38.08985, 128.42822), (38.09269, 128.41326), (38.09182, 128.40819)],
     [573458686, 652512588, 652512586, 551150421, 584319072, 584319071, 652512592, 652512591, 652512597, 652512594, 551150422,
      575162488, 575162471, 652512611, 652512607, 575162467, 652512605, 652512601, 575162482, 652512618, 652512614, 563656092,
      104371010]),
    ("guryong", "구룡령", "강원 홍천", "은행나무숲 입구", "구룡령", "구룡령로", (37.828145, 128.466462), (37.879274, 128.513992),
     [(37.83186, 128.47564), (37.85071, 128.50216), (37.85275, 128.51405), (37.8633, 128.51616)],
     [501280206, 538307991, 538307992, 469044046, 469283568, 44573157, 546133303, 1255825100, 649362299]),
    ("malti", "말티재", "충북 보은", "장재리", "말티재전망대", "속리산로", (36.49507, 127.774446), (36.49906, 127.789282),
     [(36.49762, 127.78363), (36.49712, 127.78474)],
     [149172599, 296626708, 296626705]),
    ("jeongnyeong", "정령치", "전북 남원", "고기삼거리", "정령치휴게소", "정령치로", (35.384505, 127.505211), (35.363795, 127.521998),
     [(35.36813, 127.50678), (35.36479, 127.51151), (35.36375, 127.51828)],
     [37410345, 1181286115]),
    ("jian", "지안재·오도재", "경남 함양", "지안재 북쪽", "지리산제일문", "지방도 1023호선", (35.481642, 127.697614), (35.444039, 127.700436),
     [(35.47315, 127.70241), (35.44799, 127.70032)],
     [1468997202, 1468997203]),
]


def dist(a, b):
    return math.hypot((a[0] - b[0]) * 110540, (a[1] - b[1]) * 111320 * math.cos(math.radians(a[0])))


def shortest(lines, a, b):
    """The points from the one nearest a to the one nearest b along the lines (Dijkstra)."""
    net = {}
    for g in lines:
        for p, q in zip(g, g[1:]):
            net.setdefault(p, []).append(q)
            net.setdefault(q, []).append(p)
    first, last = (min(net, key=lambda p: dist(p, t)) for t in (a, b))
    if max(dist(a, first), dist(b, last)) > 100:
        raise SystemExit("an end is more than 100 m off the road")
    best, came, heap = {first: 0}, {}, [(0, first)]
    while heap:
        d, p = heapq.heappop(heap)
        if p == last:
            break
        for q in net[p] if d == best[p] else ():
            e = d + dist(p, q)
            if e < best.get(q, math.inf):
                best[q], came[q] = e, p
                heapq.heappush(heap, (e, q))
    path = [last]
    while path[-1] != first:
        path.append(came[path[-1]])
    return path[::-1]


def main():
    ids = sorted({w for r in ROADS for w in r[-1]})
    if sys.argv[1:] == ["--query"]:
        print(f"[out:json];way(id:{','.join(map(str, ids))});out body geom;")
        return
    ways = {e["id"]: [(p["lat"], p["lon"]) for p in e["geometry"]] for e in json.load(open(sys.argv[1], encoding="utf-8"))["elements"] if e["type"] == "way"}
    rows = []
    for rid, name, region, start, end, road, a, b, marks, track in ROADS:
        path = shortest([ways[w] for w in track], a, b)
        gates = []
        for m in marks:
            i = min(range(len(path)), key=lambda k: dist(path[k], m))
            if dist(path[i], m) > 5 or not (gates or [0])[-1] < i < len(path) - 1:
                raise SystemExit(f"{rid}: look at the sector point {m} again")   # a newer extract moved it
            gates.append(i)
        length = round(sum(dist(p, q) for p, q in zip(path, path[1:])))
        rows.append((rid, name, region, start, end, road, str(length), polyline(path), ",".join(map(str, gates))))
        print(f"{rid}: {len(path)} points, {length} m, sectors {len(gates) + 1}")
    body = ",\n".join("        {" + ",".join('"' + v.replace("\\", "\\\\").replace('"', '\\"') + '"' for v in r) + "}" for r in rows)
    TARGET.write_text(f'''// Generated by scripts/winding.py from {Path(sys.argv[1]).name}. Do not edit.
// Road data © OpenStreetMap contributors, available under the Open Database License (ODbL) 1.0:
// https://www.openstreetmap.org/copyright · https://opendatacommons.org/licenses/odbl/1-0/
// This file (not the rest of the repository) is under the ODbL.
package com.veloster.vehicle;

/** 와인딩: id, name, region, A, B, road, length (m), the road from A to B as a Google polyline, and the points where a new
 *  sector starts (WindingRoad). */
final class WindingData {{
    private WindingData(){{}}
    static final String[][] ROADS={{
{body}
    }};
}}
''', encoding="utf-8", newline="\n")
    print(f"{len(rows)} roads -> {TARGET.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
