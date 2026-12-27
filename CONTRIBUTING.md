# Contributing to Northbeam Studio

Thanks for your interest in helping build an open, local-first Android live studio.

## Ground rules

- All contributions must be your own work and distributable under Apache-2.0.
- Do **not** submit proprietary PRISM code, binaries, assets, servers, credentials, or reverse-engineered material.
- Do not add ads, analytics, subscriptions, paywalls, mandatory accounts, or telemetry.
- Keep changes focused on the current milestone in [`docs/ROADMAP.md`](docs/ROADMAP.md).

## Development setup

1. Install JDK 21 and Android SDK Platform 36 + Build-Tools 36.0.0.
2. Clone the repository and set `ANDROID_HOME`.
3. Build and run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
   ```
4. Install the debug APK on a physical device and test your change.

## Pull requests

- Branch from `main` with a descriptive name (`feat/camera2-preview`, `fix/keystore-rotation`).
- Write a clear commit message and PR description explaining what changed and how it was tested.
- Include the device model, Android version, and verification steps for UI or media changes.
- CI must pass before merge.
- Never commit signing keystores, stream keys, OAuth client secrets, `local.properties`, or build outputs.

## Reporting bugs

Use the bug report issue template and include: device model, Android version, app version, steps to reproduce, expected vs. actual behavior, and a redacted logcat (never include stream keys or tokens).

## Code style

- Kotlin official style, Jetpack Compose idioms, unidirectional state flow (ViewModel → Compose).
- Keep pure logic in `core:*` modules so it can be unit tested without Android.
