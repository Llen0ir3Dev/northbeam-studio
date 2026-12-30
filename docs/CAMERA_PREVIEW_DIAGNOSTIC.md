# Camera Preview Diagnostic — Black Preview / `onConfigureFailed`

**Device:** Samsung Galaxy A17 4G (`SM-A175F`), Android 17 (SDK 37), arm64-v8a,
1080×2340 @450 dpi.
**Status:** **OPEN** — no live camera frame verified on device yet.

## Observed symptoms (real device, via `android-device` MCP)

1. `bff65a1` launch: `CameraManagerGlobal: Camera 0 facing CAMERA_FACING_BACK state now CAMERA_STATE_ACTIVE for client dev.northbeam.studio API Level 2`,
   `TextureView` `[0,809][1080,1417]` (FIT letterbox), but preview appeared black.
2. Later relaunch: `"Capture session configuration failed"` surfaced from
   `CameraSession.createSession()` `onConfigureFailed`.
3. `12-30 12:30:36` logcat: camera state transitions `CAMERA_STATE_CLOSED` for
   Camera 0 (`dev.northbeam.studio`), Camera 1 (`com.prism.live`), Camera 2/23
   (`android.system`); repeated `mtkcam-FeatureSettingPolicy: Seamless Switch: hw not ready`.
4. `12-30 13:39–13:42`: `dev.northbeam.studio` disappeared from
   `pm list packages`; `pm install -r /sdcard/Download/northbeam-studio-debug.apk`
   run through Shizuku (`~/rish`) exits **255 with no output**, so MCP
   `android_install_apk` cannot silently install on Android 17. User must
   install `/sdcard/Download/northbeam-studio-debug.apk` manually.

## Pipeline under test

```
Camera2 (CameraSession.kt)
  -> Surface(SurfaceTexture) from EglCompositor.initGl()
  -> GL_TEXTURE_EXTERNAL_OES sampled with SurfaceTexture.getTransformMatrix()
  -> single offscreen FBO (1280x720 by default)
  -> glViewport + blit to TextureView EGLSurface (preview) and MediaCodec input surface
```

`StudioEngine.attachPreview()` creates `EglCompositor`, calls
`setCameraBufferSize(quality.width, quality.height)`, then `openInitialCamera()`.
`CameraSession.open()` previously called `closeDeviceOnly()` on the caller thread
while `onOpened`/`onConfigureFailed` callbacks ran on `northbeam-camera`
HandlerThread, and passed `targetSize` without using it or checking HAL support.
`EglCompositor` used a 6-argument `eglQuerySurface` (compile error on `680f4fd`,
fixed on `6252a45`).

## Root causes identified

| # | Cause | Evidence | Fix (commit `03b8321`) |
|---|---|---|---|
| RC1 | Unsynchronized `open()` / callback race: `closeDeviceOnly()` on caller thread vs `onOpened` on camera thread; repeated `setQuality`/`switchCamera` could configure a stale/closed device → `onConfigureFailed` | `"Capture session configuration failed"` on relaunch; `open()` called from both `renderHandler` and caller threads | Generation token; all open/close/configure transitions serialized on the dedicated camera `HandlerThread`; stale callbacks ignored |
| RC2 | `targetSize` ignored and `SurfaceTexture` buffer size set once on render thread, possibly racing with `openCamera` or mismatching HAL output sizes | `CameraSession.open(..., targetSize)` never referenced `targetSize`; `setDefaultBufferSize` called on different thread | Query `SCALER_STREAM_CONFIGURATION_MAP.getOutputSizes(SurfaceTexture::class.java)`, choose closest supported size, call `surface.setDefaultBufferSize(chosen)` on camera thread before `openCamera`; log chosen + all available sizes |
| RC3 | Some MediaTek HALs reject `TEMPLATE_PREVIEW` to a SurfaceTexture at record resolution | MtkCam feature-policy warnings; `onConfigureFailed` | On `onConfigureFailed` with `TEMPLATE_PREVIEW`, retry once with `TEMPLATE_RECORD` on the same live camera; log surface validity/format and exact failure size |
| RC4 | `EglCompositor` compile error prevented validating `680f4fd` full-bleed changes | CI `52556994361` errors at `EglCompositor.kt:158` (`Too many arguments for eglQuerySurface`) | Split into two 5-argument `eglQuerySurface` calls (`6252a45`), green CI `52724108241` |

## Verification plan (six-gate, pending)

1. CI green on `03b8321`; stage APK in `/sdcard/Download/northbeam-studio-debug.apk`.
2. User installs APK manually (MCP `pm install -r` exits 255 on Android 17).
3. Launch via MCP and collect `android_logcat` filtered for `NorthbeamCamera`:
   - confirm `open gen=... chosen=W x H sized=true available=...`
   - confirm `Preview ACTIVE WxH template=...`
   - confirm no `onConfigureFailed` and no `setRepeatingRequest failed`
4. Capture screenshot via `tools/prism-ui-extractor/mcp_bridge.py capture --package dev.northbeam.studio`
   and verify the extraction report shows high-detail/non-uniform pixels in the
   preview area (`detail_std > 32`, camera colours present), not a solid black
   rectangle. **A non-empty preview must be evidenced by pixel statistics and
   live frame updates, not just camera state ACTIVE.**
5. Test permission grant, resume from background, rotation, front/back flip,
   `SurfaceTexture` recreation, and `ERROR` recovery with useful UI message.
6. Only then mark F01 `TESTED` and compare preview framing to PRISM 5.5.2.

## Evidence locations

- `tools/prism-ui-extractor/output/prism_live_capture/` — PRISM 5.5.2 real hierarchy + report
- `tools/prism-ui-extractor/output/our_main/` — earlier our-app capture (40 nodes, `#000000` dominant: black preview)
- `logs/DEV_LOG.md` — chronological CI/MCP/device log
