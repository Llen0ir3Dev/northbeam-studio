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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import dev.northbeam.studio.StudioViewModel

@Composable
fun SourcesScreen(vm: StudioViewModel) {
    val scenes by vm.scenes.collectAsState()
    val scene = scenes.firstOrNull()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        SectionCard(
            title = "Sources & layers",
            subtitle = "Layer persistence and quick text editing. Full Media, Text and layer " +
                "order controls are available in My Studio (third LIVE pager page).",
            badge = scene?.name ?: "No scene",
        ) {
            scene?.layers?.forEach { layer ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(layer.name)
                        Text(layer.javaClass.simpleName, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.deleteLayer(scene.id, layer.id) }, enabled = scene.layers.size > 1) { Text("Remove") }
                }
            }
            Button(onClick = { scene?.let { vm.addTextLayer(it.id, "Text Here") } }, modifier = Modifier.fillMaxWidth()) {
                Text("Add text layer (preview)")
            }
        }
    }
}
