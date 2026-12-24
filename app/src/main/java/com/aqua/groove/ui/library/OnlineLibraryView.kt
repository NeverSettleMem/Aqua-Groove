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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aqua.groove.data.remote.OnlineMusicRepository
import com.aqua.groove.domain.model.NeteaseArtist
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import com.aqua.groove.ui.components.ArtworkImage
import com.aqua.groove.ui.components.PlaylistCoverThumbnail
import com.aqua.groove.ui.components.TrackRowItem
import kotlinx.coroutines.launch

/**
 * Online Search screen with three dedicated search tabs:
 * 搜索歌曲 / 搜索歌单 / 搜索歌手 (with artist top-songs drill-down).
 */
@Composable
internal fun OnlineLibraryContent(
    onlineRepository: OnlineMusicRepository,
    currentTrackId: String?,
    bottomOverlayPadding: PaddingValues,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit
) {
    val scope = rememberCoroutineScope()
    val horizontalPad = LocalAdaptiveLayout.current.horizontalContentPadding
    val tabs = remember { listOf("搜索歌曲", "搜索歌单", "搜索歌手") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var songResults by remember { mutableStateOf<List<Track>>(emptyList()) }
    var playlistResults by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var artistResults by remember { mutableStateOf<List<NeteaseArtist>>(emptyList()) }

    var selectedArtist by remember { mutableStateOf<NeteaseArtist?>(null) }
    var artistSongs by remember { mutableStateOf<List<Track>>(emptyList()) }
    var isLoadingArtistSongs by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedArtist != null) {
        selectedArtist = null
    }

    fun performSearch(tabIndex: Int = selectedTab) {
        val kw = query.trim()
        if (kw.isEmpty()) return
        selectedArtist = null
        scope.launch {
            isSearching = true
            searchError = null
            when (tabIndex) {
                0 -> onlineRepository.searchOnlineSongs(kw)
                    .onSuccess { songResults = it }
                    .onFailure { searchError = it.message ?: "搜索失败" }

                1 -> onlineRepository.searchOnlinePlaylists(kw)
                    .onSuccess { playlistResults = it }
                    .onFailure { searchError = it.message ?: "搜索失败" }

                2 -> onlineRepository.searchOnlineArtists(kw)
                    .onSuccess { artistResults = it }
                    .onFailure { searchError = it.message ?: "搜索失败" }
            }
            isSearching = false
        }
    }

    fun openArtist(artist: NeteaseArtist) {
        selectedArtist = artist
        artistSongs = emptyList()
        scope.launch {
            isLoadingArtistSongs = true
            searchError = null
            onlineRepository.getArtistTopSongs(artist.artistId)
                .onSuccess { artistSongs = it }
                .onFailure { searchError = it.message ?: "加载歌手曲目失败" }
            isLoadingArtistSongs = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (selectedArtist != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad - 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedArtist = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                }
                ArtworkImage(
                    artworkUri = selectedArtist?.avatarUrl,
                    contentDescription = selectedArtist?.name,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape),
                    cornerRadius = 17.dp,
                    iconSize = 16.dp,
                    decodeSizePx = 128
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = selectedArtist?.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Text(
                text = "搜索",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(horizontal = horizontalPad, vertical = 10.dp)
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索歌曲、歌手、歌单...", style = MaterialTheme.typography.bodyMedium) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { performSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
                    .padding(bottom = 8.dp)
            )

            PillSegmentBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                onSelect = {
                    selectedTab = it
                    if (query.isNotBlank()) performSearch(it)
                },
                modifier = Modifier.padding(horizontal = horizontalPad, vertical = 4.dp)
            )
        }

        when {
            isSearching || isLoadingArtistSongs -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            searchError != null -> {
                Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text(searchError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }

            selectedArtist != null -> {
                if (artistSongs.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                        Text(
                            text = "暂无该歌手的热门曲目",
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
                            items = artistSongs,
                            key = { _, t -> t.id },
                            contentType = { _, _ -> "artist_song_row" }
                        ) { idx, track ->
                            TrackRowItem(
                                track = track,
                                isCurrentPlaying = track.id == currentTrackId,
                                onClick = { onPlayTracks(artistSongs, idx) },
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                    }
                }
            }

            selectedTab == 0 -> {
                if (songResults.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                        Text(
                            text = "输入关键词后按回车搜索歌曲",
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
                            items = songResults,
                            key = { _, t -> t.id },
                            contentType = { _, _ -> "online_song_row" }
                        ) { idx, track ->
                            TrackRowItem(
                                track = track,
                                isCurrentPlaying = track.id == currentTrackId,
                                onClick = { onPlayTracks(songResults, idx) },
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                    }
                }
            }

            selectedTab == 1 -> {
                if (playlistResults.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                        Text(
                            text = "输入关键词后按回车搜索歌单",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = playlistResults,
                            key = { it.id },
                            contentType = { "online_playlist_row" }
                        ) { playlist ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenPlaylist(playlist) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PlaylistCoverThumbnail(
                                        playlist = playlist,
                                        size = 50.dp,
                                        cornerRadius = 12.dp,
                                        decodeSizePx = 144
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "共 ${playlist.trackCount} 首 · ${playlist.creatorName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (artistResults.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                        Text(
                            text = "输入关键词后按回车搜索歌手",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = artistResults,
                            key = { it.artistId },
                            contentType = { "online_artist_row" }
                        ) { artist ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { openArtist(artist) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkImage(
                                        artworkUri = artist.avatarUrl,
                                        contentDescription = artist.name,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape),
                                        cornerRadius = 25.dp,
                                        iconSize = 22.dp,
                                        decodeSizePx = 144
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = buildString {
                                            if (artist.albumCount > 0) append("${artist.albumCount} 张专辑")
                                            if (artist.musicCount > 0) {
                                                if (isNotEmpty()) append(" · ")
                                                append("${artist.musicCount} 首单曲")
                                            }
                                        }.ifBlank { "点击查看热门单曲" }
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
