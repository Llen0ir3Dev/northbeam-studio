package dev.northbeam.studio.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import androidx.compose.ui.viewinterop.AndroidView
import dev.northbeam.camera2.CameraInfo
import dev.northbeam.camera2.CameraPreviewView
import dev.northbeam.camera2.CameraState
import dev.northbeam.camera2.FlashMode
import kotlin.math.roundToInt

@Composable
fun CameraPreviewTab(
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(CameraState.CLOSED) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<CameraInfo?>(null) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var torch by remember { mutableStateOf(false) }
    var mirror by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(FlashMode.OFF) }
    val previewView = remember { CameraPreviewView(context) }

    DisposableEffect(hasCameraPermission, previewView) {
        previewView.onStateChanged = { s, msg ->
            state = s
            error = msg
        }
        previewView.onCameraInfo = { cameraInfo, z ->
            info = cameraInfo
            maxZoom = z.coerceAtLeast(1f)
            zoom = 1f
        }
        if (hasCameraPermission) previewView.refresh()
        onDispose {
            previewView.onStateChanged = null
            previewView.onCameraInfo = null
            previewView.release()
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm2)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(NorthbeamTokens.Spacing.Lg))
                .background(NorthbeamTokens.Colors.BgMidnight),
            contentAlignment = Alignment.Center,
        ) {
            if (hasCameraPermission) {
                AndroidView(
                    factory = { previewView.apply {
                        setOnTouchListener { v, event ->
                            if (event.action == android.view.MotionEvent.ACTION_UP && v.width > 0 && v.height > 0) {
                                tapFocus(event.x / v.width, event.y / v.height)
                                v.performClick()
                            }
                            true
                        }
                    } },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm)) {
                    Text("Camera permission required", style = MaterialTheme.typography.titleMedium, color = NorthbeamTokens.Colors.TextSecondary)
                    Button(onClick = onRequestCameraPermission) { Text("Grant camera access") }
                }
            }
            if (state == CameraState.ERROR && error != null) {
                Text(
                    error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(NorthbeamTokens.Spacing.Md).background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(NorthbeamTokens.Spacing.D6)),
                )
            }
        }

        if (hasCameraPermission) {
            SectionCard(
                title = "Camera controls",
                badge = state.name,
                subtitle = info?.let { "${it.facingLabel} · ${it.hardwareLevelLabel} · sensor ${it.sensorOrientation}° · 720p30=${it.supports720p30}" }
                    ?: "Tap the preview to focus/expose",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { previewView.switchCamera() }, enabled = state == CameraState.ACTIVE) { Text("Flip") }
                    FilterChip(selected = torch, onClick = { torch = !torch; previewView.setTorch(torch) }, label = { Text("Torch") })
                    FilterChip(selected = mirror, onClick = { mirror = !mirror; previewView.setMirror(mirror) }, label = { Text("Mirror") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm)) {
                    FlashMode.entries.forEach { mode ->
                        FilterChip(selected = flash == mode, onClick = {
                            flash = mode
                            previewView.setFlashMode(mode)
                        }, label = { Text(mode.name) })
                    }
                }
                if (maxZoom > 1.01f) {
                    Text("Zoom: ${zoom.roundToInt()}x / ${maxZoom.roundToInt()}x", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = zoom,
                        valueRange = 1f..maxZoom,
                        steps = 0,
                        onValueChange = { zoom = it; previewView.setZoom(it) },
                    )
                }
            }
        }
    }
}
