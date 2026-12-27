<p align="center">
  <img src="docs/banner.svg" alt="Northbeam Studio" width="720">
</p>

<h1 align="center">Northbeam Studio</h1>

<p align="center">
  <a href="https://github.com/Llen0ir3Dev/northbeam-studio/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Llen0ir3Dev/northbeam-studio?label=latest%20release&style=for-the-badge&color=4F8BFF"></a>
  <a href="https://img.shields.io/badge/Android-12%2B%20(API%2032)-3DDC84?style=for-the-badge&logo=android&logoColor=white"><img alt="Android 12+ (API 32)" src="https://img.shields.io/badge/Android-12%2B%20(API%2032)-3DDC84?style=for-the-badge&logo=android&logoColor=white"></a>
  <a href="LICENSE"><img alt="License: Apache-2.0" src="https://img.shields.io/badge/license-Apache--2.0-2b2b33?style=for-the-badge"></a>
  <a href="https://github.com/Llen0ir3Dev/northbeam-studio/actions/workflows/android-ci.yml"><img alt="Android CI" src="https://github.com/Llen0ir3Dev/northbeam-studio/actions/workflows/android-ci.yml/badge.svg"></a>
</p>

<p align="center">
  <strong>Independent, open-source Android live streaming studio.</strong><br>
  Local-first, ad-free, subscription-free, and usable without an account.
</p>

## About

Northbeam Studio is an independent Android application built from scratch to reconstruct the core workflows of a mobile live-production studio: multi-source composition, manual RTMP/RTMPS broadcasting, local recording, scene switching, and optional YouTube integration.

It is **not** affiliated with, endorsed by, or derived from PRISM Live Studio. No proprietary code, binaries, assets, servers, or credentials are included. Everything runs on your device; configuration and stream keys stay local, encrypted with Android Keystore.

- **No ads, no analytics, no paywalls, no subscriptions.**
- **No mandatory account** — manual RTMP/RTMPS stream keys work fully offline.
- **Official Google Sign-In only** for optional YouTube integration (planned for a later milestone).
- **Chat is intentionally disabled** in this release; only an isolated interface placeholder exists.

## Features

### Available now (Milestone 1 — Foundation)

- Offline-first local configuration persisted with Android DataStore (settings, stream title/description, scenes, layers, destinations).
- Encrypted storage of manual stream keys using Android Keystore (AES-256-GCM), excluded from backups.
- Manual RTMP/RTMPS destination management: add, validate, select, enable/disable, delete.
- Scene and basic layer list management (including text-layer persistence).
- Six-tab studio shell: Studio, Scenes, Sources, Destinations, Settings, Device.
- Settings: dark theme, preview fit, auto-rotate, haptics, default resolution profile, health HUD, thermal auto-degrade preference, experimental 60 fps preference, auto-save title.
- Device diagnostics screen: runtime Camera2 capability and hardware AVC/AAC MediaCodec encoder probe, permission status.
- Explicitly disabled, isolated chat placeholder (no chat auth, backend, or networking).

### In development

- Camera2 live preview, camera switching, zoom, tap-to-focus, mirror, flash (Milestone 2).
- Single OpenGL ES 3.0 EGL compositor rendering to preview and hardware encoder input surfaces (Milestone 3/4).
- Hardware H.264/AAC `MediaCodec` encoding, `MediaMuxer` local recording, RTMP/RTMPS publisher with reconnect and multistream fan-out (Milestone 3).
- Interactive scene/layer editor: drag, scale, rotate, z-order, opacity, lock, transitions (Milestone 4).
- Official Google OAuth + YouTube Data API v3 broadcast creation and key retrieval (Milestone 5).

### Planned

- MediaProjection screen broadcasting and app-audio capture with foreground service.
- Per-bus audio mixer, gain/mute, monitoring.
- Text templates, clock/timer, color/blur/chroma key, stickers, photo capture.
- Stream health HUD, thermal auto-degrade, recordings library.

Feature parity status is tracked in [`docs/ROADMAP.md`](docs/ROADMAP.md). **Do not treat items in development or planned as working features.**

## Screenshots

Real device screenshots will be added to [`screenshots/`](screenshots/) as milestones are completed and verified on hardware.

Until then that directory contains only a placeholder guide — no fabricated or generated screenshots are presented as actual application captures.

## Installation

### From GitHub Releases (recommended)

1. Open the [Latest Release](https://github.com/Llen0ir3Dev/northbeam-studio/releases/latest).
2. Download `northbeam-studio-<version>.apk` and its `.sha256` checksum file.
3. Verify integrity on your device or computer:
   ```bash
   sha256sum -c northbeam-studio-<version>.apk.sha256
   ```
4. Transfer the APK to your phone and open it to install via the Android package installer.
5. You may be asked to allow installation from unknown sources for your file manager/browser.

### Compatibility

| Requirement | Value |
|---|---|
| Minimum Android | Android 12 (API 32) |
| Target Android | Android 36 |
| CPU architecture | `arm64-v8a` (64-bit ARM) |
| Tested reference device | Samsung Galaxy A17 4G (SM-A175F, `mt6789`, Android 17) |
| Signing | Dev-signed pre-release builds (see release notes) |

Release tags currently mark **pre-release / under development** builds only.

## Downloads

- [Latest GitHub Release](https://github.com/Llen0ir3Dev/northbeam-studio/releases/latest)
- [All releases](https://github.com/Llen0ir3Dev/northbeam-studio/releases)

## Development

### Environment

- Linux, macOS, Windows, or Termux on Android (arm64)
- JDK 21 (Temurin or OpenJDK 21)
- Android SDK Platform 36 and Build-Tools 36.0.0 (`ANDROID_HOME` configured)
- Gradle 8.13 (included wrapper `./gradlew`)

No proprietary SDKs, internal repositories, or paid services are required to build the community edition.

### Build instructions

```bash
git clone https://github.com/Llen0ir3Dev/northbeam-studio.git
cd northbeam-studio
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

Release signing requires configuring four environment variables (or GitHub Actions secrets for maintainers):
`NB_KEYSTORE_FILE`, `NB_KEYSTORE_PASSWORD`, `NB_KEY_ALIAS`, `NB_KEY_PASSWORD`.
Without them, the `release` variant is unsigned and the release workflow fails rather than publishing an incorrectly signed APK.

### Architecture

Kotlin + Jetpack Compose, modular Gradle structure:

| Module | Responsibility |
|---|---|
| `app` | Compose UI, navigation, ViewModel, Android application |
| `core:model` | Pure Kotlin serializable domain models and validation |
| `core:datastore` | DataStore Preferences JSON persistence + Android Keystore secret storage |
| `core:chat` | Isolated disabled chat module interface (no implementation) |

Planned pipelines: **Camera2** capture → single **OpenGL ES 3.0 EGL** compositor (one FBO blitted to preview and encoder input surfaces) → hardware **MediaCodec** AVC/AAC encoders → **MediaMuxer** local recording and in-house minimal **RTMP/RTMPS** publisher with multistream fan-out → single user-started foreground service (`camera|microphone|mediaProjection`).

See [`ARCHITECTURE.md`](docs/ARCHITECTURE.md) for details and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for dependency licenses.

### Contributing

See [`CONTRIBUTING.md`](CONTRIBUTING.md), [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md), and [`SECURITY.md`](SECURITY.md).

## Roadmap

See [`docs/ROADMAP.md`](docs/ROADMAP.md) and [`CHANGELOG.md`](CHANGELOG.md).

## Disclaimer

Northbeam Studio is an independent community project and is **not** affiliated with, associated with, sponsored by, or endorsed by PRISM Live Studio, its developers, or its publisher. All names, logos, and visual identity used here are original to this project. No third-party proprietary binaries, assets, servers, or credentials are distributed with this repository.

Licensed under [Apache-2.0](LICENSE).
