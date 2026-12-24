package com.aqua.groove.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Global wallpaper backdrop shared seamlessly across Home, Library, Playlists, and Settings.
 * - Verifies wallpaper file existence off the Main thread (`Dispatchers.IO`).
 * - Decodes bounded `RGB_565` bitmap via Coil to keep GPU texture RAM low.
 */
@Composable
internal fun AppWallpaperLayer(
    wallpaperPath: String?,
    scrimAlpha: Float
) {
    val context = LocalContext.current
    val wallpaperFile by produceState<File?>(initialValue = null, key1 = wallpaperPath) {
        value = if (wallpaperPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                File(wallpaperPath).takeIf { it.exists() }
            }
        }
    }

    if (wallpaperFile != null) {
        val request = remember(wallpaperFile) {
            ImageRequest.Builder(context)
                .data(wallpaperFile)
                .size(1080)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = "应用背景壁纸",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha))
        )
    }
}
