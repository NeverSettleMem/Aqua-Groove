package com.aqua.groove.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.AquaAccentTheme
import com.aqua.groove.domain.model.AudioQuality
import com.aqua.groove.domain.model.DarkModeOption
import com.aqua.groove.domain.model.NeteaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "aqua_groove_prefs")

@Immutable
data class UserSettings(
    val appMode: AppMode = AppMode.LOCAL,
    val wallpaperPath: String? = null,
    val wallpaperScrimAlpha: Float = 0.70f,
    val audioQuality: AudioQuality = AudioQuality.EXHIGH,
    val filterShortAudio: Boolean = true,
    val accentTheme: AquaAccentTheme = AquaAccentTheme.AQUA_BLUE,
    val useDynamicColor: Boolean = false,
    val darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    val neteaseUser: NeteaseUser? = null
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val APP_MODE = stringPreferencesKey("app_mode")
        val WALLPAPER_PATH = stringPreferencesKey("wallpaper_path")
        val WALLPAPER_SCRIM = floatPreferencesKey("wallpaper_scrim_alpha")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val FILTER_SHORT_AUDIO = booleanPreferencesKey("filter_short_audio")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val NETEASE_COOKIE = stringPreferencesKey("netease_cookie")
        val NETEASE_UID = longPreferencesKey("netease_uid")
        val NETEASE_NICKNAME = stringPreferencesKey("netease_nickname")
        val NETEASE_AVATAR = stringPreferencesKey("netease_avatar")
        val NETEASE_VIP = intPreferencesKey("netease_vip")
        val NETEASE_IS_SVIP = booleanPreferencesKey("netease_is_svip")
        val NETEASE_SIGNATURE = stringPreferencesKey("netease_signature")
    }

    val settingsFlow: Flow<UserSettings> = context.appDataStore.data.map { prefs ->
        val uid = prefs[Keys.NETEASE_UID] ?: 0L
        val user = if (uid > 0L) {
            NeteaseUser(
                uid = uid,
                nickname = prefs[Keys.NETEASE_NICKNAME].orEmpty(),
                avatarUrl = prefs[Keys.NETEASE_AVATAR].orEmpty(),
                vipType = prefs[Keys.NETEASE_VIP] ?: 0,
                isSvip = prefs[Keys.NETEASE_IS_SVIP] ?: false,
                signature = prefs[Keys.NETEASE_SIGNATURE].orEmpty()
            )
        } else null

        UserSettings(
            appMode = prefs[Keys.APP_MODE]?.let { runCatching { AppMode.valueOf(it) }.getOrNull() } ?: AppMode.LOCAL,
            wallpaperPath = prefs[Keys.WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
            wallpaperScrimAlpha = prefs[Keys.WALLPAPER_SCRIM] ?: 0.70f,
            audioQuality = prefs[Keys.AUDIO_QUALITY]?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() }
                ?: AudioQuality.EXHIGH,
            filterShortAudio = prefs[Keys.FILTER_SHORT_AUDIO] ?: true,
            accentTheme = prefs[Keys.ACCENT_THEME]?.let { runCatching { AquaAccentTheme.valueOf(it) }.getOrNull() }
                ?: AquaAccentTheme.AQUA_BLUE,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            darkModeOption = prefs[Keys.DARK_MODE]?.let { runCatching { DarkModeOption.valueOf(it) }.getOrNull() }
                ?: DarkModeOption.SYSTEM,
            neteaseUser = user
        )
    }.distinctUntilChanged()

    val cookieFlow: Flow<String> = context.appDataStore.data
        .map { SecureCookieCipher.decrypt(it[Keys.NETEASE_COOKIE].orEmpty()) }
        .distinctUntilChanged()

    suspend fun getCookieSync(): String = cookieFlow.first()

    suspend fun setAppMode(mode: AppMode) {
        context.appDataStore.edit { it[Keys.APP_MODE] = mode.name }
    }

    suspend fun setWallpaperPath(path: String?) {
        context.appDataStore.edit {
            if (path.isNullOrBlank()) it.remove(Keys.WALLPAPER_PATH) else it[Keys.WALLPAPER_PATH] = path
        }
    }

    suspend fun setWallpaperScrimAlpha(alpha: Float) {
        context.appDataStore.edit { it[Keys.WALLPAPER_SCRIM] = alpha.coerceIn(0.25f, 0.92f) }
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.appDataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    suspend fun setFilterShortAudio(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.FILTER_SHORT_AUDIO] = enabled }
    }

    suspend fun setAccentTheme(theme: AquaAccentTheme) {
        context.appDataStore.edit { it[Keys.ACCENT_THEME] = theme.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDarkModeOption(option: DarkModeOption) {
        context.appDataStore.edit { it[Keys.DARK_MODE] = option.name }
    }

    suspend fun saveNeteaseSession(cookie: String, user: NeteaseUser) {
        val encryptedCookie = SecureCookieCipher.encrypt(cookie)
        context.appDataStore.edit {
            it[Keys.NETEASE_COOKIE] = encryptedCookie
            it[Keys.NETEASE_UID] = user.uid
            it[Keys.NETEASE_NICKNAME] = user.nickname
            it[Keys.NETEASE_AVATAR] = user.avatarUrl
            it[Keys.NETEASE_VIP] = user.vipType
            it[Keys.NETEASE_IS_SVIP] = user.isSvip
            it[Keys.NETEASE_SIGNATURE] = user.signature
        }
    }

    suspend fun clearNeteaseSession() {
        context.appDataStore.edit {
            it.remove(Keys.NETEASE_COOKIE)
            it.remove(Keys.NETEASE_UID)
            it.remove(Keys.NETEASE_NICKNAME)
            it.remove(Keys.NETEASE_AVATAR)
            it.remove(Keys.NETEASE_VIP)
            it.remove(Keys.NETEASE_IS_SVIP)
            it.remove(Keys.NETEASE_SIGNATURE)
        }
    }
}
