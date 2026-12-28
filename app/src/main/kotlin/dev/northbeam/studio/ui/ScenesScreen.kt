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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import dev.northbeam.studio.StudioViewModel

@Composable
fun ScenesScreen(vm: StudioViewModel) {
    val scenes by vm.scenes.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        SectionCard(title = "Scenes", subtitle = "Scene switching, transitions and hotkeys arrive in Milestone 4.", badge = "${scenes.size} scenes") {
            scenes.forEach { scene ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Column {
                        Text(scene.name)
                        Text("${scene.layers.size} layers", style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.deleteScene(scene.id) }, enabled = scenes.size > 1) { Text("Delete") }
                }
            }
            Button(onClick = { vm.addScene("") }, modifier = Modifier.fillMaxWidth()) { Text("Add scene") }
        }
    }
}
