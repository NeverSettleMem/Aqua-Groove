package com.aqua.groove.ui.playlists

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.NeteaseUser
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import com.aqua.groove.ui.components.EditorialPlaylistCard
import com.aqua.groove.ui.components.PlaylistCoverThumbnail

/**
 * Playlists Hub Screen with Material 3 pull-to-refresh:
 * - Local Mode: Pull down to rescan device library; featured DokiMeki banner + custom playlists grid.
 * - Online Mode: Pull down to refresh cloud playlists; filter pills (全部/自建/收藏) + create/delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    appMode: AppMode,
    localPlaylists: List<Playlist>,
    onlinePlaylists: List<Playlist>,
    neteaseUser: NeteaseUser?,
    isScanningLocal: Boolean,
    isLoadingOnline: Boolean,
    bottomOverlayPadding: PaddingValues,
    onCreateLocalPlaylist: (String) -> Unit,
    onDeleteLocalPlaylist: (Long) -> Unit,
    onCreateOnlinePlaylist: (name: String, isPrivate: Boolean) -> Unit,
    onDeleteOnlinePlaylist: (Playlist) -> Unit,
    onRefreshLocal: () -> Unit,
    onRefreshOnlinePlaylists: () -> Unit,
    onOpenLoginDialog: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistPendingDelete by remember { mutableStateOf<Playlist?>(null) }
    var onlineFilter by remember { mutableIntStateOf(0) }
    val adaptive = LocalAdaptiveLayout.current

    val dokiMekiPlaylist = remember(localPlaylists) { localPlaylists.firstOrNull { it.isSystemDokiMeki } }
    val customLocalPlaylists = remember(localPlaylists) { localPlaylists.filterNot { it.isSystemDokiMeki } }
    val primaryOnlineLikedId = remember(onlinePlaylists) {
        onlinePlaylists.firstOrNull { !it.isSubscribed }?.rawId
    }
    val filteredOnlinePlaylists = remember(onlinePlaylists, onlineFilter) {
        when (onlineFilter) {
            1 -> onlinePlaylists.filter { !it.isSubscribed }
            2 -> onlinePlaylists.filter { it.isSubscribed }
            else -> onlinePlaylists
        }
    }

    val isRefreshing = if (appMode == AppMode.ONLINE) isLoadingOnline else isScanningLocal

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = adaptive.horizontalContentPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (appMode == AppMode.LOCAL) "本地歌单" else "云端歌单",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.weight(1f)
            )
            if (appMode == AppMode.LOCAL || neteaseUser != null) {
                IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (appMode == AppMode.LOCAL) "新建本地歌单" else "新建网易云歌单"
                    )
                }
            }
        }

        if (appMode == AppMode.ONLINE && neteaseUser != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = adaptive.horizontalContentPadding, vertical = 2.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("全部 (${onlinePlaylists.size})", "自建", "收藏").forEachIndexed { idx, label ->
                        val selected = onlineFilter == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                )
                                .clickable { onlineFilter = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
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
            Spacer(Modifier.height(6.dp))
        }

        if (appMode == AppMode.ONLINE && neteaseUser == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("登录网易云音乐账号", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "登录后读取您的全部创建歌单与收藏歌单，并支持黑胶 VIP 歌曲完整播放。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onOpenLoginDialog) {
                            Text("立即登录", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        } else if (appMode == AppMode.ONLINE && isLoadingOnline && filteredOnlinePlaylists.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    if (appMode == AppMode.ONLINE) onRefreshOnlinePlaylists() else onRefreshLocal()
                },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(adaptive.playlistGridColumns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = adaptive.horizontalContentPadding,
                        end = adaptive.horizontalContentPadding,
                        top = 8.dp,
                        bottom = bottomOverlayPadding.calculateBottomPadding() + 18.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (appMode == AppMode.LOCAL) {
                        dokiMekiPlaylist?.let { doki ->
                            item(
                                key = "hero_dokimeki",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "dokimeki_hero"
                            ) {
                                DokiMekiHeroBanner(playlist = doki, onClick = { onOpenPlaylist(doki) })
                            }
                        }

                        if (customLocalPlaylists.isEmpty()) {
                            item(
                                key = "custom_hint",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "empty_hint"
                            ) {
                                Text(
                                    text = "点击右上角 + 可新建更多本地歌单",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp)
                                )
                            }
                        } else {
                            items(
                                items = customLocalPlaylists,
                                key = { it.id },
                                contentType = { "playlist_grid_card" }
                            ) { pl ->
                                DeletablePlaylistGridCard(
                                    playlist = pl,
                                    canDelete = true,
                                    onOpen = { onOpenPlaylist(pl) },
                                    onRequestDelete = { playlistPendingDelete = pl }
                                )
                            }
                        }
                    } else {
                        items(
                            items = filteredOnlinePlaylists,
                            key = { it.id },
                            contentType = { "playlist_grid_card" }
                        ) { pl ->
                            val canDelete = !pl.isSubscribed && pl.rawId != primaryOnlineLikedId
                            DeletablePlaylistGridCard(
                                playlist = pl,
                                canDelete = canDelete,
                                onOpen = { onOpenPlaylist(pl) },
                                onRequestDelete = { playlistPendingDelete = pl }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            appMode = appMode,
            onCreate = { name, isPrivate ->
                if (appMode == AppMode.LOCAL) {
                    onCreateLocalPlaylist(name)
                } else {
                    onCreateOnlinePlaylist(name, isPrivate)
                }
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    playlistPendingDelete?.let { target ->
        DeletePlaylistConfirmDialog(
            target = target,
            onConfirm = {
                if (target.source == AppMode.LOCAL) {
                    onDeleteLocalPlaylist(target.rawId)
                } else {
                    onDeleteOnlinePlaylist(target)
                }
                playlistPendingDelete = null
            },
            onDismiss = { playlistPendingDelete = null }
        )
    }
}

@Composable
private fun DeletablePlaylistGridCard(
    playlist: Playlist,
    canDelete: Boolean,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Box {
        EditorialPlaylistCard(
            playlist = playlist,
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth()
        )
        if (canDelete) {
            Surface(
                onClick = onRequestDelete,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除歌单",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DokiMekiHeroBanner(
    playlist: Playlist,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFFFF7DA8).copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                        )
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaylistCoverThumbnail(playlist = playlist, size = 64.dp, cornerRadius = 16.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color(0xFFE84C6F),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "红心收藏 · 共 ${playlist.trackCount} 首歌曲",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "进入 DokiMeki",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
