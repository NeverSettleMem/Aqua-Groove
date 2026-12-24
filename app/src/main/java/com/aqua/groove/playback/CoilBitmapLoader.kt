package com.aqua.groove.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import com.aqua.groove.R
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future

/**
 * Coil-backed Media3 BitmapLoader ensuring Android SystemUI, Xiaomi HyperIsland,
 * OPPO Fluid Cloud, and vivo OriginOS Atomic Island always receive a crisp, non-null
 * album art Bitmap for both local MediaStore URIs and remote Netease HTTPS URLs.
 */
@OptIn(UnstableApi::class)
class CoilBitmapLoader(private val context: Context) : BitmapLoader {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val fallbackBitmap: Bitmap by lazy { renderAppIconFallback() }

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return scope.future {
            BitmapFactory.decodeByteArray(data, 0, data.size) ?: fallbackBitmap
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        return scope.future {
            val request = ImageRequest.Builder(context)
                .data(uri)
                .size(384, 384)
                .precision(Precision.INEXACT)
                .allowHardware(false)
                .bitmapConfig(Bitmap.Config.ARGB_8888)
                .addHeader("Referer", "https://music.163.com/")
                .build()

            val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
            val loaded = (result as? SuccessResult)?.drawable?.let { drawable ->
                (drawable as? BitmapDrawable)?.bitmap
            }
            loaded ?: fallbackBitmap
        }
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap> {
        val bytes = metadata.artworkData
        if (bytes != null && bytes.isNotEmpty()) {
            return decodeBitmap(bytes)
        }
        val uri = metadata.artworkUri
        if (uri != null) {
            return loadBitmap(uri)
        }
        // Always supply a crisp fallback artwork so OEM islands (especially vivo Atomic Island)
        // never reject a track lacking embedded album art.
        return Futures.immediateFuture(fallbackBitmap)
    }

    fun close() {
        scope.cancel()
    }

    private fun renderAppIconFallback(): Bitmap {
        val size = 256
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.apply {
            setBounds(0, 0, size, size)
            draw(canvas)
        }
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.apply {
            setBounds(0, 0, size, size)
            draw(canvas)
        }
        return bitmap
    }
}
