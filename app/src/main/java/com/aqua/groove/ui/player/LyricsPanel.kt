package com.aqua.groove.ui.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aqua.groove.domain.model.LyricLine
import kotlinx.coroutines.flow.StateFlow

/**
 * Butter-smooth synced bilingual scrolling lyrics panel:
 * - Constant layout metrics (fontSize/lineHeight never jump on active line change) with GPU-only
 *   `graphicsLayer` scale & alpha emphasis -> zero layout jitter during scroll!
 * - Pixel-accurate cubic-eased `animateScrollBy` centering with a 2.6s manual-drag cooldown.
 * - Zero competing tap interceptor on `LazyColumn` itself so vertical dragging in BOTH portrait
 *   and landscape always responds immediately and smoothly.
 */
@Composable
internal fun ScrollingLyricsPanel(
    lyrics: List<LyricLine>,
    isLoading: Boolean,
    activeIndexFlow: StateFlow<Int>,
    accentColor: Color,
    isLocalTrack: Boolean,
    centered: Boolean,
    largeType: Boolean,
    onSingleTap: (() -> Unit)?,
    onDoubleTapSeekTo: (Long) -> Unit,
    onRequestNeteaseMatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeIndex by activeIndexFlow.collectAsState()
    val listState = rememberLazyListState()
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start
    val horizontalAlign = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val scaleOrigin = if (centered) TransformOrigin(0.5f, 0.5f) else TransformOrigin(0f, 0.5f)

    // Track manual drag cooldown so auto-scroll never fights the user's finger
    var lastManualDragFinishedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress && lastManualDragFinishedAt == -1L) {
            lastManualDragFinishedAt = System.currentTimeMillis()
        } else if (listState.isScrollInProgress) {
            lastManualDragFinishedAt = -1L
        }
    }

    LaunchedEffect(activeIndex, lyrics.size) {
        if (activeIndex !in lyrics.indices) return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (lastManualDragFinishedAt > 0L && now - lastManualDragFinishedAt < 2600L) return@LaunchedEffect

        val layoutInfo = listState.layoutInfo
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        if (viewportHeight <= 0) {
            listState.scrollToItem((activeIndex - 2).coerceAtLeast(0))
            return@LaunchedEffect
        }

        val targetAnchor = layoutInfo.viewportStartOffset + (viewportHeight * 0.40f)
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIndex }
        if (visibleItem != null) {
            val itemCenter = visibleItem.offset + visibleItem.size / 2f
            val delta = itemCenter - targetAnchor
            if (kotlin.math.abs(delta) > 4f) {
                listState.animateScrollBy(
                    value = delta,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
        } else {
            val offsetFromTop = -(viewportHeight * 0.34f).toInt()
            listState.animateScrollToItem(index = activeIndex, scrollOffset = offsetFromTop)
        }
    }

    when {
        isLoading -> {
            Box(
                modifier = modifier.then(
                    if (onSingleTap != null) {
                        Modifier.pointerInput(Unit) { detectTapGestures(onTap = { onSingleTap() }) }
                    } else Modifier
                ),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp)) }
        }

        lyrics.isEmpty() -> {
            Column(
                modifier = modifier.then(
                    if (onSingleTap != null) {
                        Modifier.pointerInput(Unit) { detectTapGestures(onTap = { onSingleTap() }) }
                    } else Modifier
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "暂无滚动歌词",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isLocalTrack) "可从网易云在线匹配封面与歌词" else "该曲目暂无歌词或为纯音乐",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.62f),
                    textAlign = TextAlign.Center
                )
                if (isLocalTrack) {
                    Spacer(Modifier.height(14.dp))
                    FilledTonalButton(onClick = onRequestNeteaseMatch) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("匹配网易云封面与歌词", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        else -> {
            val baseFontSize = if (largeType) 20.sp else 16.sp
            val baseLineHeight = if (largeType) 28.sp else 23.sp
            val translationFontSize = if (largeType) 14.5.sp else 12.5.sp

            BoxWithConstraints(modifier = modifier) {
                val verticalPad = (maxHeight * 0.34f).coerceIn(56.dp, 160.dp)

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = verticalPad),
                    verticalArrangement = Arrangement.spacedBy(if (largeType) 18.dp else 14.dp)
                ) {
                    itemsIndexed(
                        items = lyrics,
                        key = { idx, line -> "${line.timeMs}_$idx" },
                        contentType = { _, _ -> "lyric_line" }
                    ) { index, line ->
                        val isActive = index == activeIndex
                        val emphasisScale by animateFloatAsState(
                            targetValue = if (isActive) 1.06f else 0.94f,
                            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                            label = "lyric_scale"
                        )
                        val emphasisAlpha by animateFloatAsState(
                            targetValue = if (isActive) 1f else 0.42f,
                            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                            label = "lyric_alpha"
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .pointerInput(line.timeMs, onSingleTap != null) {
                                    detectTapGestures(
                                        onTap = onSingleTap?.let { cb -> { cb() } },
                                        onDoubleTap = { onDoubleTapSeekTo(line.timeMs) }
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .graphicsLayer {
                                    scaleX = emphasisScale
                                    scaleY = emphasisScale
                                    alpha = emphasisAlpha
                                    transformOrigin = scaleOrigin
                                },
                            horizontalAlignment = horizontalAlign
                        ) {
                            Text(
                                text = line.text,
                                fontSize = baseFontSize,
                                lineHeight = baseLineHeight,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White,
                                textAlign = textAlign,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!line.translation.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = line.translation,
                                    fontSize = translationFontSize,
                                    color = if (isActive) accentColor else Color.White.copy(alpha = 0.72f),
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
