package com.aqua.groove.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aqua.groove.data.local.LocalMusicRepository
import com.aqua.groove.data.preferences.AppPreferences
import com.aqua.groove.data.remote.OnlineMusicRepository
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.LyricLine
import com.aqua.groove.domain.model.PlaybackOrderMode
import com.aqua.groove.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val orderMode: PlaybackOrderMode = PlaybackOrderMode.REPEAT_ALL,
    val lyrics: List<LyricLine> = emptyList(),
    val isLoadingLyrics: Boolean = false,
    val statusNotice: String? = null,
    val sleepTimerRemainingSec: Int? = null
)

/**
 * Low-overhead reactive playback controller:
 * - Decouples fast-changing [positionMs] & [activeLyricIndex] from [uiState].
 * - Uses StateFlow subscriptionCount so background / screen-off playback triggers ZERO
 *   polling wakeups while ExoPlayer streams natively inside PlaybackService.
 */
class PlaybackController(
    private val context: Context,
    private val localRepository: LocalMusicRepository,
    private val onlineRepository: OnlineMusicRepository,
    private val preferences: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _activeLyricIndex = MutableStateFlow(-1)
    val activeLyricIndex: StateFlow<Int> = _activeLyricIndex.asStateFlow()

    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var playRequestJob: Job? = null
    private var lyricLoadJob: Job? = null
    private var sleepTimerJob: Job? = null

    init {
        PlaybackServiceBridge.onSkipNext = { skipNext() }
        PlaybackServiceBridge.onSkipPrevious = { skipPrevious() }
        PlaybackServiceBridge.hasQueue = { _uiState.value.queue.isNotEmpty() }
        connectController()
        observeDemandDrivenTicker()
        observeOnlineLikedSync()
    }

    /**
     * Keeps active online track & queue heart states in real-time sync with Netease's liked-song set.
     */
    private fun observeOnlineLikedSync() {
        scope.launch {
            onlineRepository.likedSongIds.collect { likedIds ->
                if (likedIds.isEmpty()) return@collect
                _uiState.update { state ->
                    val cur = state.currentTrack
                    val hasOnline = cur?.source == AppMode.ONLINE || state.queue.any { it.source == AppMode.ONLINE }
                    if (!hasOnline) return@update state

                    val updatedCur = if (cur != null && cur.source == AppMode.ONLINE) {
                        val fav = likedIds.contains(cur.rawId)
                        if (cur.isFavorite == fav) cur else cur.copy(isFavorite = fav)
                    } else cur

                    var queueChanged = false
                    val updatedQueue = state.queue.map { item ->
                        if (item.source == AppMode.ONLINE) {
                            val fav = likedIds.contains(item.rawId)
                            if (item.isFavorite == fav) {
                                item
                            } else {
                                queueChanged = true
                                item.copy(isFavorite = fav)
                            }
                        } else item
                    }
                    if (updatedCur === cur && !queueChanged) {
                        state
                    } else {
                        state.copy(
                            currentTrack = updatedCur,
                            queue = if (queueChanged) updatedQueue else state.queue
                        )
                    }
                }
            }
        }
    }

    /**
     * Only runs the 500ms progress ticker when BOTH playback is active AND at least one UI
     * screen is actively observing progress or lyrics -> zero background CPU wakeups!
     */
    private fun observeDemandDrivenTicker() {
        scope.launch {
            combine(
                _uiState.map { it.isPlaying }.distinctUntilChanged(),
                _positionMs.subscriptionCount.map { it > 0 }.distinctUntilChanged(),
                _activeLyricIndex.subscriptionCount.map { it > 0 }.distinctUntilChanged()
            ) { isPlaying, hasPosObserver, hasLyricObserver ->
                isPlaying && (hasPosObserver || hasLyricObserver)
            }.distinctUntilChanged().collect { shouldTick ->
                if (shouldTick) startPositionTicker() else stopPositionTicker()
            }
        }
    }

    private fun connectController() {
        scope.launch {
            runCatching {
                val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
                val controller = MediaController.Builder(context, token).buildAsync().await()
                mediaController = controller
                controller.addListener(playerListener)
                syncPlaybackFromPlayer(controller)
            }
        }
    }

    private suspend fun ensureController(): MediaController? {
        mediaController?.let { return it }
        return runCatching {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            MediaController.Builder(context, token).buildAsync().await().also {
                mediaController = it
                it.addListener(playerListener)
            }
        }.getOrNull()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                mediaController?.currentPosition?.coerceAtLeast(0L)?.let { _positionMs.value = it }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> _uiState.update { it.copy(isBuffering = true) }
                Player.STATE_READY -> {
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: _uiState.value.currentTrack?.durationMs ?: 0L
                    _uiState.update { it.copy(isBuffering = false, durationMs = dur) }
                }

                Player.STATE_ENDED -> {
                    _uiState.update { it.copy(isBuffering = false, isPlaying = false) }
                    handleTrackEnded()
                }

                Player.STATE_IDLE -> _uiState.update { it.copy(isBuffering = false) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    statusNotice = "播放出错：${error.localizedMessage ?: "音频源不可用"}"
                )
            }
        }
    }

    private fun syncPlaybackFromPlayer(controller: Player) {
        _uiState.update {
            it.copy(
                isPlaying = controller.isPlaying,
                durationMs = controller.duration.takeIf { d -> d > 0L } ?: it.durationMs
            )
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _uiState.update { it.copy(queue = tracks, currentIndex = safeIndex, statusNotice = null) }
        playIndexInternal(safeIndex)
    }

    fun playAtQueueIndex(index: Int) {
        val queue = _uiState.value.queue
        if (index !in queue.indices) return
        _uiState.update { it.copy(currentIndex = index, statusNotice = null) }
        playIndexInternal(index)
    }

    private fun playIndexInternal(index: Int) {
        val queue = _uiState.value.queue
        val rawTrack = queue.getOrNull(index) ?: return
        val track = if (rawTrack.source == AppMode.ONLINE) {
            val isLiked = onlineRepository.isSongLiked(rawTrack.rawId) || rawTrack.isFavorite
            if (rawTrack.isFavorite == isLiked) rawTrack else rawTrack.copy(isFavorite = isLiked)
        } else {
            rawTrack
        }

        playRequestJob?.cancel()
        playRequestJob = scope.launch {
            _positionMs.value = 0L
            _activeLyricIndex.value = -1
            _uiState.update {
                it.copy(
                    currentTrack = track,
                    currentIndex = index,
                    durationMs = track.durationMs,
                    isBuffering = true,
                    statusNotice = null
                )
            }

            loadLyricsForTrack(track)

            val resolvedUri = if (track.source == AppMode.LOCAL) {
                localRepository.recordPlayback(track.rawId)
                track.mediaUri
            } else {
                onlineRepository.recordRecentOnlineTrack(track)
                val settings = preferences.settingsFlow.first()
                val info = onlineRepository.resolvePlayableUrl(track.rawId, settings.audioQuality).getOrNull()
                if (info == null || info.url.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            statusNotice = "无法获取播放链接（版权受限或需要登录网易云 VIP 账号）"
                        )
                    }
                    return@launch
                }
                if (info.isFreeTrial) {
                    _uiState.update { it.copy(statusNotice = "当前为 VIP 试听片段，登录黑胶 VIP 可听完整版") }
                }
                info.url
            }

            val controller = ensureController() ?: return@launch
            controller.setMediaItem(buildMediaItem(track, resolvedUri))
            controller.setPlaybackSpeed(_uiState.value.playbackSpeed)
            controller.prepare()
            controller.playWhenReady = true
            controller.play()
        }
    }

    private fun buildMediaItem(track: Track, playableUri: String): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title.ifBlank { "未知歌曲" })
            .setArtist(track.artist.ifBlank { "未知艺术家" })
            .setAlbumTitle(track.album.ifBlank { "未知专辑" })
            .setAlbumArtist(track.artist.ifBlank { "未知艺术家" })
            .setDisplayTitle(track.title.ifBlank { "未知歌曲" })
            .setSubtitle(track.artist.ifBlank { "未知艺术家" })
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsPlayable(true)
            .setIsBrowsable(false)

        if (track.durationMs > 0L) {
            metadataBuilder.setDurationMs(track.durationMs)
        }

        track.artworkUri?.takeIf { it.isNotBlank() }?.let { art ->
            metadataBuilder.setArtworkUri(Uri.parse(art))
        }

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(playableUri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun loadLyricsForTrack(track: Track) {
        lyricLoadJob?.cancel()
        lyricLoadJob = scope.launch {
            _uiState.update { it.copy(isLoadingLyrics = true, lyrics = emptyList()) }
            val lines = withContext(Dispatchers.IO) {
                when (track.source) {
                    AppMode.LOCAL -> {
                        val fresh = localRepository.getTrackById(track.rawId) ?: track
                        val rawLrc = fresh.matchedLyrics ?: LyricParser.loadSidecarLrc(fresh.filePath)
                        LyricParser.parse(rawLrc, fresh.matchedTranslationLyrics)
                    }

                    AppMode.ONLINE -> {
                        val res = onlineRepository.getLyrics(track.rawId).getOrNull()
                        LyricParser.parse(res?.lrc, res?.translationLrc)
                    }
                }
            }
            _uiState.update { it.copy(lyrics = lines, isLoadingLyrics = false) }
            _activeLyricIndex.value = LyricParser.findActiveIndex(lines, _positionMs.value)
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.playbackState == Player.STATE_IDLE && _uiState.value.currentTrack != null) {
            playIndexInternal(_uiState.value.currentIndex)
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(clamped)
        _positionMs.value = clamped
        val lyrics = _uiState.value.lyrics
        if (lyrics.isNotEmpty()) {
            _activeLyricIndex.value = LyricParser.findActiveIndex(lyrics, clamped)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped, statusNotice = "倍速已切换为 ${clamped}x") }
    }

    fun skipNext() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        val nextIndex = when {
            state.orderMode == PlaybackOrderMode.SHUFFLE && state.queue.size > 1 -> {
                var candidate = state.currentIndex
                while (candidate == state.currentIndex) candidate = state.queue.indices.random()
                candidate
            }

            state.currentIndex + 1 < state.queue.size -> state.currentIndex + 1
            else -> 0
        }
        playIndexInternal(nextIndex)
    }

    fun skipPrevious() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        if (_positionMs.value > 3_000L) {
            seekTo(0L)
            return
        }
        val prevIndex = if (state.currentIndex - 1 >= 0) state.currentIndex - 1 else state.queue.lastIndex
        playIndexInternal(prevIndex)
    }

    private fun handleTrackEnded() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        when (state.orderMode) {
            PlaybackOrderMode.REPEAT_ONE -> {
                seekTo(0L)
                mediaController?.play()
            }

            PlaybackOrderMode.REPEAT_ALL,
            PlaybackOrderMode.SHUFFLE -> skipNext()
        }
    }

    fun cyclePlaybackOrderMode() {
        _uiState.update { state ->
            val nextMode = state.orderMode.next()
            state.copy(orderMode = nextMode, statusNotice = nextMode.label)
        }
    }

    fun removeFromQueue(index: Int) {
        val state = _uiState.value
        if (index !in state.queue.indices) return
        val updated = state.queue.toMutableList().apply { removeAt(index) }
        if (updated.isEmpty()) {
            clearForModeSwitch()
            return
        }
        val newCurrentIdx = when {
            index < state.currentIndex -> state.currentIndex - 1
            index == state.currentIndex -> index.coerceAtMost(updated.lastIndex)
            else -> state.currentIndex
        }
        _uiState.update { it.copy(queue = updated, currentIndex = newCurrentIdx) }
        if (index == state.currentIndex) playIndexInternal(newCurrentIdx)
    }

    fun toggleCurrentTrackFavorite() {
        val track = _uiState.value.currentTrack ?: return
        scope.launch {
            if (track.source == AppMode.LOCAL) {
                val nowFavorite = localRepository.toggleFavorite(track.rawId)
                updateTrackInState(track.copy(isFavorite = nowFavorite))
                _uiState.update {
                    it.copy(statusNotice = if (nowFavorite) "已加入 DokiMeki" else "已从 DokiMeki 移除")
                }
            } else {
                val target = !track.isFavorite
                onlineRepository.likeOnlineSong(track.rawId, target)
                    .onSuccess {
                        updateTrackInState(track.copy(isFavorite = target))
                        _uiState.update {
                            it.copy(statusNotice = if (target) "已添加到网易云喜欢" else "已取消网易云喜欢")
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(statusNotice = err.message ?: "操作失败") }
                    }
            }
        }
    }

    fun refreshMatchedLocalTrack(mediaStoreId: Long) {
        scope.launch {
            val fresh = localRepository.getTrackById(mediaStoreId) ?: return@launch
            val current = _uiState.value.currentTrack
            if (current != null && current.source == AppMode.LOCAL && current.rawId == mediaStoreId) {
                updateTrackInState(fresh)
                val parsed = withContext(Dispatchers.IO) {
                    LyricParser.parse(fresh.matchedLyrics, fresh.matchedTranslationLyrics)
                }
                _uiState.update { it.copy(lyrics = parsed, statusNotice = "已更新网易云封面与歌词") }
                _activeLyricIndex.value = LyricParser.findActiveIndex(parsed, _positionMs.value)

                mediaController?.let { controller ->
                    if (controller.mediaItemCount > 0) {
                        controller.replaceMediaItem(0, buildMediaItem(fresh, fresh.mediaUri))
                    }
                }
            }
        }
    }

    private fun updateTrackInState(updated: Track) {
        _uiState.update { state ->
            val newQueue = state.queue.map { if (it.id == updated.id) updated else it }
            val newCurrent = if (state.currentTrack?.id == updated.id) updated else state.currentTrack
            state.copy(currentTrack = newCurrent, queue = newQueue)
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null, statusNotice = "已关闭定时停止") }
            return
        }
        _uiState.update { it.copy(statusNotice = "${minutes} 分钟后自动停止播放") }
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60
            while (remaining > 0 && isActive) {
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
                delay(1_000L)
                remaining--
            }
            _uiState.update { it.copy(sleepTimerRemainingSec = null) }
            mediaController?.pause()
        }
    }

    fun clearStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun clearForModeSwitch() {
        playRequestJob?.cancel()
        lyricLoadJob?.cancel()
        stopPositionTicker()
        mediaController?.let {
            it.stop()
            it.clearMediaItems()
        }
        _positionMs.value = 0L
        _activeLyricIndex.value = -1
        _uiState.value = PlayerUiState()
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    _positionMs.value = pos
                    val lyrics = _uiState.value.lyrics
                    if (lyrics.isNotEmpty()) {
                        val lyricIdx = LyricParser.findActiveIndex(lyrics, pos)
                        if (lyricIdx != _activeLyricIndex.value) {
                            _activeLyricIndex.value = lyricIdx
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }
}
