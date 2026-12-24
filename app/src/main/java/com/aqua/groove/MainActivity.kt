package com.aqua.groove

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.aqua.groove.data.preferences.UserSettings
import com.aqua.groove.playback.PlaybackService
import com.aqua.groove.ui.adaptive.ProvideAdaptiveLayout
import com.aqua.groove.ui.navigation.AquaAppShell
import com.aqua.groove.ui.theme.AquaGrooveTheme

/**
 * Minimal Activity entry point hosting Edge-to-Edge Jetpack Compose root shell.
 * Handles orientation & window-size config changes smoothly in Compose without recreation flicker.
 */
class MainActivity : ComponentActivity() {

    private var openPlayerSignal = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        handleIntent(intent)

        val container = (application as AquaGrooveApp).container

        setContent {
            val settings by container.preferences.settingsFlow.collectAsState(initial = UserSettings())
            AquaGrooveTheme(
                accentTheme = settings.accentTheme,
                darkModeOption = settings.darkModeOption,
                useDynamicColor = settings.useDynamicColor
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    ProvideAdaptiveLayout(
                        windowWidthDp = maxWidth,
                        windowHeightDp = maxHeight
                    ) {
                        AquaAppShell(
                            container = container,
                            settings = settings,
                            openPlayerSignal = openPlayerSignal.value,
                            onConsumeOpenPlayerSignal = { openPlayerSignal.value = false }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(PlaybackService.EXTRA_OPEN_PLAYER, false) == true) {
            openPlayerSignal.value = true
        }
    }
}
