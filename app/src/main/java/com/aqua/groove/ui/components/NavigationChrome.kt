package com.aqua.groove.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aqua.groove.domain.model.Track
import com.aqua.groove.ui.adaptive.AdaptiveLayoutMode
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import kotlinx.coroutines.flow.StateFlow

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "主页", Icons.Rounded.Home),
    SEARCH("search", "搜索", Icons.Rounded.Search),
    PLAYLISTS("playlists", "歌单", Icons.AutoMirrored.Rounded.PlaylistPlay),
    SETTINGS("settings", "设置", Icons.Rounded.Settings)
}

/**
 * Unified Shadowless Floating Bottom Dock with Larger Centered Circular Cover Hub (84dp):
 * - Phone Portrait: full-width capsule with 14dp margins.
 * - Landscape & Tablet: adaptively narrows based on viewport width so the bar stays balanced
 *   and ergonomic instead of over-stretching on wide screens.
 * - Center 84dp circular artwork disc: top half expands NowPlaying (`^`), hairline divider,
 *   bottom half toggles Play (`▷`) / Pause (`||`) in soft translucent gray.
 */
@Composable
fun AquaUnifiedBottomDock(
    currentRoute: String?,
    currentTrack: Track?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    durationMs: Long,
    positionFlow: StateFlow<Long>,
    layoutMode: AdaptiveLayoutMode,
    onSelectDestination: (TopLevelDestination) -> Unit,
    onExpandPlayer: () -> Unit,
    onPlayPauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalAdaptiveLayout.current
    val horizontalMargin = if (layoutMode == AdaptiveLayoutMode.PHONE_PORTRAIT) 14.dp else 20.dp
    val maxDockWidth = when (layoutMode) {
        AdaptiveLayoutMode.PHONE_PORTRAIT -> 600.dp
        AdaptiveLayoutMode.TABLET_PORTRAIT -> (adaptive.windowWidthDp * 0.72f).coerceIn(380.dp, 520.dp)
        AdaptiveLayoutMode.PHONE_LANDSCAPE -> (adaptive.windowWidthDp * 0.60f).coerceIn(390.dp, 520.dp)
        AdaptiveLayoutMode.TABLET_LANDSCAPE -> (adaptive.windowWidthDp * 0.50f).coerceIn(430.dp, 560.dp)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = horizontalMargin)
            .padding(top = 2.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxDockWidth)
                .fillMaxWidth()
                .height(86.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(29.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockNavItem(
                        destination = TopLevelDestination.HOME,
                        selected = currentRoute == TopLevelDestination.HOME.route,
                        onClick = { onSelectDestination(TopLevelDestination.HOME) },
                        modifier = Modifier.weight(1f)
                    )
                    DockNavItem(
                        destination = TopLevelDestination.SEARCH,
                        selected = currentRoute == TopLevelDestination.SEARCH.route,
                        onClick = { onSelectDestination(TopLevelDestination.SEARCH) },
                        modifier = Modifier.weight(1f)
                    )

                    // Breathing gap around the enlarged 84dp centered circular artwork hub
                    Spacer(modifier = Modifier.width(92.dp))

                    DockNavItem(
                        destination = TopLevelDestination.PLAYLISTS,
                        selected = currentRoute == TopLevelDestination.PLAYLISTS.route,
                        onClick = { onSelectDestination(TopLevelDestination.PLAYLISTS) },
                        modifier = Modifier.weight(1f)
                    )
                    DockNavItem(
                        destination = TopLevelDestination.SETTINGS,
                        selected = currentRoute == TopLevelDestination.SETTINGS.route,
                        onClick = { onSelectDestination(TopLevelDestination.SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            CenterPlayerHub(
                track = currentTrack,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                durationMs = durationMs,
                positionFlow = positionFlow,
                onExpandPlayer = onExpandPlayer,
                onPlayPauseClick = onPlayPauseClick
            )
        }
    }
}

@Composable
private fun DockNavItem(
    destination: TopLevelDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "dock_item_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "dock_item_fg"
    )

    Box(
        modifier = modifier
            .height(46.dp)
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(pillBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = destination.label,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = destination.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CenterPlayerHub(
    track: Track?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    durationMs: Long,
    positionFlow: StateFlow<Long>,
    onExpandPlayer: () -> Unit,
    onPlayPauseClick: () -> Unit
) {
    val hasTrack = track != null
    val softGraySymbol = if (hasTrack) {
        Color(0xFFDFE3E9).copy(alpha = 0.80f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    }
    val faintDividerColor = if (hasTrack) {
        Color(0xFFE6E9EE).copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
    }

    Box(
        modifier = Modifier.size(84.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            if (track != null) {
                ArtworkImage(
                    artworkUri = track.artworkUri,
                    contentDescription = track.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 42.dp,
                    iconSize = 24.dp,
                    decodeSizePx = 224
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.24f))
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Top Half: Expand NowPlaying button (^)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .semantics { contentDescription = "展开播放页" }
                        .clickable(
                            enabled = hasTrack,
                            role = Role.Button,
                            onClick = onExpandPlayer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(width = 18.dp, height = 10.dp)
                    ) {
                        val chevron = Path().apply {
                            moveTo(size.width * 0.12f, size.height * 0.78f)
                            lineTo(size.width * 0.50f, size.height * 0.22f)
                            lineTo(size.width * 0.88f, size.height * 0.78f)
                        }
                        drawPath(
                            path = chevron,
                            color = softGraySymbol,
                            style = Stroke(
                                width = 2.1.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                // Center Hairline Divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(faintDividerColor)
                )

                // Bottom Half: Play (▷) / Pause (||) toggle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .semantics { contentDescription = if (isPlaying) "暂停播放" else "开始播放" }
                        .clickable(
                            enabled = hasTrack,
                            role = Role.Button,
                            onClick = onPlayPauseClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(bottom = 3.dp)
                                .size(15.dp),
                            strokeWidth = 1.9.dp,
                            color = softGraySymbol
                        )
                    } else {
                        Canvas(
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .size(17.dp)
                        ) {
                            if (isPlaying) {
                                val strokePx = 2.3.dp.toPx()
                                val leftX = size.width * 0.30f
                                val rightX = size.width * 0.70f
                                val topY = size.height * 0.16f
                                val bottomY = size.height * 0.84f
                                drawLine(
                                    color = softGraySymbol,
                                    start = Offset(leftX, topY),
                                    end = Offset(leftX, bottomY),
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = softGraySymbol,
                                    start = Offset(rightX, topY),
                                    end = Offset(rightX, bottomY),
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round
                                )
                            } else {
                                val triangle = Path().apply {
                                    moveTo(size.width * 0.24f, size.height * 0.14f)
                                    lineTo(size.width * 0.86f, size.height * 0.50f)
                                    lineTo(size.width * 0.24f, size.height * 0.86f)
                                    close()
                                }
                                drawPath(
                                    path = triangle,
                                    color = softGraySymbol,
                                    style = Stroke(
                                        width = 2.0.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        HubProgressRing(
            hasTrack = hasTrack,
            durationMs = durationMs.coerceAtLeast(track?.durationMs ?: 0L),
            positionFlow = positionFlow
        )
    }
}

@Composable
private fun HubProgressRing(
    hasTrack: Boolean,
    durationMs: Long,
    positionFlow: StateFlow<Long>
) {
    val pos by positionFlow.collectAsState()
    val progress = if (hasTrack && durationMs > 0L) (pos.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val ringBaseColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
    val ringActiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = 1.9.dp.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, size.height - strokePx)

        drawArc(
            color = ringBaseColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx)
        )
        if (progress > 0f) {
            drawArc(
                color = ringActiveColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}
