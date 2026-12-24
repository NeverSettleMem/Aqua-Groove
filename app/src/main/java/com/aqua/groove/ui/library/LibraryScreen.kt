package com.aqua.groove.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aqua.groove.data.remote.OnlineMusicRepository
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track

/**
 * Library entry screen routing strictly between [LocalLibraryContent] and [OnlineLibraryContent]
 * to keep Local and Netease Cloud modes cleanly separated.
 */
@Composable
fun LibraryScreen(
    appMode: AppMode,
    localTracks: List<Track>,
    onlineRepository: OnlineMusicRepository,
    currentTrackId: String?,
    bottomOverlayPadding: PaddingValues,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit
) {
    if (appMode == AppMode.LOCAL) {
        LocalLibraryContent(
            tracks = localTracks,
            currentTrackId = currentTrackId,
            bottomOverlayPadding = bottomOverlayPadding,
            onPlayTracks = onPlayTracks,
            onTrackMoreClick = onTrackMoreClick
        )
    } else {
        OnlineLibraryContent(
            onlineRepository = onlineRepository,
            currentTrackId = currentTrackId,
            bottomOverlayPadding = bottomOverlayPadding,
            onPlayTracks = onPlayTracks,
            onTrackMoreClick = onTrackMoreClick,
            onOpenPlaylist = onOpenPlaylist
        )
    }
}

@Composable
internal fun PillSegmentBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, title ->
                    val selected = idx == selectedIndex
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        label = "seg_bg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillBg)
                            .clickable { onSelect(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
