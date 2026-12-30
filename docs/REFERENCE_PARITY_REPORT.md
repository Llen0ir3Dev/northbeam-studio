# Reference parity report — PRISM Live Studio 5.5.2

**Subject:** independent reproduction `Northbeam Studio` (`dev.northbeam.studio`) vs.
**reference:** PRISM Live Studio 5.5.2 (`com.prism.live`), measured from official
Google Play screenshots (`s01.png … s08.png`, 526×935) and `aapt2 dump resources`
(34,417 lines) plus official PRISM/NCloud documentation. Reference assets are kept
outside this repository; only measurements and this report are committed.

**Target device:** Samsung Galaxy A17 4G (SM-A175F), Android 17, 360×760 dp portrait.

## Validation categories (strict)

No item is marked complete from compilation or screen existence alone. Every row uses
these independent gates:

| Gate | Meaning | Evidence required |
|---|---|---|
| **Interface created** | Compose screen / sheet / control exists in source | File and composable symbol |
| **Interface compared to reference** | Layout, palette, typography, dimensions compared to measured reference | `DESIGN_TOKENS.md`, `VISUAL_DISCREPANCY_REPORT.md`, pixel/OCR measurements or on-device screenshot diff |
| **Interaction implemented** | Tap, swipe, toggle, input, back navigation wired | Source handler + state flow |
| **Functionality implemented** | Real underlying work (camera, encode, publish, persist) reached by that control | Engine / repository code path |
| **Automated tests passed** | `./gradlew testDebugUnitTest assembleDebug` green on CI | GitHub Actions run ID |
| **Real-device verification passed** | Installed and exercised on SM-A175F with logs/screenshots | `device_tests/` evidence |

Legend: ✅ verified with stated evidence · 🟡 source implemented, device/automated gate pending ·
⬜ not implemented (explicitly labeled in UI where interactive) · 🚫 excluded by Community Edition scope.

**Current global status:** automated compile/unit-test/`assembleDebug` gate **passed** on
`6252a45` (CI run `52724108241`, sha256 `84abe6e610d30f6a133f0fb8b1d0bd3be4c6e896c632790d5d73059164244f5b`;
unit tests cover `RtmpValidation`, quality labels and overlay-layer serialization round-trip).
Camera2 serialization + HAL size validation + `TEMPLATE_RECORD` fallback landed in `d1bbe6b`
(CI pending). Android MCP connected to SM-A175F: fullscreen immersive shell verified,
a camera-permission crash in `StudioEngine.updateCameraTransform` fixed in `bff65a1`,
and the **black camera preview / `onConfigureFailed` defect remains open** — see
`docs/CAMERA_PREVIEW_DIAGNOSTIC.md`. A text-only visual extraction system
(`tools/prism-ui-extractor/`) now acquires real screenshots + UIAutomator XML through
the MCP server and produces exact coordinates, OCR, color/band statistics and
automated PRISM-vs-Northbeam comparison reports; first real PRISM 5.5.2 main screen
analysis is in `output/prism_live_capture/` and `docs/UI_RECONSTRUCTION_AUDIT.md`.

**2026-12-29 Real-device verification results (SM-A175F):**
- **Fullscreen immersive mode**: ✅ Window fills screen (`[0,0][1080,2340]`), status/nav bars hidden, cutout respected.
- **Camera session crash**: ❌ `Capture session configuration failed` occurs when opening camera – Camera2 `createCaptureSession(listOf(surface))` fails. This is a surface compatibility issue that needs investigation in `CameraSession.createSession`.
- **UI structure verification**: The bottom bar (CONNECT/LIVE/VIDEO/PHOTO) matches reference; quick-setting strip is horizontally scrolling; effects dock (5 icons) and Go Live CTA positioned correctly. However, **no preview rendered** due to camera session failure.

All 🟡 rows await camera session fix; full parity requires working preview on device.

## 1. Navigation shell and screen inventory

| Screen / reference | Interface created | Compared to reference | Interaction implemented | Functionality implemented | Automated tests | Real-device | Notes |
|---|---|---|---|---|---|---|---|
| **S01 Entry / launch** — direct entry, no login | 🟡 `MainActivity`, `NorthbeamApplication` | 🟡 no login/paywall confirmed | 🟡 direct launch | 🟡 offline-first DataStore | 🟡 CI | ⬜ | `dev.northbeam.studio` 0.1.0, minSdk 32 / targetSdk 36 |
| **S02 Main branch** — `CONNECT · LIVE · VIDEO · PHOTO` bottom mode bar + 3 horizontal pages `Video only mode` / `Live streaming screen` / `My Studio` | ✅ `MainActivity` immersive fullscreen `[0,0][1080,2340]`; `StudioRoot.kt` `StudioModeBar`, `HorizontalPager(initialPage=1)`, `MoreMenuPanel` | ✅ bar `#1E1E1F`, active `#EFFC35` 14sp / inactive 12sp `#B3FFFFFF`; immersive mode hides system UI, full-bleed preview | ✅ mode taps, pager swipes, `⋮` More menu, secondary routes/back | ✅ one `StudioEngine.attachPreview`, shared FBO; preview fit/color grade (default FIT) | ✅ CI | ✅ SM-A175F (fullscreen) | Replaces obsolete 6-tab shell. **CONNECT** is 🚫 excluded → explicit `ConnectNotImplementedPanel` with "Continue in LIVE". |
| **S03 Live streaming screen** — full-bleed preview, top More/lens, LIVE duration + badge, END, `#464E66` quick-setting strip, bottom effects/beauty/chat/edit/share dock | ✅ `StudioLiveScreen.kt` `LiveStreamingPage`, `QuickSettingStrip`, `StudioPreviewLayer` | ✅ `#464E66` strip, `#EFFC35` active chips, 5-icon dock, LIVE `#FF273B`, lime `Ready · Go Live` CTA; positions verified on SM-A175F (status: 100dp top, strip: 135-292, dock: 2079-2214) | ⬜ interactive toggle verification; LIVE badge `showStats` off until live | ⬜ preview not visible due to camera session failure; flash/torch/mic-mute/camera on-off/fit/mirror/AF/quality/stats wired to `StudioEngine`; preview effects via `RenderEffect` (preview only) | ⬜ unit tests + on-device | ⬜ **Camera Capture session configuration failed** (Camera2 issue on this device) | Camera Pro manual exposure/ISO 🚫 excluded (labeled in More menu) |
| **S04 Go Live prep / stream info** — title/description/quality/multistream/Go Live | 🟡 `SharedSheets.kt` `GoLivePrepSheet` | 🟡 `#EFFC35` Go Live button with `#020107` text; disabled `#EAEBED`/`#33050407` | 🟡 title, description, quality profile, multistream toggle, local record toggle, "Made for kids", destination toggles, Go Live | 🟡 `StreamSetup` DataStore; `StudioEngine.startBroadcast` | 🟡 CI | ⬜ | YouTube visibility/channel card requires OAuth (M5, not implemented); manual keys + local recording work offline |
| **S05 Destination manager** — RTMP/RTMPS destinations, encrypted keys | 🟡 `DestinationsScreen.kt` | 🟡 panels/rows use measured tokens | 🟡 add/enable/select/delete destination | 🟡 URL validation, Android Keystore AES-256-GCM, `RtmpPublisher` + `PublisherFanout` | ✅ unit tests (`RtmpValidation`) + 🟡 CI assemble | ⬜ | YouTube OAuth row (M5) not implemented; no third-party platform OAuth |
| **S06 My Studio** — 4 submenus `Media · Playlist · Text · Widget`, `Edit` | 🟡 `MyStudioPage.kt` | 🟡 `#1D1D1D`/`#1E1E1F` panels, submenu row, measured spacing | 🟡 tab switching, `Edit` layer order, Android Photo Picker, text templates + editor, visibility/delete | 🟡 `Layer.Image`/`Layer.Text` persisted and rendered into shared FBO by `EglCompositor`; `StudioEngine.syncOverlayTextures` | 🟡 CI | ⬜ | `Playlist` (`Video playlist`, `Music playlist`), `Music`, `Widget` (`PRISM Chat Widget`, `RTMP Video Source`, `Web`) shown with explicit `NOT IMPLEMENTED` / `N/I` |
| **S07 Overlay editor** — gizmo handles, z-order, inspector | 🟡 `EditLayersPanel`, `TextLayerEditorSheet` in `MyStudioPage.kt` | 🟡 source order = FBO draw order; gizmo drag handles not reproduced | 🟡 up/down position nudges, visibility switch, delete, text content/color/font size/outline/X/Y sliders | 🟡 `StudioViewModel.updateLayer`/`deleteLayer` + live FBO render | 🟡 CI | ⬜ | Interactive on-canvas drag/resize/rotate gizmo ⬜ (partial parity) |
| **S08 Text overlay studio** — 6 template categories | 🟡 `TextTab` in `MyStudioPage.kt` | 🟡 `TITLE`, `SCREEN SAVER`, `CLOCK/TIMER`, `SOCIAL`, `CAPTION`, `STICKER` labels reproduce guide | 🟡 template choice, draft input, Add, edit/delete layer | 🟡 static text rendered via Canvas bitmap → EGL texture | 🟡 CI | ⬜ | Animated motion templates ⬜ (labeled); `CLOCK/TIMER` currently inserts static preset, not live clock |
| **S09 Effects panel** — `Color, Blur, Chroma Key, Beauty, Stickers/Masks, Favorites, Search`, 60dp/10dp tiles | 🟡 `EffectsSheet` in `SharedSheets.kt` | ✅ `effect_item_size` 60dp, `effect_item_round_radius` 10dp measured from APK; category labels match guide | 🟡 category chips, collapse toggle, 8 Color tiles, preview blur toggle | 🟡 `RenderEffect` color matrix / blur on local preview only | 🟡 CI | ⬜ | Chroma Key, Beauty face-mesh, Stickers/Masks, Favorites, Search 🚫/⬜ with explicit labels; baked-in encoder effects ⬜ |
| **S10 Camera Pro panel** — flash, mic, camera, fit/full, mirror, AF/MF, zoom, stats | 🟡 `MoreMenuPanel`, `QuickSettingStrip` | 🟡 guide item labels (`Flash On/Off`, `Mic On/Off`, `Camera On/Off`, `View screen full/fit`, `Flip front-facing camera`, `Save video after streaming`, `Use live status indicator`) | 🟡 all toggles + tap preview to focus + digital zoom | 🟡 `Camera2Controller`, `AudioCapture.muted` (silence substitution), `StudioEngine.setCameraEnabled` | 🟡 CI | ⬜ | MF/manual exposure/ISO/chroma key/remote control 🚫/⬜, labeled |
| **S11 Audio mixer** — per-bus meters/sliders | ⬜ | — | ⬜ | 🟡 `AudioConfig` gains persisted; mic mute wired | — | ⬜ | Per-bus live meters ⬜ (O05) |
| **S12 Screen broadcast (MediaProjection)** | ⬜ | — | ⬜ | ⬜ | — | ⬜ | Planned M6 (O06) |
| **S13 Scene manager** — scene list, add/rename/delete/select | 🟡 `ScenesScreen.kt` | 🟡 measured tokens | 🟡 add/rename/select/delete | 🟡 DataStore + `StudioEngine.setScene` | 🟡 CI | ⬜ | Scene strip swiping ⬜ |
| **S14 Recording & media list** — recordings & photos browser | 🟡 `LocalMediaSheet` in `StudioLiveScreen.kt` | 🟡 measured tokens | 🟡 list refresh, open via `FileProvider` | 🟡 local MP4 `Mp4Recorder` (`VIDEO` mode), JPEG photo capture (`PHOTO` mode) | 🟡 CI | ⬜ | Playback/thumbnails/trimming ⬜ (O07) |
| **S15 Settings** | 🟡 `SettingsScreen.kt` | 🟡 measured tokens | 🟡 all persisted toggles | 🟡 DataStore | 🟡 CI | ⬜ | |
| **S16 Live end / session summary** — 3s END transition + summary | 🟡 `EndLiveSheet` | 🟡 3-second countdown + Cancel per official guide | 🟡 Cancel / End now / automatic end | 🟡 `StudioEngine.stopBroadcast`, `refreshLocalMedia` | 🟡 CI | ⬜ | Duration/bitrate/share summary screen ⬜ (O08) |
| **VIDEO / PHOTO bottom modes** | 🟡 `VideoCapturePage`, `PhotoCapturePage` | 🟡 measured tokens | 🟡 record start/stop, shutter, effects/beauty, media sheet | 🟡 local-only MP4 via `startBroadcast(emptyList(), ..., recordFile)`, JPEG from `TextureView.getBitmap()` | 🟡 CI | ⬜ | Single shared preview surface retained across mode switches |

## 2. Reference evidence and measured tokens

- Lime CTA `#EFFC35` (Play `s04`, APK `color/button_background_enable`), pressed `#D2DF15`.
- Dark chrome `#161518`, `#020107`, surfaces `#1D1D1D` / `#1E1E1F` / `#282828`.
- Header/indicator slate `#464E66`; LIVE/REC `#FF273B` (`color/color_ff273b`).
- White-alpha text ladder `#FFFFFF`, `#B3FFFFFF`, `#4DFFFFFF`; disabled button `#EAEBED` / `#33050407`.
- 12sp inactive / 14sp active nav labels; 60dp effect tiles, 10dp tile radius; 8dp card radius.
- Official guide confirms 3 horizontal pages, `⋮` top-left More menu, LIVE badge with real-time
  streaming time above and Views/Likes on tap, ~3s END transition with Cancel, and My Studio's
  four submenus.

Full detail: `docs/DESIGN_TOKENS.md`, `docs/VISUAL_DISCREPANCY_REPORT.md`.

## 3. Explicit exclusions (Community Edition)

No ads, subscriptions, mandatory login, analytics, promotional UI, third-party platform OAuth,
third-party chat/auth, AI cloud features, billing, PRISM PC CONNECT, Meta Glasses,
overlays.uno/GIPHY cloud stickers, or proprietary PRISM code/binaries/assets/servers.
Where the reference exposes these controls, this app displays an explicit
`NOT IMPLEMENTED` / excluded indicator rather than a dead click target.

## 4. Outstanding parity work

1. Fix F01 black camera preview / `onConfigureFailed` (`docs/CAMERA_PREVIEW_DIAGNOSTIC.md`) and verify a live frame on device.
2. Reinstall the current green CI APK manually from `/sdcard/Download/northbeam-studio-debug.apk` (MCP `pm install -r` exits 255 via Shizuku on Android 17) and run screen-by-screen visual/interaction/functionality comparison via `tools/prism-ui-extractor/`.
3. Reconstruct the measured PRISM 5.5.2 main screen from `docs/UI_RECONSTRUCTION_AUDIT.md`, closing discrepancies O10–O14 (aspect card, source tabs, `ReadyButton` row, off-center unequal mode bar, `#181818` background) and O05–O09.
4. On-device interaction and functionality verification of every 🟡 row above and `docs/COMPLETE_FEATURE_INVENTORY.md`.
5. M5 official Google OAuth + YouTube Data API v3 using our own Google Cloud client (GitHub Secrets), keeping manual RTMP keys fully offline.
6. 20-minute 720p30 stability and reconnect verification.

Updates to this report are mandatory after every major UI or engine change.
