package dev.northbeam.studio

import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.northbeam.studio.ui.StudioRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.decorView.post { hideSystemBars() }
        syncEngineRotation()
        val container = (application as NorthbeamApplication).container
        setContent {
            StudioRoot(container)
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        syncEngineRotation()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        syncEngineRotation()
        hideSystemBars()
    }

    /** Immersive fullscreen: content draws behind cutout and all system bars are hidden. */
    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /**
     * Pass the Activity's display rotation (Surface.ROTATION_*) to the engine, which
     * holds an Application Context whose getDisplay() is unsupported on Android 17.
     */
    private fun syncEngineRotation() {
        @Suppress("DEPRECATION")
        val rotation = display?.rotation ?: Surface.ROTATION_0
        (application as NorthbeamApplication).container.engine.setDisplayRotation(rotation)
    }
}
