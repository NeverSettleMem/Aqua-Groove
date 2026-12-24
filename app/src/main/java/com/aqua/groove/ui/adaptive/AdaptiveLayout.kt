package com.aqua.groove.ui.adaptive

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Four hardware-aware form factor states.
 * All 4 states share the unified floating bottom dock with centered circular player hub
 * (stretched horizontally in landscape), while preserving landscape cutout avoidance,
 * responsive grid column counts, and adaptive Now Playing layouts.
 */
enum class AdaptiveLayoutMode {
    PHONE_PORTRAIT,
    PHONE_LANDSCAPE,
    TABLET_PORTRAIT,
    TABLET_LANDSCAPE;

    val isLandscape: Boolean
        get() = this == PHONE_LANDSCAPE || this == TABLET_LANDSCAPE

    val isTablet: Boolean
        get() = this == TABLET_PORTRAIT || this == TABLET_LANDSCAPE
}

@Immutable
data class AdaptiveLayoutSpec(
    val mode: AdaptiveLayoutMode,
    val windowWidthDp: Dp,
    val windowHeightDp: Dp
) {
    val playlistGridColumns: Int
        get() = when (mode) {
            AdaptiveLayoutMode.PHONE_PORTRAIT -> 2
            AdaptiveLayoutMode.TABLET_PORTRAIT -> 3
            AdaptiveLayoutMode.PHONE_LANDSCAPE -> 4
            AdaptiveLayoutMode.TABLET_LANDSCAPE -> if (windowWidthDp >= 1000.dp) 5 else 4
        }

    val quickTileColumns: Int
        get() = when (mode) {
            AdaptiveLayoutMode.PHONE_PORTRAIT -> 2
            AdaptiveLayoutMode.PHONE_LANDSCAPE -> 3
            AdaptiveLayoutMode.TABLET_PORTRAIT -> 3
            AdaptiveLayoutMode.TABLET_LANDSCAPE -> 4
        }

    val horizontalContentPadding: Dp
        get() = when (mode) {
            AdaptiveLayoutMode.PHONE_PORTRAIT -> 18.dp
            AdaptiveLayoutMode.PHONE_LANDSCAPE -> 20.dp
            AdaptiveLayoutMode.TABLET_PORTRAIT -> 24.dp
            AdaptiveLayoutMode.TABLET_LANDSCAPE -> 28.dp
        }
}

val LocalAdaptiveLayout = staticCompositionLocalOf {
    AdaptiveLayoutSpec(
        mode = AdaptiveLayoutMode.PHONE_PORTRAIT,
        windowWidthDp = 390.dp,
        windowHeightDp = 844.dp
    )
}

fun resolveAdaptiveLayoutSpec(
    windowWidthDp: Dp,
    windowHeightDp: Dp,
    smallestScreenWidthDp: Int,
    orientation: Int
): AdaptiveLayoutSpec {
    val isTablet = smallestScreenWidthDp >= 600
    val isLandscape = windowWidthDp > windowHeightDp ||
        (windowWidthDp == windowHeightDp && orientation == Configuration.ORIENTATION_LANDSCAPE)

    val mode = when {
        isTablet && isLandscape -> AdaptiveLayoutMode.TABLET_LANDSCAPE
        isTablet && !isLandscape -> AdaptiveLayoutMode.TABLET_PORTRAIT
        !isTablet && isLandscape -> AdaptiveLayoutMode.PHONE_LANDSCAPE
        else -> AdaptiveLayoutMode.PHONE_PORTRAIT
    }
    return AdaptiveLayoutSpec(
        mode = mode,
        windowWidthDp = windowWidthDp,
        windowHeightDp = windowHeightDp
    )
}

@Composable
fun ProvideAdaptiveLayout(
    windowWidthDp: Dp,
    windowHeightDp: Dp,
    content: @Composable () -> Unit
) {
    val config = LocalConfiguration.current
    val spec = remember(
        windowWidthDp,
        windowHeightDp,
        config.smallestScreenWidthDp,
        config.orientation
    ) {
        resolveAdaptiveLayoutSpec(
            windowWidthDp = windowWidthDp,
            windowHeightDp = windowHeightDp,
            smallestScreenWidthDp = config.smallestScreenWidthDp,
            orientation = config.orientation
        )
    }
    CompositionLocalProvider(LocalAdaptiveLayout provides spec, content = content)
}
