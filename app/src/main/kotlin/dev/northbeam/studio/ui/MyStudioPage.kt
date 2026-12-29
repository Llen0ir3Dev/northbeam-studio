package dev.northbeam.studio.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import dev.northbeam.model.Layer
import dev.northbeam.model.Transform
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTokens

private enum class StudioTab { MEDIA, PLAYLIST, TEXT, WIDGET }

private val TEXT_TEMPLATES = listOf(
    "TITLE" to "LIVE NOW",
    "SCREEN SAVER" to "STARTING SOON",
    "CLOCK/TIMER" to "00:00:00",
    "SOCIAL" to "@yourchannel",
    "CAPTION" to "Welcome to the stream",
    "STICKER" to "LIVE",
)

private val TEXT_COLORS: List<Int> = listOf(
    -1, 0xFFEFFC35.toInt(), 0xFFFF273B.toInt(), 0xFF34D3E8.toInt(), 0xFFFFB300.toInt(), 0xFF000000.toInt(),
)

/**
 * PRISM My Studio (third horizontal page): Media · Playlist · Text · Widget
 * sources registered into the active scene and composited into the shared FBO.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyStudioPage(
    vm: StudioViewModel,
    onMore: () -> Unit,
    onSecondary: (String) -> Unit,
) {
    val context = LocalContext.current
    val scene by vm.activeScene.collectAsState()
    var tab by remember { mutableStateOf(StudioTab.MEDIA) }
    var editMode by remember { mutableStateOf(false) }
    var editingLayer by remember { mutableStateOf<Layer.Text?>(null) }
    var template by remember { mutableStateOf("TITLE") }
    var message by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                val name = runCatching {
                    context.contentResolver.getDisplayName(uri) ?: "Image"
                }.getOrDefault("Image")
                vm.addImageLayer(scene.id, uri, name)
            }
            message = "${uris.size} image layer(s) added to ${scene.name}"
        }
    }

    Column(Modifier.fillMaxSize().background(NorthbeamTokens.Colors.SurfacePanel)) {
        Row(
            Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.BgDeepCharcoal)
                .padding(horizontal = NorthbeamTokens.Spacing.D4, vertical = NorthbeamTokens.Spacing.D8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "More menu", tint = Color.White)
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                StudioTab.entries.forEach { t ->
                    val label = when (t) {
                        StudioTab.MEDIA -> "Media"
                        StudioTab.PLAYLIST -> "Playlist"
                        StudioTab.TEXT -> "Text"
                        StudioTab.WIDGET -> "Widget"
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (tab == t) NorthbeamTokens.Colors.AccentLime else NorthbeamTokens.Colors.TextSecondary,
                        fontWeight = if (tab == t) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clickable { tab = t; editMode = false }
                            .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
                    )
                }
            }
            IconButton(onClick = { editMode = !editMode }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Edit source order",
                    tint = if (editMode) NorthbeamTokens.Colors.AccentLime else Color.White,
                )
            }
        }

        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(NorthbeamTokens.Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
        ) {
            Text(
                "My Studio · ${scene.name}",
                style = MaterialTheme.typography.bodySmall,
                color = NorthbeamTokens.Colors.TextSecondary,
            )
            if (message != null) {
                Text(message!!, style = MaterialTheme.typography.bodySmall, color = NorthbeamTokens.Colors.AccentLime)
            }
            if (editMode) {
                EditLayersPanel(vm, scene)
            } else {
                when (tab) {
                    StudioTab.MEDIA -> MediaTab(
                        vm = vm,
                        scene = scene,
                        onPickImages = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onEditText = { editingLayer = it },
                    )
                    StudioTab.PLAYLIST -> NotImplementedPanel(
                        title = "Playlist",
                        items = listOf("Video playlist", "Music playlist"),
                        detail = "Playlist sequencing and media playback compositing are not implemented in this build.",
                    )
                    StudioTab.TEXT -> TextTab(
                        template = template,
                        onTemplate = { template = it },
                        scene = scene,
                        onAdd = { vm.addTextLayer(scene.id, it, template) },
                        onEdit = { editingLayer = it },
                        onDelete = { vm.deleteLayer(scene.id, it) },
                    )
                    StudioTab.WIDGET -> NotImplementedPanel(
                        title = "Widget",
                        items = listOf("PRISM Chat Widget", "RTMP Video Source", "Web"),
                        detail = "Chat widgets, incoming RTMP sources and web overlays are excluded or not implemented.",
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.SurfaceBottomMenu)
                .padding(horizontal = NorthbeamTokens.Spacing.Lg, vertical = NorthbeamTokens.Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Swipe right to return to Live streaming",
                style = MaterialTheme.typography.labelSmall,
                color = NorthbeamTokens.Colors.TextSecondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Scenes ›",
                style = MaterialTheme.typography.labelSmall,
                color = NorthbeamTokens.Colors.AccentLime,
                modifier = Modifier.clickable { onSecondary("scenes") },
            )
        }
    }

    if (editingLayer != null) {
        TextLayerEditorSheet(
            layer = editingLayer!!,
            onUpdate = { updated -> vm.updateLayer(scene.id, updated.id) { updated } },
            onDelete = { vm.deleteLayer(scene.id, editingLayer!!.id); editingLayer = null },
            onDismiss = { editingLayer = null },
        )
    }
}

@Composable
private fun MediaTab(
    vm: StudioViewModel,
    scene: dev.northbeam.model.Scene,
    onPickImages: () -> Unit,
    onEditText: (Layer.Text) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md)) {
        SourceActionRow(
            icon = Icons.Default.Image,
            title = "Video and photo",
            subtitle = "Add local images as composited overlays (up to 5 layers per scene)",
            onClick = onPickImages,
        )
        SourceActionRow(
            icon = Icons.Default.MusicNote,
            title = "Music",
            subtitle = "NOT IMPLEMENTED — local audio playback / mixing is not wired into the encoder",
            onClick = null,
        )
        HorizontalDivider(color = NorthbeamTokens.Colors.BorderSubtle)
        Text("Registered sources (${scene.layers.size})", style = MaterialTheme.typography.labelLarge)
        if (scene.layers.none { it is Layer.Image || it is Layer.Text }) {
            Text(
                "No overlays yet. Add an image from your device or a text source from the Text tab.",
                style = MaterialTheme.typography.bodySmall,
                color = NorthbeamTokens.Colors.TextSecondary,
            )
        }
        scene.layers.filter { it is Layer.Image || it is Layer.Text }.forEach { layer ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = NorthbeamTokens.Spacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (layer is Layer.Image) {
                    LayerThumbnail(layer.uri, layer.name)
                } else {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                            .background(NorthbeamTokens.Colors.SurfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.TextFields, contentDescription = null, tint = Color.White)
                    }
                }
                Spacer(Modifier.width(NorthbeamTokens.Spacing.Md))
                Column(Modifier.weight(1f)) {
                    Text(layer.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        when (layer) {
                            is Layer.Text -> layer.content.take(40)
                            is Layer.Image -> "Image overlay"
                            else -> ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NorthbeamTokens.Colors.TextSecondary,
                    )
                }
                if (layer is Layer.Text) {
                    IconButton(onClick = { onEditText(layer) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit text", tint = NorthbeamTokens.Colors.AccentLime)
                    }
                }
                Switch(
                    checked = layer.transform.visible,
                    onCheckedChange = { visible -> vm.updateLayer(scene.id, layer.id) { it.withTransform(it.transform.copy(visible = visible)) } },
                )
                IconButton(onClick = { vm.deleteLayer(scene.id, layer.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete layer", tint = NorthbeamTokens.Colors.Error)
                }
            }
        }
    }
}

@Composable
private fun TextTab(
    template: String,
    onTemplate: (String) -> Unit,
    scene: dev.northbeam.model.Scene,
    onAdd: (String) -> Unit,
    onEdit: (Layer.Text) -> Unit,
    onDelete: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md)) {
        Text("Text categories", style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.D6),
        ) {
            TEXT_TEMPLATES.forEach { (name, preset) ->
                QuickChip(label = name, active = name == template, onClick = {
                    onTemplate(name)
                    draft = preset
                })
            }
        }
        Text(
            "Animated motion templates (fade/slide/ticker/auto-hide) are not implemented; " +
                "static text overlays are rendered directly into the broadcast FBO.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
        )
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("Text overlay content") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Button(
            onClick = { onAdd(draft.ifBlank { TEXT_TEMPLATES.first { it.first == template }.second }); draft = "" },
            modifier = Modifier.fillMaxWidth(),
            shape = NorthbeamTokens.ButtonShape,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = NorthbeamTokens.Colors.AccentLime,
                contentColor = NorthbeamTokens.Colors.OnAccent,
            ),
        ) { Text("Add $template text", fontWeight = FontWeight.Bold) }

        HorizontalDivider(color = NorthbeamTokens.Colors.BorderSubtle)
        Text("Text layers in ${scene.name}", style = MaterialTheme.typography.labelLarge)
        scene.layers.filterIsInstance<Layer.Text>().forEach { layer ->
            Row(
                Modifier.fillMaxWidth().clickable { onEdit(layer) }
                    .padding(vertical = NorthbeamTokens.Spacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(layer.content, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${layer.template} · fontSize ${layer.fontSizeSp.toInt()} · outline ${layer.outlineWidth.toInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NorthbeamTokens.Colors.TextSecondary,
                    )
                }
                IconButton(onClick = { onDelete(layer.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete text", tint = NorthbeamTokens.Colors.Error)
                }
            }
        }
    }
}

@Composable
private fun NotImplementedPanel(title: String, items: List<String>, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        items.forEach { item ->
            SourceActionRow(
                icon = if (title == "Playlist") Icons.Default.PlaylistPlay else Icons.Default.Web,
                title = item,
                subtitle = "NOT IMPLEMENTED",
                onClick = null,
            )
        }
        Text(detail, style = MaterialTheme.typography.bodySmall, color = NorthbeamTokens.Colors.TextSecondary)
    }
}

@Composable
private fun SourceActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth()
            .background(NorthbeamTokens.Colors.SurfaceElevated, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(NorthbeamTokens.Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (onClick != null) NorthbeamTokens.Colors.AccentLime else NorthbeamTokens.Colors.TextDisabled,
        )
        Spacer(Modifier.width(NorthbeamTokens.Spacing.Md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NorthbeamTokens.Colors.TextSecondary)
        }
        if (onClick == null) {
            Text("N/I", style = MaterialTheme.typography.labelSmall, color = NorthbeamTokens.Colors.TextDisabled)
        }
    }
}

@Composable
private fun EditLayersPanel(vm: StudioViewModel, scene: dev.northbeam.model.Scene) {
    Column(verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm)) {
        Text("Edit layers · ${scene.name}", style = MaterialTheme.typography.titleMedium)
        Text(
            "Layer order determines FBO draw order; visibility and deletion apply to both preview and stream.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
        )
        scene.layers.forEachIndexed { index, layer ->
            Row(
                Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.SurfaceElevated, RoundedCornerShape(6.dp))
                    .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(layer.name, style = MaterialTheme.typography.bodyMedium)
                    Text(layer.javaClass.simpleName, style = MaterialTheme.typography.labelSmall,
                        color = NorthbeamTokens.Colors.TextSecondary)
                }
                IconButton(
                    onClick = {
                        vm.updateLayer(scene.id, layer.id) { it.withTransform(it.transform.copy(x = (it.transform.x - 0.05f).coerceIn(0f, 1f))) }
                    },
                    enabled = index > 0,
                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move left", tint = Color.White) }
                IconButton(
                    onClick = {
                        vm.updateLayer(scene.id, layer.id) { it.withTransform(it.transform.copy(x = (it.transform.x + 0.05f).coerceIn(0f, 1f))) }
                    },
                    enabled = index < scene.layers.lastIndex,
                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move right", tint = Color.White) }
                Switch(
                    checked = layer.transform.visible,
                    onCheckedChange = { visible -> vm.updateLayer(scene.id, layer.id) { it.withTransform(it.transform.copy(visible = visible)) } },
                )
                IconButton(onClick = { vm.deleteLayer(scene.id, layer.id) }, enabled = scene.layers.size > 1) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = NorthbeamTokens.Colors.Error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextLayerEditorSheet(
    layer: Layer.Text,
    onUpdate: (Layer.Text) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NorthbeamTokens.Colors.SurfacePanel,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(NorthbeamTokens.Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
        ) {
            Text("Edit text overlay", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = layer.content,
                onValueChange = { onUpdate(layer.copy(content = it)) },
                label = { Text("Text") },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Color", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm)) {
                TEXT_COLORS.forEach { argb ->
                    Box(
                        Modifier.size(36.dp).background(Color(argb), RoundedCornerShape(6.dp))
                            .borderIf(argb == layer.colorArgb, 2.dp, NorthbeamTokens.Colors.AccentLime)
                            .clickable { onUpdate(layer.copy(colorArgb = argb)) },
                    )
                }
            }
            Text("Font size: ${layer.fontSizeSp.toInt()}sp", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = layer.fontSizeSp,
                valueRange = 12f..96f,
                onValueChange = { onUpdate(layer.copy(fontSizeSp = it)) },
            )
            Text("Outline: ${layer.outlineWidth.toInt()}px", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = layer.outlineWidth,
                valueRange = 0f..12f,
                onValueChange = { onUpdate(layer.copy(outlineWidth = it)) },
            )
            Text("Position X: ${(layer.transform.x * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = layer.transform.x,
                valueRange = 0f..1f,
                onValueChange = { onUpdate(layer.copy(transform = layer.transform.copy(x = it))) },
            )
            Text("Position Y: ${(layer.transform.y * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = layer.transform.y,
                valueRange = 0f..1f,
                onValueChange = { onUpdate(layer.copy(transform = layer.transform.copy(y = it))) },
            )
            ToggleRow(
                label = "Visible",
                checked = layer.transform.visible,
                onCheckedChange = { onUpdate(layer.copy(transform = layer.transform.copy(visible = it))) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm)) {
                Button(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Done") }
                Button(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = NorthbeamTokens.Colors.LiveAmber,
                    ),
                ) { Text("Delete") }
            }
        }
    }
}

private fun Modifier.borderIf(active: Boolean, width: androidx.compose.ui.unit.Dp, color: Color): Modifier =
    if (active) this.border(width, color, RoundedCornerShape(6.dp)) else this

@Composable
private fun LayerThumbnail(uri: String, contentDescription: String) {
    val context = LocalContext.current
    val bitmap = remember(uri) {
        runCatching {
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeStream(input, null, opts)?.asImageBitmap()
            }
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                .background(NorthbeamTokens.Colors.SurfaceElevated),
        )
    } else {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                .background(NorthbeamTokens.Colors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Image, contentDescription = contentDescription, tint = Color.White)
        }
    }
}

private fun Layer.withTransform(transform: Transform): Layer = when (this) {
    is Layer.Camera -> copy(transform = transform)
    is Layer.Screen -> copy(transform = transform)
    is Layer.Image -> copy(transform = transform)
    is Layer.Text -> copy(transform = transform)
    is Layer.Color -> copy(transform = transform)
}

private fun android.content.ContentResolver.getDisplayName(uri: Uri): String? {
    val projection = arrayOf(android.provider.MediaStore.Images.Media.DISPLAY_NAME)
    return query(uri, projection, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(android.provider.MediaStore.Images.Media.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}
