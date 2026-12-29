package dev.northbeam.studio.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.northbeam.studio.AppContainer
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTheme
import dev.northbeam.studio.ui.theme.NorthbeamTokens

private enum class StudioMode(val label: String) {
    CONNECT("CONNECT"),
    LIVE("LIVE"),
    VIDEO("VIDEO"),
    PHOTO("PHOTO"),
}

/**
 * Reference shell for PRISM Live Studio 5.5.2:
 * - 4 bottom shooting modes: CONNECT · LIVE · VIDEO · PHOTO
 * - 3 horizontal pager pages under LIVE: Video only mode | Live streaming screen | My Studio
 * - ⋮ More menu anchored top-left on every capture page.
 */
@Composable
fun StudioRoot(container: AppContainer) {
    val app = LocalContext.current.applicationContext as Application
    val vm: StudioViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                return StudioViewModel(app) as T
            }
        },
    )
    val settings by vm.settings.collectAsState()
    val setup by vm.streamSetup.collectAsState()
    val cameraEnabled by vm.cameraEnabled.collectAsState()

    var cameraGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(app, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        cameraGranted = results[Manifest.permission.CAMERA] == true || cameraGranted
        micGranted = results[Manifest.permission.RECORD_AUDIO] == true || micGranted
    }
    val requestStudioPermissions = {
        val needed = buildList {
            if (!cameraGranted) add(Manifest.permission.CAMERA)
            if (!micGranted) add(Manifest.permission.RECORD_AUDIO)
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) permissionsLauncher.launch(needed.toTypedArray())
    }

    var mode by remember { mutableStateOf(StudioMode.LIVE) }
    var secondaryRoute by remember { mutableStateOf<String?>(null) }
    var moreOpen by remember { mutableStateOf(false) }
    var effect by remember { mutableStateOf(PreviewEffectState()) }
    val captureBridge = remember { PreviewCaptureBridge() }
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    var targetPage by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(targetPage) {
        targetPage?.let { page ->
            pagerState.animateScrollToPage(page)
            targetPage = null
        }
    }
    LaunchedEffect(mode) {
        if (mode != StudioMode.LIVE) moreOpen = false
    }

    NorthbeamTheme(darkTheme = settings.darkTheme) {
        Surface(Modifier.fillMaxSize(), color = NorthbeamTokens.Colors.BgMidnight) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().weight(1f)) {
                    if (mode != StudioMode.CONNECT && cameraGranted) {
                        StudioPreviewLayer(
                            vm = vm,
                            quality = setup.quality,
                            effect = effect,
                            previewFit = settings.previewFit,
                            cameraEnabled = cameraEnabled,
                            captureBridge = captureBridge,
                        )
                    }
                    when (mode) {
                        StudioMode.CONNECT -> ConnectNotImplementedPanel(onUseLive = { mode = StudioMode.LIVE })
                        StudioMode.LIVE -> HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            when (page) {
                                0 -> VideoOnlyPage(vm = vm, onMore = { moreOpen = true })
                                1 -> LiveStreamingPage(
                                    vm = vm,
                                    container = container,
                                    hasCameraPermission = cameraGranted,
                                    hasMicPermission = micGranted,
                                    onRequestPermissions = requestStudioPermissions,
                                    onMore = { moreOpen = true },
                                    onSecondary = { secondaryRoute = it },
                                    effect = effect,
                                    onEffect = { effect = it },
                                )
                                2 -> MyStudioPage(
                                    vm = vm,
                                    onMore = { moreOpen = true },
                                    onSecondary = { secondaryRoute = it },
                                )
                            }
                        }
                        StudioMode.VIDEO -> VideoCapturePage(
                            vm = vm,
                            hasCameraPermission = cameraGranted,
                            hasMicPermission = micGranted,
                            onRequestPermissions = requestStudioPermissions,
                            onMore = { moreOpen = true },
                            effect = effect,
                            onEffect = { effect = it },
                        )
                        StudioMode.PHOTO -> PhotoCapturePage(
                            vm = vm,
                            hasCameraPermission = cameraGranted,
                            onRequestPermissions = requestStudioPermissions,
                            onMore = { moreOpen = true },
                            effect = effect,
                            onEffect = { effect = it },
                            captureBridge = captureBridge,
                        )
                    }
                    if (moreOpen) {
                        Box(
                            Modifier.fillMaxSize().background(Color(0x99020107))
                                .clickable { moreOpen = false },
                        )
                        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                            MoreMenuPanel(
                                vm = vm,
                                hasMicPermission = micGranted,
                                onMyStudio = {
                                    moreOpen = false
                                    if (mode != StudioMode.LIVE) mode = StudioMode.LIVE
                                    targetPage = 2
                                },
                                onSecondary = { route ->
                                    moreOpen = false
                                    secondaryRoute = route
                                },
                                onClose = { moreOpen = false },
                            )
                        }
                    }
                    if (secondaryRoute != null) {
                        SecondaryScreen(
                            route = secondaryRoute!!,
                            vm = vm,
                            container = container,
                            onBack = { secondaryRoute = null },
                        )
                    }
                }
                StudioModeBar(
                    mode = mode,
                    onSelect = { selected ->
                        secondaryRoute = null
                        moreOpen = false
                        mode = selected
                        if (selected == StudioMode.LIVE) targetPage = 1
                    },
                )
            }
        }
    }
}

@Composable
private fun StudioModeBar(mode: StudioMode, onSelect: (StudioMode) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.SurfaceBottomMenu)
            .padding(horizontal = NorthbeamTokens.Spacing.D4, vertical = NorthbeamTokens.Spacing.D4),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudioMode.entries.forEach { item ->
            val selected = item == mode
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).clickable { onSelect(item) }
                    .background(
                        if (selected) NorthbeamTokens.Colors.HeaderSlate else Color.Transparent,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(vertical = NorthbeamTokens.Spacing.Sm),
            ) {
                Text(
                    item.label,
                    color = if (selected) NorthbeamTokens.Colors.AccentLime else NorthbeamTokens.Colors.TextSecondary,
                    fontSize = if (selected) 14.sp else 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun ConnectNotImplementedPanel(onUseLive: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(NorthbeamTokens.Colors.BgMidnight)
            .padding(NorthbeamTokens.Spacing.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NorthbeamTokens.Spacing.Md),
    ) {
        Spacer(Modifier.weight(1f))
        Text(
            "CONNECT",
            style = androidx.compose.material3.MaterialTheme.typography.displaySmall,
            color = NorthbeamTokens.Colors.TextPrimary,
        )
        Text(
            "CONNECT mode (PRISM Lens / remote control connection) is not implemented in Northbeam Studio Community Edition.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = NorthbeamTokens.Colors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        androidx.compose.material3.Button(
            onClick = onUseLive,
            shape = NorthbeamTokens.ButtonShape,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = NorthbeamTokens.Colors.AccentLime,
                contentColor = NorthbeamTokens.Colors.OnAccent,
            ),
        ) { Text("Continue in LIVE", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun SecondaryScreen(
    route: String,
    vm: StudioViewModel,
    container: AppContainer,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(NorthbeamTokens.Colors.BgDeepCharcoal)) {
        Row(
            Modifier.fillMaxWidth().background(NorthbeamTokens.Colors.BgMidnight)
                .padding(horizontal = NorthbeamTokens.Spacing.D4, vertical = NorthbeamTokens.Spacing.D4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to studio", tint = Color.White)
            }
            Text(
                route.replaceFirstChar { it.uppercase() },
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.padding(start = NorthbeamTokens.Spacing.Sm),
            )
        }
        Box(Modifier.fillMaxSize().weight(1f)) {
            when (route) {
                "scenes" -> ScenesScreen(vm)
                "sources" -> SourcesScreen(vm)
                "destinations" -> DestinationsScreen(vm, container)
                "settings" -> SettingsScreen(vm)
                "device" -> DiagnosticsScreen()
            }
        }
    }
}
