package com.aqua.groove.data.local

import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Local-mode music repository backed by Room + MediaStoreScanner.
 * - Executes all entity-to-domain mapping and playlist grouping off the Main thread
 *   (`flowOn(Dispatchers.Default)`) with `distinctUntilChanged()` to suppress redundant UI updates.
 * - Handles chunked stale-track deletion safely beyond SQLite's 999 bind-parameter limit.
 */
class LocalMusicRepository(
    private val dao: LocalMusicDao,
    private val scanner: MediaStoreScanner
) {
    companion object {
        const val DOKIMEKI_PLAYLIST_ID = "local_dokimeki"
        const val DOKIMEKI_PLAYLIST_NAME = "DokiMeki"
        private const val SQLITE_DELETE_CHUNK_SIZE = 500
    }

    val allTracks: Flow<List<Track>> = dao.observeAllTracks()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    val recentlyAdded: Flow<List<Track>> = dao.observeRecentlyAdded()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    val recentlyPlayed: Flow<List<Track>> = dao.observeRecentlyPlayed()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    val mostPlayed: Flow<List<Track>> = dao.observeMostPlayed()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    val dokiMekiTracks: Flow<List<Track>> = dao.observeDokiMekiTracks()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    /**
     * Combines the pinned built-in "DokiMeki" favorite playlist with user-created local playlists.
     * `distinctUntilChanged()` ensures playback counter increments on tracks don't re-emit playlists
     * unless playlist membership, order, or cover art actually changed.
     */
    val playlists: Flow<List<Playlist>> = combine(
        dao.observeDokiMekiTracks(),
        dao.observePlaylists(),
        dao.observeAllPlaylistRefs(),
        dao.observeAllTracks()
    ) { favorites, customPlaylists, refs, allLocal ->
        val trackMap = allLocal.associateBy { it.mediaStoreId }
        val result = ArrayList<Playlist>(customPlaylists.size + 1)

        result += Playlist(
            id = DOKIMEKI_PLAYLIST_ID,
            rawId = -1L,
            name = DOKIMEKI_PLAYLIST_NAME,
            source = AppMode.LOCAL,
            trackCount = favorites.size,
            coverUris = favorites.mapNotNull { it.toDomain().artworkUri }.distinct().take(4),
            description = "在播放界面点亮红心的本地收藏歌曲",
            creatorName = "Aqua Groove",
            isSystemDokiMeki = true
        )

        val refsByPlaylist = refs.groupBy { it.playlistId }
        customPlaylists.forEach { entity ->
            val memberTracks = refsByPlaylist[entity.playlistId].orEmpty()
                .mapNotNull { trackMap[it.mediaStoreId]?.toDomain() }
            result += Playlist(
                id = "local_pl_${entity.playlistId}",
                rawId = entity.playlistId,
                name = entity.name,
                source = AppMode.LOCAL,
                trackCount = memberTracks.size,
                coverUris = memberTracks.mapNotNull { it.artworkUri }.distinct().take(4),
                description = "本地自建播放列表",
                creatorName = "本地"
            )
        }
        result
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    fun observeTracksForPlaylist(playlistId: String): Flow<List<Track>> {
        if (playlistId == DOKIMEKI_PLAYLIST_ID) {
            return dokiMekiTracks
        }
        val rawId = playlistId.removePrefix("local_pl_").toLongOrNull() ?: return dokiMekiTracks
        return dao.observeTracksForPlaylist(rawId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()
    }

    suspend fun scanDeviceMusic(filterShortAudio: Boolean): Int = withContext(Dispatchers.IO) {
        val scanned = scanner.scan(filterShortAudio)
        val existingById = dao.getAllTracksOnce().associateBy { it.mediaStoreId }

        val merged = scanned.map { item ->
            val prev = existingById[item.mediaStoreId]
            LocalTrackEntity(
                mediaStoreId = item.mediaStoreId,
                title = item.title,
                artist = item.artist,
                album = item.album,
                genre = item.genre,
                durationMs = item.durationMs,
                contentUri = item.contentUri,
                embeddedArtworkUri = item.embeddedArtworkUri,
                filePath = item.filePath,
                dateAddedSec = item.dateAddedSec,
                isFavorite = prev?.isFavorite ?: false,
                playCount = prev?.playCount ?: 0,
                lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                matchedCoverUrl = prev?.matchedCoverUrl,
                matchedLyrics = prev?.matchedLyrics,
                matchedTranslationLyrics = prev?.matchedTranslationLyrics
            )
        }

        if (merged.isEmpty()) {
            dao.deleteAllTracks()
        } else {
            dao.upsertAll(merged)
            val validIds = merged.mapTo(HashSet(merged.size)) { it.mediaStoreId }
            val staleIds = existingById.keys.filterNot { it in validIds }
            staleIds.chunked(SQLITE_DELETE_CHUNK_SIZE).forEach { chunk ->
                dao.deleteTracksByIds(chunk)
            }
        }
        merged.size
    }

    suspend fun toggleFavorite(mediaStoreId: Long): Boolean {
        val current = dao.getTrackById(mediaStoreId) ?: return false
        val newValue = !current.isFavorite
        dao.setFavorite(mediaStoreId, newValue)
        return newValue
    }

    suspend fun recordPlayback(mediaStoreId: Long) {
        dao.recordPlayback(mediaStoreId, System.currentTimeMillis())
    }

    suspend fun saveMatchedNeteaseMetadata(
        mediaStoreId: Long,
        coverUrl: String?,
        lyrics: String?,
        translationLyrics: String?
    ) {
        dao.updateMatchedMetadata(
            id = mediaStoreId,
            coverUrl = coverUrl?.takeIf { it.isNotBlank() },
            lyrics = lyrics?.takeIf { it.isNotBlank() },
            translationLyrics = translationLyrics?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun getTrackById(mediaStoreId: Long): Track? = dao.getTrackById(mediaStoreId)?.toDomain()

    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(LocalPlaylistEntity(name = name.trim()))
    }

    suspend fun deletePlaylist(rawPlaylistId: Long) {
        dao.clearPlaylistTracks(rawPlaylistId)
        dao.deletePlaylist(rawPlaylistId)
    }

    suspend fun addTrackToPlaylist(rawPlaylistId: Long, mediaStoreId: Long) {
        dao.addTrackToPlaylist(LocalPlaylistTrackCrossRef(rawPlaylistId, mediaStoreId))
    }

    suspend fun removeTrackFromPlaylist(rawPlaylistId: Long, mediaStoreId: Long) {
        dao.removeTrackFromPlaylist(rawPlaylistId, mediaStoreId)
    }
}
