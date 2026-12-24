package com.aqua.groove.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.aqua.groove.core.util.FormatUtils
import com.aqua.groove.data.local.LocalMusicRepository
import com.aqua.groove.data.remote.OnlineMusicRepository
import com.aqua.groove.domain.model.NeteaseSearchCandidate
import com.aqua.groove.domain.model.Track
import com.aqua.groove.ui.components.ArtworkImage
import kotlinx.coroutines.launch

@Composable
fun NeteaseMatchDialog(
    localTrack: Track,
    onlineRepository: OnlineMusicRepository,
    localRepository: LocalMusicRepository,
    onMatched: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val cleanTitle = remember(localTrack.id) { FormatUtils.cleanSearchToken(localTrack.title) }
    val cleanArtist = remember(localTrack.id) {
        if (localTrack.artist.isBlank() || localTrack.artist == "未知艺术家" || localTrack.artist == "<unknown>") {
            ""
        } else {
            FormatUtils.cleanSearchToken(localTrack.artist.substringBefore("/").substringBefore(","))
        }
    }
    val initialQuery = remember(localTrack.id) {
        if (cleanArtist.isNotBlank() && !cleanTitle.contains(cleanArtist, ignoreCase = true)) {
            "$cleanTitle $cleanArtist"
        } else cleanTitle
    }

    var query by remember { mutableStateOf(initialQuery) }
    var isLoading by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var candidates by remember { mutableStateOf<List<NeteaseSearchCandidate>>(emptyList()) }

    fun runSearch(customKeyword: String? = null, allowTitleFallback: Boolean = false) {
        val kw = (customKeyword ?: query).trim()
        if (kw.isEmpty()) return
        scope.launch {
            isLoading = true
            errorText = null
            onlineRepository.searchMatchCandidatesForLocal(kw).onSuccess { list ->
                if (list.isEmpty() && allowTitleFallback && cleanTitle.isNotBlank() && kw != cleanTitle) {
                    query = cleanTitle
                    onlineRepository.searchMatchCandidatesForLocal(cleanTitle)
                        .onSuccess { candidates = it }
                        .onFailure { errorText = it.message ?: "搜索失败，请检查网络" }
                } else {
                    candidates = list
                }
            }.onFailure { err ->
                errorText = err.message ?: "搜索失败，请检查网络连接"
            }
            isLoading = false
        }
    }

    LaunchedEffect(localTrack.id) {
        runSearch(initialQuery, allowTitleFallback = true)
    }

    AlertDialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        title = { Text("匹配网易云封面与歌词", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("输入歌名或歌手关键词", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    trailingIcon = {
                        IconButton(onClick = { runSearch() }) {
                            Icon(Icons.Rounded.Search, contentDescription = "搜索")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                when {
                    isLoading || isApplying -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.6.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (isApplying) "正在拉取高清封面与同步歌词..." else "正在搜索网易云曲库...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    errorText != null -> {
                        Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }

                    candidates.isEmpty() -> {
                        Text(
                            text = "未找到匹配结果，可精简关键词后重新搜索",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                items = candidates,
                                key = { it.songId },
                                contentType = { "match_candidate" }
                            ) { candidate ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            scope.launch {
                                                isApplying = true
                                                val lyricRes = onlineRepository.getLyrics(candidate.songId).getOrNull()
                                                localRepository.saveMatchedNeteaseMetadata(
                                                    mediaStoreId = localTrack.rawId,
                                                    coverUrl = candidate.coverUrl,
                                                    lyrics = lyricRes?.lrc,
                                                    translationLyrics = lyricRes?.translationLrc
                                                )
                                                isApplying = false
                                                onMatched(localTrack.rawId)
                                                onDismiss()
                                            }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkImage(
                                        artworkUri = candidate.coverUrl,
                                        contentDescription = candidate.title,
                                        modifier = Modifier.size(44.dp),
                                        cornerRadius = 10.dp,
                                        iconSize = 20.dp,
                                        decodeSizePx = 128
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = candidate.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${candidate.artist} · ${candidate.album}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = FormatUtils.formatDuration(candidate.durationMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isApplying) { Text("关闭") }
        }
    )
}
