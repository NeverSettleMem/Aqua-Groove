package com.aqua.groove.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.Track

@Entity(
    tableName = "local_tracks",
    indices = [
        Index(value = ["title"], name = "index_local_tracks_title"),
        Index(value = ["dateAddedSec"], name = "index_local_tracks_dateAddedSec"),
        Index(value = ["lastPlayedAt"], name = "index_local_tracks_lastPlayedAt"),
        Index(value = ["playCount"], name = "index_local_tracks_playCount"),
        Index(value = ["isFavorite"], name = "index_local_tracks_isFavorite")
    ]
)
data class LocalTrackEntity(
    @PrimaryKey val mediaStoreId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val contentUri: String,
    val embeddedArtworkUri: String?,
    val filePath: String?,
    val dateAddedSec: Long,
    // User metadata preserved across scans
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val matchedCoverUrl: String? = null,
    val matchedLyrics: String? = null,
    val matchedTranslationLyrics: String? = null
) {
    fun toDomain(): Track = Track(
        id = "local_$mediaStoreId",
        rawId = mediaStoreId,
        source = AppMode.LOCAL,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        durationMs = durationMs,
        mediaUri = contentUri,
        artworkUri = matchedCoverUrl?.takeIf { it.isNotBlank() } ?: embeddedArtworkUri,
        isFavorite = isFavorite,
        isVip = false,
        playCount = playCount,
        dateAddedSec = dateAddedSec,
        lastPlayedAt = lastPlayedAt,
        filePath = filePath,
        matchedLyrics = matchedLyrics,
        matchedTranslationLyrics = matchedTranslationLyrics
    )
}

@Entity(tableName = "local_playlists")
data class LocalPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val playlistId: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "local_playlist_tracks",
    primaryKeys = ["playlistId", "mediaStoreId"],
    indices = [
        Index(value = ["mediaStoreId"], name = "index_local_playlist_tracks_mediaStoreId")
    ]
)
data class LocalPlaylistTrackCrossRef(
    val playlistId: Long,
    val mediaStoreId: Long,
    val addedAt: Long = System.currentTimeMillis()
)
