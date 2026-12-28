# UI specification

This document records the reconstructed UI of Northbeam Studio (PRISM Live Studio Community
Edition) screen by screen, with layout structure, component placement and the design tokens
defined in [DESIGN_TOKENS.md](DESIGN_TOKENS.md). Values are derived from the reference APK
resources (`com.prism.live` 5.5.2) and the official Google Play / PRISM guide screenshots;
where a value could not be measured, it is flagged as `estimated`. See
[VISUAL_DISCREPANCY_REPORT.md](VISUAL_DISCREPANCY_REPORT.md) for the full measurement log and
screen-by-screen discrepancy tracking.

Target device: Samsung Galaxy A17 4G (SM-A175F), 360x760 dp portrait.

## Common chrome (all screens)

Measured directly from `com.prism.live` 5.5.2 APK resources and official Play screenshots:

- Background: `bg_deep_charcoal` (`#161518`, `color/dark`), preview backdrop `bg_midnight` (`#020107`).
- Panels/cards: `surface_panel` (`#1D1D1D`) / `surface_elevated` (`#282828`) with 8dp radius,
  hairline border `border_subtle` (`#33FFFFFF`).
- Accent for active/selected/focus: `accent_lime` (`#EFFC35`, `color/button_background_enable`),
  pressed `#D2DF15`; header/tab indicator `header_slate` (`#464E66`).
- Primary action (`GO LIVE`): `accent_lime` `#EFFC35` with `text_on_accent` `#020107`;
  disabled `#EAEBED` / `#33050407`.
- LIVE/REC indicator: `live_red` (`#FF273B`, `color/color_ff273b`).
- Text: `text_primary` `#FFFFFF`, `text_secondary` `#B3FFFFFF`, `text_disabled` `#4DFFFFFF`.
- Bottom navigation (portrait): `surface_bottom_menu` (`#1E1E1F`) bar, `#464E66` active
  indicator, 12sp inactive / 14sp active labels (`default_navigation_text_size`,
  `default_navigation_active_text_size`), 44dp item size (`editing_gnb_item_size`).
- Status bar insets handled via system insets; no overlap with toolbar.

## Screen inventory

| # | Screen | Tabs / routes | Implemented in this repo | Reference (5.5.2) |
|---|---|---|---|---|
| S01 | Entry / Launch | — | Offline-first entry, no login | Direct entry to S02 |
| S02 | Home / Main Branch | LIVE · CONNECT · PHOTO · VIDEO | Implemented as six-tab shell (Studio, Scenes, Sources, Destinations, Settings, Device) | Mirrors `[R] main_branch_tab_*` |
| S03 | Live Studio (center) | Studio tab | Camera2 preview + controls (Milestone 2) | Full-bleed compositor preview, top bar, status strip, bottom menubar |
| S04 | Go Live / Stream Setup | Studio tab | Broadcast details, destinations, disabled GO LIVE | Destinations, broadcast info, quality, advanced, recording |
| S05 | Destination Manager | Destinations tab | Manual RTMP/RTMPS destinations, URL validation, Keystore-encrypted keys | Destination list + YouTube row (Google sign-in planned M5) |
| S06 | My Studio (Source Library) | Sources tab | Source/asset placeholders | Photos, Videos, Music, Text, QR, Web, Playlists, Applied |
| S07 | Overlay Editor | — | Scene layers list (persisted) | Canvas, gizmo handles, inspector |
| S08 | Text Overlay Studio | — | Text layer model (persisted) | Template categories |
| S09 | Effects Panel | — | Not implemented | Color, Blur, Chroma Key, Beauty, Stickers/Masks, Favorites, Search |
| S10 | Camera Pro Panel | Studio tab | Flip, zoom, tap focus, flash, torch, mirror (Milestone 2) | AF/MF, manual focus, exposure, WB, zoom slider |
| S11 | Audio Mixer | — | Audio config persisted (sample rate, bitrate, gains, mute/solo) | Per-bus volume meters/sliders |
| S12 | Screen Broadcast Control | — | Not implemented | Share entire screen / one app |
| S13 | Scene Manager | Scenes tab | Scene list, order, layers persisted | Scene strip, `+ New`, reorder |
| S14 | Recording & Media | — | Mp4Recorder planned (M3) | Record toggle, recordings list |
| S15 | Settings | Settings tab | Dark theme, preview fit, auto-rotate, haptics, defaults, health HUD, thermal preference, 60fps experimental, auto-save title | Settings groups |
| S16 | Live End / Session Summary | — | Stream stats placeholders | Duration, bitrate, share |

## Implemented milestone status (M1/M2)

- M1: six-tab shell, DataStore persistence, manual RTMP destinations, scene/layer persistence, settings, device diagnostics, disabled chat placeholder.
- M2: Camera2 preview session (flip, zoom, tap-to-focus, AF/AE control, flash/torch/mirror), capability probe.
- M3 (in progress): OpenGL ES 3.0 EGL compositor, hardware AVC/AAC MediaCodec pipeline, MediaMuxer local recording, in-house RTMP/RTMPS publisher with reconnect and multistream fan-out.

## Known visual discrepancies (to be resolved in M3+)

Full tracking, IDs and evidence: [VISUAL_DISCREPANCY_REPORT.md](VISUAL_DISCREPANCY_REPORT.md).

- O01: bottom navigation model is a 6-tab Compose Navigation shell; the reference uses a
  4-mode `CONNECT · LIVE · VIDEO · PHOTO` bar plus horizontal swipe to My Studio / video-only.
  Bar colors and typography now match measured reference tokens.
- O02: studio screen lacks the top quick-setting strip (flash, mic, camera, fit/full, mirror,
  AF/MF, resolution, stats) and effects dock; M3 wiring is in progress.
- O04–O08: effect panel, audio mixer, screen broadcast control, overlay editor, text overlay
  studio, recording list and live end summary are not yet implemented (Planned per roadmap).
