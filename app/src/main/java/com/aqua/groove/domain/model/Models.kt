package com.aqua.groove.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class Track(
    val id: String,
    val rawId: Long,
    val source: AppMode,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "未知流派",
    val durationMs: Long = 0L,
    val mediaUri: String = "",
    val artworkUri: String? = null,
    val isFavorite: Boolean = false,
    val isVip: Boolean = false,
    val playCount: Int = 0,
    val dateAddedSec: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val filePath: String? = null,
    val matchedLyrics: String? = null,
    val matchedTranslationLyrics: String? = null
) {
    val artistAndAlbum: String
        get() = buildString {
            append(artist.ifBlank { "未知艺术家" })
            if (album.isNotBlank() && album != "<unknown>") {
                append(" · ")
                append(album)
            }
        }
}

@Immutable
data class Playlist(
    val id: String,
    val rawId: Long,
    val name: String,
    val source: AppMode,
    val trackCount: Int,
    val coverUris: List<String> = emptyList(),
    val description: String = "",
    val creatorName: String = "",
    val isSystemDokiMeki: Boolean = false,
    val isSubscribed: Boolean = false
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null
)

enum class NeteaseVipTier {
    NORMAL,
    VIP,
    SVIP
}

@Immutable
data class NeteaseUser(
    val uid: Long,
    val nickname: String,
    val avatarUrl: String,
    val vipType: Int,
    val isSvip: Boolean = false,
    val signature: String = ""
) {
    val vipTier: NeteaseVipTier
        get() = when {
            isSvip -> NeteaseVipTier.SVIP
            vipType > 0 -> NeteaseVipTier.VIP
            else -> NeteaseVipTier.NORMAL
        }

    val isVip: Boolean get() = vipTier != NeteaseVipTier.NORMAL

    val vipBadgeText: String
        get() = when (vipTier) {
            NeteaseVipTier.SVIP -> "黑胶SVIP"
            NeteaseVipTier.VIP -> if (vipType >= 11) "黑胶VIP" else "VIP"
            NeteaseVipTier.NORMAL -> "普通用户"
        }
}

@Immutable
data class NeteaseArtist(
    val artistId: Long,
    val name: String,
    val avatarUrl: String,
    val albumCount: Int = 0,
    val musicCount: Int = 0
)

@Immutable
data class NeteaseSearchCandidate(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val coverUrl: String,
    val isVip: Boolean = false
)

sealed interface QrLoginState {
    data object Idle : QrLoginState
    data object Loading : QrLoginState
    data class Ready(val qrUrl: String, val statusText: String = "请使用网易云音乐 App 扫码") : QrLoginState
    data class Scanned(val qrUrl: String, val statusText: String = "已扫码，请在手机上确认登录") : QrLoginState
    data class Success(val user: NeteaseUser) : QrLoginState
    data class Error(val message: String) : QrLoginState
}
