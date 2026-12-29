# Roadmap

Milestone gates. Each milestone requires implementation, on-device verification, error handling, and a short status update in the development log. No parity claim is made without a verified build and on-device test.

| Milestone | Scope | Status | Gate / evidence |
|---|---|---|---|
| **M0.5 — Design system** | Measured design tokens (`docs/DESIGN_TOKENS.md`), centralized `NorthbeamTokens` in Compose, UI specification (`docs/UI_SPECIFICATION.md`), visual discrepancy report (`docs/VISUAL_DISCREPANCY_REPORT.md`) | Source complete (visual QA pending) | Tokens measured from `com.prism.live` 5.5.2 resources and official Play screenshots; on-device screenshot comparison pending |
| **M0 — Build harness** | Official Android SDK 36 / Build-Tools 36.0.0, pinned Gradle 8.13 + AGP 8.13.2 + Kotlin 2.1.20, signing key, CI build | Verified on CI | APK compiles on GitHub Actions; local ARM64 AAPT2 limitation documented |
| **M1 — Foundation** | S01/S02/S15 shell (now 4-mode/3-page), DataStore + Keystore persistence, settings, device probe, disabled chat placeholder | Source complete; CI green (`52482315795`); on-device smoke test pending | UI navigable offline; settings and encrypted keys persist across restart |
| **M2 — Camera studio** | Camera2 capture, shared full-bleed preview surface, camera flip, zoom, tap AF/AE, mirror/flash, capability checks | Source complete; CI green; on-device smoke test pending | Stable preview, no crashes on camera switch |
| **M3 — Compositor, encode & streaming** | Single OpenGL ES 3.0 EGL compositor with FBO blit, hardware AVC/AAC MediaCodec, local MediaMuxer recording, minimal RTMP/RTMPS publisher, manual keys, reconnect, basic stats | Source wired (`feature:engine`); CI green; on-device verification pending | Stable 720p30 local recording and stream test, reconnect verified |
| **M4 — Studio functionality** | Scene switching, camera/image/text sources, overlay z-order/position/visibility, text editor, photo picker, VIDEO/PHOTO capture, local media list | Source complete (`MyStudioPage`, `StudioLiveScreen`); CI green; on-device verification pending | Scene switch and overlays update live in preview and stream without surface reset |
| **M5 — Platform integration** | Official Google OAuth with our own OAuth client, YouTube Data API v3 broadcast creation/bind, key retrieval, sign-out; manual keys remain offline-capable | Planned | Official OAuth flow; tokens encrypted; manual path unaffected |
| **M6 — Screen broadcasting** | MediaProjection, VirtualDisplay to compositor, app-audio capture, foreground service | Planned | Consent flow and FGS type correct |
| **M7 — Audio mixer** | Per-bus mixer, gain/mute, monitoring, A/V sync | Partial: mic mute (silence substitution) wired; meters/mixer planned | Mixer levels affect output, no feedback by default |
| **M8 — Effects & overlays** | Text templates, clock/timer, color/blur preview effects, photo capture | Partial: 8 color grades + preview blur + static text templates + JPEG capture; encoder-baked effects and live clock/timer planned | Effects visible in preview and identical in recording/stream |
| **M9 — Health & polish** | Health HUD, bandwidth pre-check, thermal auto-degrade, recordings library, licenses/NOTICE | Partial: health HUD + recordings list; stability test pending | Measured 20-minute 720p30 stability report |

Items beyond M9 are optional and only considered after the gates above pass.
