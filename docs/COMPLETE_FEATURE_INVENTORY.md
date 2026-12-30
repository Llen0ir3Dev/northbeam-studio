# Complete Feature Inventory — PRISM Live Studio 5.5.2

**Objective:** enumerate every observable feature of PRISM Live Studio 5.5.2,
with cross-referenced evidence, truthful implementation status, dependencies,
priority, blockers, and legal/technical alternatives. A button existing in our
app never counts as an implemented feature; only working behaviour observed on
the real device can move a row to `IMPLEMENTED` → `TESTED` → `VERIFIED AGAINST PRISM`.

## Evidence sources (cross-referenced)

1. **Official Google Play description** for `com.prism.live` 5.5.2 (fetched 2026-12-29).
2. **Official 5.5.2 release notes** (`apkmirror.com/apk/naver-corp/prism-live-studio-games-irl/prism-live-studio-games-irl-5-5-2-release`, fetched 2026-12-29):
   - Added microphone capture using Accessibility
   - Added real-time caption overlays
   - Added auto captions, caption editing, and auto reframing for AI clips
   - Added range adjustment for AI clips
   - Added your email address to My Account in Settings
3. **8 official 5.5.2 Play Store screenshots** in `~/prism_alt_work/playstore_screenshots/play_01.png … play_08.png`.
4. **20 real on-device PRISM 5.5.2 screenshots** in `~/prism_alt_work/device_prism_screenshots/` (Samsung Galaxy A17 4G, 1080×2340).
5. **Live MCP UIAutomator hierarchy dumps** via `android-device` (`android_ui_dump`, 65 nodes on main screen; see `tools/prism-ui-extractor/output/prism_live_capture/`).
6. **APK resource dump** (`aapt2 dump resources`, 34,417 lines locally, never redistributed) — exact colors/dimens/strings.
7. **Official help/guide pages** (`guide.prismlive.com`, `guide.ncloud-docs.com`, `prismlive.com/en_us/faq/faq.html`).
8. **Extracted text-only visual reports** in `tools/prism-ui-extractor/output/device_screens/index.md`.

## Status vocabulary

`NOT INVESTIGATED` · `RESEARCHED` · `SPECIFIED` · `NOT IMPLEMENTED` ·
`IN PROGRESS` · `IMPLEMENTED` · `TESTED` · `VERIFIED AGAINST PRISM` · `BLOCKED`

Priority: **P0** (critical/defect), **P1** (core parity), **P2** (important), **P3** (secondary), **P4** (excluded/deferred).

---

## 1. Capture sources & camera controls

| ID | Feature | Evidence | Status | Dependencies | Priority | Blockers / alternative |
|---|---|---|---|---|---|---|
| F01 | Live camera preview from Camera2 (back/front) | Play desc; device main screen `Camera` tab enabled | **IN PROGRESS** | Camera2 permission, EGL compositor | **P0** | Black preview / `onConfigureFailed` open — see `docs/CAMERA_PREVIEW_DIAGNOSTIC.md` |
| F02 | Flip front/back camera | Device top row `[161,119][296,199]`; settings `Flip front-facing camera` | IMPLEMENTED (code) / NOT VERIFIED | F01 | P1 | Verify via MCP capture after F01 fix |
| F03 | Source tabs: `Screen` (disabled in camera-off state), `Camera`, `VTuber` | Device XML `[302,1703][437,1838]` etc. | SPECIFIED | F01, F06, F07 | P1 | Reconstruct exact 5.5.2 main layout and enabled states |
| F04 | Screen capture / MediaProjection source | Play desc "Screencast"; device `Screen capture (Portrait)`, `Layers`, `My scene (9:16)` in `122736`–`122743` | NOT IMPLEMENTED | User-started foreground service, Android 14+ consent | P1 | Independent MediaProjection implementation (M6); no PRISM code |
| F05 | Accessibility mic capture for screen broadcast (new in 5.5.2) | 5.5.2 release notes; device `122725` `Use Accessibility Mic / OFF / Keep your voice on air even when another app takes over mic access.` | RESEARCHED | F04, own `AccessibilityService` with explicit user opt-in | P2 | Must be clearly optional; Google Play accessibility declaration required; independent implementation |
| F06 | VTuber / VRM avatar source | Play desc "Use VRM avatars and expressions"; device `VTuber` tab | NOT IMPLEMENTED | VRM parser/renderer (independent or Apache/MIT library) | P2 | No proprietary PRISM avatar assets; evaluate open-source VRM runtime |
| F07 | Camera Pro (manual exposure/ISO/focus/white balance) | Device settings `Camera Pro`, `Focus mode AF` | NOT IMPLEMENTED | Camera2 manual controls | P2 | HAL capability detection on SM-A175F |
| F08 | Camera Chroma Key | Device settings `Camera Chroma Key`; `EffectsSheet` placeholder | NOT IMPLEMENTED | GLSL shader in `EglCompositor` | P2 | Add shader + UI; baked into FBO/encoder |
| F09 | Stabilization | Device settings `Stabilization` | RESEARCHED | Camera2 video stabilization availability | P3 | HAL-dependent |
| F10 | Focus mode AF / tap to focus / MF | Device settings `Focus mode AF`; `CameraSession.tapToFocus` | IMPLEMENTED (tap AF) / NOT VERIFIED | F01 | P2 | MF slider pending |
| F11 | Flash off/auto/always, torch | Device settings `Flash off`; `FlashMode` | IMPLEMENTED (code) / NOT VERIFIED | F01 | P2 | Verify on device |
| F12 | Aspect ratio 9:16 / 16:9 & capture orientation portrait/landscape | Device XML `9:16`, `Video aspect ratio: 9:16`, `Capture orientation: Portrait`; `122725` `Broadcast aspect ratio 16:9` | SPECIFIED | F01, F04 | P1 | `EglCompositor` fixed FBO size; needs dynamic reconfiguration |
| F13 | Screensaver toggle + settings (`Be Right Back`, `RIGHT BACK SOON`, `COMING SOON`, `THANKS FOR WATCHING`, hide broadcasting screen) | Device XML `Screensaver` `[368,1251][582,1298]` + toggle `[591,1207][726,1342]`; screenshot `122729` | NOT IMPLEMENTED | F01 | P2 | Independent compositions; no PRISM image assets |
| F14 | View screen full (preview fit FILL/FIT) | Device settings `View screen full`; `PreviewFit` | IMPLEMENTED (code) / NOT VERIFIED | F01 | P1 | `setPreviewFit` wired to compositor cover-crop |
| F15 | Flip front-facing camera (mirror) | Device settings | IMPLEMENTED (code) / NOT VERIFIED | F01 | P2 | `mirror` in `EglCompositor.setCameraTransform` |

## 2. Live broadcast & destinations

| ID | Feature | Evidence | Status | Dependencies | Priority | Blockers / alternative |
|---|---|---|---|---|---|---|
| F16 | `LIVE` mode & `ReadyButton` → Go Live | Device XML `ReadyButton [329,1870][751,2011]`, `LIVE [501,2121][580,2168]` | IMPLEMENTED (code) / NOT VERIFIED | F01, AudioCapture, MediaEncoderPipeline | P0 | Camera preview defect; real RTMP endpoint test pending |
| F17 | Manual RTMP / RTMPS custom stream key (offline-capable) | Play desc "RTMP"; `DestinationType.CUSTOM_RTMP` | IMPLEMENTED (code) / TESTED (unit) | F16, in-house RTMP publisher | P0 | Real server verification pending |
| F18 | Multi-channel simulcast / fan-out | Play desc "multi-channel simulcasting"; `RtmpPublisherFanout` | IMPLEMENTED (code) / TESTED (unit) | F17 | P1 | Real multi-destination verification pending |
| F19 | Official Google OAuth → YouTube live | Play desc "YouTube"; `DestinationsScreen` | IN PROGRESS | Own Google Cloud OAuth client + YouTube Data API v3 | P1 | Secrets already configured; end-to-end OAuth on device pending |
| F20 | Facebook / Twitch / BAND login-based streaming | Play desc "Facebook, Twitch, BAND" | NOT IMPLEMENTED | Platform OAuth / embedded web flow | P2 | No third-party credentials in Community Edition; manual RTMP fallback always works |
| F21 | Edit/share live info (title, description, visibility) | Play desc "edit and share live info"; `GoLivePrepSheet` | IMPLEMENTED (code) / NOT VERIFIED | F19 | P2 | Platform-specific metadata requires OAuth |
| F22 | Quality 720p30 / 1080p60 hardware encode | Play desc "1080p 60fps"; `QualityProfile` | IMPLEMENTED (code) / TESTED (unit) | MediaCodec AVC/AAC | P1 | Real-device encode verification pending |
| F23 | Background streaming | Play desc "background streaming" | IMPLEMENTED (code) | Single user-started foreground service (`camera\|microphone`) | P2 | Verify Android 17 background behaviour |
| F24 | Live status indicator / `Ask me anything` | Device settings `Use live status indicator`, `Ask me anything` | RESEARCHED | F16 | P3 | UI state not yet reconstructed |
| F25 | Remote control connection / PRISM PC CONNECT | Device settings `Remote control connection`; bottom `CONNECT` tab; Play desc "CONNECT with PRISM PC app" | BLOCKED (scope) | Proprietary PRISM PC protocol | P4 | Independent remote-control protocol could be designed later; explicit placeholder label, never a fake button |
| F26 | Live chat widget / comments overlay | Play desc "chat widget"; `Ask me anything` | NOT IMPLEMENTED (isolated placeholder) | Platform chat APIs | P3 | Chat must stay isolated and disabled/clearly marked placeholder; no third-party OAuth |

## 3. VIDEO / PHOTO capture, scenes, media overlays

| ID | Feature | Evidence | Status | Dependencies | Priority | Blockers / alternative |
|---|---|---|---|---|---|---|
| F27 | `VIDEO` local MP4 recording | Device `VIDEO` tab `[654,2121][764,2168]`; `MediaMuxer` pipeline | IMPLEMENTED (code) / NOT VERIFIED | F01, AudioCapture | P1 | Real MP4 output + playback unverified |
| F28 | `PHOTO` snapshot JPEG | Device `PHOTO` tab `[838,2121][968,2168]`; `PreviewCaptureBridge` | IMPLEMENTED (code) / NOT VERIFIED | F01 | P1 | Real JPEG output unverified |
| F29 | Local media list & open/share | `LocalMediaSheet` | IMPLEMENTED (code) / NOT VERIFIED | F27, F28 | P2 | On-device verification pending |
| F30 | `My Studio` tabs: `Media / Playlist / Text / Widget / My Studio` (and `Web` in screen mode) | Device `110651`, `110655`, `110725`; `MyStudioPage` | IMPLEMENTED (UI) / NOT VERIFIED | F01 | P1 | Exact 5.5.2 layout differs; reconstruction pending |
| F31 | Import pictures/videos by swiping / add media to camera screen | Device `110642` `Import pictures and videos by swiping.`; `110651` hint | NOT IMPLEMENTED | Android share target / SAF | P2 | Independent import flow |
| F32 | Playlist sequencing | Device `Playlist` tab | NOT IMPLEMENTED | F30, ExoPlayer/MediaPlayer | P2 | Open-source media playback |
| F33 | Scene editing & layers (`+`, `X`, `Layers`, `My scene (9:16)`) | Device `122739`, `122743`; `ScenesScreen`, `Scene`, `Layer` | IMPLEMENTED (data/compositor) / PARTIAL UI | EglCompositor | P2 | Match 5.5.2 scene editor UI |
| F34 | Text overlays / Animated Text Effects | Play desc; device `Text` tab | PARTIAL (`Layer.Text` static) | EglCompositor | P2 | Animated text shaders/keyframes pending |
| F35 | Web Widgets / overlays.uno | Play desc "Web Widgets"; device `Widget` and `Web` tabs | NOT IMPLEMENTED | WebView overlay or browser source | P3 | `overlays.uno` is a third-party service; generic independent web widget alternative |

## 4. Effects, beauty, audio & AI (5.5.2)

| ID | Feature | Evidence | Status | Dependencies | Priority | Blockers / alternative |
|---|---|---|---|---|---|---|
| F36 | Camera Effects: Color grades & Blur | `EffectsSheet` (8 color grades + blur) | IMPLEMENTED (UI/code) / NOT VERIFIED | EglCompositor shader uniforms | P2 | Baked into preview/encode verification pending |
| F37 | Beauty Effects | Play desc "Beauty Effects"; `EffectsSheet` placeholder | NOT IMPLEMENTED | GLSL skin smoothing/shaping | P2 | Independent GPU shaders; no PRISM assets |
| F38 | Stickers / Masks, Favorites, Search | `EffectsSheet` categories | NOT IMPLEMENTED | Asset pipeline (own assets only) | P3 | No copyrighted stickers |
| F39 | Background Music | Play desc "Background Music" | NOT IMPLEMENTED | Audio mixer + licensed/own audio | P3 | No PRISM music library |
| F40 | Audio Mixer | Device settings `Audio Mixer`; `AudioConfig` | PARTIAL (config persisted) | `AudioCapture`, per-bus RMS | P2 | Live meters/sliders pending |
| F41 | Use Bluetooth microphone | Device settings `Use Bluetooth microphone` | RESEARCHED | Android audio device routing | P3 | HAL/API capability detection |
| F42 | Noise suppressor | Device settings `Noise suppressor` | RESEARCHED | WebRTC/independent NS or platform AEC/NS | P3 | Licensing check (BSD/WebRTC ok) |
| F43 | Voice Changer | Device settings `Voice Changer` | NOT IMPLEMENTED | Independent DSP (pitch/formant shift) | P3 | Real-time PCM processing |
| F44 | Real-time caption overlays (**new in 5.5.2**) | Official 5.5.2 release notes | RESEARCHED | On-device speech recognition, own overlay renderer | P2 | No cloud/AI API dependency; offline on-device ASR preferred |
| F45 | AI clips: auto captions, caption editing, auto reframing, range adjustment (**new in 5.5.2**) | Official 5.5.2 release notes | RESEARCHED | F27, on-device ASR, keyframe reframing | P3 | Cloud AI features excluded; independent on-device equivalent only |
| F46 | AI Scripts | Play desc "AI Scripts" | RESEARCHED | Optional on-device LLM | P4 | Cloud AI excluded; no external AI endpoint |

## 5. Account, settings & shell

| ID | Feature | Evidence | Status | Dependencies | Priority | Blockers / alternative |
|---|---|---|---|---|---|---|
| F47 | `MyPageButton` / My Page | Device XML `[928,122][1057,251]` | PARTIAL (placeholder shell) | F19 | P2 | Reconstruct 5.5.2 My Page |
| F48 | Settings list: Flash, Mic, Camera, View screen full, Stabilization, Focus mode AF, Camera Pro, Camera Chroma Key, Bluetooth mic, Noise suppressor, Audio Mixer, Voice Changer, Find the feature you need | Device screenshots `110746`–`110822` | PARTIAL (`SettingsScreen`, `MoreMenuPanel`) | F07–F43 | P1 | Exact 5.5.2 menu layout/order pending |
| F49 | Email address in My Account (**new in 5.5.2**) | Official 5.5.2 release notes | RESEARCHED | F47, OAuth account | P3 | Only if user signs in; no mandatory account |
| F50 | More menu (`more` `[26,119][161,199]`) | Device XML | IMPLEMENTED (code) / NOT VERIFIED | — | P1 | Reconstruct exact 5.5.2 menu |
| F51 | Dark theme, stats overlay, diagnostics | `SettingsScreen`, `DiagnosticsScreen`, `StreamStats` | IMPLEMENTED (code) / NOT VERIFIED | F16 | P2 | Verify on device |
| F52 | `Find the feature you need` search | Device settings screenshot | NOT IMPLEMENTED | Settings index | P3 | Local search over F01–F51 |

## 6. Explicit exclusions (Community Edition constraints)

| ID | Excluded item | Reason | Alternative |
|---|---|---|---|
| X01 | Ads, subscriptions, mandatory account, analytics, promotional UI | Prior user constraint | Fully local/offline capable app |
| X02 | Third-party platform OAuth / chat integration (Facebook, Twitch, BAND, live chat) | No third-party credentials; chat isolated & disabled | Manual RTMP/RTMPS stream keys always work offline |
| X03 | PRISM proprietary code, libraries, assets, VRM avatars, stickers, music, UI bitmaps | Legal independence | Apache-2.0 independent Kotlin/Compose/OpenGL implementation; own logo/assets |
| X04 | PRISM PC CONNECT protocol / Meta Glasses / overlays.uno service | Proprietary external services | Placeholder clearly marked; independent protocols may be added later |
| X05 | Cloud AI (AI Scripts, cloud captioning) | No cloud dependency / privacy | On-device ASR & DSP only |
| X06 | Unity/IL2CPP engine replication | Not needed for equivalent behaviour | Single OpenGL ES 3.0 EGL compositor + Camera2 + MediaCodec |

## Coverage summary (truthful, as of commit `6252a45`)

- `RESEARCHED`: F05, F09, F24, F41, F42, F44, F45, F46, F49
- `SPECIFIED`: F03, F12
- `IN PROGRESS`: F01, F19
- `IMPLEMENTED (code) / NOT VERIFIED`: F02, F10, F11, F14, F15, F16, F17, F18, F22, F23, F27, F28, F29, F30, F36, F50, F51
- `IMPLEMENTED (code) / TESTED (unit)`: F17, F18, F22
- `PARTIAL`: F33, F34, F40, F47, F48
- `NOT IMPLEMENTED`: F04, F06, F07, F08, F13, F20, F21(platform metadata), F26, F31, F32, F35, F37, F38, F39, F43, F52
- `BLOCKED (scope)`: F25

**No feature is marked `VERIFIED AGAINST PRISM` yet.** Full real-device verification requires fixing F01 (camera preview) and completing the 5.5.2 UI reconstruction, then exercising each screen through the six gates.
