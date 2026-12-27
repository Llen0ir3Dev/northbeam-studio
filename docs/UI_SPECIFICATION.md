# UI specification

This document records the reconstructed UI of Northbeam Studio (PRISM Live Studio Community
Edition) screen by screen, with layout structure, component placement and the design tokens
defined in [DESIGN_TOKENS.md](DESIGN_TOKENS.md). Values are derived from the reference APK
resources (`com.prism.live` 5.5.2) and the Phase D reconstruction plan; where a value could not
be measured, it is flagged as `estimated`.

Target device: Samsung Galaxy A17 4G (SM-A175F), 360x760 dp portrait.

## Common chrome (all screens)

- Background: `bg_deep_charcoal` (`#101318`).
- Panels/cards: `surface_panel` (`#1A1F27`) with 8dp radius, subtle border `border_subtle`.
- Accent for active/selected/focus: `accent_electric_cyan` (`#34D3E8`).
- Primary action (GO LIVE / END): `live_amber` (`#FF6B3D`), text on amber `#05121A`.
- Text: `text_primary` `#E8EDF7`; secondary `text_secondary` `#9FB0CC`; disabled `text_disabled` `#5C6A84`.
- Bottom navigation (portrait): `surface_panel` bar, compact icon+label pills, 48dp height.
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

- Bottom navigation model in this reconstruction is a 6-tab Compose Navigation shell; the
  reference uses a menubar/dock pattern. Fidelity will be revisited in the UI refinement task.
- Studio screen layout does not yet include the top bar (back/minimize, camera quick settings,
  aspect/fit toggle, health HUD, recording badge, live timer) because the M3 engine is not
  wired to the screen; this is tracked as a known limitation.
- Effect panel, audio mixer, screen broadcast control, overlay editor, text overlay studio,
  recording list and live end summary are not yet implemented (Planned/M2 per roadmap).
