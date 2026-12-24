package com.aqua.groove.ui.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aqua.groove.BuildConfig
import com.aqua.groove.data.preferences.UserSettings
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.AquaAccentTheme
import com.aqua.groove.domain.model.AudioQuality
import com.aqua.groove.domain.model.DarkModeOption
import com.aqua.groove.ui.adaptive.LocalAdaptiveLayout
import com.aqua.groove.ui.components.AudioQualityIcon

@Composable
fun SettingsScreen(
    settings: UserSettings,
    localTrackCount: Int,
    bottomOverlayPadding: PaddingValues,
    onSelectAppMode: (AppMode) -> Unit,
    onOpenNeteaseLogin: () -> Unit,
    onLogoutNetease: () -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onWallpaperScrimChange: (Float) -> Unit,
    onSelectAudioQuality: (AudioQuality) -> Unit,
    onToggleFilterShortAudio: (Boolean) -> Unit,
    onScanLocalNow: () -> Unit,
    onSelectAccentTheme: (AquaAccentTheme) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectDarkMode: (DarkModeOption) -> Unit
) {
    var showModeDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showScanDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    val adaptive = LocalAdaptiveLayout.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = adaptive.horizontalContentPadding,
            end = adaptive.horizontalContentPadding,
            top = 10.dp,
            bottom = bottomOverlayPadding.calculateBottomPadding() + 18.dp
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "settings_title") {
            Text(
                text = "设置",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            )
        }

        item(key = "sec_mode") {
            SettingsGroupCard(sectionTitle = "播放模式") {
                SettingsRowItem(
                    icon = Icons.Rounded.SwapHoriz,
                    title = "播放源",
                    value = settings.appMode.displayName,
                    onClick = { showModeDialog = true }
                )
            }
        }

        if (settings.appMode == AppMode.LOCAL) {
            item(key = "sec_local") {
                SettingsGroupCard(sectionTitle = "本地曲库") {
                    SettingsRowItem(
                        icon = Icons.Rounded.FolderOpen,
                        title = "音乐文件与扫描",
                        value = "已收录 $localTrackCount 首",
                        onClick = { showScanDialog = true }
                    )
                }
            }
        } else {
            item(key = "sec_online") {
                val accountValue = settings.neteaseUser?.let { u ->
                    if (u.isVip) "${u.nickname} (${u.vipBadgeText})" else u.nickname
                } ?: "未登录"

                SettingsGroupCard(sectionTitle = "网易云在线服务") {
                    SettingsRowItem(
                        icon = Icons.Rounded.AccountCircle,
                        title = "网易云账号",
                        value = accountValue,
                        onClick = onOpenNeteaseLogin
                    )
                    SettingsRowDivider()
                    SettingsCustomIconRowItem(
                        leadingIcon = {
                            AudioQualityIcon(
                                quality = settings.audioQuality,
                                tint = MaterialTheme.colorScheme.primary,
                                compact = true
                            )
                        },
                        title = "在线播放音质",
                        value = settings.audioQuality.displayName,
                        onClick = { showQualityDialog = true }
                    )
                    if (settings.neteaseUser != null) {
                        SettingsRowDivider()
                        SettingsRowItem(
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            title = "退出网易云账号",
                            value = "注销",
                            onClick = onLogoutNetease
                        )
                    }
                }
            }
        }

        item(key = "sec_appearance") {
            SettingsGroupCard(sectionTitle = "外观与个性化") {
                SettingsRowItem(
                    icon = Icons.Rounded.Wallpaper,
                    title = "应用背景壁纸",
                    value = if (settings.wallpaperPath != null) "已自定义" else "默认",
                    onClick = { showWallpaperDialog = true }
                )
                SettingsRowDivider()
                SettingsRowItem(
                    icon = Icons.Rounded.Palette,
                    title = "主题外观",
                    value = if (settings.useDynamicColor) "动态取色" else settings.accentTheme.displayName,
                    onClick = { showThemeDialog = true }
                )
            }
        }

        item(key = "sec_about") {
            SettingsGroupCard(sectionTitle = "关于") {
                SettingsRowItem(
                    icon = Icons.Rounded.Info,
                    title = "关于 Aqua Groove",
                    value = "v${BuildConfig.VERSION_NAME}",
                    onClick = { showAboutDialog = true }
                )
            }
        }
    }

    if (showModeDialog) {
        AlertDialog(
            onDismissRequest = { showModeDialog = false },
            title = { Text("切换播放源", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "本地音乐与网易云在线完全独立，切换后将重置当前播放队列。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AppMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectAppMode(mode)
                                    showModeDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.appMode == mode,
                                onClick = {
                                    onSelectAppMode(mode)
                                    showModeDialog = false
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(mode.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (mode == AppMode.LOCAL) {
                                        "本地扫描、DokiMeki 收藏、封面歌词匹配"
                                    } else {
                                        "网易云登录、全部歌单同步、VIP 歌曲播放"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showModeDialog = false }) { Text("关闭") } }
        )
    }

    if (showWallpaperDialog) {
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            title = { Text("应用背景壁纸", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "从相册挑选图片作为全局背景（覆盖主页、搜索、歌单与设置），系统会自动降采样以保持流畅。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showWallpaperDialog = false
                            onPickWallpaper()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("从相册选择壁纸") }

                    if (settings.wallpaperPath != null) {
                        Text(
                            text = "背景遮罩浓度：${(settings.wallpaperScrimAlpha * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = settings.wallpaperScrimAlpha,
                            onValueChange = onWallpaperScrimChange,
                            valueRange = 0.25f..0.90f
                        )
                        OutlinedButton(
                            onClick = {
                                onClearWallpaper()
                                showWallpaperDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("恢复默认背景") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showWallpaperDialog = false }) { Text("完成") } }
        )
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text("在线播放音质", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AudioQuality.entries.forEach { quality ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectAudioQuality(quality)
                                    showQualityDialog = false
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.audioQuality == quality,
                                onClick = {
                                    onSelectAudioQuality(quality)
                                    showQualityDialog = false
                                }
                            )
                            Spacer(Modifier.width(4.dp))
                            AudioQualityIcon(
                                quality = quality,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(quality.displayName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQualityDialog = false }) { Text("关闭") } }
        )
    }

    if (showScanDialog) {
        AlertDialog(
            onDismissRequest = { showScanDialog = false },
            title = { Text("音乐文件与扫描", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("过滤短音频与通话录音", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "忽略小于 30 秒的音频与系统录音",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = settings.filterShortAudio, onCheckedChange = onToggleFilterShortAudio)
                    }
                    Button(
                        onClick = {
                            onScanLocalNow()
                            showScanDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("立即重新扫描") }
                }
            },
            confirmButton = { TextButton(onClick = { showScanDialog = false }) { Text("关闭") } }
        )
    }

    if (showThemeDialog) {
        ThemeDialog(
            settings = settings,
            onSelectDarkMode = onSelectDarkMode,
            onToggleDynamicColor = onToggleDynamicColor,
            onSelectAccentTheme = onSelectAccentTheme,
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
}

@Composable
private fun SettingsGroupCard(
    sectionTitle: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    SettingsCustomIconRowItem(
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        },
        title = title,
        value = value,
        onClick = onClick
    )
}

@Composable
private fun SettingsCustomIconRowItem(
    leadingIcon: @Composable () -> Unit,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center
        ) {
            leadingIcon()
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(2.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 58.dp, end = 14.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}
