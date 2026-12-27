# Security Policy

## Supported versions

Pre-release development builds only. Security fixes are applied to `main` and included in the next tagged pre-release.

## Reporting a vulnerability

Please **do not** open a public issue for security vulnerabilities. Use GitHub's private vulnerability reporting ("Report a vulnerability" in the Security tab) or contact the maintainers privately through GitHub.

Include reproduction steps, affected version, device/Android version, and impact. Please redact any stream keys or tokens.

## Security model

- Stream keys and OAuth tokens are encrypted with a 256-bit AES-GCM key stored in Android Keystore and excluded from Android backup/device transfer.
- `android:allowBackup="false"`; no cloud sync of configuration.
- No third-party analytics or ad SDKs.
- Release signing secrets are supplied only via GitHub Actions Secrets; no keys are committed.
- Optional YouTube integration will use official Google OAuth only, with our own OAuth client and no embedded client secrets in the client app.

## Scope

This project explicitly does not attempt to bypass Android permission models (no Accessibility-based microphone bypass, no root, no background permission escalation). Reports relying on such bypasses are out of scope.
