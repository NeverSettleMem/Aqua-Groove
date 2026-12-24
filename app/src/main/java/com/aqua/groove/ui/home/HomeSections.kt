package com.aqua.groove.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.aqua.groove.core.util.AquaQuote
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.NeteaseUser
import com.aqua.groove.domain.model.NeteaseVipTier
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track
import com.aqua.groove.ui.components.EditorialPlaylistCard
import com.aqua.groove.ui.components.EditorialTrackCard
import com.aqua.groove.ui.components.QuickTrackTile
import com.aqua.groove.ui.components.RankedTrackRow

/**
 * Top-right circular user avatar with tier-colored outer ring:
 * - SVIP (黑胶SVIP): Gold ring
 * - VIP (黑胶VIP / VIP): Red ring
 * - Normal / Not logged in / Local Mode: Gray ring
 */
@Composable
internal fun HomeAvatarRingButton(
    appMode: AppMode,
    neteaseUser: NeteaseUser?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tier = if (appMode == AppMode.ONLINE) {
        neteaseUser?.vipTier ?: NeteaseVipTier.NORMAL
    } else {
        NeteaseVipTier.NORMAL
    }

    val ringBrush = remember(tier) {
        when (tier) {
            NeteaseVipTier.SVIP -> Brush.linearGradient(
                listOf(Color(0xFFFFE082), Color(0xFFF5B82E), Color(0xFFD49217))
            )
            NeteaseVipTier.VIP -> Brush.linearGradient(
                listOf(Color(0xFFFF5252), Color(0xFFE53935), Color(0xFFC62828))
            )
            NeteaseVipTier.NORMAL -> Brush.linearGradient(
                listOf(Color(0xFFA6ABB2), Color(0xFF8E939A))
            )
        }
    }

    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(width = 2.6.dp, brush = ringBrush, shape = CircleShape)
            .padding(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (appMode == AppMode.ONLINE && neteaseUser != null && neteaseUser.avatarUrl.isNotBlank()) {
            val request = remember(neteaseUser.avatarUrl) {
                ImageRequest.Builder(context)
                    .data(neteaseUser.avatarUrl)
                    .size(128)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = neteaseUser.nickname,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = if (appMode == AppMode.ONLINE) Icons.Rounded.Person else Icons.Rounded.MusicNote,
                contentDescription = if (appMode == AppMode.ONLINE) "网易云账号" else "本地音乐菜单",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Fully transparent editorial hero displaying today's date, weekday, and a curated Aqua quote.
 * Text colors automatically adapt to Light and Dark themes via `MaterialTheme.colorScheme.onBackground`.
 * Tapping gently cycles to the next Aqua quote.
 */
@Composable
internal fun TransparentDateQuoteHero(
    dateText: String,
    weekdayText: String,
    quote: AquaQuote,
    isBusy: Boolean,
    busyHint: String,
    horizontalPadding: Dp,
    onCycleQuote: () -> Unit
) {
    val primaryTextColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
    val subtleTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.54f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCycleQuote
            )
            .padding(horizontal = horizontalPadding + 6.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = dateText,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            ),
            color = primaryTextColor,
            textAlign = TextAlign.Center
        )

        Text(
            text = weekdayText,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp
            ),
            color = secondaryTextColor,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(4.dp))

        AnimatedContent(
            targetState = quote,
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
            label = "aqua_daily_quote"
        ) { currentQuote ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = currentQuote.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 23.sp
                    ),
                    color = primaryTextColor.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center
                )
                if (currentQuote.subline.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = currentQuote.subline,
                        style = MaterialTheme.typography.labelSmall,
                        color = subtleTextColor,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (isBusy) {
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.8.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = busyHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor
                )
            }
        }
    }
}

@Composable
internal fun QuickGridSection(
    title: String,
    tracks: List<Track>,
    columns: Int = 2,
    horizontalPadding: Dp = 18.dp,
    onPlay: (List<Track>, Int) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = horizontalPadding)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tracks.chunked(columns).forEachIndexed { rowIdx, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEachIndexed { colIdx, track ->
                        val flatIndex = rowIdx * columns + colIdx
                        QuickTrackTile(
                            track = track,
                            onClick = { onPlay(tracks, flatIndex) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorialTrackStrip(
    title: String,
    tracks: List<Track>,
    horizontalPadding: Dp = 18.dp,
    onPlay: (List<Track>, Int) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = tracks,
                key = { _, t -> "${title}_${t.id}" },
                contentType = { _, _ -> "track_card" }
            ) { index, track ->
                EditorialTrackCard(track = track, onClick = { onPlay(tracks, index) })
            }
        }
    }
}

@Composable
internal fun EditorialPlaylistStrip(
    title: String,
    playlists: List<Playlist>,
    horizontalPadding: Dp = 18.dp,
    onOpenPlaylist: (Playlist) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = playlists,
                key = { _, p -> "${title}_${p.id}" },
                contentType = { _, _ -> "playlist_card" }
            ) { _, playlist ->
                EditorialPlaylistCard(
                    playlist = playlist,
                    onClick = { onOpenPlaylist(playlist) },
                    modifier = Modifier.width(128.dp)
                )
            }
        }
    }
}

@Composable
internal fun RankedChartSection(
    title: String,
    tracks: List<Track>,
    horizontalPadding: Dp = 18.dp,
    onPlay: (List<Track>, Int) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = horizontalPadding)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                tracks.forEachIndexed { idx, track ->
                    RankedTrackRow(rank = idx + 1, track = track, onClick = { onPlay(tracks, idx) })
                    if (idx < tracks.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecommendedPlaylistGrid(
    title: String,
    playlists: List<Playlist>,
    columns: Int = 2,
    horizontalPadding: Dp = 18.dp,
    onOpenPlaylist: (Playlist) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = horizontalPadding)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            playlists.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { pl ->
                        EditorialPlaylistCard(
                            playlist = pl,
                            onClick = { onOpenPlaylist(pl) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptyActionCard(
    title: String,
    subtitle: String,
    buttonText: String,
    horizontalPadding: Dp = 18.dp,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onClick) { Text(buttonText, style = MaterialTheme.typography.labelMedium) }
        }
    }
}
