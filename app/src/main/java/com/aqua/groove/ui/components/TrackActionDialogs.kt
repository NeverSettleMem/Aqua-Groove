package com.aqua.groove.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.NeteaseUser
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track

/**
 * Unified track options bottom sheet supporting both Local Mode (DokiMeki / local playlists /
 * Netease metadata matching) and Online Mode (cloud-synced Netease likes & owned playlists).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionBottomSheet(
    track: Track,
    sourcePlaylist: Playlist?,
    isOnlineLiked: Boolean,
    onDismiss: () -> Unit,
    onToggleLocalFavorite: () -> Unit,
    onToggleOnlineLike: (targetLike: Boolean) -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromLocalPlaylist: (Playlist) -> Unit,
    onRemoveFromOnlinePlaylist: (Playlist) -> Unit,
    onMatchNeteaseMetadata: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = track.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = track.artistAndAlbum,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))

            if (track.source == AppMode.LOCAL) {
                ActionSheetRow(
                    icon = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (track.isFavorite) "从 DokiMeki 移除" else "添加到 DokiMeki（红心）",
                    onClick = {
                        onToggleLocalFavorite()
                        onDismiss()
                    }
                )
                ActionSheetRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = "添加到本地歌单",
                    onClick = {
                        onAddToPlaylist()
                        onDismiss()
                    }
                )
                if (sourcePlaylist != null && sourcePlaylist.source == AppMode.LOCAL && !sourcePlaylist.isSystemDokiMeki) {
                    ActionSheetRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "从「${sourcePlaylist.name}」移除",
                        onClick = {
                            onRemoveFromLocalPlaylist(sourcePlaylist)
                            onDismiss()
                        }
                    )
                }
                ActionSheetRow(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "联网匹配封面与歌词（网易云源）",
                    onClick = {
                        onMatchNeteaseMetadata()
                        onDismiss()
                    }
                )
            } else {
                ActionSheetRow(
                    icon = if (isOnlineLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (isOnlineLiked) "取消喜欢（同步网易云）" else "添加到我喜欢的音乐（同步网易云）",
                    onClick = {
                        onToggleOnlineLike(!isOnlineLiked)
                        onDismiss()
                    }
                )
                ActionSheetRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = "添加到网易云歌单",
                    onClick = {
                        onAddToPlaylist()
                        onDismiss()
                    }
                )
                if (sourcePlaylist != null && sourcePlaylist.source == AppMode.ONLINE && !sourcePlaylist.isSubscribed) {
                    ActionSheetRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "从「${sourcePlaylist.name}」移除（同步网易云）",
                        onClick = {
                            onRemoveFromOnlinePlaylist(sourcePlaylist)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Unified playlist picker dialog for adding a track to an existing Local or Netease playlist,
 * with a one-tap shortcut to create a new playlist and add the track immediately.
 */
@Composable
fun AddToPlaylistPickerDialog(
    track: Track,
    neteaseUser: NeteaseUser?,
    targetPlaylists: List<Playlist>,
    onRequestLogin: () -> Unit,
    onCreateNewAndAdd: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onDismiss: () -> Unit
) {
    val isOnlineTrack = track.source == AppMode.ONLINE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isOnlineTrack) "添加到网易云歌单" else "添加到本地歌单",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            if (isOnlineTrack && neteaseUser == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "请先登录网易云音乐账号，即可将歌曲同步添加至您的云端歌单。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            onDismiss()
                            onRequestLogin()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("立即登录") }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onCreateNewAndAdd()
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isOnlineTrack) "新建网易云歌单并添加" else "新建本地歌单并添加",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    if (targetPlaylists.isEmpty()) {
                        Text(
                            text = if (isOnlineTrack) {
                                "暂未读取到您自建的网易云歌单，可点击上方直接新建。"
                            } else {
                                "暂无自定义本地歌单，点击上方即可新建并添加。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                        ) {
                            items(
                                items = targetPlaylists,
                                key = { it.id },
                                contentType = { "playlist_picker_item" }
                            ) { pl ->
                                TextButton(
                                    onClick = {
                                        onDismiss()
                                        onSelectPlaylist(pl)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${pl.name} (${pl.trackCount} 首)",
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
