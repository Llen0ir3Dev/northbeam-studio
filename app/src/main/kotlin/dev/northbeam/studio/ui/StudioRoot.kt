package dev.northbeam.studio.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.northbeam.studio.AppContainer
import dev.northbeam.studio.StudioViewModel
import dev.northbeam.studio.ui.theme.NorthbeamTheme
import dev.northbeam.studio.ui.theme.NorthbeamTokens

data class TabSpec(val route: String, val label: String, val icon: ImageVector)

val STUDIO_TABS = listOf(
    TabSpec("studio", "Studio", Icons.Default.Dashboard),
    TabSpec("scenes", "Scenes", Icons.Default.VideoLibrary),
    TabSpec("sources", "Sources", Icons.Default.Layers),
    TabSpec("destinations", "Destinations", Icons.Default.Router),
    TabSpec("settings", "Settings", Icons.Default.Settings),
    TabSpec("device", "Device", Icons.Default.Info),
)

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
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val settings by vm.settings.collectAsState()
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

    NorthbeamTheme(darkTheme = settings.darkTheme) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Scaffold(
            contentWindowInsets = WindowInsets.systemBars,
            bottomBar = {
                NavigationBar(
                    containerColor = NorthbeamTokens.Colors.SurfaceBottomMenu,
                    contentColor = NorthbeamTokens.Colors.TextPrimary,
                ) {
                    STUDIO_TABS.forEach { tab ->
                        val selected = backStackEntry?.destination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NorthbeamTokens.Colors.AccentLime,
                                selectedTextColor = NorthbeamTokens.Colors.AccentLime,
                                indicatorColor = NorthbeamTokens.Colors.HeaderSlate,
                                unselectedIconColor = NorthbeamTokens.Colors.TextSecondary,
                                unselectedTextColor = NorthbeamTokens.Colors.TextSecondary,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = "studio",
                modifier = Modifier.padding(innerPadding),
            ) {
                composable("studio") {
                    StudioScreen(
                        vm = vm,
                        container = container,
                        hasCameraPermission = cameraGranted,
                        hasMicPermission = micGranted,
                        onRequestPermissions = requestStudioPermissions,
                    )
                }
                composable("scenes") { ScenesScreen(vm) }
                composable("sources") { SourcesScreen(vm) }
                composable("destinations") { DestinationsScreen(vm, container) }
                composable("settings") { SettingsScreen(vm) }
                composable("device") { DiagnosticsScreen() }
            }
        }
    }
    }
}
