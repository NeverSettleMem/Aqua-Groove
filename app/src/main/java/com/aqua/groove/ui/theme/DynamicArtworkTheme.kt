package com.aqua.groove.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class NowPlayingColorPalette(
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val accent: Color,
    val onBackground: Color = Color.White,
    val onBackgroundMuted: Color = Color(0xB8FFFFFF)
) {
    companion object {
        val DefaultAqua = NowPlayingColorPalette(
            backgroundTop = Color(0xFF1F4B6E),
            backgroundMid = Color(0xFF173552),
            backgroundBottom = Color(0xFF102033),
            accent = Color(0xFF7AD4FF)
        )
    }
}

private val paletteMemoryCache = LruCache<String, NowPlayingColorPalette>(24)

/**
 * Extracts dominant/key colors from a 96x96 downsampled artwork bitmap on Dispatchers.Default
 * and caches the result in a 24-entry LRU cache to eliminate redundant CPU work.
 */
@Composable
fun rememberArtworkPalette(artworkUri: String?): NowPlayingColorPalette {
    val context = LocalContext.current
    var palette by remember(artworkUri) {
        mutableStateOf(
            artworkUri?.let { paletteMemoryCache.get(it) } ?: NowPlayingColorPalette.DefaultAqua
        )
    }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            palette = NowPlayingColorPalette.DefaultAqua
            return@LaunchedEffect
        }
        paletteMemoryCache.get(artworkUri)?.let {
            palette = it
            return@LaunchedEffect
        }
        val extracted = extractPaletteFromArtwork(context, artworkUri)
        paletteMemoryCache.put(artworkUri, extracted)
        palette = extracted
    }
    return palette
}

private suspend fun extractPaletteFromArtwork(
    context: Context,
    artworkUri: String
): NowPlayingColorPalette = withContext(Dispatchers.Default) {
    runCatching {
        val request = ImageRequest.Builder(context)
            .data(artworkUri)
            .size(96, 96)
            .precision(Precision.INEXACT)
            .allowHardware(false)
            .bitmapConfig(Bitmap.Config.ARGB_8888)
            .build()

        val result = context.imageLoader.execute(request)
        val bitmap = (result as? SuccessResult)?.drawable?.let { drawable ->
            (drawable as? BitmapDrawable)?.bitmap
        } ?: return@withContext NowPlayingColorPalette.DefaultAqua

        val swatchPalette = Palette.from(bitmap)
            .maximumColorCount(10)
            .clearFilters()
            .generate()

        val primaryRaw = swatchPalette.darkVibrantSwatch?.rgb
            ?: swatchPalette.vibrantSwatch?.rgb
            ?: swatchPalette.dominantSwatch?.rgb
            ?: swatchPalette.mutedSwatch?.rgb
            ?: NowPlayingColorPalette.DefaultAqua.backgroundTop.toArgb()

        val secondaryRaw = swatchPalette.darkMutedSwatch?.rgb
            ?: swatchPalette.mutedSwatch?.rgb
            ?: primaryRaw

        val accentRaw = swatchPalette.lightVibrantSwatch?.rgb
            ?: swatchPalette.vibrantSwatch?.rgb
            ?: primaryRaw

        NowPlayingColorPalette(
            backgroundTop = Color(clampLuminance(primaryRaw, minL = 0.22f, maxL = 0.40f, minSat = 0.18f)),
            backgroundMid = Color(clampLuminance(secondaryRaw, minL = 0.15f, maxL = 0.28f, minSat = 0.14f)),
            backgroundBottom = Color(clampLuminance(secondaryRaw, minL = 0.09f, maxL = 0.18f, minSat = 0.12f)),
            accent = Color(clampLuminance(accentRaw, minL = 0.64f, maxL = 0.82f, minSat = 0.45f))
        )
    }.getOrDefault(NowPlayingColorPalette.DefaultAqua)
}

private fun clampLuminance(argb: Int, minL: Float, maxL: Float, minSat: Float): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = hsl[1].coerceIn(minSat, 0.72f)
    hsl[2] = hsl[2].coerceIn(minL, maxL)
    return ColorUtils.HSLToColor(hsl)
}
