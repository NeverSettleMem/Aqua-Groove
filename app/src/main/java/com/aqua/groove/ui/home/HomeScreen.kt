package com.aqua.groove.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aqua.groove.core.util.AquaEasterEgg
import com.aqua.groove.core.util.AquaGreeting
import com.aqua.groove.core.util.AquaQuotes
import com.aqua.groove.data.preferences.UserSettings
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import com.aqua.groove.ui.components.AquaEasterEggBanner
import com.aqua.groove.ui.components.AquaWaveEmblem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: UserSettings,
    hasAudioPermission: Boolean,
    isScanningLocal: Boolean,
    allLocalTracks: List<Track>,
    recentlyAddedLocal: List<Track>,
    recentlyPlayedLocal: List<Track>,
    mostPlayedLocal: List<Track>,
    isLoadingOnline: Boolean,
    onlineUserPlaylists: List<Playlist>,
    onlineRecommendedPlaylists: List<Playlist>,
    onlineDailySongs: List<Track>,
    onlineRecentTracks: List<Track>,
    bottomOverlayPadding: PaddingValues,
    onRequestAudioPermission: () -> Unit,
    onScanLocalMusic: () -> Unit,
    onRefreshOnline: () -> Unit,
    onOpenLoginDialog: () -> Unit,
    onLogoutNetease: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val adaptive = LocalAdaptiveLayout.current
    val contentPad = adaptive.horizontalContentPadding

    var avatarMenuExpanded by remember { mutableStateOf(false) }

    val dateText = remember { AquaQuotes.currentDateText() }
    val weekdayText = remember { AquaQuotes.currentWeekdayText() }
    var quoteOffset by remember { mutableIntStateOf(0) }
    val activeQuote = remember(quoteOffset) { AquaQuotes.quoteForDayOffset(quoteOffset) }

    var emblemTapCount by remember { mutableIntStateOf(0) }
    var activeGreeting by remember { mutableStateOf<AquaGreeting?>(null) }

    LaunchedEffect(emblemTapCount) {
        if (emblemTapCount > 0) {
            delay(2800L)
            activeGreeting = null
        }
    }

    val isRefreshing = if (settings.appMode == AppMode.ONLINE) isLoadingOnline else isScanningLocal

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (settings.appMode == AppMode.ONLINE) {
                onRefreshOnline()
            } else if (hasAudioPermission) {
                onScanLocalMusic()
            } else {
                onRequestAudioPermission()
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = bottomOverlayPadding.calculateBottomPadding() + 18.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "header", contentType = "header") {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = contentPad),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AquaWaveEmblem(
                            pulseTrigger = emblemTapCount,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                emblemTapCount++
                                val greeting = AquaEasterEgg.greetingForTapCount(emblemTapCount)
                                activeGreeting = greeting
                                scope.launch {
                                    AquaEasterEgg.playSparkleChime(isFinale = greeting.isSecretFinale)
                                }
                            }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Aqua Groove",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = settings.appMode.badgeName,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))

                        // Top-right Avatar with SVIP (Gold) / VIP (Red) / Normal (Gray) ring
                        Box {
                            HomeAvatarRingButton(
                                appMode = settings.appMode,
                                neteaseUser = settings.neteaseUser,
                                onClick = {
                                    if (settings.appMode == AppMode.ONLINE && settings.neteaseUser == null) {
                                        onOpenLoginDialog()
                                    } else {
                                        avatarMenuExpanded = true
                                    }
                                }
                            )
                            DropdownMenu(
                                expanded = avatarMenuExpanded,
                                onDismissRequest = { avatarMenuExpanded = false }
                            ) {
                                if (settings.appMode == AppMode.ONLINE) {
                                    settings.neteaseUser?.let { user ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = user.nickname,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = user.vipBadgeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.AccountCircle, null) },
                                            enabled = false,
                                            onClick = {}
                                        )
                                        HorizontalDivider()
                                    }
                                    DropdownMenuItem(
                                        text = { Text("切换 / 重新登录账号") },
                                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, null) },
                                        onClick = {
                                            avatarMenuExpanded = false
                                            onOpenLoginDialog()
                                        }
                                    )
                                    if (settings.neteaseUser != null) {
                                        DropdownMenuItem(
                                            text = { Text("退出网易云账号") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, null) },
                                            onClick = {
                                                avatarMenuExpanded = false
                                                onLogoutNetease()
                                            }
                                        )
                                    }
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("本地曲库 · ${allLocalTracks.size} 首") },
                                        leadingIcon = { Icon(Icons.Rounded.AccountCircle, null) },
                                        enabled = false,
                                        onClick = {}
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("扫描本地音乐") },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                        onClick = {
                                            avatarMenuExpanded = false
                                            if (hasAudioPermission) onScanLocalMusic() else onRequestAudioPermission()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Single-pass smooth collapsible banner (zero two-step jump on exit)
                    AquaEasterEggBanner(greeting = activeGreeting)
                }
            }

            item(key = "transparent_date_quote", contentType = "hero") {
                TransparentDateQuoteHero(
                    dateText = dateText,
                    weekdayText = weekdayText,
                    quote = activeQuote,
                    isBusy = false,
                    busyHint = "",
                    horizontalPadding = contentPad,
                    onCycleQuote = { quoteOffset++ }
                )
            }

            if (settings.appMode == AppMode.LOCAL) {
                if (!hasAudioPermission) {
                    item(key = "local_perm_card", contentType = "empty") {
                        EmptyActionCard(
                            title = "授权读取本地音乐",
                            subtitle = "扫描设备中的本地曲库，支持 DokiMeki 红心收藏与封面歌词匹配。",
                            buttonText = "授予权限并扫描",
                            horizontalPadding = contentPad,
                            onClick = onRequestAudioPermission
                        )
                    }
                } else if (allLocalTracks.isEmpty() && !isScanningLocal) {
                    item(key = "local_empty_card", contentType = "empty") {
                        EmptyActionCard(
                            title = "本地曲库为空",
                            subtitle = "点击下方按钮扫描本地音频，或在设置中调整短音频过滤规则。",
                            buttonText = "立即扫描",
                            horizontalPadding = contentPad,
                            onClick = onScanLocalMusic
                        )
                    }
                } else {
                    if (recentlyPlayedLocal.isNotEmpty()) {
                        item(key = "local_recent_grid", contentType = "grid") {
                            QuickGridSection(
                                title = "快速重温",
                                tracks = recentlyPlayedLocal.take(adaptive.quickTileColumns * 2),
                                columns = adaptive.quickTileColumns,
                                horizontalPadding = contentPad,
                                onPlay = onPlayTracks
                            )
                        }
                    }

                    if (recentlyAddedLocal.isNotEmpty()) {
                        item(key = "local_recent_added", contentType = "strip") {
                            EditorialTrackStrip(
                                title = "最近入库",
                                tracks = recentlyAddedLocal,
                                horizontalPadding = contentPad,
                                onPlay = onPlayTracks
                            )
                        }
                    }

                    if (mostPlayedLocal.isNotEmpty()) {
                        item(key = "local_most_played", contentType = "chart") {
                            RankedChartSection(
                                title = "常听旋律",
                                tracks = mostPlayedLocal.take(5),
                                horizontalPadding = contentPad,
                                onPlay = onPlayTracks
                            )
                        }
                    }
                }
            } else {
                if (onlineRecentTracks.isNotEmpty()) {
                    item(key = "online_recent_grid", contentType = "grid") {
                        QuickGridSection(
                            title = "最近播放",
                            tracks = onlineRecentTracks.take(adaptive.quickTileColumns * 2),
                            columns = adaptive.quickTileColumns,
                            horizontalPadding = contentPad,
                            onPlay = onPlayTracks
                        )
                    }
                }

                if (onlineUserPlaylists.isNotEmpty()) {
                    item(key = "online_user_playlists", contentType = "strip") {
                        EditorialPlaylistStrip(
                            title = "我的云端歌单",
                            playlists = onlineUserPlaylists.take(12),
                            horizontalPadding = contentPad,
                            onOpenPlaylist = onOpenPlaylist
                        )
                    }
                }

                if (onlineDailySongs.isNotEmpty()) {
                    item(key = "online_daily_songs", contentType = "strip") {
                        EditorialTrackStrip(
                            title = "每日推荐",
                            tracks = onlineDailySongs.take(15),
                            horizontalPadding = contentPad,
                            onPlay = onPlayTracks
                        )
                    }
                }

                if (onlineRecommendedPlaylists.isNotEmpty()) {
                    item(key = "online_recommended", contentType = "grid") {
                        RecommendedPlaylistGrid(
                            title = "精选推荐",
                            playlists = onlineRecommendedPlaylists.take(adaptive.playlistGridColumns * 2),
                            columns = adaptive.playlistGridColumns,
                            horizontalPadding = contentPad,
                            onOpenPlaylist = onOpenPlaylist
                        )
                    }
                }
            }
        }
    }
}
