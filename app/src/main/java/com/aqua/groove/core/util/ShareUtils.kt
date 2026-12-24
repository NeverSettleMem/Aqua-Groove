package com.aqua.groove.core.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.Track
import java.io.File

/**
 * System share helper for Now Playing:
 * - Online mode: shares the official Netease Cloud Music song link (`https://music.163.com/#/song?id=...`).
 * - Local mode: invokes Android's system share sheet with the audio file URI and read permission grant.
 */
object ShareUtils {

    fun shareTrack(context: Context, track: Track): Boolean {
        return runCatching {
            val sendIntent = if (track.source == AppMode.ONLINE) {
                val url = "https://music.163.com/#/song?id=${track.rawId}"
                val shareText = "${track.title} - ${track.artist}\n$url"
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, track.title)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
            } else {
                val shareUri = resolveLocalShareUri(context, track) ?: return false
                Intent(Intent.ACTION_SEND).apply {
                    type = "audio/*"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, track.title)
                    clipData = ClipData.newRawUri(track.title, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooser = Intent.createChooser(sendIntent, "分享「${track.title}」").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun resolveLocalShareUri(context: Context, track: Track): Uri? {
        if (track.mediaUri.startsWith("content://")) {
            return Uri.parse(track.mediaUri)
        }
        val path = track.filePath ?: return track.mediaUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }
}
