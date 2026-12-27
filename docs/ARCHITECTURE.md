# Architecture

## Principles

1. **Independent implementation:** no PRISM code, binaries, assets, protocols beyond open RTMP, or servers.
2. **Local-first:** all configuration lives on-device; stream keys and OAuth tokens are encrypted via Android Keystore.
3. **No background privilege escalation:** a single user-started foreground service with declared `camera`, `microphone`, and `mediaProjection` types. No Accessibility service for microphone access, no root, no hidden permissions.
4. **Single compositor, single encode path:** what you see in preview is what gets encoded, recorded, and streamed.

## Modules

```
app/                Compose UI, navigation, ViewModel, Android application
core/model/         Serializable domain models, validation (pure Kotlin/JVM)
core/datastore/     DataStore Preferences JSON store + Android Keystore AES-256-GCM secrets
core/chat/          Isolated disabled chat interface boundary
```

## Planned media pipeline

```
Camera2 / MediaProjection / Image / Text / Color sources
                      |
                      v
        OpenGL ES 3.0 EGL compositor (single FBO)
                      |
          +-----------+------------+
          v                        v
   Preview surface          MediaCodec input surface
                                   |
                    +--------------+--------------+
                    v                             v
             Hardware AVC/AAC             MediaMuxer (local MP4)
                    |
                    v
     In-house FLV muxer -> RTMP / RTMPS publisher
                    |
                    +--> multistream fan-out (selected destinations)
```

One frame is composited once per 33.3 ms target at 720p30, blitted to both preview and encoder input surfaces, and encoded by hardware `MediaCodec`. `MediaMuxer` writes the same encoded packets for local recording, avoiding a second encode pass.

## Performance budget (target: SM-A175F, mt6789, 4 GB RAM)

| Budget | Target |
|---|---|
| Steady 720p30 encode | 30 fps sustained |
| App PSS | < 180 MB |
| A/V sync drift | < 40 ms |
| Thermal policy | 720p30 → 540p30 / bitrate step-down on severe thermal state |

## Security and privacy

- `android:allowBackup="false"`; secret SharedPreferences and DataStore files excluded from backup/device transfer rules.
- Stream keys and OAuth refresh tokens encrypted with a 256-bit AES-GCM key generated in Android Keystore; keys never written to logs, DataStore, or Room.
- Debug/pre-release builds never contain signing keys or OAuth client secrets; CI release signing uses GitHub Secrets.
