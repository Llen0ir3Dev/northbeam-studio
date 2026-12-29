package dev.northbeam.studio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.northbeam.camera2.CameraState
import dev.northbeam.camera2.FlashMode
import dev.northbeam.chat.ChatStatus
import dev.northbeam.model.PreviewFit
import dev.northbeam.model.StreamState
import dev.northbeam.model.StreamStats
import dev.northbeam.studio.AppContainer
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTokens
import kotlinx.coroutines.delay
import java.io.File

private enum class LiveSheet { NONE, EFFECTS, BEAUTY, CHAT, EDIT_INFO, SHARE, END_LIVE, MEDIA_LIST }

private fun isActiveBroadcast(stats: StreamStats): Boolean =
    stats.state in setOf(StreamState.LIVE, StreamState.CONNECTING, StreamState.RECONNECTING)

/**
 * Page 2 of the 3-page reference pager: full control set over the shared preview.
 * Top: More, camera lens, live duration + red badge, END button, quick-setting strip.
 * Bottom: Ready/Go Live CTA and effects · beauty · chat · edit information · share dock.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveStreamingPage(
    vm: StudioViewModel,
    container: AppContainer,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onMore: () -> Unit,
    onSecondary: (String) -> Unit,
    effect: PreviewEffectState,
    onEffect: (PreviewEffectState) -> Unit,
) {
    val setup by vm.streamSetup.collectAsState()
    val destinations by vm.destinations.collectAsState()
    val settings by vm.settings.collectAsState()
    val stats by vm.stats.collectAsState()
    val cameraState by vm.cameraState.collectAsState()
    val chatStatus by container.chat.status.collectAsState(ChatStatus.DISABLED)
    val mirror by vm.mirror.collectAsState(false)
    val torch by vm.torch.collectAsState(false)
    val flash by vm.flashMode.collectAsState(FlashMode.OFF)
    val micMuted by vm.micMuted.collectAsState(false)
    val cameraEnabled by vm.cameraEnabled.collectAsState(true)
    val maxZoom by vm.maxZoom.collectAsState(1f)

    var sheet by remember { mutableStateOf(LiveSheet.NONE) }
    var quickSettingsOpen by remember { mutableStateOf(true) }
    var startError by remember { mutableStateOf<String?>(null) }
    var recordLocal by remember { mutableStateOf(false) }
    var badgeAtLeft by remember { mutableStateOf(false) }

    val isLive = isActiveBroadcast(stats)
    val selectedCount = destinations.count { it.enabled && it.id in setup.selectedDestinationIds }
    val canStart = hasCameraPermission && hasMicPermission && (selectedCount > 0 || recordLocal)

    LaunchedEffect(badgeAtLeft) {
        if (badgeAtLeft) {
            delay(3000)
            badgeAtLeft = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (!hasCameraPermission) {
            PermissionPrompt(onRequestPermissions, Modifier.align(Alignment.Center))
        }

        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.Scrim)
                    .padding(horizontal = NorthbeamTokens.Spacing.D4, vertical = NorthbeamTokens.Spacing.D4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.D2),
            ) {
                IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More menu", tint = Color.White)
                }
                IconButton(onClick = { vm.switchCamera() }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Select camera lens", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                if (isLive) {
                    Text(
                        formatDuration(stats.elapsedMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(end = NorthbeamTokens.Spacing.Sm),
                    )
                    IconButton(
                        onClick = { sheet = LiveSheet.END_LIVE },
                        modifier = Modifier.size(40.dp).background(NorthbeamTokens.Colors.LiveAmber, RoundedCornerShape(8.dp)),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "End live streaming", tint = Color.White)
                    }
                }
            }

            if (isLive) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = NorthbeamTokens.Spacing.Sm),
                    horizontalAlignment = if (badgeAtLeft) Alignment.Start else Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.D2),
                ) {
                    Text(formatDuration(stats.elapsedMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
                    ) {
                        Row(
                            Modifier.background(NorthbeamTokens.Colors.LiveAmber, RoundedCornerShape(4.dp))
                                .clickable { badgeAtLeft = !badgeAtLeft }
                                .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.D4),
                        ) {
                            Text(
                                if (stats.state == StreamState.LIVE) "LIVE" else stats.state.name,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        AnimatedVisibility(visible = badgeAtLeft) {
                            Text(
                                "Views / likes: unavailable without a platform chat API",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(4.dp))
                                    .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
                            )
                        }
                    }
                }
            }

            QuickSettingStrip(
                open = quickSettingsOpen,
                onToggleOpen = { quickSettingsOpen = it },
                flash = flash,
                onFlash = { vm.setFlashMode(if (flash == FlashMode.OFF) FlashMode.AUTO else FlashMode.OFF) },
                torch = torch,
                onTorch = { vm.setTorch(!torch) },
                micMuted = micMuted,
                onMic = { vm.setMicMuted(!micMuted) },
                cameraEnabled = cameraEnabled,
                onCamera = { vm.setCameraEnabled(!cameraEnabled) },
                previewFit = settings.previewFit,
                onFit = {
                    vm.updateSettings {
                        it.copy(previewFit = if (it.previewFit == PreviewFit.FIT) PreviewFit.FILL else PreviewFit.FIT)
                    }
                },
                mirror = mirror,
                onMirror = { vm.setMirror(!mirror) },
                onFocus = { vm.tapFocus(0.5f, 0.5f) },
                qualityLabel = setup.quality.label,
                onQuality = { sheet = LiveSheet.EDIT_INFO },
                showStats = settings.showHealthHud,
                onStats = { vm.updateSettings { it.copy(showHealthHud = !it.showHealthHud) } },
                maxZoom = maxZoom,
                onMore = onMore,
            )
        }

        if (settings.showHealthHud && (isLive || stats.lastError != null)) {
            Text(
                "FPS ${stats.fps.toInt()} · ${stats.videoBitrateKbps} kbps · ${stats.activeDestinations} dest" +
                    if (stats.lastError != null) " · ${stats.lastError}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(top = 132.dp, end = NorthbeamTokens.Spacing.Sm)
                    .background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(4.dp))
                    .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
            )
        }
        if (cameraState == CameraState.ERROR) {
            Text(
                "Camera error: ${stats.lastError ?: "unknown"}",
                color = NorthbeamTokens.Colors.Error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.Center)
                    .background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(4.dp))
                    .padding(NorthbeamTokens.Spacing.Sm),
            )
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (startError != null) {
                Text(
                    startError!!,
                    color = NorthbeamTokens.Colors.Error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.Scrim)
                        .padding(horizontal = NorthbeamTokens.Spacing.Lg, vertical = NorthbeamTokens.Spacing.D4),
                )
            }
            if (!isLive) {
                Button(
                    onClick = { sheet = LiveSheet.EDIT_INFO },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = NorthbeamTokens.Spacing.Lg, vertical = NorthbeamTokens.Spacing.Sm),
                    shape = NorthbeamTokens.ButtonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NorthbeamTokens.Colors.AccentLime,
                        contentColor = NorthbeamTokens.Colors.OnAccent,
                    ),
                ) {
                    Text("Ready  ·  Go Live", fontWeight = FontWeight.Bold)
                }
            }
            Row(
                Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.SurfaceBottomMenu)
                    .padding(vertical = NorthbeamTokens.Spacing.D4),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockIcon(Icons.Default.AutoAwesome, "Camera effects") { sheet = LiveSheet.EFFECTS }
                DockIcon(Icons.Default.Face, "Beauty") { sheet = LiveSheet.BEAUTY }
                DockIcon(Icons.AutoMirrored.Filled.Chat, "Chat") { sheet = LiveSheet.CHAT }
                DockIcon(Icons.Default.Edit, "Edit information") { sheet = LiveSheet.EDIT_INFO }
                DockIcon(Icons.Default.Share, "Share") { sheet = LiveSheet.SHARE }
            }
        }
    }

    if (sheet != LiveSheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { sheet = LiveSheet.NONE; startError = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = NorthbeamTokens.Colors.SurfacePanel,
        ) {
            when (sheet) {
                LiveSheet.EFFECTS -> EffectsSheet(effect = effect, onEffect = onEffect, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.BEAUTY -> BeautySheet(onColor = { sheet = LiveSheet.EFFECTS }, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.CHAT -> ChatDisabledSheet(chatStatus, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.EDIT_INFO -> GoLivePrepSheet(
                    vm = vm,
                    destinations = destinations,
                    selectedCount = selectedCount,
                    recordLocal = recordLocal,
                    onRecordLocal = { recordLocal = it },
                    canStart = canStart,
                    isLive = isLive,
                    error = startError,
                    onStart = {
                        startError = null
                        vm.startBroadcast(recordLocal).onFailure { startError = it.message }
                        if (startError == null) sheet = LiveSheet.NONE
                    },
                    onStop = { vm.stopBroadcast(); sheet = LiveSheet.NONE },
                    onDestinations = { sheet = LiveSheet.NONE; onSecondary("destinations") },
                    onDismiss = { sheet = LiveSheet.NONE },
                )
                LiveSheet.SHARE -> ShareSheet(
                    title = setup.title.ifBlank { "Northbeam Studio live" },
                    destinationCount = selectedCount,
                    onDismiss = { sheet = LiveSheet.NONE },
                )
                LiveSheet.END_LIVE -> EndLiveSheet(
                    onCancel = { sheet = LiveSheet.NONE },
                    onEnd = { vm.stopBroadcast(); sheet = LiveSheet.NONE },
                )
                LiveSheet.MEDIA_LIST -> LocalMediaSheet(vm, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.NONE -> Unit
            }
        }
    }
}

@Composable
private fun QuickSettingStrip(
    open: Boolean,
    onToggleOpen: (Boolean) -> Unit,
    flash: FlashMode,
    onFlash: () -> Unit,
    torch: Boolean,
    onTorch: () -> Unit,
    micMuted: Boolean,
    onMic: () -> Unit,
    cameraEnabled: Boolean,
    onCamera: () -> Unit,
    previewFit: PreviewFit,
    onFit: () -> Unit,
    mirror: Boolean,
    onMirror: () -> Unit,
    onFocus: () -> Unit,
    qualityLabel: String,
    onQuality: () -> Unit,
    showStats: Boolean,
    onStats: () -> Unit,
    maxZoom: Float,
    onMore: () -> Unit,
) {
    if (!open) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = NorthbeamTokens.Spacing.Sm),
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                "Settings ›",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.clickable { onToggleOpen(true) }
                    .background(NorthbeamTokens.Colors.HeaderSlate, RoundedCornerShape(6.dp))
                    .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
            )
        }
        return
    }
    Column(Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.HeaderSlate)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = NorthbeamTokens.Spacing.D8, vertical = NorthbeamTokens.Spacing.D4),
            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.D6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickChip(label = "Flash", active = flash != FlashMode.OFF, onClick = onFlash)
            QuickChip(label = "Torch", active = torch, onClick = onTorch)
            QuickChip(label = if (micMuted) "Mic off" else "Mic", active = !micMuted, onClick = onMic)
            QuickChip(label = if (cameraEnabled) "Camera" else "Cam off", active = cameraEnabled, onClick = onCamera)
            QuickChip(label = if (previewFit == PreviewFit.FIT) "Fit" else "Full", active = true, onClick = onFit)
            QuickChip(label = "Mirror", active = mirror, onClick = onMirror)
            QuickChip(label = "AF", active = true, onClick = onFocus)
            QuickChip(label = qualityLabel, active = true, onClick = onQuality)
            QuickChip(label = "Stats", active = showStats, onClick = onStats)
            if (maxZoom > 1.01f) QuickChip(label = "Zoom", active = true, onClick = onMore)
            QuickChip(label = "Hide", active = false, onClick = { onToggleOpen(false) })
        }
    }
}

/** Page 1 of the reference pager: no control sections, only the composited live video. */
@Composable
fun VideoOnlyPage(vm: StudioViewModel, onMore: () -> Unit) {
    val stats by vm.stats.collectAsState()
    val isLive = isActiveBroadcast(stats)
    Box(Modifier.fillMaxSize()) {
        IconButton(
            onClick = onMore,
            modifier = Modifier.align(Alignment.TopStart).padding(NorthbeamTokens.Spacing.D4).size(40.dp),
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = "More menu", tint = Color.White)
        }
        if (isLive) {
            Text(
                "LIVE  ·  ${formatDuration(stats.elapsedMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = NorthbeamTokens.Spacing.D8)
                    .background(NorthbeamTokens.Colors.LiveAmber, RoundedCornerShape(4.dp))
                    .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
            )
        } else {
            Text(
                "Video only mode  ·  swipe left for controls, right for My Studio",
                style = MaterialTheme.typography.labelSmall,
                color = NorthbeamTokens.Colors.TextSecondary,
                modifier = Modifier.align(Alignment.BottomCenter).padding(NorthbeamTokens.Spacing.Lg)
                    .background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(6.dp))
                    .padding(horizontal = NorthbeamTokens.Spacing.Md, vertical = NorthbeamTokens.Spacing.Sm),
            )
        }
    }
}

/** VIDEO bottom mode: local-only MP4 capture from the hardware encode pass. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoCapturePage(
    vm: StudioViewModel,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onMore: () -> Unit,
    effect: PreviewEffectState,
    onEffect: (PreviewEffectState) -> Unit,
) {
    val stats by vm.stats.collectAsState()
    val isRecording = isActiveBroadcast(stats)
    var sheet by remember { mutableStateOf(LiveSheet.NONE) }
    var error by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        if (!hasCameraPermission || !hasMicPermission) PermissionPrompt(onRequestPermissions, Modifier.align(Alignment.Center))
        ModeTopBar(
            title = "VIDEO",
            onMore = onMore,
            status = if (isRecording) "REC ${formatDuration(stats.elapsedMs)}" else null,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        if (error != null) {
            Text(
                error!!,
                color = NorthbeamTokens.Colors.Error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.Center)
                    .background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(6.dp))
                    .padding(NorthbeamTokens.Spacing.Md),
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.SurfaceBottomMenu)
                    .padding(vertical = NorthbeamTokens.Spacing.Sm),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockIcon(Icons.Default.AutoAwesome, "Camera effects") { sheet = LiveSheet.EFFECTS }
                DockIcon(Icons.Default.Face, "Beauty") { sheet = LiveSheet.BEAUTY }
                Spacer(Modifier.size(64.dp))
                DockIcon(Icons.Default.Image, "Recordings") { vm.refreshLocalMedia(); sheet = LiveSheet.MEDIA_LIST }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = NorthbeamTokens.Spacing.Lg),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        error = null
                        if (isRecording) vm.stopBroadcast()
                        else if (!hasCameraPermission || !hasMicPermission) {
                            error = "Grant camera and microphone permissions before recording"
                        } else {
                            vm.startLocalRecording().onFailure { error = it.message }
                        }
                    },
                    modifier = Modifier.size(72.dp).background(
                        if (isRecording) NorthbeamTokens.Colors.LiveAmber else Color.White,
                        CircleShape,
                    ),
                ) {
                    if (isRecording) {
                        Icon(Icons.Default.Close, contentDescription = "Stop recording", tint = Color.White, modifier = Modifier.size(28.dp))
                    } else {
                        Box(Modifier.size(28.dp).background(NorthbeamTokens.Colors.LiveAmber, CircleShape))
                    }
                }
            }
        }
    }
    if (sheet != LiveSheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { sheet = LiveSheet.NONE },
            containerColor = NorthbeamTokens.Colors.SurfacePanel,
        ) {
            when (sheet) {
                LiveSheet.EFFECTS -> EffectsSheet(effect = effect, onEffect = onEffect, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.BEAUTY -> BeautySheet(onColor = { sheet = LiveSheet.EFFECTS }, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.MEDIA_LIST -> LocalMediaSheet(vm, onDismiss = { sheet = LiveSheet.NONE })
                else -> Unit
            }
        }
    }
}

/** PHOTO bottom mode: captures the composited EGL preview to Pictures/Northbeam. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCapturePage(
    vm: StudioViewModel,
    hasCameraPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onMore: () -> Unit,
    effect: PreviewEffectState,
    onEffect: (PreviewEffectState) -> Unit,
    captureBridge: PreviewCaptureBridge,
) {
    val media by vm.localMedia.collectAsState()
    val lastPhoto = media.firstOrNull { it.extension.equals("jpg", true) }
    var sheet by remember { mutableStateOf(LiveSheet.NONE) }
    var status by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        if (!hasCameraPermission) PermissionPrompt(onRequestPermissions, Modifier.align(Alignment.Center))
        ModeTopBar(title = "PHOTO", onMore = onMore, status = null, modifier = Modifier.align(Alignment.TopCenter))
        if (status != null) {
            Text(
                status!!,
                style = MaterialTheme.typography.labelSmall,
                color = NorthbeamTokens.Colors.AccentLime,
                modifier = Modifier.align(Alignment.Center)
                    .background(NorthbeamTokens.Colors.Scrim, RoundedCornerShape(6.dp))
                    .padding(NorthbeamTokens.Spacing.Md),
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.SurfaceBottomMenu)
                    .padding(vertical = NorthbeamTokens.Spacing.Sm),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockIcon(Icons.Default.AutoAwesome, "Camera effects") { sheet = LiveSheet.EFFECTS }
                DockIcon(Icons.Default.Face, "Beauty") { sheet = LiveSheet.BEAUTY }
                Spacer(Modifier.size(64.dp))
                DockIcon(Icons.Default.Image, "Photos and videos") { vm.refreshLocalMedia(); sheet = LiveSheet.MEDIA_LIST }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = NorthbeamTokens.Spacing.Lg),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (lastPhoto != null) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                            .background(NorthbeamTokens.Colors.SurfaceElevated)
                            .clickable { sheet = LiveSheet.MEDIA_LIST },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "Open saved media", tint = Color.White)
                    }
                    Spacer(Modifier.width(NorthbeamTokens.Spacing.Xl))
                }
                IconButton(
                    onClick = {
                        val bitmap = captureBridge.captureBitmap()
                        status = if (bitmap == null) {
                            "Preview surface not ready"
                        } else {
                            vm.capturePhoto(bitmap).fold(
                                onSuccess = { "Saved ${it.name}" },
                                onFailure = { "Save failed: ${it.message}" },
                            )
                        }
                    },
                    modifier = Modifier.size(72.dp).background(Color.White, CircleShape),
                ) {
                    Box(Modifier.size(60.dp).background(Color.White, CircleShape))
                }
            }
        }
    }
    if (sheet != LiveSheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { sheet = LiveSheet.NONE },
            containerColor = NorthbeamTokens.Colors.SurfacePanel,
        ) {
            when (sheet) {
                LiveSheet.EFFECTS -> EffectsSheet(effect = effect, onEffect = onEffect, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.BEAUTY -> BeautySheet(onColor = { sheet = LiveSheet.EFFECTS }, onDismiss = { sheet = LiveSheet.NONE })
                LiveSheet.MEDIA_LIST -> LocalMediaSheet(vm, onDismiss = { sheet = LiveSheet.NONE })
                else -> Unit
            }
        }
    }
}

@Composable
private fun ModeTopBar(title: String, onMore: () -> Unit, status: String?, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(NorthbeamTokens.Colors.Scrim)
            .padding(horizontal = NorthbeamTokens.Spacing.D4, vertical = NorthbeamTokens.Spacing.D4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = "More menu", tint = Color.White)
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = NorthbeamTokens.Spacing.Sm),
        )
        Spacer(Modifier.weight(1f))
        if (status != null) {
            Text(
                status,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.background(NorthbeamTokens.Colors.LiveAmber, RoundedCornerShape(4.dp))
                    .padding(horizontal = NorthbeamTokens.Spacing.Sm, vertical = NorthbeamTokens.Spacing.D4),
            )
        }
    }
}

@Composable
private fun PermissionPrompt(onRequestPermissions: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(NorthbeamTokens.Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        Text("Camera & microphone access required", style = MaterialTheme.typography.titleMedium)
        Text(
            "Studio preview and hardware encoding need CAMERA, RECORD_AUDIO and POST_NOTIFICATIONS.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRequestPermissions) { Text("Grant permissions") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EndLiveSheet(onCancel: () -> Unit, onEnd: () -> Unit) {
    var remaining by remember { mutableStateOf(3) }
    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1000)
            remaining -= 1
        }
        onEnd()
    }
    Column(Modifier.fillMaxWidth().padding(NorthbeamTokens.Spacing.Lg)) {
        Text("End Live streaming", style = MaterialTheme.typography.titleMedium)
        Text(
            "Streaming will end automatically in $remaining s, matching the reference 3-second end transition.",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            modifier = Modifier.padding(top = NorthbeamTokens.Spacing.Sm),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = NorthbeamTokens.Spacing.Md),
            horizontalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
        ) {
            Button(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = onEnd,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = NorthbeamTokens.Colors.LiveAmber),
            ) { Text("End now") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalMediaSheet(vm: StudioViewModel, onDismiss: () -> Unit) {
    val media by vm.localMedia.collectAsState()
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(NorthbeamTokens.Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Sm),
    ) {
        Text("Recordings & photos", style = MaterialTheme.typography.titleMedium)
        Text(
            "Saved locally in app-specific storage (${media.size} file(s)).",
            style = MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
        )
        if (media.isEmpty()) {
            Text("No recordings or photos yet.", style = MaterialTheme.typography.bodySmall)
        } else {
            media.forEach { file: File ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        runCatching {
                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                vm.getApplication<android.app.Application>(),
                                "${vm.getApplication<android.app.Application>().packageName}.fileprovider",
                                file,
                            )
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, if (file.extension == "mp4") "video/mp4" else "image/jpeg")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            vm.getApplication<android.app.Application>().startActivity(intent)
                        }
                        onDismiss()
                    }.padding(vertical = NorthbeamTokens.Spacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (file.extension == "mp4") Icons.Default.Videocam else Icons.Default.Image,
                        contentDescription = null,
                        tint = NorthbeamTokens.Colors.AccentLime,
                    )
                    Spacer(Modifier.width(NorthbeamTokens.Spacing.Md))
                    Column(Modifier.weight(1f)) {
                        Text(file.name, style = MaterialTheme.typography.bodyMedium)
                        Text("${file.length() / 1024} KB", style = MaterialTheme.typography.bodySmall,
                            color = NorthbeamTokens.Colors.TextSecondary)
                    }
                    Text("Open ›", style = MaterialTheme.typography.labelSmall, color = NorthbeamTokens.Colors.AccentLime)
                }
            }
        }
        Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Close") }
    }
}
