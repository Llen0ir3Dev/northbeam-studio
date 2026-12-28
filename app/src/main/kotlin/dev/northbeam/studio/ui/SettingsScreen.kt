package dev.northbeam.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import dev.northbeam.model.PreviewFit
import dev.northbeam.studio.StudioViewModel

@Composable
fun SettingsScreen(vm: StudioViewModel) {
    val settings by vm.settings.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        SectionCard(title = "Appearance & preview") {
            ToggleRow("Dark theme", checked = settings.darkTheme) { value ->
                vm.updateSettings { it.copy(darkTheme = value) }
            }
            Text("Preview fit", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm)) {
                PreviewFit.entries.forEach { fit ->
                    FilterChip(
                        selected = settings.previewFit == fit,
                        onClick = { vm.updateSettings { it.copy(previewFit = fit) } },
                        label = { Text(fit.name) },
                    )
                }
            }
            ToggleRow("Auto-rotate preview", checked = settings.autoRotate) { value ->
                vm.updateSettings { it.copy(autoRotate = value) }
            }
            ToggleRow("Haptic feedback", checked = settings.hapticsEnabled) { value ->
                vm.updateSettings { it.copy(hapticsEnabled = value) }
            }
        }

        SectionCard(title = "Broadcast defaults") {
            Text("Default resolution", style = MaterialTheme.typography.bodyMedium)
            val profiles = listOf(
                Triple(1280, 720, 30),
                Triple(960, 540, 30),
                Triple(640, 360, 30),
                Triple(1920, 1080, 30),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm)) {
                profiles.forEach { (w, h, fps) ->
                    FilterChip(
                        selected = settings.defaultQuality.width == w && settings.defaultQuality.height == h,
                        onClick = {
                            vm.updateSettings { s ->
                                s.copy(defaultQuality = s.defaultQuality.copy(width = w, height = h, fps = fps))
                            }
                        },
                        label = { Text("${h}p${fps}") },
                    )
                }
            }
            ToggleRow("Show health HUD", checked = settings.showHealthHud) { value ->
                vm.updateSettings { it.copy(showHealthHud = value) }
            }
            ToggleRow("Thermal auto-degrade (M3)", checked = settings.thermalAutoDegrade) { value ->
                vm.updateSettings { it.copy(thermalAutoDegrade = value) }
            }
            ToggleRow("Allow experimental 60 fps (M3)", checked = settings.allowExperimental60Fps) { value ->
                vm.updateSettings { it.copy(allowExperimental60Fps = value) }
            }
            ToggleRow("Auto-save stream title", checked = settings.autoSaveTitle) { value ->
                vm.updateSettings { it.copy(autoSaveTitle = value) }
            }
        }

        SectionCard(
            title = "Privacy",
            subtitle = "No ads, no analytics, no mandatory account, no cloud sync. All configuration stays on this device.",
        ) {
            Text("Community Edition · no subscriptions or paywalls", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
