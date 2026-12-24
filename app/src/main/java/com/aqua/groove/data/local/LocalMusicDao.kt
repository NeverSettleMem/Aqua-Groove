package com.aqua.groove.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalMusicDao {

    @Query("SELECT * FROM local_tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks ORDER BY dateAddedSec DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 15): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 15): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 15): Flow<List<LocalTrackEntity>>

    /** DokiMeki favorites playlist: all hearted local songs */
    @Query("SELECT * FROM local_tracks WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeDokiMekiTracks(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks")
    suspend fun getAllTracksOnce(): List<LocalTrackEntity>

    @Query("SELECT * FROM local_tracks WHERE mediaStoreId = :id LIMIT 1")
    suspend fun getTrackById(id: Long): LocalTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<LocalTrackEntity>)

    @Query("DELETE FROM local_tracks WHERE mediaStoreId IN (:ids)")
    suspend fun deleteTracksByIds(ids: List<Long>)

    @Query("DELETE FROM local_tracks")
    suspend fun deleteAllTracks()

    @Query("UPDATE local_tracks SET isFavorite = :favorite WHERE mediaStoreId = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE local_tracks SET playCount = playCount + 1, lastPlayedAt = :playedAt WHERE mediaStoreId = :id")
    suspend fun recordPlayback(id: Long, playedAt: Long)

    @Query(
        """
        UPDATE local_tracks
        SET matchedCoverUrl = COALESCE(:coverUrl, matchedCoverUrl),
            matchedLyrics = COALESCE(:lyrics, matchedLyrics),
            matchedTranslationLyrics = COALESCE(:translationLyrics, matchedTranslationLyrics)
        WHERE mediaStoreId = :id
        """
    )
    suspend fun updateMatchedMetadata(
        id: Long,
        coverUrl: String?,
        lyrics: String?,
        translationLyrics: String?
    )

    // Custom local playlists
    @Query("SELECT * FROM local_playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<LocalPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: LocalPlaylistEntity): Long

    @Query("DELETE FROM local_playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM local_playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(ref: LocalPlaylistTrackCrossRef)

    @Query("DELETE FROM local_playlist_tracks WHERE playlistId = :playlistId AND mediaStoreId = :mediaStoreId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, mediaStoreId: Long)

    @Query(
        """
        SELECT t.* FROM local_tracks t
        INNER JOIN local_playlist_tracks r ON t.mediaStoreId = r.mediaStoreId
        WHERE r.playlistId = :playlistId
        ORDER BY r.addedAt DESC
        """
    )
    fun observeTracksForPlaylist(playlistId: Long): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_playlist_tracks")
    fun observeAllPlaylistRefs(): Flow<List<LocalPlaylistTrackCrossRef>>
}
