# Visual discrepancy report

Reference authority: **PRISM Live Studio 5.5.2** (`com.prism.live`) — APK resources
(`aapt2 dump resources`) and official Google Play / PRISM guide screenshots captured
2026-12-28 into `~/prism_alt_work/reference_screenshots/s01.png … s08.png`
(reference images are **not** committed to this repository; only measurements and
documentation are).

Target device: Samsung Galaxy A17 4G (SM-A175F), 360×760 dp portrait.

## Measurement method

1. `aapt2 dump resources com.prism.live.apk` → exact ARGB hex values for `type color`
   and `type dimen` (34,417 lines saved locally, never redistributed).
2. Pixel/histogram analysis of the 8 official Google Play screenshots with Pillow:
   dominant colors in top/bottom bands, bounding boxes, and OCR (`tesseract`) for labels.
3. Cross-check against official documentation of mobile screen elements
   (`guide.prismlive.com`, `guide.ncloud-docs.com`, `prismlive.com/en_us/faq/faq.html`).

### Confirmed reference measurements

| Source | Exact measured value | Matches APK resource |
|---|---|---|
| Play screenshot `s04.png` Go Live CTA | `#EFFC35` | `color/button_background_enable` = `#FFEFFC35` |
| Play screenshot `s07.png` My Studio bottom menu | `#1E1E1F`, `#1D1D1D` | `color/mystudio_bottom_menu_background`, `color/color_1d1d1d` |
| Play screenshot `s02.png`, `s03.png` dark chrome | `#181818`, `#0D0D0D` | `color/color_161617`, `color/color_0d0d0e` |
| APK `color/header_background`, `color/tab_indicator` | `#464E66` | slate header/selected tab |
| APK `color/color_ff273b` | `#FF273B` | LIVE/REC red |
| APK `color/button_text_color_enable` | `#020107` | text on lime button |
| APK `color/button_background_disable` | `#EAEBED` | disabled primary button |
| APK `dimen/default_navigation_active_text_size` | 14sp | active nav label |
| APK `dimen/default_navigation_text_size` | 12sp | inactive nav label |
| APK `dimen/effect_item_size` / `effect_item_round_radius` | 60dp / 10dp | effect tiles |

## Resolved discrepancies (Phase D → measured reference)

| ID | Area | Phase D approximation | Reference (measured) | Resolution |
|---|---|---|---|---|
| D01 | Palette — primary accent | `#34D3E8` electric cyan | `#EFFC35` lime | Replaced in `NorthbeamTokens` and all UI screens; `DarkColors.primary` = `AccentLime`. |
| D02 | Palette — LIVE/REC | `#FF6B3D` amber | `#FF273B` red (`color/color_ff273b`) | `LiveAmber` alias now `#FF273B`; LIVE badge and stop control use measured red. |
| D03 | Palette — base/panels | `#101318` / `#1A1F27` / `#232B38` | `#161518` / `#1D1D1D` / `#282828` / `#1E1E1F` | `BgDeepCharcoal`, `SurfacePanel`, `SurfaceElevated`, `SurfaceBottomMenu` updated. |
| D04 | Palette — text | `#E8EDF7` / `#9FB0CC` / `#5C6A84` | `#FFFFFF` / `#B3FFFFFF` / `#4DFFFFFF` | Updated to white-alpha ladder from resources. |
| D05 | Bottom navigation colors | generic Material defaults | `#1E1E1F` bar, `#464E66` indicator, `#EFFC35` selected icon/text, 12/14sp labels | `StudioRoot.kt` `NavigationBar`/`NavigationBarItemDefaults` updated. |
| D06 | Spacing/shape tokens | ad-hoc `14.dp`, `10.dp` | measured 2/4/6/8/10/12/16/20/24/32/48dp, 8dp card radius, 10dp effect tile radius | `NorthbeamTokens.Spacing` and `NorthbeamTokens.Shapes` centralized. |

## Open discrepancies (tracked, not yet closed)

| ID | Screen / area | Reference behaviour | Current implementation | Priority | Notes |
|---|---|---|---|---|---|
| O01 | S02 navigation model | 4-mode bottom bar `CONNECT · LIVE · VIDEO · PHOTO` + horizontal swipe to My Studio / video-only mode | Implemented in `StudioRoot.kt`: 4-mode bar (`#1E1E1F`, `#EFFC35` 14sp active / 12sp inactive), 3-page `HorizontalPager` (`Video only mode` \| `Live streaming screen` \| `My Studio`), `⋮` More menu | High | Source parity complete; **on-device visual/interaction comparison pending**. CONNECT is excluded by scope and explicitly labeled. |
| O02 | S03 live studio preview | Full-bleed preview, top quick-setting strip (flash, mic, camera, fit/full, mirror, AF/MF, resolution, stats), bottom magic-wand/effects & `Ready`/`Go Live` dock | Implemented in `StudioLiveScreen.kt` + `StudioPreviewLayer.kt`: single shared full-bleed `TextureView`, `#464E66` quick-setting strip, top More/lens/END, lime `Ready · Go Live` CTA, 5-icon dock | High | Source parity complete; **on-device screenshot comparison pending** for exact band positions. |
| O03 | S04 Go Live prep | `Ready` → stream info (title, visibility, quality `720p`/`1080p`, multistream toggle, channel card), yellow `Go Live` button | Implemented `GoLivePrepSheet` with title, description, 4 quality profiles, multistream, local record, made-for-kids, destination toggles, `#EFFC35` Go Live CTA | Medium | Platform visibility/channel card depends on M5 official OAuth; manual RTMP and local recording work offline. |
| O04 | S09 effects panel | Magic wand → bottom sheet with `Color, Blur, Chroma Key, Beauty, Stickers/Masks, Favorites, Search`; `effect_item_size` 60dp, radius 10dp | Implemented `EffectsSheet`: all 7 categories, 8 preview color grades + blur toggle, 60dp/10dp tiles | Planned | **Measured dimensions match**; Chroma Key / Beauty / Stickers / Favorites / Search show explicit not-implemented/excluded labels; baked-in encoder effects not implemented. |
| O05 | S11 audio mixer | Per-bus volume meters/sliders | `AudioConfig` persisted; mic mute wired through `AudioCapture` silence substitution; no live meters | Planned | `AudioCapture` RMS can feed meters in M7. |
| O06 | S12 screen broadcast | `Screen` source mode with Android MediaProjection | Camera2 only | Planned | Requires user-started foreground service + MediaProjection consent (M6). |
| O07 | S14 recording list | Recordings list & playback | Implemented `LocalMediaSheet`: lists local MP4/JPEG with `FileProvider` open action; `VIDEO`/`PHOTO` capture wired | Planned | **On-device MP4/JPEG output and playback unverified.** |
| O08 | S16 live end summary | Duration, bitrate, share | Implemented `EndLiveSheet` 3-second countdown + Cancel/End now per official guide; no post-stream summary screen | Planned | Add duration/bitrate/share summary after on-device live verification. |
| O09 | Typography | System Roboto; 12/14sp nav, no bundled app fonts | System Roboto via Material3 Typography; exact 12sp inactive / 14sp active nav labels | Low | Font family cannot be measured from APK (no packaged font assets); on-device comparison pending. |

## Open discrepancies from real PRISM 5.5.2 device capture (2026-12-30)

Measured by `tools/prism-ui-extractor/` from MCP `android_screenshot` +
`android_ui_dump` (65 nodes) on `com.prism.live` 5.5.2, SM-A175F 1080×2340.
Full structured evidence: `tools/prism-ui-extractor/output/prism_live_capture/`
and `docs/UI_RECONSTRUCTION_AUDIT.md`.

| ID | Area | Reference (measured px) | Current implementation | Priority |
|---|---|---|---|---|
| O10 | Initial main screen structure | Camera-off setup state: 9:16 aspect card `[401,611][679,1106]`, `9:16` `[499,834][582,883]`, `edit_icon` `[561,595][696,730]`, aspect text `[335,1134][744,1220]`, `Screensaver` `[368,1251][582,1298]` + toggle `[591,1207][726,1342]` | `StudioRoot.kt` opens `HorizontalPager` initialPage 1 (`LiveStreamingPage`); no aspect card / screensaver setup state | **P0** |
| O11 | Source tabs | `Screen` (disabled) `[302,1703][437,1838]`, `Camera` `[471,1703][606,1838]`, `VTuber` `[643,1703][778,1838]` | No source tabs in initial page | **P0** |
| O12 | Ready row | Left circle `[149,1874][284,2009]`, `ReadyButton` `[329,1870][751,2011]`, right circle (disabled) `[797,1874][932,2009]` | Lime `Ready · Go Live` CTA in `StudioLiveScreen.kt` at different bounds; left/right circles absent | **P0** |
| O13 | Bottom mode bar geometry | Off-center 794 px wide `[211,2079][1005,2214]`, unequal segments CONNECT 253 / LIVE 153 / VIDEO 184 / PHOTO 204 px | `StudioModeBar` uses 4 equal `weight(1f)` columns across full width | **P1** |
| O14 | Background / band profile | Dominant `#181818` (78.4%), solid bands y 292–585 and y 1365–1657 | Current `#000000` dominant (black preview failure) | **P0** |

## Visual QA checklist (each verification run)

- [ ] `NorthbeamTokens` is the single source of colors, spacing, shapes, typography.
- [ ] No hardcoded Phase D hex literals remain in UI sources (`#101318`, `#1A1F27`, `#34D3E8`, `#FF6B3D`).
- [ ] Bottom bar uses `#1E1E1F` with `#464E66` indicator and `#EFFC35` active state.
- [ ] Primary action button uses `#EFFC35` with `#020107` text; disabled uses `#EAEBED` / `#33050407`.
- [ ] LIVE/REC indicator uses `#FF273B`.
- [ ] Screenshots captured on SM-A175F (360×760 dp) and compared to `s01–s08` measurements.
- [ ] No commercial/paywalled/ads/login/promotional UI present.

## Evidence links

- Official PRISM mobile guide: https://guide.prismlive.com/mobile/guides/getting-started-with-prism-mobile
- Official mobile screen elements: https://guide.ncloud-docs.com/docs/en/b2bpls-live-streaming-screen
- Official FAQ (screen elements): https://prismlive.com/en_us/faq/faq.html
- Google Play listing: https://play.google.com/store/apps/details?id=com.prism.live
