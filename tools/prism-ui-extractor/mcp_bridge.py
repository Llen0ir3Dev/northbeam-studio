#!/usr/bin/env python3
"""Direct MCP bridge to the user's real android-device MCP server.

Spawns `node ~/android-mcp/index.mjs` over stdio and speaks MCP JSON-RPC 2.0,
so the extraction engine can acquire real screenshots and UIAutomator XML
through the exact MCP server used by the coding agent — no invented tools,
no adb emulation.

Usage:
  python3 mcp_bridge.py list
  python3 mcp_bridge.py capture --package com.prism.live --out output/prism_home
  python3 mcp_bridge.py dump --out output/prism_home/hierarchy.xml
  python3 mcp_bridge.py call android_device_info
"""
from __future__ import annotations

import argparse
import base64
import json
import os
import subprocess
import sys
from pathlib import Path

HOME = Path(os.environ.get("HOME", "/data/data/com.termux/files/home"))
MCP_ENTRY = HOME / "android-mcp" / "index.mjs"


class McpClient:
    def __init__(self, entry: Path = MCP_ENTRY):
        self.proc = subprocess.Popen(
            ["node", str(entry)],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            bufsize=1,
            env={**os.environ, "HOME": str(HOME)},
        )
        self._id = 0
        self._rpc("initialize", {
            "protocolVersion": "2025-03-26",
            "capabilities": {},
            "clientInfo": {"name": "prism-ui-extractor", "version": "1.0"},
        })

    def _rpc(self, method: str, params: dict | None = None) -> dict:
        self._id += 1
        msg = {"jsonrpc": "2.0", "id": self._id, "method": method}
        if params is not None:
            msg["params"] = params
        assert self.proc.stdin is not None
        self.proc.stdin.write(json.dumps(msg) + "\n")
        self.proc.stdin.flush()
        assert self.proc.stdout is not None
        while True:
            line = self.proc.stdout.readline()
            if not line:
                raise RuntimeError("MCP server closed stdout: " + (self.proc.stderr.read() if self.proc.stderr else ""))
            try:
                data = json.loads(line)
            except json.JSONDecodeError:
                continue
            if data.get("id") == self._id:
                if "error" in data:
                    raise RuntimeError(f"MCP error: {data['error']}")
                return data.get("result", {})

    def list_tools(self) -> list[dict]:
        r = self._rpc("tools/list", {})
        return r.get("tools", [])

    def call(self, name: str, args: dict | None = None) -> dict:
        return self._rpc("tools/call", {"name": name, "arguments": args or {}})

    def close(self):
        try:
            if self.proc.stdin:
                self.proc.stdin.close()
            self.proc.terminate()
            self.proc.wait(timeout=5)
        except Exception:
            self.proc.kill()


def extract_text_and_image(result: dict) -> tuple[str, bytes | None]:
    text_parts = []
    image = None
    for c in result.get("content", []):
        if c.get("type") == "text":
            text_parts.append(c.get("text", ""))
        elif c.get("type") == "image" and c.get("data"):
            image = base64.b64decode(c["data"])
    return "\n".join(text_parts), image


def cmd_list(args):
    c = McpClient()
    tools = c.list_tools()
    for t in tools:
        print(f"{t['name']}: {t.get('description', '')}")
    c.close()


def cmd_call(args):
    c = McpClient()
    res = c.call(args.name, json.loads(args.arguments) if args.arguments else {})
    text, img = extract_text_and_image(res)
    print(text)
    if img and args.save_image:
        Path(args.save_image).write_bytes(img)
        print(f"[image saved to {args.save_image}, {len(img)} bytes]")
    c.close()


def cmd_capture(args):
    from extract import analyze, compare

    c = McpClient()
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    if args.package:
        launch_res = c.call("android_launch_app", {"package_name": args.package})
        launch_text, _ = extract_text_and_image(launch_res)
        (out / "mcp_launch.txt").write_text(launch_text)
    # Verify the foreground hierarchy belongs to the expected package; retry
    # (the device can briefly show Termux/launcher while a launch settles).
    expected = args.package
    dump_text = ""
    for attempt in range(4):
        c.call("android_screenshot")  # acts as a short settle operation on device
        dump_res = c.call("android_ui_dump")
        dump_text, _ = extract_text_and_image(dump_res)
        if not expected or f'package="{expected}"' in dump_text:
            break
        if args.package:
            c.call("android_launch_app", {"package_name": args.package})
    else:
        raise RuntimeError(f"Foreground app never matched {expected}; last hierarchy saved to {out / 'hierarchy.xml'}")
    (out / "hierarchy.xml").write_text(dump_text)
    shot_res = c.call("android_screenshot")
    shot_text, img = extract_text_and_image(shot_res)
    (out / "mcp_screenshot.txt").write_text(shot_text)
    if not img:
        c.close()
        raise RuntimeError("MCP android_screenshot returned no image: " + shot_text[:500])
    shot_path = out / "original.png"
    shot_path.write_bytes(img)
    c.close()

    r = analyze(shot_path, out, hierarchy_path=out / "hierarchy.xml", label=args.label or out.name)
    print(f"Captured via MCP -> {out}/visual_description.md")
    print(json.dumps(r["analysis"]["summary"], indent=2))
    if args.compare_to:
        cmp_res = compare(Path(args.compare_to), shot_path, out / "comparison")
        print(json.dumps({k: v for k, v in cmp_res.items() if k != "band_color_diffs"}, indent=2))


def cmd_dump(args):
    c = McpClient()
    text, _ = extract_text_and_image(c.call("android_ui_dump"))
    Path(args.out).write_text(text)
    c.close()
    print(f"Wrote hierarchy XML ({len(text)} bytes) to {args.out}")


def main():
    p = argparse.ArgumentParser(description="MCP bridge for real Android device capture")
    sub = p.add_subparsers(dest="cmd", required=True)
    sub.add_parser("list")
    cc = sub.add_parser("call")
    cc.add_argument("name")
    cc.add_argument("--arguments")
    cc.add_argument("--save-image")
    cap = sub.add_parser("capture")
    cap.add_argument("--package")
    cap.add_argument("--out", type=Path, required=True)
    cap.add_argument("--label")
    cap.add_argument("--compare-to", type=Path)
    d = sub.add_parser("dump")
    d.add_argument("--out", type=Path, required=True)
    args = p.parse_args()
    {"list": cmd_list, "call": cmd_call, "capture": cmd_capture, "dump": cmd_dump}[args.cmd](args)


if __name__ == "__main__":
    main()
