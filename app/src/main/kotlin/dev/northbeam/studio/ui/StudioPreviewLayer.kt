package dev.northbeam.studio.ui

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.graphics.RenderEffect
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.northbeam.model.PreviewFit
import dev.northbeam.model.QualityProfile
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTokens

/** Bridge letting VIDEO/PHOTO shutters read the composited EGL preview frames. */
class PreviewCaptureBridge {
    @Volatile
    var view: TextureView? = null
        private set

    fun register(view: TextureView?) {
        this.view = view
    }

    fun captureBitmap(): Bitmap? = runCatching { view?.getBitmap() }.getOrNull()
}

private data class PreviewGrade(val saturation: Float, val contrast: Float, val warmth: Float, val blur: Boolean)

private val PREVIEW_ORIGINAL = PreviewGrade(1f, 1f, 0f, false)

/** Live color grading state hoisted to the root so Effects sheets on any page share one preview. */
data class PreviewEffectState(
    val name: String = "Original",
    val saturation: Float = 1f,
    val contrast: Float = 1f,
    val warmth: Float = 0f,
    val blur: Boolean = false,
)

/**
 * Single full-bleed TextureView backing every studio mode: the EGL compositor blits
 * its offscreen FBO here and into the MediaCodec input surface from the same pass.
 */
@Composable
fun StudioPreviewLayer(
    vm: StudioViewModel,
    quality: QualityProfile,
    effect: PreviewEffectState,
    previewFit: PreviewFit,
    cameraEnabled: Boolean,
    captureBridge: PreviewCaptureBridge,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val engine = vm.engine
    Box(
        modifier.fillMaxSize().background(NorthbeamTokens.Colors.BgMidnight),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var outputSurface: android.view.Surface? = null
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            outputSurface = android.view.Surface(st)
                            engine.attachPreview(outputSurface!!, quality)
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            if (captureBridge.view === this@apply) captureBridge.register(null)
                            engine.detachPreview()
                            runCatching { outputSurface?.release() }
                            outputSurface = null
                            return true
                        }
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                    setOnTouchListener { v, event ->
                        if (event.action == MotionEvent.ACTION_UP && v.width > 0 && v.height > 0) {
                            vm.tapFocus(event.x / v.width, event.y / v.height)
                            v.performClick()
                        }
                        true
                    }
                }
            },
            update = { view ->
                captureBridge.register(view)
                val grade = PreviewGrade(effect.saturation, effect.contrast, effect.warmth, effect.blur)
                if (grade == PREVIEW_ORIGINAL) {
                    view.setRenderEffect(null)
                } else {
                    val cm = ColorMatrix()
                    cm.setSaturation(grade.saturation)
                    val c = grade.contrast
                    val w = grade.warmth
                    cm.postConcat(ColorMatrix(floatArrayOf(
                        c * (1f + w), 0f, 0f, 0f, 0f,
                        0f, c, 0f, 0f, 0f,
                        0f, 0f, c * (1f - w), 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )))
                    val colorEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
                    view.setRenderEffect(if (grade.blur) {
                        RenderEffect.createBlurEffect(6f, 6f, colorEffect, android.graphics.Shader.TileMode.CLAMP)
                    } else colorEffect)
                }
            },
            modifier = if (previewFit == PreviewFit.FIT) {
                Modifier.fillMaxWidth().aspectRatio(quality.width.toFloat() / quality.height.toFloat())
            } else {
                Modifier.fillMaxSize()
            },
        )
        if (!cameraEnabled) {
            CameraOffOverlay()
        }
    }
}

@Composable
private fun CameraOffOverlay() {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(NorthbeamTokens.Colors.BgMidnight), contentAlignment = Alignment.Center) {
        val logo = runCatching {
            context.packageManager.getApplicationIcon(context.packageName)
        }.getOrNull()
        if (logo != null) {
            val bitmap = runCatching {
                val d = logo
                val b = android.graphics.Bitmap.createBitmap(
                    d.intrinsicWidth.coerceAtLeast(96), d.intrinsicHeight.coerceAtLeast(96),
                    android.graphics.Bitmap.Config.ARGB_8888,
                )
                android.graphics.Canvas(b).let { c -> d.setBounds(0, 0, c.width, c.height); d.draw(c) }
                b
            }.getOrNull()
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = "Camera off", modifier = Modifier.size(96.dp))
            }
        }
    }
}
