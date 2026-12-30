#!/usr/bin/env python3
"""PRISM UI visual extraction engine for text-only AI agents.

Converts Android screenshots + UIAutomator XML hierarchies into precise
structured JSON and detailed Markdown descriptions, and compares two
screens pixel-by-pixel, by region, by color, and by OCR text.

Dependencies: Python 3, Pillow, NumPy, tesseract CLI (optional but recommended).
No OpenCV required.

Usage:
  python3 extract.py analyze SHOT.png --out output/home_studio [--hierarchy hierarchy.xml] [--label HOME_STUDIO]
  python3 extract.py compare REF.png OURS.png --out output/comparison
  python3 extract.py compare REF_DIR OURS_DIR --out output/comparison
"""
from __future__ import annotations

import argparse
import json
import math
import os
import re
import shutil
import subprocess
import sys
from collections import Counter
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageEnhance, ImageFilter, ImageOps

TESSERACT = shutil.which("tesseract")


# --------------------------------------------------------------------------- #
# Helpers
# --------------------------------------------------------------------------- #

def hex_of(rgb) -> str:
    r, g, b = (int(round(float(c))) for c in rgb[:3])
    return f"#{r:02X}{g:02X}{b:02X}"


def norm_bounds(b: tuple[int, int, int, int], w: int, h: int) -> dict:
    x1, y1, x2, y2 = b
    return {
        "x": round(x1 / w, 4),
        "y": round(y1 / h, 4),
        "width": round(max(0, x2 - x1) / w, 4),
        "height": round(max(0, y2 - y1) / h, 4),
    }


def px_bounds(b: tuple[int, int, int, int]) -> dict:
    x1, y1, x2, y2 = b
    return {"x": x1, "y": y1, "width": max(0, x2 - x1), "height": max(0, y2 - y1)}


def rgb_dist(a, b) -> float:
    return math.sqrt(sum((float(a[i]) - float(b[i])) ** 2 for i in range(3)))


def load_image(path: Path) -> Image.Image:
    im = Image.open(path)
    return im.convert("RGB")


# --------------------------------------------------------------------------- #
# Color analysis
# --------------------------------------------------------------------------- #

def quantize(arr: np.ndarray, step: int = 16) -> np.ndarray:
    """Bucket RGB values to coarse bins for dominant-color counting."""
    return (arr.astype(np.int32) // step * step).clip(0, 255).astype(np.uint8)


def dominant_colors(im: Image.Image, top: int = 12, step: int = 12) -> list[dict]:
    small = im.resize((min(im.width, 540), min(im.height, 1170)), Image.Resampling.BILINEAR)
    arr = np.asarray(small)
    q = quantize(arr, step)
    flat = q.reshape(-1, 3)
    # Count exact bucket tuples
    packed = (flat[:, 0].astype(np.int32) << 16) | (flat[:, 1].astype(np.int32) << 8) | flat[:, 2].astype(np.int32)
    counts = np.bincount(packed, minlength=1 << 24)
    idx = np.argsort(counts)[::-1][: top * 3]
    total = float(flat.shape[0])
    out = []
    for i in idx:
        cnt = int(counts[i])
        if cnt == 0:
            continue
        r, g, b = (i >> 16) & 255, (i >> 8) & 255, i & 255
        # compute exact mean RGB for this bucket
        mask = (packed == i)
        mean = flat[mask].mean(axis=0)
        out.append({"hex": hex_of(mean), "rgb": [int(round(v)) for v in mean],
                    "fraction": round(cnt / total, 5), "pixels_estimate": int(round(cnt / total * im.width * im.height))})
        if len(out) >= top:
            break
    return out


def band_colors(im: Image.Image, band_count: int = 24) -> list[dict]:
    arr = np.asarray(im)
    h = arr.shape[0]
    out = []
    for i in range(band_count):
        y1 = int(i * h / band_count)
        y2 = int((i + 1) * h / band_count)
        band = arr[y1:y2]
        flat = band.reshape(-1, 3)
        mean = flat.mean(axis=0)
        std = flat.std(axis=0).mean()
        q = quantize(flat, 16)
        packed = (q[:, 0].astype(np.int32) << 16) | (q[:, 1].astype(np.int32) << 8) | q[:, 2].astype(np.int32)
        bc = np.bincount(packed, minlength=1 << 24)
        top_i = int(np.argmax(bc))
        dom_rgb = [((top_i >> 16) & 255) + 8, ((top_i >> 8) & 255) + 8, (top_i & 255) + 8]
        out.append({
            "index": i,
            "y": [y1, y2],
            "y_normalized": [round(y1 / h, 4), round(y2 / h, 4)],
            "mean_hex": hex_of(mean),
            "dominant_hex": hex_of(dom_rgb),
            "dominant_fraction": round(float(bc[top_i]) / flat.shape[0], 4),
            "mean_brightness": round(float(mean.mean()), 2),
            "detail_std": round(float(std), 2),
            "kind": "high_detail" if std > 32 else ("solid_panel" if float(bc[top_i]) / flat.shape[0] > 0.55 else "mixed"),
        })
    return out


def edge_density(im: Image.Image, cols: int = 6, rows: int = 12) -> list[dict]:
    """Per-tile edge density via PIL FIND_EDGES; detects icon/detail clusters."""
    small = im.resize((cols * 60, rows * 60), Image.Resampling.BILINEAR)
    gray = ImageOps.grayscale(small)
    edges = np.asarray(gray.filter(ImageFilter.FIND_EDGES), dtype=np.float32)
    tiles = []
    w, h = im.width, im.height
    tw, th = 60, 60
    for r in range(rows):
        for c in range(cols):
            tile = edges[r * th:(r + 1) * th, c * tw:(c + 1) * tw]
            density = float((tile > 28).mean())
            x1, y1 = int(c * w / cols), int(r * h / rows)
            x2, y2 = int((c + 1) * w / cols), int((r + 1) * h / rows)
            tiles.append({
                "grid": [c, r],
                "bounds_px": px_bounds((x1, y1, x2, y2)),
                "bounds_normalized": norm_bounds((x1, y1, x2, y2), w, h),
                "edge_density": round(density, 4),
                "dominant_hex": dominant_colors(im.crop((x1, y1, x2, y2)), top=1, step=16)[0]["hex"],
            })
    return tiles


def detect_components(im: Image.Image) -> dict:
    """Estimate uniform-color panels and high-detail (icon/text) clusters.

    Uses quantized color runs for panels and connected components on a
    downsampled edge mask for detail clusters. All results are tagged as
    estimates; only UIAutomator XML supplies confirmed controls.
    """
    w, h = im.size
    arr = np.asarray(im.resize((w // 2, h // 2), Image.Resampling.BILINEAR), dtype=np.int16)
    sw, sh = arr.shape[1], arr.shape[0]

    # --- uniform-color horizontal strips (panels / toolbars) ---
    # Quantize to 8-step bins; a row is "uniform" if >85% of pixels share one bin.
    q = (arr // 8).astype(np.int32)
    packed = (q[:, :, 0] << 16) | (q[:, :, 1] << 8) | q[:, :, 2]
    strips = []
    start = 0
    cur_dom = None
    for y in range(sh + 1):
        dom = None
        frac = 0.0
        if y < sh:
            bc = np.bincount(packed[y], minlength=1 << 24)
            dom = int(np.argmax(bc))
            frac = float(bc[dom]) / sw
        ok = frac > 0.85
        if cur_dom is None and ok:
            start, cur_dom = y, dom
        elif cur_dom is not None and (not ok or dom != cur_dom or y == sh):
            height = y - start
            if height >= 12:  # >=24 px at original scale
                block = packed[start:y]
                bc = np.bincount(block.ravel(), minlength=1 << 24)
                d = int(np.argmax(bc))
                rgb = [((d >> 16) & 255) + 4, ((d >> 8) & 255) + 4, (d & 255) + 4]
                # estimate left/right margin where dominant color holds
                col_match = (block == d).mean(axis=0)
                xs = np.where(col_match > 0.9)[0]
                x1, x2 = (int(xs[0]) * 2, int(xs[-1] + 1) * 2) if len(xs) else (0, w)
                strips.append({
                    "bounds_px": px_bounds((x1, start * 2, x2, y * 2)),
                    "bounds_normalized": norm_bounds((x1, start * 2, x2, y * 2), w, h),
                    "background_hex_estimate": hex_of(rgb),
                    "uniformity": round(float(bc[d]) / block.size, 3),
                    "detection_method": "quantized_uniform_row_runs",
                    "kind": "solid_panel_estimate",
                })
            cur_dom = dom if ok else None
            start = y

    # --- detail clusters (icons, text glyph groups) ---
    gray = ImageOps.grayscale(Image.fromarray(arr.astype(np.uint8)))
    edges = np.asarray(gray.filter(ImageFilter.FIND_EDGES), dtype=np.int16)
    mask = edges > 26
    # downsample mask by 2 more (135 x 292) for fast connected components
    small = mask.reshape(sh // 2, 2, sw // 2, 2).any(axis=(1, 3))
    mh, mw = small.shape
    seen = np.zeros_like(small, dtype=bool)
    clusters = []
    scale = 4  # small pixel -> original pixel
    for y in range(mh):
        for x in range(mw):
            if not small[y, x] or seen[y, x]:
                continue
            stack = [(y, x)]
            seen[y, x] = True
            minx = maxx = x
            miny = maxy = y
            count = 0
            while stack:
                cy, cx = stack.pop()
                count += 1
                if cx < minx: minx = cx
                if cx > maxx: maxx = cx
                if cy < miny: miny = cy
                if cy > maxy: maxy = cy
                for ny, nx in ((cy-1, cx), (cy+1, cx), (cy, cx-1), (cy, cx+1)):
                    if 0 <= ny < mh and 0 <= nx < mw and small[ny, nx] and not seen[ny, nx]:
                        seen[ny, nx] = True
                        stack.append((ny, nx))
            bx1, by1, bx2, by2 = minx * scale, miny * scale, (maxx + 1) * scale, (maxy + 1) * scale
            bw, bh = bx2 - bx1, by2 - by1
            if count >= 6 and 16 <= bw <= 400 and 16 <= bh <= 400:
                crop = im.crop((bx1, by1, bx2, by2))
                clusters.append({
                    "bounds_px": px_bounds((bx1, by1, bx2, by2)),
                    "bounds_normalized": norm_bounds((bx1, by1, bx2, by2), w, h),
                    "edge_pixels": count,
                    "region_mean_hex": hex_of(np.asarray(crop).reshape(-1, 3).mean(axis=0)),
                    "kind": "detail_cluster_estimate_icon_or_text",
                    "detection_method": "edge_connected_components",
                })
    clusters.sort(key=lambda c: (c["bounds_px"]["y"], c["bounds_px"]["x"]))
    return {"uniform_panels": strips, "detail_clusters": clusters}


# --------------------------------------------------------------------------- #
# OCR
# --------------------------------------------------------------------------- #

def _tesseract_pass(im: Image.Image, offset_y: int, scale: int, contrast: float, psm: int, method: str) -> list[dict]:
    if not TESSERACT:
        return []
    work = im.resize((im.width * scale, im.height * scale), Image.Resampling.LANCZOS)
    work = ImageEnhance.Contrast(ImageOps.grayscale(work)).enhance(contrast)
    tmp = "/data/data/com.termux/files/usr/tmp/opencode/_ocr_input.png"
    work.save(tmp)
    cmd = [TESSERACT, tmp, "stdout", "--psm", str(psm), "tsv", "-l", "eng"]
    try:
        out = subprocess.check_output(cmd, stderr=subprocess.DEVNULL, text=True, timeout=90)
    except (subprocess.SubprocessError, OSError):
        return []
    rows = []
    for line in out.splitlines()[1:]:
        parts = line.split("\t")
        if len(parts) < 12:
            continue
        level, page, block, par, line_no, word_no, left, top, width, height, conf, text = parts[:12]
        txt = (text or "").strip()
        if not txt:
            continue
        try:
            c = float(conf)
            x = int(left) / scale
            y = int(top) / scale + offset_y
            bw, bh = int(width) / scale, int(height) / scale
        except ValueError:
            continue
        rows.append({
            "text": txt,
            "confidence": round(c, 1),
            "uncertain": c < 60,
            "bounds_px": {"x": round(x), "y": round(y), "width": round(bw), "height": round(bh)},
            "bounds_normalized": norm_bounds((round(x), round(y), round(x + bw), round(y + bh)), im.width, im.height),
            "estimated_font_px": round(bh, 1),
            "method": method,
        })
    return rows


def run_tesseract_tsv(im: Image.Image, psm: int = 11) -> list[dict]:
    """Multiple OCR passes; keep highest-confidence recognition per bounding region."""
    if not TESSERACT:
        return []
    passes = [
        (0, 2, 1.55, psm, "full_2x_contrast155_psm11"),
        (100, 2, 1.50, psm, "contentcrop_2x_contrast150_psm11"),
        (0, 2, 1.55, 6, "full_2x_contrast155_psm6"),
    ]
    all_rows = []
    for off_y, scale, contrast, p, method in passes:
        crop = im.crop((0, off_y, im.width, im.height)) if off_y else im
        all_rows.extend(_tesseract_pass(crop, off_y, scale, contrast, p, method))
    # de-duplicate overlapping identical tokens, prefer higher confidence
    best: list[dict] = []
    for r in sorted(all_rows, key=lambda x: (-x["confidence"], x["bounds_px"]["y"])):
        b = r["bounds_px"]
        dup = False
        for e in best:
            eb = e["bounds_px"]
            if r["text"].lower() == e["text"].lower() and abs(b["x"] - eb["x"]) < 25 and abs(b["y"] - eb["y"]) < 30:
                dup = True
                break
        if not dup:
            best.append(r)
    return sorted(best, key=lambda x: (x["bounds_px"]["y"], x["bounds_px"]["x"]))


def group_ocr_lines(words: list[dict], y_tolerance: int = 18) -> list[dict]:
    """Merge word boxes into horizontal text lines."""
    words = sorted(words, key=lambda w: (w["bounds_px"]["y"], w["bounds_px"]["x"]))
    lines = []
    for w in words:
        y = w["bounds_px"]["y"]
        placed = False
        for ln in lines:
            if abs(y - ln["y"]) <= y_tolerance:
                ln["words"].append(w)
                ln["x1"] = min(ln["x1"], w["bounds_px"]["x"])
                ln["y1"] = min(ln["y1"], w["bounds_px"]["y"])
                ln["x2"] = max(ln["x2"], w["bounds_px"]["x"] + w["bounds_px"]["width"])
                ln["y2"] = max(ln["y2"], w["bounds_px"]["y"] + w["bounds_px"]["height"])
                placed = True
                break
        if not placed:
            lines.append({"y": y, "x1": w["bounds_px"]["x"], "y1": w["bounds_px"]["y"],
                          "x2": w["bounds_px"]["x"] + w["bounds_px"]["width"],
                          "y2": w["bounds_px"]["y"] + w["bounds_px"]["height"], "words": [w]})
    out = []
    for ln in lines:
        ws = sorted(ln["words"], key=lambda w: w["bounds_px"]["x"])
        text = " ".join(w["text"] for w in ws)
        confs = [w["confidence"] for w in ws]
        box = (ln["x1"], ln["y1"], ln["x2"], ln["y2"])
        out.append({
            "text": text,
            "mean_confidence": round(sum(confs) / len(confs), 1),
            "uncertain": any(w["uncertain"] for w in ws),
            "bounds_px": px_bounds(box),
            "bounds_normalized": norm_bounds(box, 1080, 2340),  # replaced below
            "estimated_font_px": round(max(w["estimated_font_px"] for w in ws), 1),
            "alignment": "center" if abs((ln["x1"] + ln["x2"]) / 2 - 540) < 90 else
                         ("left" if ln["x1"] < 360 else "right"),
            "words": ws,
        })
    return out


# --------------------------------------------------------------------------- #
# UIAutomator hierarchy
# --------------------------------------------------------------------------- #

def parse_hierarchy(xml_path: Path) -> dict:
    import xml.etree.ElementTree as ET
    root = ET.parse(xml_path).getroot()
    w = h = 1080
    nodes = []
    for n in root.iter("node"):
        b = n.attrib.get("bounds", "")
        m = re.match(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", b)
        bounds = tuple(int(v) for v in m.groups()) if m else (0, 0, 0, 0)
        if bounds[2] > w:
            w = bounds[2]
        if bounds[3] > h:
            h = bounds[3]
        nodes.append({
            "class": n.attrib.get("class", ""),
            "resource_id": n.attrib.get("resource-id", ""),
            "text": n.attrib.get("text", ""),
            "content_desc": n.attrib.get("content-desc", ""),
            "package": n.attrib.get("package", ""),
            "bounds_px": px_bounds(bounds),
            "clickable": n.attrib.get("clickable") == "true",
            "enabled": n.attrib.get("enabled") == "true",
            "focusable": n.attrib.get("focusable") == "true",
            "selected": n.attrib.get("selected") == "true",
            "scrollable": n.attrib.get("scrollable") == "true",
            "bounds_raw": bounds,
        })
    for n in nodes:
        n["bounds_normalized"] = norm_bounds(n["bounds_raw"], w, h)
        del n["bounds_raw"]
        n["visible"] = n["bounds_px"]["width"] > 0 and n["bounds_px"]["height"] > 0
    return {"source": str(xml_path), "screen_px": [w, h], "node_count": len(nodes), "nodes": nodes}


# --------------------------------------------------------------------------- #
# Region inference
# --------------------------------------------------------------------------- #

def infer_regions(im: Image.Image, bands: list[dict], hierarchy: dict | None) -> list[dict]:
    """Combine band color/detail changes and hierarchy bounds into coarse regions."""
    regions = []
    h = im.height
    # Group contiguous bands with identical kind, min 3 bands (~290 px)
    cur = None
    for b in bands + [{"index": len(bands), "y": [h, h], "kind": "END"}]:
        if cur is None:
            cur = {"kind": b["kind"], "y1": b["y"][0], "y2": b["y"][1], "bands": [b["index"]]}
        elif b["kind"] == cur["kind"]:
            cur["y2"] = b["y"][1]
            cur["bands"].append(b["index"])
        else:
            if cur["y2"] - cur["y1"] >= int(h * 0.04):
                regions.append(cur)
            cur = {"kind": b["kind"], "y1": b["y"][0], "y2": b["y"][1], "bands": [b["index"]]}
    out = []
    for i, r in enumerate(regions):
        crop = im.crop((0, r["y1"], im.width, r["y2"]))
        dom = dominant_colors(crop, top=1, step=12)[0]["hex"]
        mean = np.asarray(crop).reshape(-1, 3).mean(axis=0)
        out.append({
            "id": f"R{i + 1}",
            "role_estimate": "high_detail_content" if r["kind"] == "high_detail" else
                             ("solid_control_band" if r["kind"] == "solid_panel" else "mixed_band"),
            "bounds_px": px_bounds((0, r["y1"], im.width, r["y2"])),
            "bounds_normalized": norm_bounds((0, r["y1"], im.width, r["y2"]), im.width, im.height),
            "dominant_hex": dom,
            "mean_hex": hex_of(mean),
            "detection_method": "horizontal_band_color_and_variance",
            "band_indices": r["bands"],
        })
    if hierarchy:
        # Attach exact measured hierarchy controls as confirmed elements
        controls = []
        for n in hierarchy["nodes"]:
            if not n["visible"]:
                continue
            if n["text"] or n["content_desc"] or n["clickable"]:
                controls.append({
                    "class": n["class"].split(".")[-1],
                    "text": n["text"],
                    "content_desc": n["content_desc"],
                    "bounds_px": n["bounds_px"],
                    "bounds_normalized": n["bounds_normalized"],
                    "clickable": n["clickable"],
                    "enabled": n["enabled"],
                    "selected": n["selected"],
                    "detection_method": "uiautomator_hierarchy",
                })
        out.append({"id": "H1", "role_estimate": "confirmed_hierarchy_controls",
                    "detection_method": "uiautomator_hierarchy", "elements": controls})
    return out


# --------------------------------------------------------------------------- #
# Main analyze
# --------------------------------------------------------------------------- #

def analyze(image_path: Path, out_dir: Path, hierarchy_path: Path | None = None,
            label: str | None = None, ocr_enabled: bool = True) -> dict:
    out_dir.mkdir(parents=True, exist_ok=True)
    dest = out_dir / "original.png"
    if image_path.resolve() != dest.resolve():
        shutil.copy2(image_path, dest)
    im = load_image(image_path)
    w, h = im.size

    colors = {
        "resolution": [w, h],
        "aspect_ratio": round(w / h, 5),
        "dominant_colors": dominant_colors(im),
        "horizontal_bands": band_colors(im),
        "method": "quantized_histogram_plus_band_statistics",
    }
    bands = colors["horizontal_bands"]
    tiles = edge_density(im)
    components = detect_components(im)
    regions = infer_regions(im, bands, parse_hierarchy(hierarchy_path) if hierarchy_path else None)
    ocr_words = run_tesseract_tsv(im) if ocr_enabled else []
    ocr_lines = group_ocr_lines(ocr_words)
    for ln in ocr_lines:
        ln["bounds_normalized"] = norm_bounds(
            (ln["bounds_px"]["x"], ln["bounds_px"]["y"],
             ln["bounds_px"]["x"] + ln["bounds_px"]["width"],
             ln["bounds_px"]["y"] + ln["bounds_px"]["height"]), w, h)
    hierarchy = parse_hierarchy(hierarchy_path) if hierarchy_path else None
    if hierarchy:
        (out_dir / "hierarchy.xml").write_bytes(hierarchy_path.read_bytes())

    analysis = {
        "label": label or image_path.stem,
        "source_image": str(image_path),
        "resolution": [w, h],
        "aspect_ratio": round(w / h, 5),
        "orientation": "portrait" if h > w else "landscape",
        "incomplete_or_cropped": (w == 0 or h == 0),
        "methods_used": ["pixel_statistics", "band_analysis", "tile_edge_density", "tesseract_ocr"]
                        + (["uiautomator_hierarchy"] if hierarchy else []),
        "summary": {
            "dominant_background": colors["dominant_colors"][0]["hex"] if colors["dominant_colors"] else None,
            "band_count": len(bands),
            "ocr_line_count": len(ocr_lines),
            "hierarchy_node_count": hierarchy["node_count"] if hierarchy else 0,
        },
    }
    (out_dir / "analysis.json").write_text(json.dumps(analysis, indent=2, ensure_ascii=False))
    (out_dir / "colors.json").write_text(json.dumps(colors, indent=2, ensure_ascii=False))
    (out_dir / "regions.json").write_text(json.dumps(regions, indent=2, ensure_ascii=False))
    (out_dir / "ocr.json").write_text(json.dumps({"lines": ocr_lines, "words": ocr_words}, indent=2, ensure_ascii=False))
    if hierarchy:
        (out_dir / "hierarchy.json").write_text(json.dumps(hierarchy, indent=2, ensure_ascii=False))
    (out_dir / "tiles.json").write_text(json.dumps(tiles, indent=2, ensure_ascii=False))
    (out_dir / "components.json").write_text(json.dumps(components, indent=2, ensure_ascii=False))
    md = render_visual_description(analysis, colors, regions, ocr_lines, hierarchy, components)
    (out_dir / "visual_description.md").write_text(md)
    return {"analysis": analysis, "colors": colors, "regions": regions, "ocr": ocr_lines,
            "hierarchy": hierarchy, "components": components, "markdown": md}


def render_visual_description(analysis, colors, regions, ocr_lines, hierarchy, components=None) -> str:
    w, h = analysis["resolution"]
    L = [f"# VISUAL DESCRIPTION: {analysis['label']}", "",
         "Generated by tools/prism-ui-extractor/extract.py for text-only AI inspection.",
         "Every observation is labelled with its detection method. Estimates are explicit.", "",
         "## DEVICE / SCREEN",
         f"- Resolution: {w} x {h} px (aspect {analysis['aspect_ratio']}, {analysis['orientation']})",
         f"- Incomplete/cropped: {analysis['incomplete_or_cropped']}",
         f"- Methods: {', '.join(analysis['methods_used'])}", "",
         "## COLORS (measured, quantized histogram)", ""]
    for c in colors["dominant_colors"][:8]:
        L.append(f"- {c['hex']} RGB{c['rgb']} — {c['fraction'] * 100:.1f}% (~{c['pixels_estimate']} px)")
    L += ["", "## HORIZONTAL BANDS (24 equal bands, y in px)", "",
          "| # | Y range | Mean | Dominant | Detail std | Kind |",
          "|---|---------|------|----------|-----------|------|"]
    for b in colors["horizontal_bands"]:
        L.append(f"| {b['index']:2d} | {b['y'][0]:4d}-{b['y'][1]:4d} | {b['mean_hex']} | {b['dominant_hex']} "
                 f"({b['dominant_fraction']*100:.0f}%) | {b['detail_std']:.1f} | {b['kind']} |")
    L += ["", "## REGIONS (estimated from band color/variance transitions)", ""]
    for r in regions:
        if r["id"].startswith("H"):
            continue
        bp = r["bounds_px"]
        L.append(f"### {r['id']} — {r['role_estimate']} ({r['detection_method']})")
        L.append(f"- Bounds px: [{bp['x']},{bp['y']}][{bp['x']+bp['width']},{bp['y']+bp['height']}] | "
                 f"normalized: {r['bounds_normalized']}")
        L.append(f"- Dominant: {r['dominant_hex']} | Mean: {r['mean_hex']}")
        L.append("")
    L += ["## OCR TEXT (tesseract, uncertain items marked)", ""]
    if not ocr_lines:
        L.append("_No text recognized with sufficient confidence._")
    else:
        L.append("| Text | Confidence | Uncertain | Bounds px | Font px | Align |")
        L.append("|------|-----------|-----------|-----------|---------|-------|")
        for ln in ocr_lines:
            b = ln["bounds_px"]
            L.append(f"| `{ln['text']}` | {ln['mean_confidence']} | {ln['uncertain']} | "
                     f"[{b['x']},{b['y']}][{b['x']+b['width']},{b['y']+b['height']}] | "
                     f"{ln['estimated_font_px']} | {ln['alignment']} |")
    L.append("")
    if components:
        L += ["## ESTIMATED UNIFORM PANELS (pixel run analysis; not confirmed buttons)", ""]
        for p in components["uniform_panels"][:30]:
            b = p["bounds_px"]
            L.append(f"- [{b['x']},{b['y']}][{b['x']+b['width']},{b['y']+b['height']}] "
                     f"{p['background_hex_estimate']} uniformity={p['uniformity']} "
                     f"norm={p['bounds_normalized']}")
        L += ["", "## ESTIMATED DETAIL CLUSTERS (icons/text glyphs; not confirmed buttons)", ""]
        for c in components["detail_clusters"][:40]:
            b = c["bounds_px"]
            L.append(f"- [{b['x']},{b['y']}][{b['x']+b['width']},{b['y']+b['height']}] "
                     f"edges={c['edge_pixels']} mean={c['region_mean_hex']} "
                     f"norm={c['bounds_normalized']}")
        L.append("")
    if hierarchy:
        L += ["## CONFIRMED UI HIERARCHY CONTROLS (UIAutomator XML)", "",
              "| Class | Text | Content-desc | Bounds px | Clickable | Enabled | Selected |",
              "|--------|------|--------------|-----------|-----------|---------|----------|"]
        seen = set()
        for n in hierarchy["nodes"]:
            if not n["visible"] or not (n["text"] or n["content_desc"] or n["clickable"]):
                continue
            b = n["bounds_px"]
            key = (n["class"], n["text"], n["content_desc"], tuple(b.values()))
            if key in seen:
                continue
            seen.add(key)
            L.append(f"| {n['class'].split('.')[-1]} | {n['text']} | {n['content_desc']} | "
                     f"[{b['x']},{b['y']}][{b['x']+b['width']},{b['y']+b['height']}] | "
                     f"{n['clickable']} | {n['enabled']} | {n['selected']} |")
        L.append("")
    L += ["## UNCERTAINTY / LIMITATIONS",
          "- Icon glyphs and bitmap controls cannot be identified by OCR; use hierarchy content-desc when present.",
          "- Region boundaries are inferred from pixel statistics, not from the app's source layout.",
          "- Text inside custom OpenGL/Unity surfaces may be absent from UIAutomator XML.",
          "- Confidence < 60 is flagged `uncertain=True`; do not treat as verified text.", ""]
    return "\n".join(L)


# --------------------------------------------------------------------------- #
# Comparison
# --------------------------------------------------------------------------- #

def compare(ref_path: Path, ours_path: Path, out_dir: Path) -> dict:
    out_dir.mkdir(parents=True, exist_ok=True)
    ref = load_image(ref_path)
    ours = load_image(ours_path)
    if ref.size != ours.size:
        ours_cmp = ours.resize(ref.size, Image.Resampling.LANCZOS)
    else:
        ours_cmp = ours
    a = np.asarray(ref, dtype=np.float32)
    b = np.asarray(ours_cmp, dtype=np.float32)
    diff = np.abs(a - b)
    mean_abs = float(diff.mean())
    pixel_diff_pct = float((diff.max(axis=2) > 24).mean() * 100)
    # Luminance SSIM-like global statistic (mean/variance/covariance)
    la, lb = a.mean(axis=2), b.mean(axis=2)
    ma, mb = la.mean(), lb.mean()
    va, vb = la.var(), lb.var()
    cov = ((la - ma) * (lb - mb)).mean()
    c1, c2 = (0.01 * 255) ** 2, (0.03 * 255) ** 2
    ssim = float(((2 * ma * mb + c1) * (2 * cov + c2)) / ((ma * ma + mb * mb + c1) * (va + vb + c2)))
    # Band-level color difference
    ref_bands = band_colors(ref)
    our_bands = band_colors(ours_cmp)
    band_diffs = []
    for rb, ob in zip(ref_bands, our_bands):
        d = rgb_dist(
            tuple(int(rb["mean_hex"][i:i+2], 16) for i in (1, 3, 5)),
            tuple(int(ob["mean_hex"][i:i+2], 16) for i in (1, 3, 5)),
        )
        band_diffs.append({"band": rb["index"], "y": rb["y"],
                           "ref_mean": rb["mean_hex"], "ours_mean": ob["mean_hex"],
                           "color_distance": round(d, 1),
                           "ref_kind": rb["kind"], "ours_kind": ob["kind"]})
    # OCR diff
    ref_ocr = group_ocr_lines(run_tesseract_tsv(ref))
    our_ocr = group_ocr_lines(run_tesseract_tsv(ours_cmp))
    ref_texts = {re.sub(r"[^a-z0-9 ]", "", x["text"].lower()).strip() for x in ref_ocr}
    our_texts = {re.sub(r"[^a-z0-9 ]", "", x["text"].lower()).strip() for x in our_ocr}
    missing = sorted(t for t in ref_texts - our_texts if len(t) >= 3)
    extra = sorted(t for t in our_texts - ref_texts if len(t) >= 3)

    # Component position / size / spacing differences (pixel-derived estimates)
    ref_comp = detect_components(ref)
    our_comp = detect_components(ours_cmp)

    def _center(c):
        b = c["bounds_px"]
        return b["x"] + b["width"] / 2, b["y"] + b["height"] / 2

    def _match(list_a, list_b, threshold):
        remaining = list(range(len(list_b)))
        matched = []
        for i, a in enumerate(list_a):
            ax, ay = _center(a)
            best_j, best_d = None, threshold
            for j in remaining:
                bx, by = _center(list_b[j])
                d = math.hypot(ax - bx, ay - by)
                if d < best_d:
                    best_d, best_j = d, j
            if best_j is not None:
                remaining.remove(best_j)
                b = list_b[best_j]
                ab, bb = a["bounds_px"], b["bounds_px"]
                matched.append({
                    "ref_bounds_px": ab, "ours_bounds_px": bb,
                    "dx": bb["x"] - ab["x"], "dy": bb["y"] - ab["y"],
                    "dw": bb["width"] - ab["width"], "dh": bb["height"] - ab["height"],
                    "center_distance": round(best_d, 1),
                })
        missing = [list_a[i] for i in range(len(list_a))
                   if not any(m["ref_bounds_px"] == list_a[i]["bounds_px"] for m in matched)]
        extra = [list_b[j] for j in remaining]
        return matched, missing, extra

    panel_match, panel_missing, panel_extra = _match(
        ref_comp["uniform_panels"], our_comp["uniform_panels"], 160)
    cluster_match, cluster_missing, cluster_extra = _match(
        ref_comp["detail_clusters"], our_comp["detail_clusters"], 90)

    # Confirmed hierarchy control differences when XML exists next to either PNG
    hierarchy_diff = None
    ref_xml = ref_path.parent / "hierarchy.xml"
    our_xml = ours_path.parent / "hierarchy.xml"
    if ref_xml.exists() and our_xml.exists():
        rh = parse_hierarchy(ref_xml)
        oh = parse_hierarchy(our_xml)
        def keyed(h):
            d = {}
            for n in h["nodes"]:
                k = (n["text"], n["content_desc"])
                if any(k):
                    d.setdefault(k, []).append(n)
            return d
        rk, ok = keyed(rh), keyed(oh)
        h_matched, h_missing, h_extra = [], [], []
        for k, nodes in rk.items():
            if k not in ok:
                h_missing.append({"text": k[0], "content_desc": k[1],
                                  "bounds_px": nodes[0]["bounds_px"]})
            else:
                a, b = nodes[0], ok[k][0]
                ab, bb = a["bounds_px"], b["bounds_px"]
                h_matched.append({"text": k[0], "content_desc": k[1],
                                  "ref_bounds_px": ab, "ours_bounds_px": bb,
                                  "dx": bb["x"] - ab["x"], "dy": bb["y"] - ab["y"],
                                  "dw": bb["width"] - ab["width"], "dh": bb["height"] - ab["height"]})
        for k, nodes in ok.items():
            if k not in rk:
                h_extra.append({"text": k[0], "content_desc": k[1],
                                "bounds_px": nodes[0]["bounds_px"]})
        hierarchy_diff = {"matched": h_matched, "missing_in_ours": h_missing,
                          "extra_in_ours": h_extra,
                          "method": "uiautomator_hierarchy_keyed_by_text_and_content_desc"}

    # Output images
    diff_img = Image.fromarray(np.clip(diff * 2, 0, 255).astype(np.uint8))
    diff_img.save(out_dir / "diff.png")
    overlay = Image.blend(ref, ours_cmp, 0.5)
    overlay.save(out_dir / "overlay.png")

    result = {
        "reference": str(ref_path), "ours": str(ours_path),
        "reference_resolution": list(ref.size), "ours_resolution": list(ours.size),
        "mean_absolute_pixel_diff": round(mean_abs, 2),
        "pixels_different_pct": round(pixel_diff_pct, 2),
        "luminance_ssim_estimate": round(ssim, 4),
        "band_color_diffs": band_diffs,
        "ocr_missing_in_ours": missing,
        "ocr_extra_in_ours": extra,
        "component_diffs": {
            "uniform_panels": {"matched": panel_match, "missing_in_ours": panel_missing, "extra_in_ours": panel_extra},
            "detail_clusters": {"matched": cluster_match, "missing_in_ours": cluster_missing, "extra_in_ours": cluster_extra},
            "method": "pixel_uniform_runs_and_edge_connected_components",
        },
        "hierarchy_diff": hierarchy_diff,
        "outputs": {"diff": str(out_dir / "diff.png"), "overlay": str(out_dir / "overlay.png")},
    }
    (out_dir / "comparison.json").write_text(json.dumps(result, indent=2, ensure_ascii=False))
    lines = ["# UI COMPARISON REPORT", "",
             f"- Reference: `{ref_path}` ({ref.size[0]}x{ref.size[1]})",
             f"- Ours: `{ours_path}` ({ours.size[0]}x{ours.size[1]})",
             f"- Mean absolute pixel diff: **{mean_abs:.2f}** / 255",
             f"- Pixels differing >24: **{pixel_diff_pct:.2f}%**",
             f"- Luminance SSIM estimate: **{ssim:.4f}**", "",
             "## BAND-BY-BAND COLOR DIFFERENCE", "",
             "| Band | Y range | Ref mean | Ours mean | ΔRGB | Ref kind | Ours kind |",
             "|------|---------|----------|-----------|------|----------|-----------|"]
    for bd in band_diffs:
        lines.append(f"| {bd['band']:2d} | {bd['y'][0]:4d}-{bd['y'][1]:4d} | {bd['ref_mean']} | "
                     f"{bd['ours_mean']} | {bd['color_distance']} | {bd['ref_kind']} | {bd['ours_kind']} |")
    lines += ["", "## OCR TEXT DIFFERENCE", "",
              f"- Missing in ours: {missing or 'none'}",
              f"- Extra in ours: {extra or 'none'}", "",
              "## COMPONENT POSITION / SIZE DIFFERENCES (estimated from pixels)", "",
              f"- Matched uniform panels: {len(panel_match)} | missing: {len(panel_missing)} | extra: {len(panel_extra)}",
              f"- Matched detail clusters: {len(cluster_match)} | missing: {len(cluster_missing)} | extra: {len(cluster_extra)}",
              "", "| Ref panel bounds | Ours panel bounds | Δx | Δy | Δw | Δh | Center Δ |",
              "|------------------|-------------------|----|----|----|----|----------|"]
    for m in panel_match[:24]:
        a, b = m["ref_bounds_px"], m["ours_bounds_px"]
        lines.append(f"| [{a['x']},{a['y']}][{a['x']+a['width']},{a['y']+a['height']}] | "
                     f"[{b['x']},{b['y']}][{b['x']+b['width']},{b['y']+b['height']}] | "
                     f"{m['dx']:+d} | {m['dy']:+d} | {m['dw']:+d} | {m['dh']:+d} | {m['center_distance']} |")
    if hierarchy_diff:
        lines += ["", "## CONFIRMED HIERARCHY CONTROL DIFFERENCES (UIAutomator XML)", "",
                  "| Text / content-desc | Ref bounds | Ours bounds | Δx | Δy | Δw | Δh |",
                  "|----------------------|------------|-------------|----|----|----|----|"]
        for m in hierarchy_diff["matched"][:40]:
            a, b = m["ref_bounds_px"], m["ours_bounds_px"]
            label = m["text"] or m["content_desc"]
            lines.append(f"| `{label}` | [{a['x']},{a['y']}][{a['x']+a['width']},{a['y']+a['height']}] | "
                         f"[{b['x']},{b['y']}][{b['x']+b['width']},{b['y']+b['height']}] | "
                         f"{m['dx']:+d} | {m['dy']:+d} | {m['dw']:+d} | {m['dh']:+d} |")
        lines += ["", f"- Missing controls in ours: {hierarchy_diff['missing_in_ours'] or 'none'}",
                  f"- Extra controls in ours: {hierarchy_diff['extra_in_ours'] or 'none'}"]
    lines += ["", "## VERDICT",
              "Major discrepancies remain" if (pixel_diff_pct > 20 or missing) else "Minor discrepancies",
              ""]
    (out_dir / "comparison_report.md").write_text("\n".join(lines))
    return result


def main():
    p = argparse.ArgumentParser(description="PRISM UI visual extraction engine")
    sub = p.add_subparsers(dest="cmd", required=True)
    a = sub.add_parser("analyze")
    a.add_argument("image", type=Path)
    a.add_argument("--out", type=Path, required=True)
    a.add_argument("--hierarchy", type=Path)
    a.add_argument("--label")
    c = sub.add_parser("compare")
    c.add_argument("reference", type=Path)
    c.add_argument("ours", type=Path)
    c.add_argument("--out", type=Path, required=True)
    args = p.parse_args()
    if args.cmd == "analyze":
        r = analyze(args.image, args.out, args.hierarchy, args.label)
        print(json.dumps(r["analysis"], indent=2))
        print(f"Wrote {args.out}/visual_description.md")
    else:
        r = compare(args.reference, args.ours, args.out)
        print(json.dumps({k: v for k, v in r.items()
                          if k not in ("band_color_diffs", "component_diffs", "hierarchy_diff")}, indent=2))


if __name__ == "__main__":
    main()
