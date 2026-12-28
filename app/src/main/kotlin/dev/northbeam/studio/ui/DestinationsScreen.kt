package dev.northbeam.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import dev.northbeam.studio.AppContainer
import dev.northbeam.studio.StudioViewModel

@Composable
fun DestinationsScreen(vm: StudioViewModel, container: AppContainer) {
    val destinations by vm.destinations.collectAsState()
    val setup by vm.streamSetup.collectAsState()
    var label by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        SectionCard(
            title = "Manual RTMP / RTMPS",
            subtitle = "Works completely offline; stream keys are encrypted in Android Keystore and never logged.",
        ) {
            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Server URL (rtmp:// or rtmps://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = key, onValueChange = { key = it },
                label = { Text("Stream key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) {
                Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val result = vm.addDestination(label, url, key)
                    if (result.isSuccess) {
                        label = ""; url = ""; key = ""; error = null
                    } else {
                        error = result.exceptionOrNull()?.message
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save destination") }
        }

        SectionCard(title = "Saved destinations", badge = "${destinations.size}") {
            if (destinations.isEmpty()) {
                Text("No destinations yet.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            destinations.forEach { dest ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(dest.label)
                        Text(dest.rtmpUrl, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Key stored: ${container.secrets.get(dest.credentialId.orEmpty()) != null}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary)
                    }
                    Checkbox(
                        checked = dest.id in setup.selectedDestinationIds,
                        onCheckedChange = { vm.selectDestination(dest.id) },
                    )
                    TextButton(onClick = { vm.toggleDestination(dest.id) }) {
                        Text(if (dest.enabled) "On" else "Off")
                    }
                    TextButton(onClick = { vm.deleteDestination(dest.id) }) { Text("Delete") }
                }
            }
        }

        SectionCard(
            title = "YouTube",
            badge = "MILESTONE 5",
            subtitle = "Official Google Sign-In with our own OAuth client will be added in M5. " +
                "Manual RTMP keys remain available without any Google account.",
        ) {
            Text("Not configured in this build.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
