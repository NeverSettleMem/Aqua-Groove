package com.aqua.groove.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track
import com.aqua.groove.ui.components.PlaylistCoverThumbnail
import com.aqua.groove.ui.components.TrackRowItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Playlist detail screen with pull-to-refresh and off-main-thread real-time search.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    tracks: List<Track>,
    isLoading: Boolean,
    errorMessage: String?,
    currentTrackId: String?,
    bottomOverlayPadding: PaddingValues,
    onBack: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onTrackMoreClick: ((Track) -> Unit)?
) {
    var searchVisible by remember(playlist.id) { mutableStateOf(false) }
    var searchQuery by remember(playlist.id) { mutableStateOf("") }

    BackHandler(enabled = searchVisible) {
        searchVisible = false
        searchQuery = ""
    }

    val filteredTracks by produceState(initialValue = tracks, key1 = tracks, key2 = searchQuery) {
        value = withContext(Dispatchers.Default) {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                tracks
            } else {
                tracks.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.artist.contains(q, ignoreCase = true) ||
                        it.album.contains(q, ignoreCase = true)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    searchVisible = !searchVisible
                    if (!searchVisible) searchQuery = ""
                }
            ) {
                Icon(
                    imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "搜索歌单曲目"
                )
            }
        }

        AnimatedVisibility(visible = searchVisible) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜索歌单内的歌曲、歌手、专辑...", style = MaterialTheme.typography.bodyMedium) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 8.dp)
            )
        }

        if (!searchVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlaylistCoverThumbnail(playlist = playlist, size = 80.dp, cornerRadius = 18.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = buildString {
                            append("共 ${if (tracks.isNotEmpty()) tracks.size else playlist.trackCount} 首")
                            if (playlist.creatorName.isNotBlank()) append(" · ${playlist.creatorName}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks, 0) },
                        enabled = tracks.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("播放全部", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        } else if (searchQuery.isNotBlank()) {
            Text(
                text = "匹配到 ${filteredTracks.size} 首歌曲",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        val contentBody: @Composable () -> Unit = {
            when {
                isLoading && tracks.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }
                errorMessage != null -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                filteredTracks.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text(
                        text = when {
                            searchQuery.isNotBlank() -> "歌单内未找到包含「${searchQuery.trim()}」的曲目"
                            playlist.isSystemDokiMeki -> "在播放界面点击红心，即可将本地歌曲加入 DokiMeki"
                            else -> "该歌单暂时没有歌曲"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = bottomOverlayPadding.calculateBottomPadding() + 18.dp
                        )
                    ) {
                        itemsIndexed(
                            items = filteredTracks,
                            key = { idx, t -> "${t.id}_$idx" },
                            contentType = { _, _ -> "detail_track_row" }
                        ) { index, track ->
                            TrackRowItem(
                                track = track,
                                isCurrentPlaying = track.id == currentTrackId,
                                onClick = {
                                    val realIndex = if (searchQuery.isBlank()) {
                                        index
                                    } else {
                                        tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    }
                                    onPlayTracks(tracks, realIndex)
                                },
                                onMoreClick = onTrackMoreClick?.let { cb -> { cb(track) } }
                            )
                            if (index < filteredTracks.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 66.dp, end = 12.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (onRefresh != null) {
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                contentBody()
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                contentBody()
            }
        }
    }
}
