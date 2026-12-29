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
| S02 | Home / Main Branch | 4 modes `CONNECT · LIVE · VIDEO · PHOTO` + 3 horizontal pages | `StudioRoot.kt`: 4-mode bar, pager (`Video only mode` \| `Live streaming screen` \| `My Studio`), `⋮` More menu; CONNECT explicitly excluded | Mirrors `[R] main_branch_tab_*` |
| S03 | Live Studio (center) | LIVE page | Full-bleed shared EGL preview, quick-setting strip, LIVE badge, END transition, effects/beauty/chat/edit/share dock | Full-bleed compositor preview, top bar, status strip, bottom menubar |
| S04 | Go Live / Stream Setup | LIVE page → prep sheet | `GoLivePrepSheet`: title, description, quality, multistream, local record, `#EFFC35` Go Live CTA | Destinations, broadcast info, quality, advanced, recording |
| S05 | Destination Manager | More → Destinations | Manual RTMP/RTMPS destinations, URL validation, Keystore-encrypted keys | Destination list + YouTube row (Google sign-in planned M5) |
| S06 | My Studio (Source Library) | 3rd pager page | `Media` (photo picker → composited image layers), `Playlist`, `Text`, `Widget`, `Edit` | Photos, Videos, Music, Text, QR, Web, Playlists, Applied |
| S07 | Overlay Editor | My Studio → Edit | Layer order/visibility/delete + text inspector sliders (canvas gizmo pending) | Canvas, gizmo handles, inspector |
| S08 | Text Overlay Studio | My Studio → Text | 6 template categories + static Canvas text overlays | Template categories |
| S09 | Effects Panel | Effects dock → sheet | 7 categories, 8 Color grades + preview blur, 60dp/10dp tiles; cloud/chroma/AI labeled excluded | Color, Blur, Chroma Key, Beauty, Stickers/Masks, Favorites, Search |
| S10 | Camera Pro Panel | Quick strip + More | Flash, torch, mic mute, camera on/off, fit/full, mirror, AF, zoom, stats; manual exposure/ISO excluded | AF/MF, manual focus, exposure, WB, zoom slider |
| S11 | Audio Mixer | — | `AudioConfig` persisted + mic mute; live meters planned | Per-bus volume meters/sliders |
| S12 | Screen Broadcast Control | — | Not implemented (planned M6) | Share entire screen / one app |
| S13 | Scene Manager | More → Scenes | Scene list, order, layers persisted | Scene strip, `+ New`, reorder |
| S14 | Recording & Media | VIDEO/PHOTO → media sheet | Local MP4 recording, JPEG capture, `LocalMediaSheet` + `FileProvider` open | Record toggle, recordings list |
| S15 | Settings | More → Settings | Dark theme, preview fit, auto-rotate, haptics, defaults, health HUD, thermal preference, 60fps experimental, auto-save title | Settings groups |
| S16 | Live End / Session Summary | LIVE → END | 3-second countdown + Cancel/End now; post-stream summary planned | Duration, bitrate, share |

## Implemented milestone status (M1–M4, source complete; device verification pending)

- M1: DataStore persistence, manual RTMP destinations, settings, device diagnostics, disabled chat placeholder.
- M2: Camera2 preview session (flip, zoom, tap-to-focus, AF/AE control, flash/torch/mirror), capability probe.
- M3: OpenGL ES 3.0 EGL compositor, hardware AVC/AAC MediaCodec pipeline, MediaMuxer local recording, in-house RTMP/RTMPS publisher with reconnect and multistream fan-out.
- M4: 4-mode/3-page reference shell, shared full-bleed preview, live controls, effects preview grades, My Studio Media/Text overlays, VIDEO/PHOTO capture, local media browser.

See [REFERENCE_PARITY_REPORT.md](REFERENCE_PARITY_REPORT.md) for the strict six-gate validation matrix.

## Known visual discrepancies

Full tracking, IDs and evidence: [VISUAL_DISCREPANCY_REPORT.md](VISUAL_DISCREPANCY_REPORT.md).

- O01–O04, O07–O09: source parity implemented; **on-device screenshot/interaction comparison still pending**.
- O05–O06: audio mixer meters and MediaProjection remain planned.
