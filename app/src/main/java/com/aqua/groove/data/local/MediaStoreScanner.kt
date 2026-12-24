package com.aqua.groove.data.local

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight MediaStore scanner that discovers audio files on the device
 * without reading entire files into memory (minimal CPU/RAM overhead).
 */
class MediaStoreScanner(private val context: Context) {

    data class ScannedTrack(
        val mediaStoreId: Long,
        val title: String,
        val artist: String,
        val album: String,
        val genre: String,
        val durationMs: Long,
        val contentUri: String,
        val embeddedArtworkUri: String?,
        val filePath: String?,
        val dateAddedSec: Long
    )

    suspend fun scan(filterShortAndCallRecordings: Boolean): List<ScannedTrack> = withContext(Dispatchers.IO) {
        val result = mutableListOf<ScannedTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val selection = buildString {
            append("${MediaStore.Audio.Media.IS_MUSIC} != 0")
            if (filterShortAndCallRecordings) {
                append(" AND ${MediaStore.Audio.Media.DURATION} >= 30000")
            }
        }

        val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateAddedIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val genreIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val title = cursor.getString(titleIdx).orEmpty().ifBlank { "未知歌曲" }
                val rawArtist = cursor.getString(artistIdx).orEmpty()
                val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "未知艺术家" else rawArtist
                val rawAlbum = cursor.getString(albumIdx).orEmpty()
                val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "未知专辑" else rawAlbum
                val albumId = cursor.getLong(albumIdIdx)
                val duration = cursor.getLong(durationIdx)
                val dateAdded = cursor.getLong(dateAddedIdx)
                val filePath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                val genre = if (genreIdx >= 0) {
                    cursor.getString(genreIdx).orEmpty().ifBlank { "未知流派" }
                } else {
                    "未知流派"
                }

                if (filterShortAndCallRecordings && isCallRecording(filePath, album, title)) {
                    continue
                }

                val contentUri = ContentUris.withAppendedId(collection, id).toString()
                val artUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                } else null

                result += ScannedTrack(
                    mediaStoreId = id,
                    title = title,
                    artist = artist,
                    album = album,
                    genre = genre,
                    durationMs = duration,
                    contentUri = contentUri,
                    embeddedArtworkUri = artUri,
                    filePath = filePath,
                    dateAddedSec = dateAdded
                )
            }
        }
        result
    }

    private fun isCallRecording(path: String?, album: String, title: String): Boolean {
        val combined = "${path.orEmpty()} $album $title".lowercase()
        return combined.contains("callrecord") ||
            combined.contains("call_rec") ||
            combined.contains("/call/") ||
            combined.contains("soundrecorder/call") ||
            combined.contains("miui/sound_recorder/call_rec") ||
            combined.contains("通话录音")
    }
}
