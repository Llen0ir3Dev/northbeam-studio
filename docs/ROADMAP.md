# Roadmap

Milestone gates. Each milestone requires implementation, on-device verification, error handling, and a short status update in the development log. No parity claim is made without a verified build and on-device test.

| Milestone | Scope | Status | Gate / evidence |
|---|---|---|---|
| **M0.5 — Design system** | Design token specification (`docs/DESIGN_TOKENS.md`), PRISM design tokens in the Compose theme, UI specification (`docs/UI_SPECIFICATION.md`) | In progress | Tokens match reference design language |
| **M0 — Build harness** | Official Android SDK 36 / Build-Tools 36.0.0, pinned Gradle 8.13 + AGP 8.13.2 + Kotlin 2.1.20, signing key, CI build | Verified on CI | APK compiles on GitHub Actions; local ARM64 AAPT2 limitation documented |
| **M1 — Foundation** | S01/S02/S15 shell, 6-tab navigation, DataStore + Keystore persistence, settings, device probe, disabled chat placeholder | In progress (source complete; on-device smoke test pending) | UI navigable offline; settings and encrypted keys persist across restart |
| **M2 — Camera studio** | Camera2 capture, preview surface, camera flip, zoom, tap AF/AE, mirror/flash, capability checks | Planned | Stable preview, no crashes on camera switch |
| **M3 — Compositor, encode & streaming** | Single OpenGL ES 3.0 EGL compositor with FBO blit, hardware AVC/AAC MediaCodec, local MediaMuxer recording, minimal RTMP/RTMPS publisher, manual keys, reconnect, basic stats | Planned | Stable 720p30 local recording and stream test, reconnect verified |
| **M4 — Studio functionality** | Scene switching, camera/image/text sources, overlay positioning/scaling/rotation, z-order, opacity, lock, transitions | Planned | Scene switch while previewing without surface reset; transforms accurate |
| **M5 — Platform integration** | Official Google OAuth with our own OAuth client, YouTube Data API v3 broadcast creation/bind, key retrieval, sign-out; manual keys remain offline-capable | Planned | Official OAuth flow; tokens encrypted; manual path unaffected |
| **M6 — Screen broadcasting** | MediaProjection, VirtualDisplay to compositor, app-audio capture, foreground service | Planned | Consent flow and FGS type correct |
| **M7 — Audio mixer** | Per-bus mixer, gain/mute, monitoring, A/V sync | Planned | Mixer levels affect output, no feedback by default |
| **M8 — Effects & overlays** | Text templates, clock/timer, color/blur/chroma key, stickers, photo capture | Planned | Effects visible in preview and identical in recording/stream |
| **M9 — Health & polish** | Health HUD, bandwidth pre-check, thermal auto-degrade, recordings library, licenses/NOTICE | Planned | Measured 20-minute 720p30 stability report |

Items beyond M9 are optional and only considered after the gates above pass.
