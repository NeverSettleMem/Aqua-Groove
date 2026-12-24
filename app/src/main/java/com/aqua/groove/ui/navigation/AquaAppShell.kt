package com.aqua.groove.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aqua.groove.core.di.AppContainer
import com.aqua.groove.core.util.ShareUtils
import com.aqua.groove.core.util.WallpaperStorage
import com.aqua.groove.data.preferences.UserSettings
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track
import com.aqua.groove.playback.PlaybackController
import com.aqua.groove.ui.adaptive.AdaptiveLayoutMode
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import com.aqua.groove.ui.components.AddToPlaylistPickerDialog
import com.aqua.groove.ui.components.AquaUnifiedBottomDock
import com.aqua.groove.ui.components.QueueBottomSheet
import com.aqua.groove.ui.components.TopLevelDestination
import com.aqua.groove.ui.components.TrackActionBottomSheet
import com.aqua.groove.ui.home.HomeScreen
import com.aqua.groove.ui.library.LibraryScreen
import com.aqua.groove.ui.player.NeteaseMatchDialog
import com.aqua.groove.ui.player.NowPlayingScreen
import com.aqua.groove.ui.playlists.CreatePlaylistDialog
import com.aqua.groove.ui.playlists.PlaylistDetailScreen
import com.aqua.groove.ui.playlists.PlaylistsScreen
import com.aqua.groove.ui.settings.NeteaseLoginDialog
import com.aqua.groove.ui.settings.SettingsScreen
import com.aqua.groove.ui.theme.SyncSystemBarIcons
import com.aqua.groove.ui.theme.isAppDarkTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun AquaAppShell(
    container: AppContainer,
    settings: UserSettings,
    openPlayerSignal: Boolean,
    onConsumeOpenPlayerSignal: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val adaptive = LocalAdaptiveLayout.current
    val layoutMode = adaptive.mode

    val isLocalMode = settings.appMode == AppMode.LOCAL
    val allLocalTracks by container.localRepository.allTracks.collectAsStateWhen(isLocalMode, emptyList())
    val recentlyAddedLocal by container.localRepository.recentlyAdded.collectAsStateWhen(isLocalMode, emptyList())
    val recentlyPlayedLocal by container.localRepository.recentlyPlayed.collectAsStateWhen(isLocalMode, emptyList())
    val mostPlayedLocal by container.localRepository.mostPlayed.collectAsStateWhen(isLocalMode, emptyList())
    val localPlaylists by container.localRepository.playlists.collectAsStateWhen(isLocalMode, emptyList())

    val onlineUserPlaylists by container.onlineRepository.userPlaylists.collectAsStateWhen(!isLocalMode, emptyList())
    val onlineRecommended by container.onlineRepository.recommendedPlaylists.collectAsStateWhen(!isLocalMode, emptyList())
    val onlineDailySongs by container.onlineRepository.dailySongs.collectAsStateWhen(!isLocalMode, emptyList())
    val onlineRecentTracks by container.onlineRepository.recentlyPlayedOnline.collectAsStateWhen(!isLocalMode, emptyList())
    val isLoadingOnline by container.onlineRepository.isLoading.collectAsStateWhen(!isLocalMode, false)

    val hasActiveTrackFlow = remember(container) {
        container.playbackController.uiState.map { it.currentTrack != null }.distinctUntilChanged()
    }
    val currentTrackIdFlow = remember(container) {
        container.playbackController.uiState.map { it.currentTrack?.id }.distinctUntilChanged()
    }
    val hasActiveTrack by hasActiveTrackFlow.collectAsState(initial = false)
    val currentTrackId by currentTrackIdFlow.collectAsState(initial = null)

    var isScanningLocal by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var activeDetailPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var detailOnlineTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var trackActionContext by remember { mutableStateOf<Pair<Track, Playlist?>?>(null) }
    var trackForNeteaseMatch by remember { mutableStateOf<Track?>(null) }
    var trackForAddToPlaylist by remember { mutableStateOf<Track?>(null) }
    var createPlaylistThenAddTrack by remember { mutableStateOf<Track?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun showFeedback(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = activeDetailPlaylist != null && !showNowPlaying) {
        activeDetailPlaylist = null
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun triggerLocalScan() {
        if (!hasAudioPermission || isScanningLocal) return
        scope.launch {
            isScanningLocal = true
            runCatching { container.localRepository.scanDeviceMusic(settings.filterShortAudio) }
            isScanningLocal = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[audioPermission] == true
        if (audioPermission in grants) {
            hasAudioPermission = granted
            if (granted) triggerLocalScan()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        }
    }

    fun requestPermissions() {
        val toRequest = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(toRequest.toTypedArray())
    }

    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                WallpaperStorage.saveCompressed(context, uri)?.let { savedPath ->
                    container.preferences.setWallpaperPath(savedPath)
                }
            }
        }
    }

    fun launchWallpaperPicker() {
        wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun loadOnlinePlaylistDetail(playlistId: Long, forceRefresh: Boolean) {
        scope.launch {
            detailLoading = true
            detailError = null
            if (!forceRefresh) detailOnlineTracks = emptyList()
            container.onlineRepository.loadPlaylistTracks(playlistId, forceRefresh = forceRefresh)
                .onSuccess { detailOnlineTracks = it }
                .onFailure { detailError = it.message ?: "歌单曲目加载失败" }
            detailLoading = false
        }
    }

    fun logoutNeteaseAccount() {
        scope.launch {
            if (settings.appMode == AppMode.ONLINE) {
                container.playbackController.clearForModeSwitch()
            }
            container.onlineRepository.logout()
            showFeedback("已退出网易云账号")
        }
    }

    LaunchedEffect(openPlayerSignal, hasActiveTrack) {
        if (openPlayerSignal && hasActiveTrack) {
            showNowPlaying = true
            onConsumeOpenPlayerSignal()
        }
    }

    LaunchedEffect(settings.appMode, hasAudioPermission) {
        activeDetailPlaylist = null
        if (settings.appMode == AppMode.LOCAL) {
            if (hasAudioPermission && allLocalTracks.isEmpty()) triggerLocalScan()
        } else {
            container.onlineRepository.refreshOnlineHomeAndPlaylists()
        }
    }

    LaunchedEffect(activeDetailPlaylist?.id) {
        val pl = activeDetailPlaylist ?: return@LaunchedEffect
        if (pl.source == AppMode.ONLINE) {
            loadOnlinePlaylistDetail(pl.rawId, forceRefresh = false)
        }
    }

    val bottomClearance = 104.dp
    val bottomOverlayPadding = remember { PaddingValues(bottom = bottomClearance) }

    val navigateToDestination: (TopLevelDestination) -> Unit = { dest ->
        activeDetailPlaylist = null
        navController.navigate(dest.route) {
            popUpTo(TopLevelDestination.HOME.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val activeNavRoute = if (activeDetailPlaylist != null) {
        TopLevelDestination.PLAYLISTS.route
    } else {
        currentRoute
    }

    val horizontalSafeInsets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Horizontal)

    val isDarkTheme = isAppDarkTheme(settings.darkModeOption)
    val isNowPlayingVisible = showNowPlaying && hasActiveTrack
    SyncSystemBarIcons(useDarkIcons = !isDarkTheme && !isNowPlayingVisible)

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize()) {
            AppWallpaperLayer(
                wallpaperPath = settings.wallpaperPath,
                scrimAlpha = settings.wallpaperScrimAlpha
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (layoutMode.isLandscape) {
                            Modifier.windowInsetsPadding(horizontalSafeInsets)
                        } else {
                            Modifier
                        }
                    )
            ) {
                if (activeDetailPlaylist != null) {
                    val detailPl = activeDetailPlaylist!!
                    val localDetailTracks by remember(detailPl.id) {
                        container.localRepository.observeTracksForPlaylist(detailPl.id)
                    }.collectAsState(initial = emptyList())

                    PlaylistDetailScreen(
                        playlist = detailPl,
                        tracks = if (detailPl.source == AppMode.LOCAL) localDetailTracks else detailOnlineTracks,
                        isLoading = detailPl.source == AppMode.ONLINE && detailLoading,
                        errorMessage = if (detailPl.source == AppMode.ONLINE) detailError else null,
                        currentTrackId = currentTrackId,
                        bottomOverlayPadding = bottomOverlayPadding,
                        onBack = { activeDetailPlaylist = null },
                        onRefresh = if (detailPl.source == AppMode.ONLINE) {
                            { loadOnlinePlaylistDetail(detailPl.rawId, forceRefresh = true) }
                        } else null,
                        onPlayTracks = { list, idx -> container.playbackController.playQueue(list, idx) },
                        onTrackMoreClick = { clickedTrack ->
                            trackActionContext = clickedTrack to detailPl
                        }
                    )
                } else {
                    NavHost(
                        navController = navController,
                        startDestination = TopLevelDestination.HOME.route,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(TopLevelDestination.HOME.route) {
                            HomeScreen(
                                settings = settings,
                                hasAudioPermission = hasAudioPermission,
                                isScanningLocal = isScanningLocal,
                                allLocalTracks = allLocalTracks,
                                recentlyAddedLocal = recentlyAddedLocal,
                                recentlyPlayedLocal = recentlyPlayedLocal,
                                mostPlayedLocal = mostPlayedLocal,
                                isLoadingOnline = isLoadingOnline,
                                onlineUserPlaylists = onlineUserPlaylists,
                                onlineRecommendedPlaylists = onlineRecommended,
                                onlineDailySongs = onlineDailySongs,
                                onlineRecentTracks = onlineRecentTracks,
                                bottomOverlayPadding = bottomOverlayPadding,
                                onRequestAudioPermission = ::requestPermissions,
                                onScanLocalMusic = ::triggerLocalScan,
                                onRefreshOnline = {
                                    scope.launch { container.onlineRepository.refreshOnlineHomeAndPlaylists() }
                                },
                                onOpenLoginDialog = { showLoginDialog = true },
                                onLogoutNetease = ::logoutNeteaseAccount,
                                onPlayTracks = { list, idx -> container.playbackController.playQueue(list, idx) },
                                onOpenPlaylist = { activeDetailPlaylist = it }
                            )
                        }

                        composable(TopLevelDestination.SEARCH.route) {
                            LibraryScreen(
                                appMode = settings.appMode,
                                localTracks = allLocalTracks,
                                onlineRepository = container.onlineRepository,
                                currentTrackId = currentTrackId,
                                bottomOverlayPadding = bottomOverlayPadding,
                                onPlayTracks = { list, idx -> container.playbackController.playQueue(list, idx) },
                                onTrackMoreClick = { clickedTrack -> trackActionContext = clickedTrack to null },
                                onOpenPlaylist = { activeDetailPlaylist = it }
                            )
                        }

                        composable(TopLevelDestination.PLAYLISTS.route) {
                            PlaylistsScreen(
                                appMode = settings.appMode,
                                localPlaylists = localPlaylists,
                                onlinePlaylists = onlineUserPlaylists,
                                neteaseUser = settings.neteaseUser,
                                isScanningLocal = isScanningLocal,
                                isLoadingOnline = isLoadingOnline,
                                bottomOverlayPadding = bottomOverlayPadding,
                                onCreateLocalPlaylist = { name ->
                                    scope.launch {
                                        container.localRepository.createPlaylist(name)
                                        showFeedback("已创建本地歌单「$name」")
                                    }
                                },
                                onDeleteLocalPlaylist = { rawId ->
                                    scope.launch {
                                        container.localRepository.deletePlaylist(rawId)
                                        showFeedback("已删除本地歌单")
                                    }
                                },
                                onCreateOnlinePlaylist = { name, isPrivate ->
                                    scope.launch {
                                        container.onlineRepository.createOnlinePlaylist(name, isPrivate)
                                            .onSuccess { showFeedback("已同步创建网易云歌单「$name」") }
                                            .onFailure { showFeedback(it.message ?: "创建云端歌单失败") }
                                    }
                                },
                                onDeleteOnlinePlaylist = { pl ->
                                    scope.launch {
                                        container.onlineRepository.deleteOnlinePlaylist(pl.rawId)
                                            .onSuccess { showFeedback("已同步删除网易云歌单「${pl.name}」") }
                                            .onFailure { showFeedback(it.message ?: "删除云端歌单失败") }
                                    }
                                },
                                onRefreshLocal = {
                                    if (hasAudioPermission) triggerLocalScan() else requestPermissions()
                                },
                                onRefreshOnlinePlaylists = {
                                    scope.launch { container.onlineRepository.refreshOnlineHomeAndPlaylists() }
                                },
                                onOpenLoginDialog = { showLoginDialog = true },
                                onOpenPlaylist = { activeDetailPlaylist = it }
                            )
                        }

                        composable(TopLevelDestination.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                localTrackCount = allLocalTracks.size,
                                bottomOverlayPadding = bottomOverlayPadding,
                                onSelectAppMode = { targetMode ->
                                    if (targetMode != settings.appMode) {
                                        scope.launch {
                                            container.playbackController.clearForModeSwitch()
                                            container.preferences.setAppMode(targetMode)
                                        }
                                    }
                                },
                                onOpenNeteaseLogin = { showLoginDialog = true },
                                onLogoutNetease = ::logoutNeteaseAccount,
                                onPickWallpaper = ::launchWallpaperPicker,
                                onClearWallpaper = {
                                    scope.launch {
                                        WallpaperStorage.deleteFile(settings.wallpaperPath)
                                        container.preferences.setWallpaperPath(null)
                                    }
                                },
                                onWallpaperScrimChange = { alpha ->
                                    scope.launch { container.preferences.setWallpaperScrimAlpha(alpha) }
                                },
                                onSelectAudioQuality = { quality ->
                                    scope.launch { container.preferences.setAudioQuality(quality) }
                                },
                                onToggleFilterShortAudio = { enabled ->
                                    scope.launch {
                                        container.preferences.setFilterShortAudio(enabled)
                                        if (hasAudioPermission) {
                                            isScanningLocal = true
                                            runCatching { container.localRepository.scanDeviceMusic(enabled) }
                                            isScanningLocal = false
                                        }
                                    }
                                },
                                onScanLocalNow = {
                                    if (hasAudioPermission) triggerLocalScan() else requestPermissions()
                                },
                                onSelectAccentTheme = { theme ->
                                    scope.launch { container.preferences.setAccentTheme(theme) }
                                },
                                onToggleDynamicColor = { enabled ->
                                    scope.launch { container.preferences.setUseDynamicColor(enabled) }
                                },
                                onSelectDarkMode = { opt ->
                                    scope.launch { container.preferences.setDarkModeOption(opt) }
                                }
                            )
                        }
                    }
                }

                UnifiedBottomDockSlot(
                    playbackController = container.playbackController,
                    currentRoute = activeNavRoute,
                    layoutMode = layoutMode,
                    onSelectDestination = navigateToDestination,
                    onExpandPlayer = { showNowPlaying = true },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            // Fluid shared-motion bloom anchored at the bottom-center circular album hub
            AnimatedVisibility(
                visible = isNowPlayingVisible,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    initialOffsetY = { (it * 0.24f).toInt() }
                ) + scaleIn(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    initialScale = 0.84f,
                    transformOrigin = TransformOrigin(0.5f, 0.94f)
                ) + fadeIn(tween(240, easing = FastOutSlowInEasing)),
                exit = slideOutVertically(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetOffsetY = { (it * 0.22f).toInt() }
                ) + scaleOut(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetScale = 0.86f,
                    transformOrigin = TransformOrigin(0.5f, 0.94f)
                ) + fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                NowPlayingScreen(
                    playbackController = container.playbackController,
                    currentAudioQuality = settings.audioQuality,
                    onDismiss = { showNowPlaying = false },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenNeteaseMatch = { trackForNeteaseMatch = it },
                    onAddToPlaylist = { trackForAddToPlaylist = it },
                    onShareTrack = { targetTrack ->
                        val ok = ShareUtils.shareTrack(context, targetTrack)
                        if (!ok) showFeedback("无法调用系统分享该曲目")
                    },
                    onChangeAudioQuality = { q ->
                        scope.launch { container.preferences.setAudioQuality(q) }
                    }
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomClearance + 8.dp, start = 16.dp, end = 16.dp)
            )
        }
    }

    if (showQueueSheet) {
        QueueOverlaySlot(
            playbackController = container.playbackController,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showLoginDialog) {
        NeteaseLoginDialog(
            onlineRepository = container.onlineRepository,
            onLoginSuccess = { scope.launch { container.onlineRepository.refreshOnlineHomeAndPlaylists() } },
            onDismiss = { showLoginDialog = false }
        )
    }

    trackActionContext?.let { (track, sourcePlaylist) ->
        TrackActionBottomSheet(
            track = track,
            sourcePlaylist = sourcePlaylist,
            isOnlineLiked = track.source == AppMode.ONLINE &&
                (container.onlineRepository.isSongLiked(track.rawId) || track.isFavorite),
            onDismiss = { trackActionContext = null },
            onToggleLocalFavorite = {
                scope.launch {
                    val fav = container.localRepository.toggleFavorite(track.rawId)
                    showFeedback(if (fav) "已加入 DokiMeki" else "已从 DokiMeki 移除")
                }
            },
            onToggleOnlineLike = { targetLike ->
                scope.launch {
                    container.onlineRepository.likeOnlineSong(track.rawId, targetLike)
                        .onSuccess {
                            detailOnlineTracks = detailOnlineTracks.map { item ->
                                if (item.rawId == track.rawId) item.copy(isFavorite = targetLike) else item
                            }
                            showFeedback(if (targetLike) "已同步添加到我喜欢的音乐" else "已同步取消喜欢")
                        }
                        .onFailure { showFeedback(it.message ?: "操作失败，请先登录网易云账号") }
                }
            },
            onAddToPlaylist = { trackForAddToPlaylist = track },
            onRemoveFromLocalPlaylist = { pl ->
                scope.launch {
                    container.localRepository.removeTrackFromPlaylist(pl.rawId, track.rawId)
                    showFeedback("已从「${pl.name}」移除")
                }
            },
            onRemoveFromOnlinePlaylist = { pl ->
                scope.launch {
                    container.onlineRepository.removeTrackFromOnlinePlaylist(pl.rawId, track.rawId)
                        .onSuccess {
                            detailOnlineTracks = detailOnlineTracks.filterNot { it.rawId == track.rawId }
                            activeDetailPlaylist = activeDetailPlaylist?.let { cur ->
                                if (cur.id == pl.id) {
                                    cur.copy(trackCount = (cur.trackCount - 1).coerceAtLeast(0))
                                } else cur
                            }
                            showFeedback("已从网易云歌单「${pl.name}」移除")
                        }
                        .onFailure { showFeedback(it.message ?: "从网易云歌单移除失败") }
                }
            },
            onMatchNeteaseMetadata = { trackForNeteaseMatch = track }
        )
    }

    trackForAddToPlaylist?.let { track ->
        val isOnlineTrack = track.source == AppMode.ONLINE
        val targetPlaylists = remember(isOnlineTrack, onlineUserPlaylists, localPlaylists) {
            if (isOnlineTrack) {
                onlineUserPlaylists.filterNot { it.isSubscribed }
            } else {
                localPlaylists.filterNot { it.isSystemDokiMeki }
            }
        }
        AddToPlaylistPickerDialog(
            track = track,
            neteaseUser = settings.neteaseUser,
            targetPlaylists = targetPlaylists,
            onRequestLogin = { showLoginDialog = true },
            onCreateNewAndAdd = { createPlaylistThenAddTrack = track },
            onSelectPlaylist = { pl ->
                scope.launch {
                    if (isOnlineTrack) {
                        container.onlineRepository.addTrackToOnlinePlaylist(pl.rawId, track.rawId)
                            .onSuccess { showFeedback("已同步添加至网易云歌单「${pl.name}」") }
                            .onFailure { showFeedback(it.message ?: "添加至网易云歌单失败") }
                    } else {
                        container.localRepository.addTrackToPlaylist(pl.rawId, track.rawId)
                        showFeedback("已添加至本地歌单「${pl.name}」")
                    }
                }
            },
            onDismiss = { trackForAddToPlaylist = null }
        )
    }

    createPlaylistThenAddTrack?.let { pendingTrack ->
        CreatePlaylistDialog(
            appMode = pendingTrack.source,
            onCreate = { name, isPrivate ->
                createPlaylistThenAddTrack = null
                scope.launch {
                    if (pendingTrack.source == AppMode.LOCAL) {
                        val newId = container.localRepository.createPlaylist(name)
                        container.localRepository.addTrackToPlaylist(newId, pendingTrack.rawId)
                        showFeedback("已创建本地歌单「$name」并添加歌曲")
                    } else {
                        container.onlineRepository.createOnlinePlaylist(name, isPrivate)
                            .onSuccess { newPlaylistId ->
                                container.onlineRepository.addTrackToOnlinePlaylist(newPlaylistId, pendingTrack.rawId)
                                    .onSuccess { showFeedback("已创建网易云歌单「$name」并同步添加歌曲") }
                                    .onFailure { showFeedback("已创建歌单「$name」，但添加歌曲失败：${it.message}") }
                            }
                            .onFailure { showFeedback(it.message ?: "创建网易云歌单失败") }
                    }
                }
            },
            onDismiss = { createPlaylistThenAddTrack = null }
        )
    }

    trackForNeteaseMatch?.let { localTrack ->
        NeteaseMatchDialog(
            localTrack = localTrack,
            onlineRepository = container.onlineRepository,
            localRepository = container.localRepository,
            onMatched = { matchedId -> container.playbackController.refreshMatchedLocalTrack(matchedId) },
            onDismiss = { trackForNeteaseMatch = null }
        )
    }
}

@Composable
private fun UnifiedBottomDockSlot(
    playbackController: PlaybackController,
    currentRoute: String?,
    layoutMode: AdaptiveLayoutMode,
    onSelectDestination: (TopLevelDestination) -> Unit,
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playerState by playbackController.uiState.collectAsState()
    AquaUnifiedBottomDock(
        currentRoute = currentRoute,
        currentTrack = playerState.currentTrack,
        isPlaying = playerState.isPlaying,
        isBuffering = playerState.isBuffering,
        durationMs = playerState.durationMs,
        positionFlow = playbackController.positionMs,
        layoutMode = layoutMode,
        onSelectDestination = onSelectDestination,
        onExpandPlayer = onExpandPlayer,
        onPlayPauseClick = { playbackController.togglePlayPause() },
        modifier = modifier
    )
}

@Composable
private fun QueueOverlaySlot(
    playbackController: PlaybackController,
    onDismiss: () -> Unit
) {
    val playerState by playbackController.uiState.collectAsState()
    QueueBottomSheet(
        queue = playerState.queue,
        currentIndex = playerState.currentIndex,
        onSelectIndex = {
            playbackController.playAtQueueIndex(it)
            onDismiss()
        },
        onRemoveIndex = { playbackController.removeFromQueue(it) },
        onDismiss = onDismiss
    )
}

@Composable
private fun <T> Flow<T>.collectAsStateWhen(enabled: Boolean, initial: T): State<T> {
    return if (enabled) {
        collectAsState(initial = initial)
    } else {
        remember(initial) { mutableStateOf(initial) }
    }
}

@Composable
private fun <T> StateFlow<T>.collectAsStateWhen(enabled: Boolean, fallback: T): State<T> {
    return if (enabled) {
        collectAsState()
    } else {
        remember(fallback) { mutableStateOf(fallback) }
    }
}
