package dev.northbeam.engine

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Size
import android.view.Surface
import androidx.core.content.ContextCompat
import dev.northbeam.camera2.CameraSession
import dev.northbeam.camera2.CameraState
import dev.northbeam.camera2.FlashMode
import dev.northbeam.compositor.EglCompositor
import dev.northbeam.datastore.LocalStore
import dev.northbeam.datastore.SecureSecrets
import dev.northbeam.encode.AudioCapture
import dev.northbeam.encode.EncoderConfig
import dev.northbeam.encode.MediaEncoderPipeline
import dev.northbeam.encode.Mp4Recorder
import dev.northbeam.model.AudioConfig
import dev.northbeam.model.Destination
import dev.northbeam.model.Layer
import dev.northbeam.model.QualityProfile
import dev.northbeam.model.Scene
import dev.northbeam.model.StreamState
import dev.northbeam.model.StreamStats
import dev.northbeam.rtmp.PublishState
import dev.northbeam.rtmp.PublisherFanout
import dev.northbeam.rtmp.RtmpEndpoint
import dev.northbeam.rtmp.RtmpUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Application-scoped studio engine wiring the approved M2–M3 pipeline:
 * Camera2 -> single EGL ES 3.0 FBO compositor -> hardware AVC/AAC MediaCodec
 * -> RTMP/RTMPS multistream fan-out and MediaMuxer local recording.
 *
 * All OpenGL/EGL calls are confined to the compositor handler thread.
 */
class StudioEngine(
    private val context: Context,
    private val secrets: SecureSecrets,
) {
    private val camera = CameraSession(context)
    private val fanout = PublisherFanout()
    private val renderThread = HandlerThread("northbeam-compositor").apply { start() }
    private val renderHandler = Handler(renderThread.looper)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _stats = MutableStateFlow(StreamStats())
    val stats: StateFlow<StreamStats> = _stats.asStateFlow()

    private val _cameraState = MutableStateFlow(CameraState.CLOSED)
    val cameraState: StateFlow<CameraState> = _cameraState.asStateFlow()

    private val _maxZoom = MutableStateFlow(1f)
    val maxZoom: StateFlow<Float> = _maxZoom.asStateFlow()

    private var compositor: EglCompositor? = null
    private var encoder: MediaEncoderPipeline? = null
    private var recorder: Mp4Recorder? = null
    private var statsJob: Job? = null

    @Volatile
    private var activeScene: Scene = LocalStore.DEFAULT_SCENE
    @Volatile
    private var cameraRotationDeg = 0f
    @Volatile
    private var mirror = false
    @Volatile
    private var micMuted = false
    @Volatile
    private var cameraEnabled = true
    @Volatile
    private var displayRotation = Surface.ROTATION_0
    @Volatile
    private var previewAttached = false
    @Volatile
    private var broadcasting = false
    private var startedAtMs = 0L
    private var lastStatsMs = 0L
    private var lastVideoFrames = 0L
    private var lastVideoBytes = 0L
    private var lastAudioBytes = 0L
    private var frameRateMs = 1000L / 30L
    /** Overlay textures keyed by layer id, uploaded on the render thread. */
    private var currentOverlayTextures: Map<String, Int> = emptyMap()

    private val renderTask = object : Runnable {
        override fun run() {
            if (!renderThread.isAlive) return
            compositor?.renderSceneWithOverlays(activeScene, currentOverlayTextures)
            renderHandler.postDelayed(this, frameRateMs)
        }
    }

    init {
        active = this
        camera.setListener { state, message ->
            _cameraState.value = state
            if (state == CameraState.ERROR && message != null) {
                _stats.value = _stats.value.copy(lastError = message)
            }
        }
    }

    fun setScene(scene: Scene) {
        activeScene = scene
        renderHandler.post { syncOverlayTextures(scene) }
    }

    /** Apply preview/encode quality before starting a broadcast (not changed mid-stream). */
    fun setQuality(quality: QualityProfile) {
        if (broadcasting) return
        frameRateMs = (1000L / quality.fps.coerceIn(10, 60))
        renderHandler.post {
            compositor?.setCameraBufferSize(quality.width, quality.height)
        }
        camera.cameraId?.let { id ->
            compositor?.cameraSurface?.let { s ->
                camera.open(id, s, Size(quality.width, quality.height), compositor?.cameraTextureSurface)
            }
        }
    }

    /** Attach the preview window surface; creates the compositor and opens Camera2 on first attach. */
    fun attachPreview(surface: Surface, quality: QualityProfile = QualityProfile()) {
        frameRateMs = 1000L / quality.fps.coerceIn(10, 60)
        previewAttached = true
        renderHandler.post {
            val existing = compositor
            if (existing == null) {
                val comp = EglCompositor(quality.width, quality.height)
                val ok = runCatching { comp.start(surface) }.isSuccess
                if (!ok) {
                    _stats.value = _stats.value.copy(
                        state = StreamState.ERROR,
                        lastError = "OpenGL ES 3.0 compositor could not start",
                    )
                    return@post
                }
                compositor = comp
                comp.setCameraBufferSize(quality.width, quality.height)
                syncOverlayTextures(activeScene)
                openInitialCamera(comp, quality)
                if (!renderHandler.hasCallbacks(renderTask)) renderHandler.post(renderTask)
                _stats.value = _stats.value.copy(state = StreamState.PREVIEW)
            } else {
                runCatching { existing.setPreviewSurface(surface) }
                    .onFailure { _stats.value = _stats.value.copy(lastError = it.message) }
            }
        }
    }

    fun detachPreview() {
        previewAttached = false
        renderHandler.post {
            runCatching { compositor?.setPreviewSurface(null) }
        }
    }

    fun switchCamera(quality: QualityProfile = QualityProfile()): String? {
        val ids = camera.availableCameraIds()
        if (ids.size < 2) return null
        val next = ids.firstOrNull { it != camera.cameraId } ?: return null
        renderHandler.post {
            val comp = compositor ?: return@post
            updateCameraTransform(comp, next)
            comp.cameraSurface?.let { s ->
                camera.open(next, s, Size(quality.width, quality.height), comp.cameraTextureSurface)
            }
        }
        return next
    }

    fun setZoom(factor: Float) = camera.setZoom(factor)

    fun tapToFocus(x: Float, y: Float) = camera.tapToFocus(x, y)

    fun setFlashMode(mode: FlashMode) = camera.setFlashMode(mode)

    fun setTorch(enabled: Boolean) = camera.setTorch(enabled)

    fun setMirror(enabled: Boolean) {
        mirror = enabled
        renderHandler.post {
            val comp = compositor ?: return@post
            val id = camera.cameraId
            if (id != null) updateCameraTransform(comp, id)
        }
    }

    /** Replace microphone PCM with silence while keeping AAC frames continuous. */
    fun setMicMuted(muted: Boolean) {
        micMuted = muted
        encoder?.micMuted = muted
    }

    /** Hide the camera layer in both preview and encode (audio continues). */
    fun setCameraEnabled(enabled: Boolean) {
        cameraEnabled = enabled
    }

    /** FILL cover-crops the FBO to the full-bleed preview; FIT preserves the whole frame. */
    fun setPreviewFit(fit: dev.northbeam.model.PreviewFit) {
        renderHandler.post { compositor?.setPreviewCover(fit == dev.northbeam.model.PreviewFit.FILL) }
    }

    /**
     * Rotation from the Activity's visual Context (Surface.ROTATION_* constant).
     * The engine holds an Application Context, whose getDisplay() throws on Android 17.
     */
    fun setDisplayRotation(rotation: Int) {
        if (displayRotation == rotation) return
        displayRotation = rotation
        renderHandler.post {
            val comp = compositor ?: return@post
            camera.cameraId?.let { updateCameraTransform(comp, it) }
        }
    }

    /**
     * Start live publishing and/or local MP4 recording from one hardware encode pass.
     * Calling without destinations and without [recordFile] is rejected.
     */
    fun startBroadcast(
        destinations: List<Destination>,
        quality: QualityProfile,
        audio: AudioConfig,
        recordFile: File? = null,
    ): Result<Unit> {
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return Result.failure(IllegalStateException("CAMERA permission is required"))
        }
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return Result.failure(IllegalStateException("RECORD_AUDIO permission is required"))
        }
        val targets = mutableListOf<Pair<String, RtmpEndpoint>>()
        for (dest in destinations.filter { it.enabled }) {
            val key = dest.credentialId?.let { secrets.get(it) }.orEmpty()
            val endpoint = RtmpUrl.parse(dest.rtmpUrl, key).getOrElse {
                return Result.failure(IllegalArgumentException("${dest.label}: ${it.message}"))
            }
            targets += dest.label to endpoint
        }
        if (targets.isEmpty() && recordFile == null) {
            return Result.failure(IllegalArgumentException("Select a destination or enable local recording"))
        }
        if (broadcasting) stopBroadcast()

        return runCatching {
            val cfg = EncoderConfig(
                width = quality.width,
                height = quality.height,
                fps = quality.fps,
                videoBitrate = quality.videoBitrateKbps * 1000,
                audioBitrate = audio.bitrateKbps * 1000,
                sampleRate = audio.sampleRate,
                channelCount = audio.channels,
                keyframeIntervalSec = quality.keyframeIntervalSec,
            )
            val rec = recordFile?.let { Mp4Recorder(it) }
            val enc = MediaEncoderPipeline(cfg, AudioCapture(cfg.sampleRate, cfg.channelCount))
            enc.micMuted = micMuted
            enc.addSink(fanout)
            fanout.configure(targets, cfg.width, cfg.height, cfg.fps)
            fanout.startAll()
            val surface = enc.start(rec).getOrThrow()
            runOnRenderThread {
                compositor?.setEncoderSurface(surface)
                compositor?.setCameraBufferSize(cfg.width, cfg.height)
            }
            encoder = enc
            recorder = rec
            broadcasting = true
            startedAtMs = SystemClock.elapsedRealtime()
            lastStatsMs = startedAtMs
            lastVideoFrames = 0
            lastVideoBytes = 0
            lastAudioBytes = 0
            startStatsTicker()
            StudioForegroundService.start(context)
            _stats.value = _stats.value.copy(state = StreamState.CONNECTING, lastError = null, activeDestinations = targets.size)
        }.onFailure { error ->
            fanout.stopAll()
            runCatching { recorder?.stop() }
            recorder = null
            encoder = null
            broadcasting = false
            _stats.value = _stats.value.copy(
                state = StreamState.ERROR,
                lastError = error.message ?: "Broadcast start failed",
            )
        }
    }

    fun stopBroadcast() {
        if (!broadcasting && encoder == null) return
        broadcasting = false
        statsJob?.cancel()
        statsJob = null
        fanout.stopAll()
        val enc = encoder
        val rec = recorder
        encoder = null
        recorder = null
        runOnRenderThread {
            compositor?.setEncoderSurface(null)
            enc?.stop()
            rec?.stop()
        }
        StudioForegroundService.stop(context)
        _stats.value = _stats.value.copy(
            state = if (previewAttached) StreamState.PREVIEW else StreamState.IDLE,
            activeDestinations = 0,
            elapsedMs = 0L,
            fps = 0f,
            videoBitrateKbps = 0,
            audioBitrateKbps = 0,
        )
    }

    fun release() {
        stopBroadcast()
        detachPreview()
        renderHandler.removeCallbacks(renderTask)
        renderHandler.post {
            currentOverlayTextures.values.forEach { runCatching { compositor?.deleteTexture(it) } }
            currentOverlayTextures = emptyMap()
            compositor?.release()
            compositor = null
        }
        renderThread.quitSafely()
        camera.close()
        scope.cancel()
        if (active === this) active = null
    }

    private fun openInitialCamera(comp: EglCompositor, quality: QualityProfile) {
        val ids = camera.availableCameraIds()
        val id = ids.firstOrNull {
            camera.characteristicsFor(it)?.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: ids.firstOrNull() ?: return
        updateCameraTransform(comp, id)
        val surface = comp.cameraSurface ?: return
        camera.open(id, surface, Size(quality.width, quality.height), comp.cameraTextureSurface)
    }

    private fun updateCameraTransform(comp: EglCompositor, cameraId: String) {
        val chars = camera.characteristicsFor(cameraId)
        val sensorOrientation = chars?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val displayDeg = when (displayRotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        val isFront = chars?.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
        cameraRotationDeg = ((sensorOrientation - displayDeg + 360) % 360).toFloat()
        _maxZoom.value = (chars?.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f).coerceAtLeast(1f)
        comp.setCameraTransform(cameraRotationDeg, mirror && isFront)
    }

    private fun startStatsTicker() {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (isActive && broadcasting) {
                delay(500)
                val enc = encoder ?: break
                val now = SystemClock.elapsedRealtime()
                val dt = (now - lastStatsMs).coerceAtLeast(1L)
                val vf = enc.videoFrames
                val vb = enc.videoBytes
                val ab = enc.audioBytes
                val fps = (vf - lastVideoFrames) * 1000f / dt
                val vKbps = ((vb - lastVideoBytes) * 8 / dt).toInt()
                val aKbps = ((ab - lastAudioBytes) * 8 / dt).toInt()
                lastVideoFrames = vf
                lastVideoBytes = vb
                lastAudioBytes = ab
                lastStatsMs = now

                val publishers = fanout.active.toList()
                val state = when {
                    enc.error != null -> StreamState.ERROR
                    publishers.any { it.state == PublishState.LIVE } || publishers.isEmpty() -> StreamState.LIVE
                    publishers.any { it.state == PublishState.RECONNECTING } -> StreamState.RECONNECTING
                    publishers.any { it.state == PublishState.CONNECTING } -> StreamState.CONNECTING
                    else -> StreamState.LIVE
                }
                val thermal = runCatching {
                    (context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: 0)
                }.getOrDefault(0)
                _stats.value = StreamStats(
                    state = state,
                    fps = fps.roundToInt().toFloat().coerceAtLeast(0f),
                    videoBitrateKbps = vKbps.coerceAtLeast(0),
                    audioBitrateKbps = aKbps.coerceAtLeast(0),
                    droppedFrames = publishers.sumOf { it.droppedPackets.get() },
                    reconnects = publishers.sumOf { it.reconnects.get() },
                    elapsedMs = now - startedAtMs,
                    thermalStatus = thermal,
                    activeDestinations = publishers.count { it.state == PublishState.LIVE },
                    lastError = enc.error ?: publishers.firstNotNullOfOrNull { it.lastError },
                )
            }
        }
    }

    private fun runOnRenderThread(block: () -> Unit) {
        if (Looper.myLooper() == renderHandler.looper) {
            runCatching(block)
            return
        }
        val latch = CountDownLatch(1)
        renderHandler.post {
            runCatching(block)
            latch.countDown()
        }
        runCatching { latch.await(5, TimeUnit.SECONDS) }
    }

    /** Reconcile GPU textures with the active scene's text/image layers on the render thread. */
    private fun syncOverlayTextures(scene: Scene) {
        val comp = compositor ?: return
        val layerTextures = mutableMapOf<String, Int>()
        scene.layers.filter { it is Layer.Text || it is Layer.Image }.forEach { layer ->
            val bitmap = when (layer) {
                is Layer.Text -> renderTextBitmap(layer)
                is Layer.Image -> loadImageBitmap(layer.uri)
                else -> null
            }
            val tex = bitmap?.let { comp.uploadBitmapTexture(it) } ?: 0
            if (tex != 0) layerTextures[layer.id] = tex else comp.deleteTexture(tex)
        }
        currentOverlayTextures = layerTextures
    }

    private fun renderTextBitmap(layer: Layer.Text): Bitmap {
        val width = 1024
        val height = 256
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val size = layer.fontSizeSp.coerceIn(12f, 120f) * 2f
        val outline = layer.outlineWidth > 0f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            if (outline) {
                style = Paint.Style.STROKE
                strokeWidth = layer.outlineWidth * 2f
                color = Color.BLACK
            } else {
                color = layer.colorArgb
            }
        }
        val lines = layer.content.replace("\\n", "\n").split("\n")
        val lineHeight = size * 1.25f
        val startY = height / 2f - (lines.size - 1) * lineHeight / 2f
        lines.forEachIndexed { index, line ->
            var drawn = line
            while (drawn.isNotEmpty() && paint.measureText(drawn) > width - 32f) {
                drawn = drawn.dropLast(1)
            }
            val y = startY + index * lineHeight
            if (outline) {
                canvas.drawText(drawn, width / 2f, y, paint)
                paint.style = Paint.Style.FILL
                paint.color = layer.colorArgb
            }
            canvas.drawText(drawn, width / 2f, y, paint)
            if (outline) {
                paint.style = Paint.Style.STROKE
                paint.color = Color.BLACK
            }
        }
        return bitmap
    }

    private fun loadImageBitmap(uri: String): Bitmap? = runCatching {
        val stream = context.contentResolver.openInputStream(Uri.parse(uri)) ?: return null
        stream.use { input ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, bounds)
            val maxSide = 1024
            val scale = maxOf(bounds.outWidth, bounds.outHeight).toFloat() / maxSide
            val sample = if (scale > 1f) (scale.toInt().coerceAtLeast(1)) else 1
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { second ->
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeStream(second, null, options)
            }
        }
    }.getOrNull()

    private fun EglCompositor.renderSceneWithOverlays(scene: Scene, textures: Map<String, Int>) {
        val effective = if (cameraEnabled) scene else scene.copy(layers = scene.layers.filterNot { it is Layer.Camera })
        runCatching { render(effective, textures) }.onFailure {
            _stats.value = _stats.value.copy(lastError = "Render error: ${it.message}")
        }
    }

    companion object {
        @Volatile
        var active: StudioEngine? = null
            private set
    }
}
