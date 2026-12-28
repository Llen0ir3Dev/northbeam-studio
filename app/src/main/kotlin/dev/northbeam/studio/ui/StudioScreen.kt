package dev.northbeam.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import dev.northbeam.chat.ChatStatus
import dev.northbeam.model.StreamState
import dev.northbeam.studio.AppContainer
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTokens

@Composable
fun StudioScreen(
    vm: StudioViewModel,
    container: AppContainer,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onRequestPermissions: () -> Unit,
) {
    val setup by vm.streamSetup.collectAsState()
    val destinations by vm.destinations.collectAsState()
    val settings by vm.settings.collectAsState()
    val stats by vm.stats.collectAsState()
    val cameraState by vm.cameraState.collectAsState()
    val chatStatus by container.chat.status.collectAsState(ChatStatus.DISABLED)
    var recordLocal by remember { mutableStateOf(false) }
    var startError by remember { mutableStateOf<String?>(null) }
    val selectedCount = destinations.count { it.enabled && it.id in setup.selectedDestinationIds }
    val isLive = stats.state in setOf(StreamState.LIVE, StreamState.CONNECTING, StreamState.RECONNECTING)
    val canStart = hasCameraPermission && hasMicPermission && (selectedCount > 0 || recordLocal)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    "Northbeam Studio",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Community Edition · hardware encode · local-first",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stats.state.name,
                style = MaterialTheme.typography.labelLarge,
                color = if (isLive) NorthbeamTokens.Colors.LiveAmber else NorthbeamTokens.Colors.AccentLime,
            )
        }

        StudioPreview(
            vm = vm,
            settings = settings,
            quality = setup.quality,
            stats = stats,
            cameraState = cameraState,
            hasCameraPermission = hasCameraPermission,
            onRequestPermissions = onRequestPermissions,
        )

        Button(
            onClick = {
                startError = null
                vm.startBroadcast(recordLocal).onFailure { startError = it.message }
            },
            enabled = !isLive && canStart,
            modifier = Modifier.fillMaxWidth(),
            shape = NorthbeamTokens.ButtonShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = NorthbeamTokens.Colors.AccentLime,
                contentColor = NorthbeamTokens.Colors.OnAccent,
                disabledContainerColor = NorthbeamTokens.Colors.ButtonDisabled,
                disabledContentColor = NorthbeamTokens.Colors.TextDisabledOnAccent,
            ),
        ) {
            Text(if (isLive) "ON AIR" else if (recordLocal && selectedCount == 0) "RECORD LOCAL" else "GO LIVE")
        }
        if (isLive) {
            Button(
                onClick = { vm.stopBroadcast() },
                modifier = Modifier.fillMaxWidth(),
                shape = NorthbeamTokens.ButtonShape,
            ) {
                Text("END BROADCAST")
            }
        }
        if (startError != null) {
            Text(startError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        SectionCard(title = "Broadcast details", badge = "Local only") {
            OutlinedTextField(
                value = setup.title,
                onValueChange = vm::updateTitle,
                label = { Text("Stream title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = setup.description,
                onValueChange = vm::updateDescription,
                label = { Text("Description (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            ToggleRow(
                label = "Record locally (MP4)",
                description = "Save an MP4 alongside the live encode using the same hardware pass",
                checked = recordLocal,
                onCheckedChange = { recordLocal = it },
            )
        }

        SectionCard(
            title = "Destinations",
            subtitle = if (destinations.isEmpty()) "No destinations configured. Add a manual RTMP/RTMPS key in the Destinations tab."
                       else "$selectedCount selected for next broadcast",
        ) {
            if (destinations.isNotEmpty()) {
                destinations.take(4).forEach { dest ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dest.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (dest.id in setup.selectedDestinationIds) "Selected" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }

        SectionCard(title = "Live chat", badge = "DISABLED PLACEHOLDER") {
            Text(
                "Chat identity, authentication and platform chat APIs are intentionally not implemented. " +
                    "This isolated placeholder does not connect to any service (state: $chatStatus).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (settings.showHealthHud) {
            SectionCard(title = "Stream health", subtitle = "Hardware encoder and RTMP publisher telemetry") {
                Text(
                    "State: ${stats.state}   |   FPS: ${stats.fps.toInt()}   |   Video: ${stats.videoBitrateKbps} kbps   |   " +
                        "Audio: ${stats.audioBitrateKbps} kbps   |   Reconnects: ${stats.reconnects}   |   " +
                        "Dropped: ${stats.droppedFrames}   |   Thermal: ${stats.thermalStatus}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
