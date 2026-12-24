package com.aqua.groove.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aqua.groove.core.util.FormatUtils
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.AudioQuality
import com.aqua.groove.domain.model.PlaybackOrderMode
import com.aqua.groove.domain.model.Track
import com.aqua.groove.playback.PlayerUiState
import com.aqua.groove.ui.components.ArtworkImage
import com.aqua.groove.ui.components.AudioQualityIcon
import com.aqua.groove.ui.components.VipBadge
import com.aqua.groove.ui.theme.NowPlayingColorPalette
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

@Composable
internal fun CoverArtworkCard(
    artworkUri: String?,
    title: String,
    size: Dp,
    cornerRadius: Dp = 24.dp,
    onClick: () -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit
) {
    val density = LocalDensity.current
    val triggerThresholdPx = remember(density) { with(density) { 64.dp.toPx() } }
    val latestSwipeNext by rememberUpdatedState(onSwipeNext)
    val latestSwipePrevious by rememberUpdatedState(onSwipePrevious)

    var isDragging by remember { mutableStateOf(false) }
    var rawDragX by remember { mutableFloatStateOf(0f) }

    val displayOffsetX by animateFloatAsState(
        targetValue = if (isDragging) (rawDragX * 0.55f).coerceIn(-180f, 180f) else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "cover_swipe_offset"
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                translationX = displayOffsetX
                alpha = (1f - abs(displayOffsetX) / 480f).coerceIn(0.68f, 1f)
            }
            .shadow(20.dp, RoundedCornerShape(cornerRadius), clip = false)
            .clip(RoundedCornerShape(cornerRadius))
            .pointerInput(triggerThresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        rawDragX = 0f
                    },
                    onDragCancel = {
                        isDragging = false
                        rawDragX = 0f
                    },
                    onDragEnd = {
                        val total = rawDragX
                        isDragging = false
                        rawDragX = 0f
                        when {
                            total <= -triggerThresholdPx -> latestSwipeNext()
                            total >= triggerThresholdPx -> latestSwipePrevious()
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        rawDragX += dragAmount
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        ArtworkImage(
            artworkUri = artworkUri,
            contentDescription = title,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = cornerRadius,
            iconSize = (size * 0.28f).coerceIn(36.dp, 76.dp),
            decodeSizePx = 720
        )
    }
}

@Composable
internal fun NoticePill(
    notice: String?,
    modifier: Modifier = Modifier
) {
    if (notice != null) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.Black.copy(alpha = 0.34f),
            modifier = modifier.padding(bottom = 6.dp)
        ) {
            Text(
                text = notice,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
internal fun TrackInfoAndHeartRow(
    track: Track,
    palette: NowPlayingColorPalette,
    compact: Boolean,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = track.title,
                    style = (if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium)
                        .copy(fontWeight = FontWeight.Bold),
                    color = palette.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isVip) VipBadge()
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = track.artistAndAlbum,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(if (compact) 36.dp else 44.dp)
        ) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "红心收藏",
                tint = if (track.isFavorite) Color(0xFFFF5C87) else palette.onBackground,
                modifier = Modifier.size(if (compact) 21.dp else 25.dp)
            )
        }
    }
}

/**
 * 5-button transport row:
 * [3-State Order (单曲循环 / 列表循环 / 随机播放)] [Prev] [Play/Pause] [Next] [Playback Queue]
 */
@Composable
internal fun TransportButtonsRow(
    uiState: PlayerUiState,
    palette: NowPlayingColorPalette,
    compact: Boolean,
    onCycleOrderMode: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val playBtnSize = if (compact) 46.dp else 62.dp
    val skipBtnSize = if (compact) 38.dp else 48.dp
    val skipIconSize = if (compact) 26.dp else 34.dp
    val sideIconSize = if (compact) 19.dp else 22.dp

    val orderIcon = when (uiState.orderMode) {
        PlaybackOrderMode.REPEAT_ONE -> Icons.Rounded.RepeatOne
        PlaybackOrderMode.REPEAT_ALL -> Icons.Rounded.Repeat
        PlaybackOrderMode.SHUFFLE -> Icons.Rounded.Shuffle
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onCycleOrderMode, modifier = Modifier.size(skipBtnSize)) {
            Icon(
                imageVector = orderIcon,
                contentDescription = uiState.orderMode.label,
                tint = palette.accent,
                modifier = Modifier.size(sideIconSize)
            )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(skipBtnSize)) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "上一曲",
                tint = palette.onBackground,
                modifier = Modifier.size(skipIconSize)
            )
        }
        Surface(
            onClick = onPlayPause,
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier.size(playBtnSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (uiState.isBuffering) {
                    CircularProgressIndicator(
                        color = palette.backgroundBottom,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(if (compact) 20.dp else 26.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                        tint = palette.backgroundBottom,
                        modifier = Modifier.size(if (compact) 26.dp else 34.dp)
                    )
                }
            }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(skipBtnSize)) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "下一曲",
                tint = palette.onBackground,
                modifier = Modifier.size(skipIconSize)
            )
        }
        IconButton(onClick = onOpenQueue, modifier = Modifier.size(skipBtnSize)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                contentDescription = "当前播放队列",
                tint = palette.onBackgroundMuted,
                modifier = Modifier.size(sideIconSize + 2.dp)
            )
        }
    }
}

/**
 * 3-button bottom utility row:
 * [Add to Playlist] [Audio Quality Tier Icon (Online) / Match Lyrics (Local)] [Share]
 */
@Composable
internal fun UtilityActionsRow(
    track: Track,
    currentAudioQuality: AudioQuality,
    palette: NowPlayingColorPalette,
    compact: Boolean,
    onAddToPlaylist: () -> Unit,
    onOpenMatchOrQuality: () -> Unit,
    onShareTrack: () -> Unit
) {
    val btnSize = if (compact) 34.dp else 44.dp
    val iconSize = if (compact) 18.dp else 22.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (compact) 0.dp else 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(btnSize)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                contentDescription = if (track.source == AppMode.LOCAL) "添加到本地歌单" else "添加到网易云歌单",
                tint = palette.onBackgroundMuted,
                modifier = Modifier.size(iconSize + 1.dp)
            )
        }
        if (track.source == AppMode.LOCAL) {
            IconButton(onClick = onOpenMatchOrQuality, modifier = Modifier.size(btnSize)) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "匹配网易云封面与歌词",
                    tint = palette.onBackgroundMuted,
                    modifier = Modifier.size(iconSize)
                )
            }
        } else {
            IconButton(onClick = onOpenMatchOrQuality, modifier = Modifier.size(btnSize)) {
                AudioQualityIcon(
                    quality = currentAudioQuality,
                    tint = palette.onBackgroundMuted,
                    compact = compact
                )
            }
        }
        IconButton(onClick = onShareTrack, modifier = Modifier.size(btnSize)) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "分享歌曲",
                tint = palette.onBackgroundMuted,
                modifier = Modifier.size(iconSize - 1.dp)
            )
        }
    }
}

@Composable
internal fun IsolatedProgressSection(
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    accentColor: Color,
    mutedColor: Color,
    onSeekTo: (Long) -> Unit
) {
    val livePos by positionFlow.collectAsState()
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val latestDuration by rememberUpdatedState(safeDuration)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)

    val fraction = if (dragging) dragFraction else (livePos.toFloat() / safeDuration).coerceIn(0f, 1f)
    val displayPos = if (dragging) (dragFraction * safeDuration).toLong() else livePos

    val thumbRadius by animateDpAsState(
        targetValue = if (dragging) 9.dp else 6.5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "seek_thumb_radius"
    )
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 6.dp else 4.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "seek_track_height"
    )

    val density = LocalDensity.current
    val horizontalPadPx = remember(density) { with(density) { 14.dp.toPx() } }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .systemGestureExclusion()
                .pointerInput(horizontalPadPx) {
                    fun calcFraction(x: Float): Float {
                        val usableWidth = (size.width - horizontalPadPx * 2f).coerceAtLeast(1f)
                        return ((x - horizontalPadPx) / usableWidth).coerceIn(0f, 1f)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        dragging = true
                        dragFraction = calcFraction(down.position.x)

                        val pointerId = down.id
                        var completed = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                dragFraction = calcFraction(change.position.x)
                                change.consume()
                                completed = true
                                break
                            }
                            dragFraction = calcFraction(change.position.x)
                            change.consume()
                        }

                        val targetMs = (dragFraction * latestDuration).toLong()
                        dragging = false
                        if (completed) {
                            latestOnSeekTo(targetMs)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            ) {
                val startX = horizontalPadPx
                val endX = (size.width - horizontalPadPx).coerceAtLeast(startX + 1f)
                val cy = size.height / 2f
                val activeX = startX + (endX - startX) * fraction
                val strokePx = trackHeight.toPx()

                drawLine(
                    color = Color.White.copy(alpha = 0.24f),
                    start = Offset(startX, cy),
                    end = Offset(endX, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
                if (activeX > startX) {
                    drawLine(
                        color = accentColor,
                        start = Offset(startX, cy),
                        end = Offset(activeX, cy),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius.toPx(),
                    center = Offset(activeX, cy)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = FormatUtils.formatDuration(displayPos),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor
            )
            Text(
                text = FormatUtils.formatDuration(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor
            )
        }
    }
}
