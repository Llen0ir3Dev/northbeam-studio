package dev.northbeam.studio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.northbeam.camera2.FlashMode
import dev.northbeam.model.PreviewFit
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTokens

/**
 * Top-anchored More menu (⋮ in the top-left of the reference live screen):
 * camera/device controls plus navigation to studio configuration screens.
 */
@Composable
fun MoreMenuPanel(
    vm: StudioViewModel,
    hasMicPermission: Boolean,
    onMyStudio: () -> Unit,
    onSecondary: (String) -> Unit,
    onClose: () -> Unit,
) {
    val settings by vm.settings.collectAsState()
    val flash by vm.flashMode.collectAsState(FlashMode.OFF)
    val mirror by vm.mirror.collectAsState(false)
    val micMuted by vm.micMuted.collectAsState(false)
    val cameraEnabled by vm.cameraEnabled.collectAsState(true)
    val maxZoom by vm.maxZoom.collectAsState(1f)

    Column(
        Modifier.fillMaxWidth().height(460.dp)
            .background(NorthbeamTokens.Colors.SurfacePanel, RoundedCornerShape(bottomEnd = 12.dp))
            .verticalScroll(rememberScrollState())
            .padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.D4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("More", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close More menu", tint = Color.White)
            }
        }
        MenuSwitch("Flash on/off", if (flash != FlashMode.OFF) "AUTO" else "OFF", flash != FlashMode.OFF) {
            vm.setFlashMode(if (flash == FlashMode.OFF) FlashMode.AUTO else FlashMode.OFF)
        }
        MenuSwitch("Mic on/off", if (micMuted) "MUTED" else "ON", !micMuted && hasMicPermission) {
            vm.setMicMuted(!micMuted)
        }
        MenuSwitch("Camera on/off", if (cameraEnabled) "ON" else "OFF", cameraEnabled) {
            vm.setCameraEnabled(!cameraEnabled)
        }
        MenuSwitch(
            "View screen full/fit",
            if (settings.previewFit == PreviewFit.FILL) "FULL" else "FIT",
            settings.previewFit == PreviewFit.FILL,
        ) {
            vm.updateSettings {
                it.copy(previewFit = if (it.previewFit == PreviewFit.FIT) PreviewFit.FILL else PreviewFit.FIT)
            }
        }
        MenuSwitch("Flip front-facing camera", "SWITCH", false) { vm.switchCamera() }
        MenuSwitch("Flip preview (mirror)", if (mirror) "ON" else "OFF", mirror) { vm.setMirror(!mirror) }
        MenuSwitch(
            "Use live status indicator",
            if (settings.showHealthHud) "ON" else "OFF",
            settings.showHealthHud,
        ) { vm.updateSettings { it.copy(showHealthHud = !it.showHealthHud) } }
        MenuSwitch(
            "Save video after streaming",
            if (settings.defaultRecording.autoSaveAfterStream) "ON" else "OFF",
            settings.defaultRecording.autoSaveAfterStream,
        ) {
            vm.updateSettings { s ->
                s.copy(defaultRecording = s.defaultRecording.copy(
                    autoSaveAfterStream = !s.defaultRecording.autoSaveAfterStream,
                ))
            }
        }
        Text(
            "Focus mode: auto (tap preview to focus; max digital zoom ${String.format("%.1f", maxZoom)}x). " +
                "Camera Pro exposure/ISO controls are not implemented.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            modifier = Modifier.padding(vertical = NorthbeamTokens.Spacing.Sm),
        )
        Spacer(Modifier.height(NorthbeamTokens.Spacing.D4))
        Text("STUDIO", style = MaterialTheme.typography.labelSmall, color = NorthbeamTokens.Colors.AccentLime)
        listOf(
            "My Studio" to onMyStudio,
            "Scenes" to { onSecondary("scenes") },
            "Sources" to { onSecondary("sources") },
            "Destinations" to { onSecondary("destinations") },
            "Settings" to { onSecondary("settings") },
            "Device diagnostics" to { onSecondary("device") },
        ).forEach { (label, action) ->
            Row(
                Modifier.fillMaxWidth().clickable { action() }.padding(vertical = NorthbeamTokens.Spacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("›", color = NorthbeamTokens.Colors.TextSecondary)
            }
        }
        Text(
            "CONNECT / VTuber / PC CONNECT / chat widgets are excluded from the Community Edition.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            modifier = Modifier.padding(top = NorthbeamTokens.Spacing.Sm),
        )
    }
}

@Composable
private fun MenuSwitch(label: String, state: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }
            .padding(vertical = NorthbeamTokens.Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(NorthbeamTokens.Spacing.Sm))
        Text(
            state,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (checked) NorthbeamTokens.Colors.AccentLime else NorthbeamTokens.Colors.TextSecondary,
        )
    }
}
