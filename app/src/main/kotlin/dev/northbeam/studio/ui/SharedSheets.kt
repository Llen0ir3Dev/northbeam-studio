package dev.northbeam.studio.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.northbeam.chat.ChatStatus
import dev.northbeam.model.Destination
import dev.northbeam.model.QualityProfile
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import java.util.Locale

val EFFECT_CATEGORIES = listOf("Color", "Blur", "Chroma Key", "Beauty", "Stickers/Masks", "Favorites", "Search")

val COLOR_EFFECTS = listOf(
    PreviewEffectState("Original", 1f, 1f, 0f, false),
    PreviewEffectState("Vivid", 1.35f, 1.12f, 0f, false),
    PreviewEffectState("Warm", 1.1f, 1.05f, 0.12f, false),
    PreviewEffectState("Cool", 1.05f, 1.05f, -0.12f, false),
    PreviewEffectState("Noir", 0f, 1.25f, 0f, false),
    PreviewEffectState("Pastel", 0.72f, 0.92f, 0.04f, false),
    PreviewEffectState("Cinema", 0.85f, 1.18f, -0.04f, false),
    PreviewEffectState("Sunset", 1.22f, 1.08f, 0.22f, false),
)

@Composable
fun QuickChip(label: String, active: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = NorthbeamTokens.Colors.AccentLime,
            selectedLabelColor = NorthbeamTokens.Colors.OnAccent,
            containerColor = NorthbeamTokens.Colors.HeaderSlate,
            labelColor = Color.White,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = active,
            borderColor = NorthbeamTokens.Colors.BorderSubtle,
            selectedBorderColor = NorthbeamTokens.Colors.AccentLime,
        ),
    )
}

@Composable
fun DockIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
fun ToggleRow(
    label: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }
            .padding(vertical = NorthbeamTokens.Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = NorthbeamTokens.Spacing.Md)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = NorthbeamTokens.Colors.TextSecondary)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun EffectsSheet(
    initialCategory: String = "Color",
    effect: PreviewEffectState,
    onEffect: (PreviewEffectState) -> Unit,
    onDismiss: () -> Unit,
) {
    var category by remember { mutableStateOf(initialCategory) }
    var expanded by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxWidth().padding(bottom = NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
    ) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = NorthbeamTokens.Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.D6),
        ) {
            EFFECT_CATEGORIES.forEach { cat ->
                QuickChip(label = cat, active = cat == category, onClick = { category = cat; expanded = true })
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = NorthbeamTokens.Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Camera effects · $category",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                    contentDescription = if (expanded) "Collapse effect list" else "Expand effect list",
                    tint = Color.White,
                )
            }
        }
        if (expanded) {
            when (category) {
                "Color" -> LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.fillMaxWidth().height(220.dp).padding(horizontal = NorthbeamTokens.Spacing.Lg),
                    horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
                ) {
                    items(COLOR_EFFECTS) { tile ->
                        val selected = tile.name == effect.name
                        Box(
                            Modifier.size(60.dp) // measured effect_item_size = 60dp
                                .clip(RoundedCornerShape(10.dp)) // effect_item_round_radius = 10dp
                                .background(
                                    if (selected) NorthbeamTokens.Colors.AccentLime else NorthbeamTokens.Colors.SurfaceElevated,
                                    RoundedCornerShape(10.dp),
                                )
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) NorthbeamTokens.Colors.AccentLime else NorthbeamTokens.Colors.BorderSubtle,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { onEffect(tile) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                tile.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) NorthbeamTokens.Colors.OnAccent else Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(4.dp),
                            )
                        }
                    }
                }
                "Blur" -> Column(Modifier.padding(horizontal = NorthbeamTokens.Spacing.Lg)) {
                    ToggleRow(
                        label = "Preview background blur",
                        description = "Applies to the local preview pass only; the encoder stream is unchanged.",
                        checked = effect.blur,
                        onCheckedChange = { onEffect(effect.copy(blur = it, name = if (it) "Blur" else "Original")) },
                    )
                }
                else -> Text(
                    when (category) {
                        "Chroma Key" -> "Chroma key compositing is not implemented in this build."
                        "Beauty" -> "AI face-mesh beauty presets are excluded; use Beauty > Color for local preview grading."
                        "Stickers/Masks" -> "Cloud sticker catalogs are excluded. Static image/text overlays are available in My Studio."
                        "Favorites" -> "No favorites saved. Select a Color effect to create a local preview grade."
                        else -> "Effect search is unavailable offline."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = NorthbeamTokens.Colors.TextSecondary,
                    modifier = Modifier.padding(horizontal = NorthbeamTokens.Spacing.Lg),
                )
            }
        }
        Text(
            "On-device preview effect only. Baked-in encoder effects are not implemented.",
            style = MaterialTheme.typography.labelSmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            modifier = Modifier.padding(horizontal = NorthbeamTokens.Spacing.Lg),
        )
    }
}

@Composable
fun BeautySheet(onColor: () -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(NorthbeamTokens.Spacing.Lg)) {
        Text("Beauty / Color", style = MaterialTheme.typography.titleMedium)
        Text(
            "Face-mesh makeup presets are not implemented in the Community Edition. " +
                "Color grading is available for the local preview.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            modifier = Modifier.padding(top = NorthbeamTokens.Spacing.Sm),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = NorthbeamTokens.Spacing.Md),
            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
        ) {
            Button(onClick = onColor, modifier = Modifier.weight(1f)) { Text("Color") }
            Button(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Close") }
        }
    }
}

@Composable
fun ChatDisabledSheet(status: ChatStatus, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(NorthbeamTokens.Spacing.Lg)) {
        Text("Chat  ·  NOT IMPLEMENTED", style = MaterialTheme.typography.titleMedium)
        Text(
            "Chat identity, authentication and viewer chat APIs are intentionally not implemented ($status). " +
                "No third-party chat service is connected.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            modifier = Modifier.padding(top = NorthbeamTokens.Spacing.Sm),
        )
        Button(onClick = onDismiss, modifier = Modifier.padding(top = NorthbeamTokens.Spacing.Md)) { Text("Close") }
    }
}

@Composable
fun ShareSheet(title: String, destinationCount: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(NorthbeamTokens.Spacing.Lg)) {
        Text("Share", style = MaterialTheme.typography.titleMedium)
        Text(
            "Share your stream title with other apps. Watch URLs depend on the destination platform " +
                "($destinationCount destination(s) selected).",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            modifier = Modifier.padding(top = NorthbeamTokens.Spacing.Sm),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = NorthbeamTokens.Spacing.Md),
            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
        ) {
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, title.ifBlank { "Northbeam Studio live" })
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "Share stream")) }
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            ) { Text("Share title") }
            Button(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Stream title", title))
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            ) { Text("Copy title") }
        }
    }
}

@Composable
fun GoLivePrepSheet(
    vm: StudioViewModel,
    destinations: List<Destination>,
    selectedCount: Int,
    recordLocal: Boolean,
    onRecordLocal: (Boolean) -> Unit,
    canStart: Boolean,
    isLive: Boolean,
    error: String? = null,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onDestinations: () -> Unit,
    onDismiss: () -> Unit,
) {
    val setup by vm.streamSetup.collectAsState()
    val qualities = listOf(
        QualityProfile(1280, 720, 30, 3000),
        QualityProfile(1280, 720, 60, 4500),
        QualityProfile(1920, 1080, 30, 6000),
        QualityProfile(1920, 1080, 60, 8000),
    )
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        Text(if (isLive) "Edit information" else "Live stream info", style = MaterialTheme.typography.titleMedium)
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
        if (!isLive) {
            Text("Quality", style = MaterialTheme.typography.labelLarge)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
            ) {
                qualities.forEach { q ->
                    QuickChip(
                        label = q.label,
                        active = q.width == setup.quality.width && q.height == setup.quality.height && q.fps == setup.quality.fps,
                        onClick = { vm.updateStreamSetup { it.copy(quality = q) } },
                    )
                }
            }
            ToggleRow(
                label = "Multistream",
                description = "$selectedCount destination(s) selected · ${destinations.size} configured",
                checked = selectedCount > 1,
                onCheckedChange = { enabled ->
                    vm.updateStreamSetup { s ->
                        s.copy(selectedDestinationIds = if (enabled) {
                            destinations.filter { it.enabled }.map { it.id }.toSet()
                        } else {
                            s.selectedDestinationIds.take(1).toSet()
                        })
                    }
                },
            )
            ToggleRow(
                label = "Record locally (MP4)",
                description = "Mux an MP4 from the same hardware encode pass",
                checked = recordLocal,
                onCheckedChange = onRecordLocal,
            )
            ToggleRow(
                label = "Made for kids",
                checked = setup.madeForKids,
                onCheckedChange = { vm.updateStreamSetup { it.copy(madeForKids = !it.madeForKids) } },
            )
        }
        Text(
            "Destinations",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clickable(onClick = onDestinations),
            color = NorthbeamTokens.Colors.AccentLime,
        )
        if (destinations.isEmpty()) {
            Text(
                "No RTMP destinations configured. Add a manual RTMP/RTMPS server, or record locally.",
                style = MaterialTheme.typography.bodySmall,
                color = NorthbeamTokens.Colors.TextSecondary,
            )
        } else {
            destinations.take(5).forEach { dest ->
                ToggleRow(
                    label = dest.label,
                    description = dest.rtmpUrl,
                    checked = dest.id in setup.selectedDestinationIds && dest.enabled,
                    onCheckedChange = { vm.selectDestination(dest.id) },
                )
            }
        }
        if (isLive) {
            Button(
                onClick = onStop,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = NorthbeamTokens.Colors.LiveAmber),
            ) { Text("Save and end live") }
        } else {
            if (error != null) {
                Text(
                    error!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = NorthbeamTokens.Colors.Error,
                )
            }
            Button(
                onClick = onStart,
                enabled = canStart,
                modifier = Modifier.fillMaxWidth(),
                shape = NorthbeamTokens.ButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NorthbeamTokens.Colors.AccentLime,
                    contentColor = NorthbeamTokens.Colors.OnAccent,
                    disabledContainerColor = NorthbeamTokens.Colors.ButtonDisabled,
                    disabledContentColor = NorthbeamTokens.Colors.TextDisabledOnAccent,
                ),
            ) { Text("Go Live", fontWeight = FontWeight.Bold) }
            if (!canStart) {
                Text(
                    "Grant camera + microphone permissions and select a destination or local recording.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NorthbeamTokens.Colors.TextSecondary,
                )
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val total = ms / 1000
    return String.format(Locale.US, "%02d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60)
}
