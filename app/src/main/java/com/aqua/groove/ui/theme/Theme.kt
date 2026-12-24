package com.aqua.groove.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowInsetsControllerCompat
import com.aqua.groove.domain.model.AquaAccentTheme
import com.aqua.groove.domain.model.DarkModeOption

/**
 * Generates an authentic Material Design 3 tonal color scheme from any Aqua theme seed color,
 * guaranteeing crisp contrast across light and dark surfaces.
 */
private fun tonalColor(seedArgb: Int, saturationFactor: Float, lightness: Float, maxSat: Float = 0.85f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seedArgb, hsl)
    hsl[1] = (hsl[1] * saturationFactor).coerceIn(0.05f, maxSat)
    hsl[2] = lightness.coerceIn(0.04f, 0.99f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun lightSchemeFor(accent: AquaAccentTheme): ColorScheme {
    val seed = Color(accent.seedColorHex).toArgb()
    val isNeutralGray = accent == AquaAccentTheme.TWILIGHT_GRAY
    val primary = if (isNeutralGray) Color(0xFF4F5864) else tonalColor(seed, 0.92f, 0.36f, 0.78f)
    val primaryContainer = if (isNeutralGray) Color(0xFFE1E5EC) else tonalColor(seed, 0.78f, 0.90f, 0.72f)
    val onPrimaryContainer = if (isNeutralGray) Color(0xFF1A2028) else tonalColor(seed, 0.85f, 0.16f, 0.75f)
    val secondary = tonalColor(seed, 0.32f, 0.42f, 0.30f)
    val secondaryContainer = tonalColor(seed, 0.38f, 0.91f, 0.36f)
    val onSecondaryContainer = tonalColor(seed, 0.40f, 0.17f, 0.35f)
    val surfaceTintLight = tonalColor(seed, 0.22f, 0.975f, 0.18f)

    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tonalColor(seed, 0.50f, 0.45f, 0.45f),
        tertiaryContainer = tonalColor(seed, 0.45f, 0.92f, 0.42f),
        background = surfaceTintLight,
        onBackground = Color(0xFF171B20),
        surface = surfaceTintLight,
        onSurface = Color(0xFF171B20),
        surfaceVariant = tonalColor(seed, 0.22f, 0.92f, 0.20f),
        onSurfaceVariant = Color(0xFF56606C),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = tonalColor(seed, 0.20f, 0.955f, 0.18f),
        surfaceContainer = tonalColor(seed, 0.22f, 0.935f, 0.20f),
        surfaceContainerHigh = tonalColor(seed, 0.24f, 0.91f, 0.22f),
        surfaceContainerHighest = tonalColor(seed, 0.25f, 0.885f, 0.24f),
        outline = Color(0xFF76808C),
        outlineVariant = tonalColor(seed, 0.18f, 0.84f, 0.16f)
    )
}

private fun darkSchemeFor(accent: AquaAccentTheme): ColorScheme {
    val seed = Color(accent.seedColorHex).toArgb()
    val isNeutralGray = accent == AquaAccentTheme.TWILIGHT_GRAY
    val primary = if (isNeutralGray) Color(0xFFB8C2CE) else tonalColor(seed, 0.85f, 0.72f, 0.82f)
    val onPrimary = if (isNeutralGray) Color(0xFF1C222B) else tonalColor(seed, 0.85f, 0.14f, 0.75f)
    val primaryContainer = if (isNeutralGray) Color(0xFF333B46) else tonalColor(seed, 0.65f, 0.24f, 0.58f)
    val onPrimaryContainer = if (isNeutralGray) Color(0xFFE7ECF2) else tonalColor(seed, 0.78f, 0.90f, 0.75f)

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = tonalColor(seed, 0.30f, 0.76f, 0.28f),
        secondaryContainer = tonalColor(seed, 0.30f, 0.22f, 0.26f),
        onSecondaryContainer = tonalColor(seed, 0.35f, 0.88f, 0.32f),
        background = Color(0xFF0E1318),
        onBackground = Color(0xFFE7ECF2),
        surface = Color(0xFF0E1318),
        onSurface = Color(0xFFE7ECF2),
        surfaceVariant = Color(0xFF1F2730),
        onSurfaceVariant = Color(0xFF9AA7B5),
        surfaceContainerLowest = Color(0xFF0A0E12),
        surfaceContainerLow = Color(0xFF141A21),
        surfaceContainer = Color(0xFF19212A),
        surfaceContainerHigh = Color(0xFF202A34),
        surfaceContainerHighest = Color(0xFF283340),
        outline = Color(0xFF6B7886),
        outlineVariant = Color(0xFF313D49)
    )
}

private val AquaTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 9.5.sp,
        lineHeight = 13.sp
    )
)

@Composable
fun isAppDarkTheme(darkModeOption: DarkModeOption): Boolean = when (darkModeOption) {
    DarkModeOption.SYSTEM -> isSystemInDarkTheme()
    DarkModeOption.LIGHT -> false
    DarkModeOption.DARK -> true
}

/**
 * Synchronizes Android status-bar and navigation-bar icon tint ONLY when [useDarkIcons]
 * actually changes (using LaunchedEffect instead of SideEffect to prevent WindowManager IPC
 * relayout storms and touch drops on OEM ROMs).
 */
@Composable
fun SyncSystemBarIcons(useDarkIcons: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, useDarkIcons) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            WindowInsetsControllerCompat(window, view).apply {
                isAppearanceLightStatusBars = useDarkIcons
                isAppearanceLightNavigationBars = useDarkIcons
            }
        }
    }
}

@Composable
fun AquaGrooveTheme(
    accentTheme: AquaAccentTheme = AquaAccentTheme.AQUA_BLUE,
    darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = isAppDarkTheme(darkModeOption)
    val context = LocalContext.current
    val colorScheme = remember(accentTheme, isDark, useDynamicColor) {
        when {
            useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            isDark -> darkSchemeFor(accentTheme)
            else -> lightSchemeFor(accentTheme)
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AquaTypography,
        content = content
    )
}
