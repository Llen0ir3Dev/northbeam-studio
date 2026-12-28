package dev.northbeam.studio.ui

import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import dev.northbeam.camera2.CameraState
import dev.northbeam.camera2.FlashMode
import dev.northbeam.model.AppSettings
import dev.northbeam.model.QualityProfile
import dev.northbeam.model.StreamState
import dev.northbeam.model.StreamStats
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full-bleed compositor preview driven by [StudioEngine]; the TextureView surface is
 * the EGL window target for the single FBO blit (preview + MediaCodec input).
 */
@Composable
fun StudioPreview(
    vm: StudioViewModel,
    settings: AppSettings,
    quality: QualityProfile,
    stats: StreamStats,
    cameraState: CameraState,
    hasCameraPermission: Boolean,
    onRequestPermissions: () -> Unit,
) {
    val maxZoomValue by vm.maxZoom.collectAsState(1f)
    var zoom by remember { mutableFloatStateOf(1f) }
    val mirror by vm.mirror.collectAsState(false)
    val torch by vm.torch.collectAsState(false)
    val flash by vm.flashMode.collectAsState(FlashMode.OFF)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(NorthbeamTokens.Spacing.Md))
                .background(NorthbeamTokens.Colors.BgDeepCharcoal),
            contentAlignment = Alignment.Center,
        ) {
            if (hasCameraPermission) {
                val engine = vm.engine
                AndroidView(
                    factory = { context ->
                        TextureView(context).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                private var outputSurface: android.view.Surface? = null
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                    outputSurface = android.view.Surface(st)
                                    engine.attachPreview(outputSurface!!, quality)
                                }
                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit
                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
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
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
                ) {
                    Text("Camera & microphone access required", style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.Button(onClick = onRequestPermissions) {
                        Text("Grant permissions")
                    }
                }
            }

            if (stats.state == StreamState.LIVE || stats.state == StreamState.CONNECTING ||
                stats.state == StreamState.RECONNECTING
            ) {
                Row(
                    Modifier.align(Alignment.TopStart).padding(NorthbeamTokens.Spacing.Md)
                        .background(NorthbeamTokens.Colors.LiveAmber, RoundedCornerShape(NorthbeamTokens.Spacing.D4))
                        .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Xs),
                ) {
                    Text(
                        if (stats.state == StreamState.LIVE) "LIVE" else stats.state.name,
                        color = NorthbeamTokens.Colors.OnAccent,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(formatDuration(stats.elapsedMs), color = NorthbeamTokens.Colors.OnAccent, style = MaterialTheme.typography.labelSmall)
                }
            }

            if (settings.showHealthHud) {
                Text(
                    "FPS ${stats.fps.toInt()}  ·  ${stats.videoBitrateKbps} kbps  ·  ${stats.activeDestinations} dest" +
                        if (stats.lastError != null) "  ·  ${stats.lastError}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(NorthbeamTokens.Spacing.Md)
                        .background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(NorthbeamTokens.Spacing.Xs))
                        .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.Xs),
                )
            }
            if (cameraState == CameraState.ERROR) {
                Text(
                    "Camera error",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.BottomStart).padding(NorthbeamTokens.Spacing.Md)
                        .background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(NorthbeamTokens.Spacing.Xs))
                        .padding(NorthbeamTokens.Spacing.Sm),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = false, onClick = { vm.switchCamera() }, label = { Text("Flip") })
            FilterChip(selected = torch, onClick = { vm.setTorch(!torch) }, label = { Text("Torch") })
            FilterChip(selected = mirror, onClick = { vm.setMirror(!mirror) }, label = { Text("Mirror") })
            FilterChip(
                selected = flash != FlashMode.OFF,
                onClick = { vm.setFlashMode(if (flash == FlashMode.OFF) FlashMode.AUTO else FlashMode.OFF) },
                label = { Text(if (flash == FlashMode.OFF) "Flash" else "Auto") },
            )
        }
        if (maxZoomValue > 1.01f) {
            Text("Zoom ${zoom.roundToInt()}x / ${maxZoomValue.roundToInt()}x", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = zoom.coerceIn(1f, maxZoomValue),
                valueRange = 1f..maxZoomValue,
                onValueChange = { zoom = it; vm.setZoom(it) },
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val total = ms / 1000
    return String.format(Locale.US, "%02d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60)
}
