# Privacy

Northbeam Studio is local-first:

- No ads, no analytics, no telemetry, no crash-reporting SDKs.
- No account is required; manual RTMP/RTMPS keys work offline.
- Configuration is stored locally with Android DataStore (`allowBackup="false"`).
- Stream keys and any future OAuth tokens are encrypted with a key held in Android Keystore and excluded from backup and device transfer.
- Optional YouTube integration (planned) will use official Google OAuth only; tokens remain encrypted on-device and can be revoked by the user.
- Live chat is disabled and does not contact any server.

The app requests only the permissions needed for its declared features: `INTERNET` and `ACCESS_NETWORK_STATE` for streaming, `CAMERA` and `RECORD_AUDIO` for capture, `POST_NOTIFICATIONS` and foreground-service types for the user-started live service, and `VIBRATE` for optional haptics.
