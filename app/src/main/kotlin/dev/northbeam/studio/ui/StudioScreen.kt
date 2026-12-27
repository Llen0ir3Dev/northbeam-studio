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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.northbeam.chat.ChatStatus
import dev.northbeam.studio.AppContainer
import dev.northbeam.studio.StudioViewModel

@Composable
fun StudioScreen(vm: StudioViewModel, container: AppContainer) {
    val setup by vm.streamSetup.collectAsState()
    val destinations by vm.destinations.collectAsState()
    val chatStatus by container.chat.status.collectAsState(ChatStatus.DISABLED)
    val selectedCount = destinations.count { it.enabled && it.id in setup.selectedDestinationIds }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Northbeam Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Community Edition · Milestone 1 Foundation", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF05070C)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("STUDIO PREVIEW", style = MaterialTheme.typography.titleMedium, color = Color(0xFF7C8AA5))
                Text("Camera2 + OpenGL ES 3.0 compositor · Milestone 3/4",
                    style = MaterialTheme.typography.bodySmall, color = Color(0xFF5C6A84))
            }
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
                        Text(if (dest.id in setup.selectedDestinationIds) "Selected" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary)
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

        Button(
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Text("GO LIVE  ·  available in Milestone 3")
        }

        SectionCard(title = "Stream health", subtitle = "Hardware probe and live stats arrive with M3.") {
            Text("State: IDLE   |   FPS: --   |   Bitrate: --   |   Reconnects: 0",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
