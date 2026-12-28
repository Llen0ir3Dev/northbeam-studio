package dev.northbeam.studio.ui

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import androidx.core.content.ContextCompat

@Composable
fun DiagnosticsScreen() {
    val context = LocalContext.current
    val report = remember { probeDevice(context) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        SectionCard(title = "Device", subtitle = "Runtime hardware capability probe") {
            report.lines().forEach {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
        SectionCard(title = "About Northbeam Studio") {
            Text("Independent community live-studio reconstruction, version 0.1.0-m1.",
                style = MaterialTheme.typography.bodySmall)
            Text("No PRISM code, binaries, assets or servers are included.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

private fun probeDevice(context: Context): String {
    val lines = mutableListOf<String>()
    lines += "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MODEL} / ${Build.HARDWARE}"
    val cam = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    val cameraIds = runCatching { cam?.cameraIdList?.toList() }.getOrNull()
    lines += "Camera2 IDs: ${cameraIds?.joinToString() ?: "unavailable"}"
    cameraIds?.forEach { id ->
        val chars = runCatching { cam?.getCameraCharacteristics(id) }.getOrNull()
        val facing = chars?.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING)
        val levels = chars?.get(android.hardware.camera2.CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        lines += "  $id: facing=$facing level=$levels"
    }
    val codecs = runCatching {
        MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { !it.isEncoder }
            .filter { it.supportedTypes.any { type -> type == "video/avc" || type == "audio/mp4a-latm" } }
    }.getOrNull()
    val encoders = runCatching {
        MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { it.isEncoder }
            .filter { it.supportedTypes.any { type -> type == "video/avc" || type == "audio/mp4a-latm" } }
    }.getOrNull()
    lines += "AVC/AAC encoders: ${encoders?.size ?: "unavailable"}"
    encoders?.forEach { info: MediaCodecInfo ->
        val hw = info.isHardwareAccelerated
        val types = info.supportedTypes.filter { it == "video/avc" || it == "audio/mp4a-latm" }
        lines += "  ${info.name} (hw=$hw, ${types.joinToString()})"
    }
    lines += "Permissions: CAMERA=${ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED}, " +
        "RECORD_AUDIO=${ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED}"
    return lines.joinToString("\n")
}
