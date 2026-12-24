package com.aqua.groove.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aqua.groove.domain.model.Track
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import com.aqua.groove.ui.components.ArtworkImage
import com.aqua.groove.ui.components.TrackRowItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class LocalSortOrder(val label: String) {
    TITLE("按歌名"),
    RECENT("按添加时间"),
    DURATION("按时长"),
    MOST_PLAYED("按播放次数")
}

/**
 * Merged Search + Local Library screen:
 * Performs search filtering, sorting, and grouping off the Main thread (`Dispatchers.Default`)
 * with zero-allocation case-insensitive comparisons so even 2,000+ local libraries stay 60fps.
 */
@Composable
internal fun LocalLibraryContent(
    tracks: List<Track>,
    currentTrackId: String?,
    bottomOverlayPadding: PaddingValues,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onTrackMoreClick: (Track) -> Unit
) {
    val adaptive = LocalAdaptiveLayout.current
    val horizontalPad = adaptive.horizontalContentPadding
    val tabs = remember { listOf("歌曲", "艺术家", "专辑", "流派") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(LocalSortOrder.TITLE) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedGroupName by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = selectedGroupName != null) {
        selectedGroupName = null
    }

    val filteredSortedTracks by produceState(
        initialValue = tracks,
        key1 = tracks,
        key2 = searchQuery,
        key3 = sortOrder
    ) {
        value = withContext(Dispatchers.Default) {
            val q = searchQuery.trim()
            val filtered = if (q.isEmpty()) {
                tracks
            } else {
                tracks.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.artist.contains(q, ignoreCase = true) ||
                        it.album.contains(q, ignoreCase = true)
                }
            }
            when (sortOrder) {
                LocalSortOrder.TITLE -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
                LocalSortOrder.RECENT -> filtered.sortedByDescending { it.dateAddedSec }
                LocalSortOrder.DURATION -> filtered.sortedByDescending { it.durationMs }
                LocalSortOrder.MOST_PLAYED -> filtered.sortedByDescending { it.playCount }
            }
        }
    }

    val groupedEntries by produceState<List<Pair<String, List<Track>>>>(
        initialValue = emptyList(),
        key1 = filteredSortedTracks,
        key2 = selectedTab
    ) {
        value = if (selectedTab == 0) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                val map = when (selectedTab) {
                    1 -> filteredSortedTracks.groupBy { it.artist }
                    2 -> filteredSortedTracks.groupBy { it.album }
                    3 -> filteredSortedTracks.groupBy { it.genre }
                    else -> emptyMap()
                }
                map.entries
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.key })
                    .map { it.key to it.value }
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
                .padding(horizontal = horizontalPad, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedGroupName != null) {
                IconButton(onClick = { selectedGroupName = null }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = selectedGroupName.orEmpty(),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    text = "搜索",
                    style = MaterialTheme.typography.displaySmall,
                    maxLines = 1
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "${filteredSortedTracks.size} 首",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
            }

            Box {
                IconButton(onClick = { sortMenuExpanded = true }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "排序", modifier = Modifier.size(22.dp))
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    LocalSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                sortOrder = order
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("搜索歌曲、歌手、专辑...", style = MaterialTheme.typography.bodyMedium) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(18.dp))
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad)
                .padding(bottom = 8.dp)
        )

        if (selectedGroupName == null) {
            PillSegmentBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                onSelect = {
                    selectedTab = it
                    selectedGroupName = null
                },
                modifier = Modifier.padding(horizontal = horizontalPad, vertical = 4.dp)
            )
        }

        val activeList = remember(selectedGroupName, groupedEntries, filteredSortedTracks) {
            if (selectedGroupName != null) {
                groupedEntries.firstOrNull { it.first == selectedGroupName }?.second.orEmpty()
            } else {
                filteredSortedTracks
            }
        }

        if (selectedTab == 0 || selectedGroupName != null) {
            if (activeList.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(
                        text = "暂无符合条件的本地歌曲",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalPad - 6.dp,
                        end = horizontalPad - 6.dp,
                        top = 8.dp,
                        bottom = bottomOverlayPadding.calculateBottomPadding() + 18.dp
                    )
                ) {
                    itemsIndexed(
                        items = activeList,
                        key = { _, track -> track.id },
                        contentType = { _, _ -> "local_track_row" }
                    ) { index, track ->
                        TrackRowItem(
                            track = track,
                            isCurrentPlaying = track.id == currentTrackId,
                            onClick = { onPlayTracks(activeList, index) },
                            onMoreClick = { onTrackMoreClick(track) }
                        )
                        if (index < activeList.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp, end = 12.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = 8.dp,
                    bottom = bottomOverlayPadding.calculateBottomPadding() + 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = groupedEntries,
                    key = { it.first },
                    contentType = { "local_group_row" }
                ) { (name, groupTracks) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedGroupName = name },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                artworkUri = groupTracks.firstNotNullOfOrNull { it.artworkUri },
                                contentDescription = name,
                                modifier = Modifier.size(46.dp),
                                cornerRadius = 11.dp,
                                decodeSizePx = 128
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "共 ${groupTracks.size} 首",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
