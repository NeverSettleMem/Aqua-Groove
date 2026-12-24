package com.aqua.groove.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.aqua.groove.core.util.FormatUtils
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track

/**
 * Memory- & scroll-optimized album artwork composable:
 * - Uses standard [AsyncImage] layered over a lightweight gradient placeholder (zero
 *   SubcomposeLayout overhead during LazyColumn / LazyRow / LazyVerticalGrid flinging).
 * - Explicitly downsamples to [decodeSizePx] with RGB_565 (~75% less RAM on modest devices).
 */
@Composable
fun ArtworkImage(
    artworkUri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    iconSize: Dp = 24.dp,
    decodeSizePx: Int = 256
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier.clip(shape),
        contentAlignment = Alignment.Center
    ) {
        ArtworkPlaceholder(modifier = Modifier.fillMaxSize(), iconSize = iconSize)
        if (!artworkUri.isNullOrBlank()) {
            val context = LocalContext.current
            val request = remember(artworkUri, decodeSizePx) {
                ImageRequest.Builder(context)
                    .data(artworkUri)
                    .size(decodeSizePx)
                    .precision(Precision.INEXACT)
                    .allowRgb565(true)
                    .crossfade(if (decodeSizePx > 256) 140 else 0)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ArtworkPlaceholder(modifier: Modifier, iconSize: Dp) {
    val c1 = MaterialTheme.colorScheme.primaryContainer
    val c2 = MaterialTheme.colorScheme.secondaryContainer
    val iconTint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
    val gradientBrush = remember(c1, c2) { Brush.linearGradient(listOf(c1, c2)) }
    Box(
        modifier = modifier.background(gradientBrush),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun PlaylistCoverThumbnail(
    playlist: Playlist,
    modifier: Modifier = Modifier,
    size: Dp? = 62.dp,
    cornerRadius: Dp = 16.dp,
    decodeSizePx: Int = 288
) {
    val shape = RoundedCornerShape(cornerRadius)
    val sizedModifier = if (size != null) modifier.size(size) else modifier
    when {
        playlist.coverUris.size >= 4 -> {
            Column(modifier = sizedModifier.clip(shape)) {
                Row(modifier = Modifier.weight(1f)) {
                    ArtworkImage(playlist.coverUris[0], null, Modifier.weight(1f).fillMaxSize(), 0.dp, 14.dp, 144)
                    ArtworkImage(playlist.coverUris[1], null, Modifier.weight(1f).fillMaxSize(), 0.dp, 14.dp, 144)
                }
                Row(modifier = Modifier.weight(1f)) {
                    ArtworkImage(playlist.coverUris[2], null, Modifier.weight(1f).fillMaxSize(), 0.dp, 14.dp, 144)
                    ArtworkImage(playlist.coverUris[3], null, Modifier.weight(1f).fillMaxSize(), 0.dp, 14.dp, 144)
                }
            }
        }

        playlist.coverUris.isNotEmpty() -> {
            ArtworkImage(
                artworkUri = playlist.coverUris.first(),
                contentDescription = playlist.name,
                modifier = sizedModifier,
                cornerRadius = cornerRadius,
                iconSize = 26.dp,
                decodeSizePx = decodeSizePx
            )
        }

        playlist.isSystemDokiMeki -> {
            Box(
                modifier = sizedModifier
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(Color(0xFFFF7DA8), Color(0xFF28B5F4)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "DokiMeki",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        else -> {
            val c1 = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            val c2 = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
            Box(
                modifier = sizedModifier
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(c1, c2))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun QuickTrackTile(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                modifier = Modifier.size(54.dp),
                cornerRadius = 12.dp,
                iconSize = 20.dp,
                decodeSizePx = 144
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 9.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EditorialTrackCard(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(128.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            ArtworkImage(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 16.dp,
                iconSize = 34.dp,
                decodeSizePx = 300
            )
            if (track.isVip) {
                VipBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }
            if (track.durationMs > 0L) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = FormatUtils.formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EditorialPlaylistCard(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            PlaylistCoverThumbnail(
                playlist = playlist,
                modifier = Modifier.fillMaxSize(),
                size = null,
                cornerRadius = 16.dp,
                decodeSizePx = 320
            )
            if (playlist.trackCount > 0) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                ) {
                    Text(
                        text = "${playlist.trackCount} 首",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (playlist.creatorName.isNotBlank()) {
            Text(
                text = playlist.creatorName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RankedTrackRow(
    rank: Int,
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "%02d".format(rank),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(26.dp)
        )
        Spacer(Modifier.width(8.dp))
        ArtworkImage(
            artworkUri = track.artworkUri,
            contentDescription = track.title,
            modifier = Modifier.size(42.dp),
            cornerRadius = 10.dp,
            iconSize = 18.dp,
            decodeSizePx = 128
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        ) {
            Text(
                text = "${track.playCount} 次",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun TrackRowItem(
    track: Track,
    isCurrentPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isCurrentPlaying) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            Color.Transparent
        },
        label = "track_row_bg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isCurrentPlaying) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(8.dp))
        }
        ArtworkImage(
            artworkUri = track.artworkUri,
            contentDescription = track.title,
            modifier = Modifier.size(46.dp),
            cornerRadius = 11.dp,
            iconSize = 20.dp,
            decodeSizePx = 128
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isCurrentPlaying) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isCurrentPlaying) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isVip) VipBadge()
                if (track.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "DokiMeki",
                        tint = Color(0xFFE84C6F),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.artistAndAlbum,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        if (track.durationMs > 0L) {
            Text(
                text = FormatUtils.formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "更多",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun VipBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(5.dp),
        color = Color(0xFFD9383A).copy(alpha = 0.92f)
    ) {
        Text(
            text = "VIP",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}
