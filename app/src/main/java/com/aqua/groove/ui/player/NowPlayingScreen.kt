package com.aqua.groove.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.aqua.groove.core.util.FormatUtils
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.AudioQuality
import com.aqua.groove.domain.model.PlaybackOrderMode
import com.aqua.groove.domain.model.Track
import com.aqua.groove.playback.PlaybackController
import com.aqua.groove.playback.PlayerUiState
import com.aqua.groove.ui.adaptive.AdaptiveLayoutMode
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import com.aqua.groove.ui.theme.NowPlayingColorPalette
import com.aqua.groove.ui.theme.rememberArtworkPalette
import kotlinx.coroutines.delay

private enum class PlayerStage {
    PORTRAIT,
    LANDSCAPE_SPLIT,
    LANDSCAPE_CENTERED_LYRICS
}

@Composable
fun NowPlayingScreen(
    playbackController: PlaybackController,
    currentAudioQuality: AudioQuality,
    onDismiss: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenNeteaseMatch: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onChangeAudioQuality: (AudioQuality) -> Unit
) {
    val uiState by playbackController.uiState.collectAsState()
    val track = uiState.currentTrack ?: return
    val adaptive = LocalAdaptiveLayout.current
    val layoutMode = adaptive.mode

    val rawPalette = rememberArtworkPalette(track.artworkUri)
    val bgTop by animateColorAsState(rawPalette.backgroundTop, tween(480), label = "np_top")
    val bgMid by animateColorAsState(rawPalette.backgroundMid, tween(480), label = "np_mid")
    val bgBottom by animateColorAsState(rawPalette.backgroundBottom, tween(480), label = "np_bot")
    val accent by animateColorAsState(rawPalette.accent, tween(480), label = "np_accent")

    val palette = remember(bgTop, bgMid, bgBottom, accent) {
        NowPlayingColorPalette(
            backgroundTop = bgTop,
            backgroundMid = bgMid,
            backgroundBottom = bgBottom,
            accent = accent
        )
    }
    val backgroundBrush = remember(bgTop, bgMid, bgBottom) {
        Brush.verticalGradient(listOf(bgTop, bgMid, bgBottom))
    }

    var focusedLyrics by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var localToast by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (focusedLyrics) focusedLyrics = false else onDismiss()
    }

    LaunchedEffect(localToast) {
        if (localToast != null) {
            delay(1600L)
            localToast = null
        }
    }

    LaunchedEffect(uiState.statusNotice) {
        if (uiState.statusNotice != null) {
            delay(2200L)
            playbackController.clearStatusNotice()
        }
    }

    val stage = when {
        !layoutMode.isLandscape -> PlayerStage.PORTRAIT
        focusedLyrics -> PlayerStage.LANDSCAPE_CENTERED_LYRICS
        else -> PlayerStage.LANDSCAPE_SPLIT
    }

    val horizontalCutoutSafe = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Horizontal)

    // Layer 0 sibling pointer blocker absorbs all blank-area touches so nothing leaks to screens
    // below, WITHOUT sitting in the parent chain of LazyColumn lyrics or interactive controls!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { isTraversalGroup = true }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(
                    if (layoutMode.isLandscape) {
                        Modifier.windowInsetsPadding(horizontalCutoutSafe)
                    } else {
                        Modifier
                    }
                )
                .padding(
                    horizontal = if (layoutMode == AdaptiveLayoutMode.TABLET_LANDSCAPE) 28.dp else 22.dp,
                    vertical = if (layoutMode == AdaptiveLayoutMode.PHONE_LANDSCAPE) 2.dp else 6.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PlayerTopBar(
                track = track,
                currentAudioQuality = currentAudioQuality,
                playbackSpeed = uiState.playbackSpeed,
                sleepTimerRemainingSec = uiState.sleepTimerRemainingSec,
                palette = palette,
                showMoreMenu = showMoreMenu,
                onDismissOrBack = { if (focusedLyrics) focusedLyrics = false else onDismiss() },
                onShowMoreChange = { showMoreMenu = it },
                onOpenSpeed = { showSpeedDialog = true },
                onOpenSleepTimer = { showSleepTimerDialog = true }
            )

            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    (fadeIn(tween(320, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(320, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                            scaleOut(targetScale = 0.97f, animationSpec = tween(220)))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "player_adaptive_stage"
            ) { currentStage ->
                when (currentStage) {
                    PlayerStage.PORTRAIT -> PortraitPlayerContent(
                        track = track,
                        uiState = uiState,
                        playbackController = playbackController,
                        currentAudioQuality = currentAudioQuality,
                        palette = palette,
                        isTabletPortrait = layoutMode == AdaptiveLayoutMode.TABLET_PORTRAIT,
                        showLyrics = focusedLyrics,
                        activeNotice = localToast ?: uiState.statusNotice,
                        onToggleLyrics = { focusedLyrics = it },
                        onDoubleTapSeek = { timeMs ->
                            playbackController.seekTo(timeMs)
                            localToast = "已跳转至 ${FormatUtils.formatDuration(timeMs)}"
                        },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onOpenMatchOrQuality = {
                            if (track.source == AppMode.LOCAL) onOpenNeteaseMatch(track) else showQualityDialog = true
                        },
                        onShareTrack = { onShareTrack(track) },
                        onOpenQueue = onOpenQueue
                    )

                    PlayerStage.LANDSCAPE_SPLIT -> LandscapeSplitPlayerContent(
                        track = track,
                        uiState = uiState,
                        playbackController = playbackController,
                        currentAudioQuality = currentAudioQuality,
                        palette = palette,
                        isCompactHeight = layoutMode == AdaptiveLayoutMode.PHONE_LANDSCAPE,
                        activeNotice = localToast ?: uiState.statusNotice,
                        onArtworkTapToCenterLyrics = { focusedLyrics = true },
                        onDoubleTapSeek = { timeMs ->
                            playbackController.seekTo(timeMs)
                            localToast = "已跳转至 ${FormatUtils.formatDuration(timeMs)}"
                        },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onOpenMatchOrQuality = {
                            if (track.source == AppMode.LOCAL) onOpenNeteaseMatch(track) else showQualityDialog = true
                        },
                        onShareTrack = { onShareTrack(track) },
                        onOpenQueue = onOpenQueue
                    )

                    PlayerStage.LANDSCAPE_CENTERED_LYRICS -> LandscapeCenteredLyricsContent(
                        track = track,
                        uiState = uiState,
                        playbackController = playbackController,
                        palette = palette,
                        isCompactHeight = layoutMode == AdaptiveLayoutMode.PHONE_LANDSCAPE,
                        activeNotice = localToast ?: uiState.statusNotice,
                        onSingleTapReturnSplit = { focusedLyrics = false },
                        onDoubleTapSeek = { timeMs ->
                            playbackController.seekTo(timeMs)
                            localToast = "已跳转至 ${FormatUtils.formatDuration(timeMs)}"
                        },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onOpenMatchOrQuality = {
                            if (track.source == AppMode.LOCAL) onOpenNeteaseMatch(track) else showQualityDialog = true
                        },
                        onShareTrack = { onShareTrack(track) },
                        onOpenQueue = onOpenQueue
                    )
                }
            }
        }
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            onSelectMinutes = { playbackController.setSleepTimerMinutes(it) },
            onDismiss = { showSleepTimerDialog = false }
        )
    }

    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = uiState.playbackSpeed,
            onSelectSpeed = { playbackController.setPlaybackSpeed(it) },
            onDismiss = { showSpeedDialog = false }
        )
    }

    if (showQualityDialog) {
        AudioQualityDialog(
            currentQuality = currentAudioQuality,
            onSelectQuality = onChangeAudioQuality,
            onDismiss = { showQualityDialog = false }
        )
    }
}

@Composable
private fun PlayerTopBar(
    track: Track,
    currentAudioQuality: AudioQuality,
    playbackSpeed: Float,
    sleepTimerRemainingSec: Int?,
    palette: NowPlayingColorPalette,
    showMoreMenu: Boolean,
    onDismissOrBack: () -> Unit,
    onShowMoreChange: (Boolean) -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSleepTimer: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onDismissOrBack, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "收起播放器",
                tint = palette.onBackground,
                modifier = Modifier.size(26.dp)
            )
        }

        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.14f)) {
            Text(
                text = buildString {
                    append(if (track.source == AppMode.LOCAL) "本地音乐" else "网易云 · ${currentAudioQuality.badge}")
                    if (playbackSpeed != 1.0f) append(" · ${playbackSpeed}x")
                    sleepTimerRemainingSec?.let { sec ->
                        append(" · ${sec / 60}:${"%02d".format(sec % 60)}")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.onBackground,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
            )
        }

        Box {
            IconButton(onClick = { onShowMoreChange(true) }, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "更多",
                    tint = palette.onBackground,
                    modifier = Modifier.size(24.dp)
                )
            }
            // Concise More menu containing only Playback Speed & Sleep Timer
            DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { onShowMoreChange(false) }
            ) {
                DropdownMenuItem(
                    text = { Text("播放倍速 (${playbackSpeed}x)") },
                    leadingIcon = { Icon(Icons.Rounded.Speed, null) },
                    onClick = {
                        onShowMoreChange(false)
                        onOpenSpeed()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            sleepTimerRemainingSec?.let { sec ->
                                "定时停止播放 (${sec / 60}:${"%02d".format(sec % 60)})"
                            } ?: "定时停止播放"
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Timer, null) },
                    onClick = {
                        onShowMoreChange(false)
                        onOpenSleepTimer()
                    }
                )
            }
        }
    }
}

@Composable
private fun PortraitPlayerContent(
    track: Track,
    uiState: PlayerUiState,
    playbackController: PlaybackController,
    currentAudioQuality: AudioQuality,
    palette: NowPlayingColorPalette,
    isTabletPortrait: Boolean,
    showLyrics: Boolean,
    activeNotice: String?,
    onToggleLyrics: (Boolean) -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenMatchOrQuality: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val controlsMaxWidth = if (isTabletPortrait) 500.dp else 600.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(if (isTabletPortrait) 0.18f else 0.28f))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.38f),
            contentAlignment = Alignment.Center
        ) {
            val safeCoverSize = min(
                min(maxWidth * if (isTabletPortrait) 0.72f else 0.84f, maxHeight * 0.94f),
                440.dp
            )
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(170)) },
                label = "portrait_artwork_lyrics"
            ) { lyricsMode ->
                if (!lyricsMode) {
                    CoverArtworkCard(
                        artworkUri = track.artworkUri,
                        title = track.title,
                        size = safeCoverSize,
                        onClick = { onToggleLyrics(true) },
                        onSwipeNext = { playbackController.skipNext() },
                        onSwipePrevious = { playbackController.skipPrevious() }
                    )
                } else {
                    ScrollingLyricsPanel(
                        lyrics = uiState.lyrics,
                        isLoading = uiState.isLoadingLyrics,
                        activeIndexFlow = playbackController.activeLyricIndex,
                        accentColor = palette.accent,
                        isLocalTrack = track.source == AppMode.LOCAL,
                        centered = true,
                        largeType = isTabletPortrait,
                        onSingleTap = { onToggleLyrics(false) },
                        onDoubleTapSeekTo = onDoubleTapSeek,
                        onRequestNeteaseMatch = onOpenMatchOrQuality,
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxSize()
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        NoticePill(notice = activeNotice)

        Column(
            modifier = Modifier
                .widthIn(max = controlsMaxWidth)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TrackInfoAndHeartRow(
                track = track,
                palette = palette,
                compact = false,
                onToggleFavorite = { playbackController.toggleCurrentTrackFavorite() }
            )
            Spacer(Modifier.height(10.dp))
            IsolatedProgressSection(
                positionFlow = playbackController.positionMs,
                durationMs = uiState.durationMs.coerceAtLeast(track.durationMs),
                accentColor = palette.accent,
                mutedColor = palette.onBackgroundMuted,
                onSeekTo = { playbackController.seekTo(it) }
            )
            Spacer(Modifier.height(10.dp))
            TransportButtonsRow(
                uiState = uiState,
                palette = palette,
                compact = false,
                onCycleOrderMode = { playbackController.cyclePlaybackOrderMode() },
                onPrevious = { playbackController.skipPrevious() },
                onPlayPause = { playbackController.togglePlayPause() },
                onNext = { playbackController.skipNext() },
                onOpenQueue = onOpenQueue
            )
            Spacer(Modifier.height(12.dp))
            UtilityActionsRow(
                track = track,
                currentAudioQuality = currentAudioQuality,
                palette = palette,
                compact = false,
                onAddToPlaylist = onAddToPlaylist,
                onOpenMatchOrQuality = onOpenMatchOrQuality,
                onShareTrack = onShareTrack
            )
        }
    }
}

@Composable
private fun LandscapeSplitPlayerContent(
    track: Track,
    uiState: PlayerUiState,
    playbackController: PlaybackController,
    currentAudioQuality: AudioQuality,
    palette: NowPlayingColorPalette,
    isCompactHeight: Boolean,
    activeNotice: String?,
    onArtworkTapToCenterLyrics: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenMatchOrQuality: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenQueue: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (isCompactHeight) 2.dp else 8.dp, bottom = if (isCompactHeight) 4.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 20.dp else 36.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(if (isCompactHeight) 0.46f else 0.44f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            val coverSize = if (isCompactHeight) {
                min(min(maxWidth * 0.62f, maxHeight * 0.42f), 148.dp)
            } else {
                min(min(maxWidth * 0.86f, maxHeight * 0.48f), 340.dp)
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 390.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CoverArtworkCard(
                    artworkUri = track.artworkUri,
                    title = track.title,
                    size = coverSize,
                    cornerRadius = if (isCompactHeight) 16.dp else 22.dp,
                    onClick = onArtworkTapToCenterLyrics,
                    onSwipeNext = { playbackController.skipNext() },
                    onSwipePrevious = { playbackController.skipPrevious() }
                )
                Spacer(Modifier.height(if (isCompactHeight) 8.dp else 18.dp))
                TrackInfoAndHeartRow(
                    track = track,
                    palette = palette,
                    compact = isCompactHeight,
                    onToggleFavorite = { playbackController.toggleCurrentTrackFavorite() }
                )
                Spacer(Modifier.height(if (isCompactHeight) 4.dp else 10.dp))
                IsolatedProgressSection(
                    positionFlow = playbackController.positionMs,
                    durationMs = uiState.durationMs.coerceAtLeast(track.durationMs),
                    accentColor = palette.accent,
                    mutedColor = palette.onBackgroundMuted,
                    onSeekTo = { playbackController.seekTo(it) }
                )
                Spacer(Modifier.height(if (isCompactHeight) 4.dp else 10.dp))
                TransportButtonsRow(
                    uiState = uiState,
                    palette = palette,
                    compact = isCompactHeight,
                    onCycleOrderMode = { playbackController.cyclePlaybackOrderMode() },
                    onPrevious = { playbackController.skipPrevious() },
                    onPlayPause = { playbackController.togglePlayPause() },
                    onNext = { playbackController.skipNext() },
                    onOpenQueue = onOpenQueue
                )
                if (!isCompactHeight) Spacer(Modifier.height(10.dp))
                UtilityActionsRow(
                    track = track,
                    currentAudioQuality = currentAudioQuality,
                    palette = palette,
                    compact = isCompactHeight,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenMatchOrQuality = onOpenMatchOrQuality,
                    onShareTrack = onShareTrack
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(if (isCompactHeight) 0.54f else 0.56f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                NoticePill(
                    notice = activeNotice,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                ScrollingLyricsPanel(
                    lyrics = uiState.lyrics,
                    isLoading = uiState.isLoadingLyrics,
                    activeIndexFlow = playbackController.activeLyricIndex,
                    accentColor = palette.accent,
                    isLocalTrack = track.source == AppMode.LOCAL,
                    centered = false,
                    largeType = !isCompactHeight,
                    onSingleTap = null,
                    onDoubleTapSeekTo = onDoubleTapSeek,
                    onRequestNeteaseMatch = onOpenMatchOrQuality,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LandscapeCenteredLyricsContent(
    track: Track,
    uiState: PlayerUiState,
    playbackController: PlaybackController,
    palette: NowPlayingColorPalette,
    isCompactHeight: Boolean,
    activeNotice: String?,
    onSingleTapReturnSplit: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenMatchOrQuality: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val orderIcon = when (uiState.orderMode) {
        PlaybackOrderMode.REPEAT_ONE -> Icons.Rounded.RepeatOne
        PlaybackOrderMode.REPEAT_ALL -> Icons.Rounded.Repeat
        PlaybackOrderMode.SHUFFLE -> Icons.Rounded.Shuffle
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScrollingLyricsPanel(
            lyrics = uiState.lyrics,
            isLoading = uiState.isLoadingLyrics,
            activeIndexFlow = playbackController.activeLyricIndex,
            accentColor = palette.accent,
            isLocalTrack = track.source == AppMode.LOCAL,
            centered = true,
            largeType = !isCompactHeight,
            onSingleTap = onSingleTapReturnSplit,
            onDoubleTapSeekTo = onDoubleTapSeek,
            onRequestNeteaseMatch = onOpenMatchOrQuality,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .weight(1f)
        )

        NoticePill(notice = activeNotice)

        Surface(
            modifier = Modifier
                .widthIn(max = if (isCompactHeight) 440.dp else 490.dp)
                .fillMaxWidth()
                .padding(bottom = if (isCompactHeight) 4.dp else 10.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color.Black.copy(alpha = 0.22f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isCompactHeight) 14.dp else 20.dp,
                        vertical = if (isCompactHeight) 8.dp else 12.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TrackInfoAndHeartRow(
                    track = track,
                    palette = palette,
                    compact = true,
                    onToggleFavorite = { playbackController.toggleCurrentTrackFavorite() }
                )
                IsolatedProgressSection(
                    positionFlow = playbackController.positionMs,
                    durationMs = uiState.durationMs.coerceAtLeast(track.durationMs),
                    accentColor = palette.accent,
                    mutedColor = palette.onBackgroundMuted,
                    onSeekTo = { playbackController.seekTo(it) }
                )
                Spacer(Modifier.height(if (isCompactHeight) 2.dp else 6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "添加到歌单",
                            tint = palette.onBackgroundMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { playbackController.cyclePlaybackOrderMode() }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = orderIcon,
                            contentDescription = uiState.orderMode.label,
                            tint = palette.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { playbackController.skipPrevious() }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "上一曲",
                            tint = palette.onBackground,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Surface(
                        onClick = { playbackController.togglePlayPause() },
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier.size(if (isCompactHeight) 44.dp else 50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (uiState.isBuffering) {
                                CircularProgressIndicator(
                                    color = palette.backgroundBottom,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                                    tint = palette.backgroundBottom,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = { playbackController.skipNext() }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "下一曲",
                            tint = palette.onBackground,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(onClick = onOpenQueue, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = "播放队列",
                            tint = palette.onBackgroundMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = onShareTrack, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "分享歌曲",
                            tint = palette.onBackgroundMuted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
