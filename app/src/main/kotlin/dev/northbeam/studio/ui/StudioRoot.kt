package dev.northbeam.studio.ui

import android.app.Application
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
        factory = ViewModelProvider.Factory { StudioViewModel(app) },
    )
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val settings by vm.settings.collectAsState()

    NorthbeamTheme(darkTheme = settings.darkTheme) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Scaffold(
            contentWindowInsets = WindowInsets.systemBars,
            bottomBar = {
                NavigationBar {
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
                composable("studio") { StudioScreen(vm, container) }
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
