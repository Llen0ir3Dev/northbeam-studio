package dev.northbeam.camera2

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.util.AttributeSet
import android.util.Size
import android.view.Display
import android.view.Surface
import android.view.TextureView
import kotlin.math.abs

/**
 * TextureView hosting a Camera2 preview session. Owns SurfaceTexture lifecycle
 * so camera open/close stays synchronized with the surface.
 */
class CameraPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : TextureView(context, attrs), TextureView.SurfaceTextureListener {

    private val session = CameraSession(context)
    private var surface: Surface? = null
    private var bufferSize = Size(1280, 720)
    private var mirror = false
    private var preferredCameraId: String? = null

    var onStateChanged: ((CameraState, String?) -> Unit)? = null
    var onCameraInfo: ((CameraInfo?, Float) -> Unit)? = null

    init {
        surfaceTextureListener = this
        session.setListener { state, message -> onStateChanged?.invoke(state, message) }
    }

    fun refresh() {
        val st = surfaceTexture
        if (isAvailable && st != null) onSurfaceTextureAvailable(st, width, height)
    }

    fun release() {
        runCatching { surface?.release() }
        surface = null
        session.close()
    }

    val maxZoom: Float get() = session.characteristicsFor(session.cameraId ?: "")
        ?.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f

    fun switchCamera() {
        val s = surface ?: return
        val next = session.switchCamera(s, bufferSize) ?: return
        preferredCameraId = next
        notifyInfo()
    }

    fun setZoom(factor: Float) = session.setZoom(factor)

    fun tapFocus(normalizedX: Float, normalizedY: Float) = session.tapToFocus(normalizedX, normalizedY)

    fun setFlashMode(mode: FlashMode) = session.setFlashMode(mode)

    fun setTorch(enabled: Boolean) = session.setTorch(enabled)

    fun setMirror(enabled: Boolean) {
        mirror = enabled
        updateTransform()
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
        runCatching { surface?.release() }
        surface = Surface(st)
        val ids = session.availableCameraIds()
        val id = preferredCameraId?.takeIf { it in ids }
            ?: ids.firstOrNull { session.characteristicsFor(it)?.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK }
            ?: ids.firstOrNull()
        if (id == null) {
            onStateChanged?.invoke(CameraState.ERROR, "No camera available")
            return
        }
        val info = session.characteristicsFor(id)
        bufferSize = choosePreviewSize(info) { width to height }
        st.setDefaultBufferSize(bufferSize.width, bufferSize.height)
        session.open(id, surface!!, bufferSize)
        notifyInfo()
        updateTransform()
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
        val info = session.characteristicsFor(preferredCameraId ?: session.cameraId)
        bufferSize = choosePreviewSize(info) { width to height }
        st.setDefaultBufferSize(bufferSize.width, bufferSize.height)
        updateTransform()
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        session.close()
        runCatching { surface?.release() }
        surface = null
        return true
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit

    private fun notifyInfo() {
        val id = session.cameraId
        val info = id?.let { probeCameras(context).cameras.find { c -> c.id == it } }
        onCameraInfo?.invoke(info, maxZoom)
    }

    private fun updateTransform() {
        val info = session.characteristicsFor(session.cameraId)
        val orientation = info?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val rotation = when (context.display?.rotation) {
            Display.ROTATION_90 -> 90
            Display.ROTATION_180 -> 180
            Display.ROTATION_270 -> 270
            else -> 0
        }
        val isFront = info?.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
        CameraSession.updateTextureTransform(this, bufferSize, orientation, rotation, mirror && isFront)
    }

    private fun choosePreviewSize(info: CameraCharacteristics?, viewSize: () -> Pair<Int, Int>): Size {
        val map = info?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
        val (vw, vh) = viewSize()
        val targetAspect = if (vw > 0 && vh > 0) vw.toFloat() / vh else 16f / 9f
        return sizes.filter { it.width <= 1920 && it.height <= 1080 }
            .minByOrNull { size ->
                val aspectDiff = abs((size.width.toFloat() / size.height) - targetAspect)
                val areaDiff = abs((size.width.toLong() * size.height) - 1280L * 720) / (1280.0 * 720)
                aspectDiff * 3.0 + areaDiff
            } ?: Size(1280, 720)
    }
}
