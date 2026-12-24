package com.aqua.groove.domain.model

enum class AppMode(val displayName: String, val badgeName: String, val subtitle: String) {
    LOCAL("本地音乐", "本地", "离线曲库"),
    ONLINE("网易云在线", "在线", "网易云音乐")
}

enum class AudioQuality(val displayName: String, val apiLevel: String, val badge: String) {
    STANDARD("标准", "standard", "STD"),
    EXHIGH("极高", "exhigh", "HQ"),
    LOSSLESS("无损 SQ", "lossless", "SQ"),
    HIRES("Hi-Res", "hires", "HR")
}

/**
 * Unified 3-state playback order mode cycled by a single player control button:
 * 单曲循环 -> 列表循环 -> 随机播放
 */
enum class PlaybackOrderMode(val label: String) {
    REPEAT_ONE("单曲循环"),
    REPEAT_ALL("列表循环"),
    SHUFFLE("随机播放");

    fun next(): PlaybackOrderMode = when (this) {
        REPEAT_ALL -> SHUFFLE
        SHUFFLE -> REPEAT_ONE
        REPEAT_ONE -> REPEAT_ALL
    }
}

enum class DarkModeOption(val displayName: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色")
}

/**
 * 10-color Aqua Groove Material 3 theme palette with concise single-line color names.
 */
enum class AquaAccentTheme(
    val displayName: String,
    val seedColorHex: Long
) {
    AQUA_BLUE("海洋蓝", 0xFF009FE8),
    MIKAN_ORANGE("蜜柑橙", 0xFFFF8A2B),
    SAKURA_PINK("樱梨粉", 0xFFFF82A3),
    EMERALD_GREEN("果南绿", 0xFF12B892),
    CRIMSON_RED("黛雅红", 0xFFE6394F),
    SAILOR_SKY("水手蓝", 0xFF39A8F6),
    TWILIGHT_GRAY("堕天灰", 0xFF77808C),
    SUNFLOWER_GOLD("向日葵黄", 0xFFD9A600),
    ELEGANT_VIOLET("鞠莉紫", 0xFF9F54C4),
    COTTON_ROSE("露比粉", 0xFFF266AB)
}
