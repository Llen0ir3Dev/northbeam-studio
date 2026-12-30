package dev.northbeam.camera2

import android.content.Context
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.MeteringRectangle
import android.hardware.camera2.params.StreamConfigurationMap
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Range
import android.util.Size
import android.view.Surface
import android.view.TextureView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CameraState { CLOSED, OPENING, ACTIVE, ERROR }

enum class FlashMode { OFF, AUTO, ALWAYS }

/**
 * Camera2 preview session for a single output Surface (TextureView in M2,
 * EGL compositor output in M3). All Camera2 callbacks run on a dedicated
 * HandlerThread; state callbacks are dispatched on Main.
 */
class CameraSession(private val context: Context) {
    private val manager = context.getSystemService(CameraManager::class.java)
    private val thread = HandlerThread("northbeam-camera").apply { start() }
    private val handler = Handler(thread.looper)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var device: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var requestBuilder: CaptureRequest.Builder? = null
    private var characteristics: CameraCharacteristics? = null

    var cameraId: String? = null
        private set
    var state: CameraState = CameraState.CLOSED
        private set
    var zoom: Float = 1f
        private set
    var torchEnabled: Boolean = false
        private set
    var flashMode: FlashMode = FlashMode.OFF
        private set

    private var onStateChanged: ((CameraState, String?) -> Unit)? = null

    fun setListener(listener: (CameraState, String?) -> Unit) {
        onStateChanged = listener
    }

    fun availableCameraIds(): List<String> = runCatching { manager?.cameraIdList?.toList().orEmpty() }.getOrDefault(emptyList())

    fun characteristicsFor(id: String): CameraCharacteristics? = runCatching { manager?.getCameraCharacteristics(id) }.getOrNull()

    private var generation = 0

    fun open(cameraId: String, surface: Surface, targetSize: Size) {
        val mgr = manager ?: run {
            emit(CameraState.ERROR, "CameraManager unavailable")
            return
        }
        val gen = ++generation
        // All camera state transitions happen on the dedicated camera thread so
        // a stale onOpened/onConfigured callback from a previous open cannot
        // race with a newer session (a known cause of onConfigureFailed).
        handler.post {
            if (gen != generation) return@post
            closeDeviceOnlyLocked()
            this.cameraId = cameraId
            this.characteristics = characteristicsFor(cameraId)
            emit(CameraState.OPENING, null)

            val map: StreamConfigurationMap? = runCatching {
                characteristics?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            }.getOrNull()
            val sizes = runCatching {
                map?.getOutputSizes(SurfaceTexture::class.java)?.toList()
            }.getOrDefault(emptyList()).orEmpty()
            val chosen = chooseSize(sizes, targetSize)
            val sized = runCatching { surface.setDefaultBufferSize(chosen.width, chosen.height) }
            Log.i(TAG, "open gen=$gen id=$cameraId target=${targetSize.width}x${targetSize.height} " +
                "chosen=${chosen.width}x${chosen.height} sized=${sized.isSuccess} " +
                "available=${sizes.joinToString { "${it.width}x${it.height}" }}")
            if (sizes.isNotEmpty() && !sizes.contains(chosen)) {
                Log.w(TAG, "Chosen preview size is not in HAL output size list; configure may fail")
            }
            try {
                mgr.openCamera(cameraId, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (gen != generation) {
                            camera.close()
                            return
                        }
                        device = camera
                        createSession(camera, surface, chosen, gen, template = CameraDevice.TEMPLATE_PREVIEW)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        if (gen == generation) {
                            device = null
                            emit(CameraState.CLOSED, "Camera disconnected")
                        }
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        if (gen == generation) {
                            device = null
                            emit(CameraState.ERROR, "Camera open error $error")
                        }
                    }
                }, handler)
            } catch (e: SecurityException) {
                emit(CameraState.ERROR, "CAMERA permission denied")
            } catch (e: Exception) {
                Log.e(TAG, "openCamera failed", e)
                emit(CameraState.ERROR, e.message ?: "Camera open failed")
            }
        }
    }

    private fun chooseSize(sizes: List<Size>, target: Size): Size {
        if (sizes.isEmpty()) return target
        // Prefer exact or closest area to the requested encoding size, capped
        // by the largest HAL-advertised SurfaceTexture size.
        return sizes.minByOrNull { s ->
            val areaDiff = kotlin.math.abs(s.width.toLong() * s.height - target.width.toLong() * target.height)
            val aspectDiff = kotlin.math.abs(
                (s.width.toFloat() / s.height) - (target.width.toFloat() / target.height)
            )
            areaDiff + (aspectDiff * 100_000L).toLong()
        } ?: sizes.first()
    }

    private fun createSession(
        camera: CameraDevice,
        surface: Surface,
        chosen: Size,
        gen: Int,
        template: Int,
    ) {
        try {
            val builder = camera.createCaptureRequest(template).apply {
                addTarget(surface)
                val af = characteristics?.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
                if (CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO in af) {
                    set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                }
                set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
            }
            requestBuilder = builder
            camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (gen != generation) {
                        session.close()
                        return
                    }
                    captureSession = session
                    applyZoomLocked()
                    applyFlashLocked()
                    runCatching { session.setRepeatingRequest(builder.build(), null, handler) }
                        .onFailure {
                            Log.e(TAG, "setRepeatingRequest failed (${chosen.width}x${chosen.height}, template=$template)", it)
                            emit(CameraState.ERROR, "Preview start failed: ${it.message}")
                        }
                        .onSuccess {
                            Log.i(TAG, "Preview ACTIVE ${chosen.width}x${chosen.height} template=$template")
                            emit(CameraState.ACTIVE, null)
                        }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    if (gen != generation) return
                    Log.e(TAG, "onConfigureFailed size=${chosen.width}x${chosen.height} template=$template " +
                        "surface=${surface.isValid} format=${surfaceFormatName(surface)}")
                    // Some HALs reject TEMPLATE_PREVIEW to a SurfaceTexture at
                    // record resolution; retry once with TEMPLATE_RECORD on the
                    // same live camera before reporting an error.
                    if (template == CameraDevice.TEMPLATE_PREVIEW) {
                        Log.w(TAG, "Retrying capture session with TEMPLATE_RECORD")
                        createSession(camera, surface, chosen, gen, CameraDevice.TEMPLATE_RECORD)
                    } else {
                        emit(CameraState.ERROR, "Capture session configuration failed at ${chosen.width}x${chosen.height}")
                    }
                }
            }, handler)
        } catch (e: Exception) {
            Log.e(TAG, "createCaptureSession threw", e)
            emit(CameraState.ERROR, e.message ?: "Capture session creation failed")
        }
    }

    private fun surfaceFormatName(surface: Surface): String = runCatching {
        when (val fmt = surface.format()) {
            PixelFormat.RGBA_8888 -> "RGBA_8888"
            PixelFormat.RGBX_8888 -> "RGBX_8888"
            else -> "format=$fmt"
        }
    }.getOrDefault("unknown")

    fun switchCamera(surface: Surface, targetSize: Size): String? {
        val ids = availableCameraIds()
        if (ids.size < 2) return null
        val current = cameraId
        val next = ids.firstOrNull { it != current } ?: return null
        open(next, surface, targetSize)
        return next
    }

    fun setZoom(factor: Float) {
        val maxZoom = characteristics?.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f
        zoom = factor.coerceIn(1f, maxZoom.coerceAtLeast(1f))
        handler.post {
            applyZoomLocked()
            repeatRequest()
        }
    }

    private fun applyZoomLocked() {
        val builder = requestBuilder ?: return
        val sensorRect = characteristics?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return
        val maxZoom = characteristics?.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f
        val effective = zoom.coerceIn(1f, maxZoom.coerceAtLeast(1f))
        val halfW = (sensorRect.width() / (2f * effective)).roundToInt()
        val halfH = (sensorRect.height() / (2f * effective)).roundToInt()
        val cx = sensorRect.centerX()
        val cy = sensorRect.centerY()
        val crop = Rect(
            max(sensorRect.left, cx - halfW),
            max(sensorRect.top, cy - halfH),
            min(sensorRect.right, cx + halfW),
            min(sensorRect.bottom, cy + halfH),
        )
        builder.set(CaptureRequest.SCALER_CROP_REGION, crop)
    }

    fun tapToFocus(normalizedX: Float, normalizedY: Float) {
        val c = characteristics ?: return
        val sensor = c.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return
        val orientation = c.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        // Map view coordinates into sensor coordinates for the current rotation.
        val (rotX, rotY) = when (orientation) {
            90 -> normalizedY to (1f - normalizedX)
            270 -> (1f - normalizedY) to normalizedX
            180 -> (1f - normalizedX) to (1f - normalizedY)
            else -> normalizedX to normalizedY
        }
        val x = (sensor.left + rotX * sensor.width()).roundToInt().coerceIn(sensor.left, sensor.right - 1)
        val y = (sensor.top + rotY * sensor.height()).roundToInt().coerceIn(sensor.top, sensor.bottom - 1)
        val rect = MeteringRectangle(x - 60, y - 60, 120, 120, MeteringRectangle.METERING_WEIGHT_MAX)
        handler.post {
            val builder = requestBuilder ?: return@post
            val afModes = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
            if (CameraMetadata.CONTROL_AF_MODE_AUTO in afModes) {
                builder.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(rect))
                builder.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_AUTO)
            }
            val aeModes = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES) ?: intArrayOf()
            if (CameraMetadata.CONTROL_AE_MODE_ON in aeModes) {
                builder.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(rect))
            }
            repeatRequest()
            handler.postDelayed({
                requestBuilder?.set(
                    CaptureRequest.CONTROL_AF_MODE,
                    if (CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO in afModes)
                        CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                    else CameraMetadata.CONTROL_AF_MODE_AUTO,
                )
                repeatRequest()
            }, 2000L)
        }
    }

    fun setFlashMode(mode: FlashMode) {
        flashMode = mode
        handler.post {
            applyFlashLocked()
            repeatRequest()
        }
    }

    private fun applyFlashLocked() {
        val builder = requestBuilder ?: return
        val flashAvailable = characteristics?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        if (!flashAvailable) {
            builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
            builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            return
        }
        when (flashMode) {
            FlashMode.OFF -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            }
            FlashMode.AUTO -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            }
            FlashMode.ALWAYS -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON_ALWAYS_FLASH)
            }
        }
    }

    fun setTorch(enabled: Boolean) {
        val available = characteristics?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        torchEnabled = enabled && available
        handler.post {
            requestBuilder?.set(
                CaptureRequest.FLASH_MODE,
                if (torchEnabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF,
            )
            repeatRequest()
        }
    }

    fun setExposureCompensation(value: Int) {
        val range = characteristics?.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE) ?: return
        handler.post {
            requestBuilder?.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, value.coerceIn(range.lower, range.upper))
            repeatRequest()
        }
    }

    private fun repeatRequest() {
        val builder = requestBuilder ?: return
        val session = captureSession ?: return
        runCatching { session.setRepeatingRequest(builder.build(), null, handler) }
    }

    fun close() {
        generation++
        mainScope.cancel()
        handler.post {
            closeDeviceOnlyLocked()
            thread.quitSafely()
        }
    }

    private fun closeDeviceOnlyLocked() {
        runCatching { captureSession?.close() }
        runCatching { device?.close() }
        captureSession = null
        device = null
        requestBuilder = null
        state = CameraState.CLOSED
    }

    private fun emit(next: CameraState, message: String?) {
        state = next
        mainScope.launch { onStateChanged?.invoke(next, message) }
    }

    companion object {
        private const val TAG = "NorthbeamCamera"

        /** Configure a TextureView transform so the camera preview fills the view upright. */
        fun updateTextureTransform(
            view: TextureView,
            bufferSize: Size,
            sensorOrientation: Int,
            displayRotationDeg: Int,
            mirror: Boolean = false,
        ) {
            val w = view.width
            val h = view.height
            if (w <= 0 || h <= 0 || bufferSize.width <= 0 || bufferSize.height <= 0) return
            val rotation = (sensorOrientation - displayRotationDeg + 360) % 360
            val matrix = Matrix()
            val cx = w / 2f
            val cy = h / 2f
            val swapped = rotation % 180 != 0
            val effectiveW = if (swapped) bufferSize.height else bufferSize.width
            val effectiveH = if (swapped) bufferSize.width else bufferSize.height
            val scale = max(w / effectiveW.toFloat(), h / effectiveH.toFloat())
            matrix.setScale(if (mirror) -scale else scale, scale, cx, cy)
            matrix.postRotate(rotation.toFloat(), cx, cy)
            view.setTransform(matrix)
        }
    }
}
