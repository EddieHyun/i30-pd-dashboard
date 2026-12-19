#!/usr/bin/env python3
"""PC 조작 도구 (owner 12-19 T4): an MCP server (stdio, JSON-RPC lines, stdlib only) with four tools for an agent —
screen · dump · tap · shot — over the apps' adb TEST commands (i30t.py, docs/TEST_SHORTCUTS.md). Works where Mobile MCP
does not (its device server needs Android 9+): the car app on 4.2 and 8.1, the phone app on any.

  claude mcp add i30 -- python D:/path/to/scripts/i30mcp.py      (device: the tool's "device", else $I30_DEVICE, else the only one)
"""
import base64, io, json, os, subprocess, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import i30t   # noqa: E402

DEV = {"type": "string", "description": "adb serial (default: $I30_DEVICE or the only device)"}
APP = {"type": "string", "enum": ["car", "phone"], "description": "car app (default) or phone app"}
TOOLS = [
    {"name": "screen", "description": "Open a car screen by number or name (screen 32, screen 레이스); optional look. Or a settings page: what='settings 1'.",
     "inputSchema": {"type": "object", "properties": {"what": {"type": "string", "description": "'32', '32 3', '레이스', 'settings 1', 'settings close'"}, "device": DEV},
                     "required": ["what"]}},
    {"name": "dump", "description": "What is on the screen now as text: head line, values, then each element 'UI <id> \"text\" [l,t r,b] state actions' (800x480 units for the car).",
     "inputSchema": {"type": "object", "properties": {"app": APP, "device": DEV}}},
    {"name": "tap", "description": "Press an element by id or its text, as a finger would (tap, hold, left, right, up, down). Ids from dump.",
     "inputSchema": {"type": "object", "properties": {"id": {"type": "string"}, "how": {"type": "string", "enum": ["tap", "hold", "left", "right", "up", "down"]},
                                                      "app": APP, "device": DEV}, "required": ["id"]}},
    {"name": "shot", "description": "A screenshot of the device (PNG, at most 800 px wide).",
     "inputSchema": {"type": "object", "properties": {"device": DEV}}},
]
_devs = {}


def dev(serial):
    serial = serial or os.environ.get("I30_DEVICE")
    if not serial:
        found = [l.split()[0] for l in subprocess.run(["adb", "devices"], capture_output=True, text=True).stdout.splitlines()[1:] if l.endswith("\tdevice")]
        if len(found) != 1:
            raise ValueError("choose a device: " + ", ".join(found or ["none connected"]))
        serial = found[0]
    if serial not in _devs:
        _devs[serial] = i30t.Dev(serial)
    return _devs[serial]


def call(name, a):
    d = dev(a.get("device"))
    if name == "screen":
        w = a["what"].strip()
        p = w.split()
        if p[0].isdigit():
            w = " ".join(x for x in p if x.isdigit())   # "8 Classic": the number (and a look number) only
        cmd = w if w.startswith("settings") else "screen " + w
        return [{"type": "text", "text": "\n".join(d.send(cmd, until=r"^TEST (screen|settings|refused)", timeout=10))}]
    if name == "dump":
        app = a.get("app", "car")
        lines = d.send("ui", app, until=r"^UI (end|no )", timeout=15)
        return [{"type": "text", "text": "\n".join(l for l in lines if l.startswith("UI"))}]
    if name == "tap":
        cmd = f"press {a['id']} {a.get('how', 'tap')}"
        return [{"type": "text", "text": "\n".join(d.send(cmd, a.get("app", "car"), until=r"(: now |no such|refused|: tap)", timeout=12))}]
    if name == "shot":
        p = d.shot(Path(os.environ.get("TEMP", "/tmp")) / f"i30mcp_{d.s.replace(':', '_')}.png")
        data = p.read_bytes()
        try:
            from PIL import Image
            im = Image.open(p)
            if im.width > 800:
                im = im.resize((800, im.height * 800 // im.width))
                b = io.BytesIO(); im.save(b, "PNG"); data = b.getvalue()
        except ImportError:
            pass
        return [{"type": "image", "data": base64.b64encode(data).decode(), "mimeType": "image/png"}]
    raise ValueError("no tool " + name)


def answer(msg):
    m, i = msg.get("method"), msg.get("id")
    if i is None:
        return None   # a notification
    if m == "initialize":
        res = {"protocolVersion": msg.get("params", {}).get("protocolVersion", "2024-11-05"), "capabilities": {"tools": {}},
               "serverInfo": {"name": "i30", "version": "1"}}
    elif m == "tools/list":
        res = {"tools": TOOLS}
    elif m == "tools/call":
        p = msg.get("params", {})
        try:
            res = {"content": call(p.get("name"), p.get("arguments") or {})}
        except Exception as e:
            res = {"content": [{"type": "text", "text": f"error: {e}"}], "isError": True}
    elif m == "ping":
        res = {}
    else:
        return {"jsonrpc": "2.0", "id": i, "error": {"code": -32601, "message": "no method " + str(m)}}
    return {"jsonrpc": "2.0", "id": i, "result": res}


def main():
    out = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8", newline="\n")
    for line in io.TextIOWrapper(sys.stdin.buffer, encoding="utf-8"):
        if not line.strip():
            continue
        r = answer(json.loads(line))
        if r is not None:
            out.write(json.dumps(r, ensure_ascii=False) + "\n")
            out.flush()


if __name__ == "__main__":
    main()
