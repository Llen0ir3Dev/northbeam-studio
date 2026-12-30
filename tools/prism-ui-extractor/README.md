# PRISM UI Visual Extraction System

A reusable pipeline that converts **real Android screenshots + UIAutomator XML**
into exact, structured, text-only descriptions an AI without vision can use to
reconstruct PRISM Live Studio 5.5.2 — and to compare PRISM against our
independent implementation.

It acquires screenshots **through the user's real `android-device` MCP server**
(no invented tools, no adb emulation, no fabricated coordinates).

## Components

| File | Purpose |
|------|---------|
| `extract.py` | Core engine: color/band statistics, uniform panel detection, edge connected components, Tesseract OCR with confidence, UIAutomator XML parsing, region inference, Markdown visual report, pixel/SSIM/color/OCR comparison. |
| `mcp_bridge.py` | Direct stdio JSON-RPC client for `~/android-mcp/index.mjs`; discovers and calls all 22 real MCP tools; saves real PNG + XML; runs analyze/compare. |
| `batch.py` | Bulk index for all saved PRISM 5.5.2 device/Play Store screenshots. |
| `output/` | Generated per-screen artifacts (preserved original PNG, JSON specs, text-only Markdown description, comparison reports). |

## Real MCP server tool schemas (discovered via `tools/list`)

All 22 tools exist on `android-device` v2.3.0 (`node ~/android-mcp/index.mjs`).
Arguments shown are the exact schemas from the server:

| Tool | Arguments | Use in pipeline |
|------|-----------|-----------------|
| `android_screenshot` | none | Capture real PNG (returns base64 image + byte count) |
| `android_ui_dump` | none | Return full UIAutomator XML string |
| `android_ui_inspect` | none | Formatted element list from XML |
| `android_launch_app` | `package_name: string` | Open PRISM (`com.prism.live`) or ours (`dev.northbeam.studio`) |
| `android_force_stop` | `package_name: string` | Reset app state before capture |
| `android_clear_app_data` | `package_name: string` | Destructive reset (only when explicitly needed) |
| `android_install_apk` | `filename: string` | Install APK from `/sdcard/Download` |
| `android_list_apks` | none | List downloadable APKs |
| `android_list_apps` | none | Installed third-party apps |
| `android_uninstall_app` | `package_name: string` | Uninstall |
| `android_device_info` | none | Model / OS / ABI |
| `android_screen_info` | none | Resolution / density / display info |
| `android_logcat` | `lines?: int (1–300)`, `filter?: "all"\|"errors"\|"warnings"` | Runtime logs |
| `android_clear_logcat` | none | Clear log buffers |
| `android_crash_report` | `lines?: int (20–500)` | Fatal exceptions |
| `android_debug_start` | `package_name: string` | Clear logs + launch + debug session |
| `android_debug_check` | `lines?: int (20–500)` | Process status + crash buffer |
| `android_debug_stop` | none | End debug session |
| `android_running_processes` | none | Process list |
| `android_app_memory` | `package_name: string` | App memory stats |
| `android_memory_info` | none | System RAM |
| `android_battery_info` | none | Battery level / temp |

**Important:** this MCP server has **no tap / swipe / input injection tool**.
Screen navigation must be performed by the user on the physical device;
the agent captures and analyses each resulting state via MCP.

Note also that `android_screenshot` returns an image block which this text-only
model cannot render directly; `mcp_bridge.py` saves the exact bytes to
`original.png` and the extractor produces the readable description instead.

## Output formats per screen

```
output/<screen_label>/
  original.png            # unchanged original screenshot
  hierarchy.xml           # exact UIAutomator XML captured through MCP
  analysis.json           # resolution, methods, summary
  colors.json             # dominant colors + 24 horizontal bands
  regions.json            # inferred regions + confirmed hierarchy controls
  components.json         # estimated uniform panels & detail/icon clusters
  ocr.json                # OCR words/lines with bounding boxes & confidence
  tiles.json              # 6x12 edge-density grid
  hierarchy.json          # parsed nodes with normalized bounds + flags
  visual_description.md   # TEXT-ONLY AI-READABLE REPORT (primary artifact)
  comparison/             # when --compare-to is used
    diff.png
    overlay.png
    comparison.json
    comparison_report.md
```

## Usage

### 1. Capture a live screen through MCP + extract

```bash
cd tools/prism-ui-extractor
python3 mcp_bridge.py capture --package com.prism.live --out output/prism_main
```

The user navigates PRISM on the phone, then:

```bash
python3 mcp_bridge.py capture --out output/prism_settings --label PRISM_SETTINGS
```

### 2. Capture our app and compare to the same PRISM screen

```bash
python3 mcp_bridge.py capture --package dev.northbeam.studio \
    --out output/our_main --label OUR_MAIN \
    --compare-to output/prism_main/original.png
```

### 3. Compare two already-captured screenshots

```bash
python3 extract.py compare <prism.png> <ours.png> --out output/comparison
```

### 4. Analyse a preserved device/Play Store screenshot

```bash
python3 extract.py analyze "$HOME/prism_alt_work/device_prism_screenshots/Screenshot_20261230_122725_PRISM Live.png" \
    --out output/prism_screen_settings --label PRISM_SCREEN_SETTINGS
```

### 5. Batch-index all reference screenshots

```bash
python3 batch.py --input "$HOME/prism_alt_work/device_prism_screenshots" --out output/device_screens
```

### 6. Inspect MCP directly

```bash
python3 mcp_bridge.py list
python3 mcp_bridge.py call android_screen_info
```

## Accuracy rules enforced by the engine

- Every observation is labelled with its `detection_method`
  (`uiautomator_hierarchy`, `tesseract_tsv`, `quantized_uniform_row_runs`,
  `edge_connected_components`, `horizontal_band_color_and_variance`).
- **Confirmed** controls come only from UIAutomator XML (class, resource-id,
  text, content-desc, bounds, clickable, enabled, selected, scrollable).
- Pixel-derived panels and icon clusters are explicitly marked **estimate**;
  no rectangle is asserted to be a button without hierarchy evidence.
- OCR confidence is recorded per word/line; confidence < 60 is flagged
  `uncertain: true` and never silently discarded.
- Coordinates are given in both `bounds_px` and `bounds_normalized`
  (relative to measured resolution), supporting density/resolution differences.
- The original PNG is copied byte-for-byte and never modified.
- `incomplete_or_cropped` records degenerate/cropped captures.

## Workflow loop for the coding agent

1. `mcp_bridge.py capture --package com.prism.live ...` → read `visual_description.md`.
2. Read `hierarchy.json` for exact confirmed control bounds and states.
3. Modify our Compose UI in `~/prism_alt_work/project/app/src/main/kotlin/...`.
4. Build via GitHub Actions; user installs APK from `/sdcard/Download`.
5. `mcp_bridge.py capture --package dev.northbeam.studio ... --compare-to <prism.png>`.
6. Read `comparison/comparison_report.md` and `visual_description.md`.
7. Fix discrepancies and repeat until structural, positional, color, text and
   state parity pass all six gates on the real device.
