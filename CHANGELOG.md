# Changelog

All notable changes to Northbeam Studio are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses semantic versioning.

## [Unreleased]

### In development
- PRISM 5.5.2 reference navigation shell: `CONNECT · LIVE · VIDEO · PHOTO` mode bar, 3 horizontal pages (`Video only mode` / `Live streaming screen` / `My Studio`), single shared full-bleed EGL preview, `⋮` More menu, live badge and 3-second END transition, Go Live prep sheet, effects panel (60dp/10dp tiles), My Studio Media/Text overlays, VIDEO local MP4 recording, PHOTO JPEG capture, local media browser.
- Strict screen-by-screen parity report (`docs/REFERENCE_PARITY_REPORT.md`) with six independent validation gates.
- Official Northbeam Studio logo: editable 1024×1024 vector master (`branding/logo-master.svg`), PNG exports (1024/512/192/96 + transparent) and Android adaptive launcher icon within the 66dp safe zone.
- Measured design tokens from `com.prism.live` 5.5.2 resources and official Play screenshots (`docs/DESIGN_TOKENS.md`), centralized in `NorthbeamTokens`, with screen inventory (`docs/UI_SPECIFICATION.md`) and visual discrepancy report (`docs/VISUAL_DISCREPANCY_REPORT.md`).
- Camera2 live preview and camera controls (M2).
- Single OpenGL ES 3.0 compositor, hardware AVC/AAC encoding, local MP4 recording, RTMP/RTMPS multistream publishing, user-started foreground service, and live health HUD (M3).
- Interactive scene/layer editor (M4).
- Official Google OAuth and YouTube broadcast integration (M5).

## [0.1.0] - 2026-12-27 — Pre-release (Milestone 1 Foundation)

### Added
- Six-tab studio shell: Studio, Scenes, Sources, Destinations, Settings, Device.
- Offline-first local configuration persisted with Android DataStore (settings, stream title/description, scenes, layers, destinations).
- Manual RTMP/RTMPS destination management with URL validation and Android Keystore AES-256-GCM encrypted stream keys.
- Scene and basic layer persistence (including text layers).
- Settings: dark theme, preview fit, auto-rotate, haptics, default resolution profile, health HUD, thermal auto-degrade preference, experimental 60 fps preference, auto-save title.
- Device diagnostics screen: Camera2 capability and hardware AVC/AAC MediaCodec encoder probe, permission status.
- Unit tests for RTMP destination validation.
- GitHub Actions CI and signed release workflow, issue/PR templates, and project documentation.
- Explicitly disabled isolated chat module interface placeholder.

### Known issues
- Camera preview, compositor, encoding, local recording, RTMP publishing, scene switching, and YouTube OAuth are not yet implemented.
- GO LIVE button and chat placeholder are intentionally disabled.
- Pre-release APK is signed with a development signing key.

[Unreleased]: https://github.com/Llen0ir3Dev/northbeam-studio/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/Llen0ir3Dev/northbeam-studio/releases/tag/v0.1.0
