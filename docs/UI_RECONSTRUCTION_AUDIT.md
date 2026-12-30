# UI Reconstruction Audit — PRISM Live Studio 5.5.2

**Authority:** real device `SM-A175F` (Android 17, 1080×2340 @450 dpi),
`com.prism.live` version 5.5.2, captured through the `android-device` MCP server
(`android_screenshot` + `android_ui_dump`) and via 20 preserved on-device
screenshots in `~/prism_alt_work/device_prism_screenshots/` plus 8 official
5.5.2 Play Store screenshots in `~/prism_alt_work/playstore_screenshots/`.

**Text-only visual understanding:** every screenshot is converted by
`tools/prism-ui-extractor/` into `visual_description.md` + structured JSON.
No observation below is based on guessing image content; hierarchy rows are
**confirmed** measurements, while pixel-derived regions are explicitly
**estimated**.

## Extraction workflow (reproducible)

```bash
cd tools/prism-ui-extractor
python3 mcp_bridge.py capture --package com.prism.live --out output/prism_main
# user navigates PRISM on device
python3 mcp_bridge.py capture --out output/prism_<next> --label PRISM_<NEXT>
python3 mcp_bridge.py capture --package dev.northbeam.studio --out output/our_main \
    --compare-to output/prism_main/original.png
```

Generated artifacts: `original.png` (unchanged), `hierarchy.xml`,
`analysis.json`, `colors.json`, `regions.json`, `components.json`, `ocr.json`,
`tiles.json`, `hierarchy.json`, `visual_description.md`,
`comparison/comparison_report.md`.

## Confirmed PRISM 5.5.2 main screen (Camera off / setup state)

Measured from `tools/prism-ui-extractor/output/prism_live_capture/hierarchy.xml`
(65 nodes, `android_screenshot` 1080×2340). Confirmation method:
`uiautomator_hierarchy`.

### Global window

| Property | Measured value |
|---|---|
| Content frame | `[0,101][1080,2205]` (clickable FrameLayout) |
| System status bar | `[0,0][1080,97]`, pure `#000000` (hidden/immersive) |
| System nav / gesture bar | `[0,2205][1080,2340]` |
| Dominant background | `#181818` (78.4% of pixels) |
| Secondary colors | `#000000` 9.9%, `#0C1824` 4.1%, `#FCFCFC` 2.3%, `#303030` 1.2% |

### Top row (`y = 117–199`)

| Control | Confirmed bounds px | Flags | Notes |
|---|---|---|---|
| `more` (ImageView) | `[26,119][161,199]` | clickable | 135×80 |
| flip camera (View) | `[161,119][296,199]` | clickable | 135×80, adjacent to `more` |
| right pill (View) | `[697,117][914,199]` | clickable | 217×82 |
| `MyPageButton` (View) | `[925,119][1060,199]` | — | inner `[928,122][1057,251]` |
| extra full-width row (View) | `[0,199][1080,334]` | clickable | y 199–334 |

### Preview / aspect card (`y = 595–1342`)

| Element | Confirmed bounds px | Flags |
|---|---|---|
| center 9:16 aspect card (View) | `[401,611][679,1106]` | clickable, 278×495 |
| `9:16` (TextView) | `[499,834][582,883]` | not clickable |
| `edit_icon` (ImageView) | `[561,595][696,730]` | clickable |
| `Video aspect ratio: 9:16\nCapture orientation: Portrait` | `[335,1134][744,1220]` | not clickable |
| `Screensaver` (TextView) | `[368,1251][582,1298]` | not clickable |
| Screensaver toggle (View) | `[591,1207][726,1342]` | clickable |

### Source tabs (`y = 1703–1838`)

| Label | Bounds px | Clickable | Enabled |
|---|---|---|---|
| `Screen` | `[302,1703][437,1838]` | true | **false** (disabled in this state) |
| `Camera` | `[471,1703][606,1838]` | true | true |
| `VTuber` | `[643,1703][778,1838]` | true | true |

### Ready row (`y = 1870–2011`)

| Element | Bounds px | Clickable | Enabled |
|---|---|---|---|
| left circle (View) | `[149,1874][284,2009]` | true | true |
| `ReadyButton` (View) | `[329,1870][751,2011]` | false | true |
| right circle (View) | `[797,1874][932,2009]` | true | **false** |

### Bottom mode bar (`y = 2079–2214`)

| Mode label | Label bounds px | Parent clickable bounds px |
|---|---|---|
| `CONNECT` | `[248,2121][427,2168]` | `[211,2079][464,2214]` |
| `LIVE` | `[501,2121][580,2168]` | `[464,2079][617,2214]` |
| `VIDEO` | `[654,2121][764,2168]` | `[617,2079][801,2214]` |
| `PHOTO` | `[838,2121][968,2168]` | `[801,2079][1005,2214]` |

Mode bar widths are **not equal**: CONNECT 253 px, LIVE 153 px, VIDEO 184 px,
PHOTO 204 px (total 794 px, left margin 211 px, right margin 75 px).

### OCR-confirmed text (from `ocr.json` on the same capture)

`9:16`, `Video aspect ratio: 9:16`, `Capture orientation: Portrait`,
`Screensaver`, `Camera`, `VTuber`, `Ready`, `CONNECT`, `LIVE`, `VIDEO`, `PHOTO`.

## Other confirmed 5.5.2 screens (from preserved device screenshots)

| Screenshot | OCR-confirmed content |
|---|---|
| `110642` | `Import pictures and videos by swiping.`, `Screen`, `Camera`, `VTuber`, `Ready` |
| `110651`, `110655` | `Media`, `Playlist`, `Text`, `Widget`, `My Studio`, `Try adding media files/sources to your camera screen via My Studio.` |
| `110725` | `Media`, `Playlist`, `Text`, `Web`, `My Studio`, `Try adding media files/sou…` |
| `110746`–`110822` | settings list: `Flash off`, `Mic on`, `Camera off`, `View screen full`, `Ask me anything`, `Live`, `Use live status indicator`, `Remote control connection`, `Camera`, `Flip front-facing camera`, `Stabilization`, `Focus mode AF`, `Camera Pro`, `Camera Chroma Key`, `Audio`, `Use Bluetooth microphone`, `Noise suppressor`, `Audio Mixer`, `Voice Changer`, `Find the feature you need` |
| `122725` | `9:16`, `Video aspect ratio: 9:16`, `Capture orientation: Portrait`, `Screen settings`, `Close`, `Broadcast aspect ratio`, `16:9`, `Scene editing`, `Screensaver settings`, `Use Accessibility Mic`, `Keep your voice on air even when another app takes over mic access.`, `OFF` |
| `122729` | `9:16`, `Video aspect ratio: 9:16`, `Capture orientation: Portrait`, `Screensaver`, `Back`, `Screensaver settings`, `Close`, `Hide broadcasting screen`, `Display screensaver image on the live.`, `Select the style`, `Be Right Back`, `RIGHT BACK SOON`, `COMING SOON`, `THANKS FOR WATCHING` |
| `122736`, `122739`, `122743` | `Screen capture (Portrait)`, `Layers`, `+`, `X`, `Screen capture`, `My scene (9:16)` |
| `110703` | `Video only mode`, `Swipe left for broadcast settings.` |

Full per-screenshot descriptions are indexed in
`tools/prism-ui-extractor/output/device_screens/index.md` (generated by `batch.py`).

## Known structural conflicts with current implementation

The current `StudioRoot.kt` was designed from older reference screenshots and
**does not match** the measured 5.5.2 main screen:

1. Current app uses `StudioPreviewLayer` full-bleed behind a 3-page
   `HorizontalPager` with `VideoOnlyPage | LiveStreamingPage | MyStudioPage`;
   PRISM 5.5.2 opens directly on the **setup state** above, with the 9:16
   aspect card, source tabs (`Screen` disabled / `Camera` / `VTuber`), and the
   `ReadyButton` row at fixed measured coordinates.
2. Current `StudioModeBar` divides the bottom bar into 4 equal weights; PRISM's
   measured bar is 794 px wide, offset from the left (211 px), with unequal
   segment widths (253 / 153 / 184 / 204 px).
3. Current app's top bar, quick-setting strip and dock positions have not yet
   been measured against PRISM's captured hierarchy.

These are tracked as open discrepancies in `docs/VISUAL_DISCREPANCY_REPORT.md`
and must be closed with repeated MCP capture → extract → compare cycles before
any six-gate screen is marked passed.

## Gate status

| Gate | Status |
|---|---|
| Interface created | Partial — existing shell predates 5.5.2 reconstruction |
| Interface compared to reference | **In progress** — extraction system built and first real capture analysed |
| Interaction implemented | Partial — not yet aligned to 5.5.2 screen structure |
| Functionality implemented | Partial — camera preview defect open |
| Automated tests passed | CI build currently failing on `EglCompositor.kt:158` (`680f4fd`) |
| Real-device verification passed | **Not passed** |
