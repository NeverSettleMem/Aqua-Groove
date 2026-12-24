package com.aqua.groove.data.remote

import com.aqua.groove.core.network.SharedHttpClient
import com.aqua.groove.domain.model.AppMode
import com.aqua.groove.domain.model.AudioQuality
import com.aqua.groove.domain.model.NeteaseArtist
import com.aqua.groove.domain.model.NeteaseSearchCandidate
import com.aqua.groove.domain.model.NeteaseUser
import com.aqua.groove.domain.model.Playlist
import com.aqua.groove.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class QrCheckResult(
    val code: Int,
    val message: String,
    val cookie: String
)

data class SongUrlResult(
    val url: String?,
    val bitrate: Int = 0,
    val isFreeTrial: Boolean = false,
    val format: String = ""
)

data class LyricsResult(
    val lrc: String?,
    val translationLrc: String?
)

/**
 * Pure-Kotlin Netease Cloud Music API client.
 * - Reuses the app-wide shared [OkHttpClient] connection pool.
 * - Uses verified `/api/search/get` + `/api/v3/song/detail` batch enrichment for search & matching.
 * - Uses aligned desktop User-Agent and `weapi` / `eapi` crypto for QR login, playlists,
 *   VIP playback, and cloud-synced playlist management.
 */
class NeteaseApiService(
    private val client: OkHttpClient = SharedHttpClient.create()
) {

    companion object {
        private const val PC_CLIENT_UA =
            "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Safari/537.36 Chrome/91.0.4472.164 NeteaseMusicDesktop/3.1.17.204416"
        private const val PC_APP_VER = "3.1.17.204416"
    }

    private data class RawResponse(
        val body: String,
        val setCookies: List<String>
    )

    // region Cookie & HTTP Transport

    fun normalizeCookie(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        val base = if (trimmed.contains("=")) trimmed else "MUSIC_U=$trimmed"
        val map = LinkedHashMap<String, String>()
        base.split(";").forEach { segment ->
            val idx = segment.indexOf('=')
            if (idx > 0) {
                val k = segment.substring(0, idx).trim()
                val v = segment.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
            }
        }
        map.putIfAbsent("os", "pc")
        map.putIfAbsent("appver", PC_APP_VER)
        return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun extractCookieValue(cookie: String, key: String): String {
        return cookie.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter("$key=")
            .orEmpty()
    }

    private suspend fun postPlainApi(
        path: String,
        params: Map<String, String>,
        cookie: String = ""
    ): RawResponse = withContext(Dispatchers.IO) {
        val normalizedCookie = if (cookie.isBlank()) "os=pc; appver=$PC_APP_VER" else normalizeCookie(cookie)
        val formBuilder = FormBody.Builder()
        params.forEach { (k, v) -> formBuilder.add(k, v) }

        val request = Request.Builder()
            .url("https://music.163.com/api/$path")
            .post(formBuilder.build())
            .header("User-Agent", PC_CLIENT_UA)
            .header("Referer", "https://music.163.com/")
            .header("Cookie", normalizedCookie)
            .build()

        client.newCall(request).execute().use { response ->
            RawResponse(
                body = response.body?.string().orEmpty(),
                setCookies = response.headers("Set-Cookie")
            )
        }
    }

    private suspend fun postWeapi(
        path: String,
        payload: JSONObject,
        cookie: String = ""
    ): RawResponse = withContext(Dispatchers.IO) {
        val normalizedCookie = if (cookie.isBlank()) "os=pc; appver=$PC_APP_VER" else normalizeCookie(cookie)
        val csrf = extractCookieValue(normalizedCookie, "__csrf")
        if (!payload.has("csrf_token")) {
            payload.put("csrf_token", csrf)
        }
        val encrypted = NeteaseCrypto.weapiEncrypt(payload.toString())
        val formBody = FormBody.Builder()
            .add("params", encrypted.params)
            .add("encSecKey", encrypted.encSecKey)
            .build()

        val url = "https://music.163.com/weapi/$path" + if (csrf.isNotEmpty()) "?csrf_token=$csrf" else ""
        val request = Request.Builder()
            .url(url)
            .post(formBody)
            .header("User-Agent", PC_CLIENT_UA)
            .header("Referer", "https://music.163.com/")
            .header("Origin", "https://music.163.com")
            .header("Cookie", normalizedCookie)
            .build()

        client.newCall(request).execute().use { response ->
            RawResponse(
                body = response.body?.string().orEmpty(),
                setCookies = response.headers("Set-Cookie")
            )
        }
    }

    private suspend fun postEapi(
        endpointSuffix: String,
        payload: JSONObject,
        cookie: String = ""
    ): RawResponse = withContext(Dispatchers.IO) {
        val normalizedCookie = if (cookie.isBlank()) "os=pc; appver=$PC_APP_VER" else normalizeCookie(cookie)
        val musicU = extractCookieValue(normalizedCookie, "MUSIC_U")
        val csrf = extractCookieValue(normalizedCookie, "__csrf")

        val headerJson = JSONObject().apply {
            put("osver", "Microsoft-Windows-10-Professional-build-19045-64bit")
            put("deviceId", "aqua-groove-desktop")
            put("appver", PC_APP_VER)
            put("os", "pc")
            put("channel", "netease")
            put("requestId", "${System.currentTimeMillis()}_0001")
            if (musicU.isNotEmpty()) put("MUSIC_U", musicU)
            if (csrf.isNotEmpty()) put("__csrf", csrf)
        }
        payload.put("header", headerJson.toString())

        val apiPath = "/api/$endpointSuffix"
        val encryptedParams = NeteaseCrypto.eapiEncrypt(apiPath, payload.toString())
        val formBody = FormBody.Builder()
            .add("params", encryptedParams)
            .build()

        val request = Request.Builder()
            .url("https://interface3.music.163.com/eapi/$endpointSuffix")
            .post(formBody)
            .header("User-Agent", PC_CLIENT_UA)
            .header("Referer", "https://music.163.com/")
            .header("Cookie", normalizedCookie)
            .build()

        client.newCall(request).execute().use { response ->
            RawResponse(
                body = response.body?.string().orEmpty(),
                setCookies = response.headers("Set-Cookie")
            )
        }
    }

    // endregion

    // region Authentication & Account

    suspend fun createQrKey(): Result<String> = runCatching {
        val resp = postWeapi("login/qrcode/unikey", JSONObject().apply { put("type", 1) })
        val json = LenientJson.parseObject(resp.body)
        val key = json.optString("unikey")
        require(key.isNotBlank()) { "获取登录二维码失败 (code=${json.optInt("code")})" }
        key
    }

    suspend fun checkQrStatus(uniKey: String): Result<QrCheckResult> = runCatching {
        val resp = postWeapi(
            "login/qrcode/client/login",
            JSONObject().apply {
                put("key", uniKey)
                put("type", 1)
            }
        )
        val json = LenientJson.parseObject(resp.body)
        val code = json.optInt("code", 800)
        val message = json.optString("message", "")
        val cookiePairs = resp.setCookies.mapNotNull { header ->
            header.substringBefore(";").trim().takeIf { it.contains("=") }
        }
        val combinedCookie = if (cookiePairs.isNotEmpty()) {
            normalizeCookie(cookiePairs.joinToString("; "))
        } else {
            ""
        }
        QrCheckResult(code = code, message = message, cookie = combinedCookie)
    }

    suspend fun getAccountInfo(cookie: String): Result<NeteaseUser> = runCatching {
        val resp = postWeapi("w/nuser/account/get", JSONObject(), cookie)
        val json = LenientJson.parseObject(resp.body)
        val profile = json.optJSONObject("profile")
        val account = json.optJSONObject("account")
        require(profile != null && profile.optLong("userId", 0L) > 0L) {
            "未获取到有效的登录账号，请检查 Cookie 或重新扫码登录"
        }
        var vipType = maxOf(
            profile.optInt("vipType", 0),
            account?.optInt("vipType", 0) ?: 0
        )
        val vipDetail = fetchVipTierDetail(cookie)
        if (vipDetail.hasActiveVip && vipType <= 0) {
            vipType = 11
        }
        NeteaseUser(
            uid = profile.optLong("userId"),
            nickname = profile.optString("nickname", "网易云用户"),
            avatarUrl = LenientJson.toHttps(profile.optString("avatarUrl", "")),
            vipType = vipType,
            isSvip = vipDetail.isSvip,
            signature = profile.optString("signature", "")
        )
    }

    private data class VipTierDetail(
        val isSvip: Boolean = false,
        val hasActiveVip: Boolean = false
    )

    /**
     * Queries Netease VIP membership details to distinguish SVIP (redplus / 黑胶SVIP)
     * from standard VIP (associator / 黑胶VIP) and normal accounts.
     */
    private suspend fun fetchVipTierDetail(cookie: String): VipTierDetail {
        if (cookie.isBlank()) return VipTierDetail()
        return runCatching {
            val resp = postWeapi("music-vipmembership/client/vip/info", JSONObject(), cookie)
            val data = LenientJson.parseObject(resp.body).optJSONObject("data")
                ?: return@runCatching VipTierDetail()
            val now = System.currentTimeMillis()
            val redplus = data.optJSONObject("redplus")
            val associator = data.optJSONObject("associator")
            val isSvip = redplus != null && (
                redplus.optLong("expireTime", 0L) > now ||
                    (redplus.optInt("vipCode", 0) > 0 && redplus.optBoolean("isSign", false))
                )
            val hasAssociator = associator != null && associator.optLong("expireTime", 0L) > now
            VipTierDetail(isSvip = isSvip, hasActiveVip = isSvip || hasAssociator)
        }.getOrDefault(VipTierDetail())
    }

    // endregion

    // region Playlists & Discovery

    suspend fun getAllUserPlaylists(uid: Long, cookie: String): Result<List<Playlist>> = runCatching {
        val allPlaylists = mutableListOf<Playlist>()
        var offset = 0
        val pageSize = 50
        var hasMore = true

        while (hasMore && offset < 1000) {
            val resp = postWeapi(
                "user/playlist",
                JSONObject().apply {
                    put("uid", uid)
                    put("limit", pageSize)
                    put("offset", offset)
                    put("includeVideo", true)
                },
                cookie
            )
            val json = LenientJson.parseObject(resp.body)
            val array = json.optJSONArray("playlist") ?: break
            if (array.length() == 0) break

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optLong("id")
                val cover = LenientJson.toHttps(obj.optString("coverImgUrl", ""))
                val creator = obj.optJSONObject("creator")
                val creatorUid = creator?.optLong("userId", 0L) ?: 0L
                allPlaylists += Playlist(
                    id = "netease_pl_$id",
                    rawId = id,
                    name = obj.optString("name", "未命名歌单"),
                    source = AppMode.ONLINE,
                    trackCount = obj.optInt("trackCount", 0),
                    coverUris = if (cover.isNotBlank()) listOf(cover) else emptyList(),
                    description = obj.optString("description", "").takeIf { it != "null" }.orEmpty(),
                    creatorName = creator?.optString("nickname", "").orEmpty(),
                    isSubscribed = creatorUid != uid
                )
            }
            hasMore = json.optBoolean("more", false)
            offset += array.length()
        }
        allPlaylists
    }

    suspend fun getPlaylistTracks(playlistId: Long, cookie: String): Result<List<Track>> = runCatching {
        val resp = postPlainApi(
            "v6/playlist/detail",
            mapOf("id" to playlistId.toString(), "n" to "100000", "s" to "8"),
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val playlistObj = json.optJSONObject("playlist")
            ?: error("歌单加载失败 (code=${json.optInt("code")})")

        val resolvedById = LinkedHashMap<Long, Track>()
        val directTracks = playlistObj.optJSONArray("tracks")
        if (directTracks != null) {
            for (i in 0 until directTracks.length()) {
                val track = parseSongObject(directTracks.getJSONObject(i))
                resolvedById[track.rawId] = track
            }
        }

        val trackIdsArr = playlistObj.optJSONArray("trackIds")
        if (trackIdsArr == null || trackIdsArr.length() == 0) {
            return@runCatching resolvedById.values.toList()
        }

        val orderedIds = buildList(trackIdsArr.length()) {
            for (i in 0 until trackIdsArr.length()) {
                val id = trackIdsArr.getJSONObject(i).optLong("id", 0L)
                if (id > 0L) add(id)
            }
        }

        val missingIds = orderedIds.filterNot { resolvedById.containsKey(it) }
        if (missingIds.isNotEmpty()) {
            fetchSongDetailsBatch(missingIds, cookie).forEach { track ->
                resolvedById[track.rawId] = track
            }
        }

        orderedIds.mapNotNull { resolvedById[it] }
    }

    private suspend fun fetchSongDetailsBatch(songIds: List<Long>, cookie: String): List<Track> {
        val result = ArrayList<Track>(songIds.size)
        songIds.chunked(300).forEach { chunk ->
            val cArray = JSONArray().apply {
                chunk.forEach { id -> put(JSONObject().put("id", id)) }
            }
            val resp = postPlainApi(
                "v3/song/detail",
                mapOf("c" to cArray.toString()),
                cookie
            )
            val detailJson = runCatching { LenientJson.parseObject(resp.body) }.getOrNull() ?: return@forEach
            val songs = detailJson.optJSONArray("songs") ?: return@forEach
            for (i in 0 until songs.length()) {
                result += parseSongObject(songs.getJSONObject(i))
            }
        }
        return result
    }

    suspend fun getPersonalizedPlaylists(limit: Int = 12, cookie: String = ""): Result<List<Playlist>> = runCatching {
        val resp = postPlainApi(
            "personalized/playlist",
            mapOf("limit" to limit.toString(), "total" to "true", "n" to "1000"),
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val result = json.optJSONArray("result") ?: return@runCatching emptyList()
        buildList(result.length()) {
            for (i in 0 until result.length()) {
                val obj = result.getJSONObject(i)
                val id = obj.optLong("id")
                val cover = LenientJson.toHttps(obj.optString("picUrl", ""))
                add(
                    Playlist(
                        id = "netease_pl_$id",
                        rawId = id,
                        name = obj.optString("name", "推荐歌单"),
                        source = AppMode.ONLINE,
                        trackCount = obj.optInt("trackCount", 0),
                        coverUris = if (cover.isNotBlank()) listOf(cover) else emptyList(),
                        description = obj.optString("copywriter", ""),
                        creatorName = "网易云推荐"
                    )
                )
            }
        }
    }

    suspend fun getDailyRecommendSongs(cookie: String): Result<List<Track>> = runCatching {
        if (cookie.isBlank()) return@runCatching emptyList()
        val resp = postWeapi("v3/discovery/recommend/songs", JSONObject(), cookie)
        val json = LenientJson.parseObject(resp.body)
        val songs = json.optJSONObject("data")?.optJSONArray("dailySongs")
            ?: return@runCatching emptyList()
        buildList(songs.length()) {
            for (i in 0 until songs.length()) {
                add(parseSongObject(songs.getJSONObject(i)))
            }
        }
    }

    // endregion

    // region Search, Playback Streams & Lyrics

    suspend fun getSongPlayUrl(
        songId: Long,
        quality: AudioQuality,
        cookie: String
    ): Result<SongUrlResult> = runCatching {
        val tiers = buildList {
            add(quality.apiLevel)
            if (quality != AudioQuality.EXHIGH) add(AudioQuality.EXHIGH.apiLevel)
            if (quality != AudioQuality.STANDARD) add(AudioQuality.STANDARD.apiLevel)
        }

        for (level in tiers) {
            val encodeType = if (level == "lossless" || level == "hires") "flac" else "aac"
            val payload = JSONObject().apply {
                put("ids", "[$songId]")
                put("level", level)
                put("encodeType", encodeType)
            }
            val eapiResult = runCatching {
                val resp = postEapi("song/enhance/player/url/v1", payload, cookie)
                parseSongUrlResponse(resp.body)
            }.getOrNull()

            if (eapiResult != null && !eapiResult.url.isNullOrBlank()) {
                return@runCatching eapiResult
            }

            val weapiResult = runCatching {
                val resp = postWeapi(
                    "song/enhance/player/url/v1",
                    JSONObject().apply {
                        put("ids", JSONArray().put(songId))
                        put("level", level)
                        put("encodeType", encodeType)
                    },
                    cookie
                )
                parseSongUrlResponse(resp.body)
            }.getOrNull()

            if (weapiResult != null && !weapiResult.url.isNullOrBlank()) {
                return@runCatching weapiResult
            }
        }

        SongUrlResult(url = null)
    }

    private fun parseSongUrlResponse(body: String): SongUrlResult? {
        if (body.isBlank()) return null
        val json = LenientJson.parseObject(body)
        val data = json.optJSONArray("data") ?: return null
        if (data.length() == 0) return null
        val item = data.getJSONObject(0)
        val rawUrl = item.optString("url", "")
        val url = if (rawUrl.isBlank() || rawUrl == "null") null else LenientJson.toHttps(rawUrl)
        val trial = item.optJSONObject("freeTrialInfo") != null
        return SongUrlResult(
            url = url,
            bitrate = item.optInt("br", 0),
            isFreeTrial = trial,
            format = item.optString("type", "")
        )
    }

    suspend fun searchSongs(
        keywords: String,
        limit: Int = 20,
        offset: Int = 0,
        cookie: String = ""
    ): Result<List<NeteaseSearchCandidate>> = runCatching {
        val resp = postPlainApi(
            "search/get",
            mapOf(
                "s" to keywords,
                "type" to "1",
                "limit" to limit.toString(),
                "offset" to offset.toString()
            ),
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val code = json.optInt("code", 200)
        require(code == 200) {
            json.optString("message").ifBlank { "网易云搜索返回异常 (code=$code)" }
        }

        val songsArr = json.optJSONObject("result")?.optJSONArray("songs")
            ?: return@runCatching emptyList()
        if (songsArr.length() == 0) return@runCatching emptyList()

        val basicTracks = buildList(songsArr.length()) {
            for (i in 0 until songsArr.length()) {
                add(parseSongObject(songsArr.getJSONObject(i)))
            }
        }

        val detailedById = runCatching {
            fetchSongDetailsBatch(basicTracks.map { it.rawId }, cookie).associateBy { it.rawId }
        }.getOrDefault(emptyMap())

        basicTracks.map { basic ->
            val rich = detailedById[basic.rawId] ?: basic
            NeteaseSearchCandidate(
                songId = rich.rawId,
                title = rich.title,
                artist = rich.artist,
                album = rich.album,
                durationMs = if (rich.durationMs > 0L) rich.durationMs else basic.durationMs,
                coverUrl = rich.artworkUri.orEmpty(),
                isVip = rich.isVip || basic.isVip
            )
        }
    }

    suspend fun searchPlaylists(
        keywords: String,
        limit: Int = 20,
        cookie: String = ""
    ): Result<List<Playlist>> = runCatching {
        val resp = postPlainApi(
            "search/get",
            mapOf(
                "s" to keywords,
                "type" to "1000",
                "limit" to limit.toString(),
                "offset" to "0"
            ),
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val playlists = json.optJSONObject("result")?.optJSONArray("playlists")
            ?: return@runCatching emptyList()
        buildList(playlists.length()) {
            for (i in 0 until playlists.length()) {
                val obj = playlists.getJSONObject(i)
                val id = obj.optLong("id")
                val cover = LenientJson.toHttps(obj.optString("coverImgUrl", ""))
                add(
                    Playlist(
                        id = "netease_pl_$id",
                        rawId = id,
                        name = obj.optString("name", "未命名歌单"),
                        source = AppMode.ONLINE,
                        trackCount = obj.optInt("trackCount", 0),
                        coverUris = if (cover.isNotBlank()) listOf(cover) else emptyList(),
                        description = obj.optString("description", "").takeIf { it != "null" }.orEmpty(),
                        creatorName = obj.optJSONObject("creator")?.optString("nickname", "").orEmpty()
                    )
                )
            }
        }
    }

    suspend fun searchArtists(
        keywords: String,
        limit: Int = 20,
        cookie: String = ""
    ): Result<List<NeteaseArtist>> = runCatching {
        val resp = postPlainApi(
            "search/get",
            mapOf(
                "s" to keywords,
                "type" to "100",
                "limit" to limit.toString(),
                "offset" to "0"
            ),
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val artists = json.optJSONObject("result")?.optJSONArray("artists")
            ?: return@runCatching emptyList()
        buildList(artists.length()) {
            for (i in 0 until artists.length()) {
                val obj = artists.getJSONObject(i)
                val id = obj.optLong("id", 0L)
                if (id <= 0L) continue
                val pic = LenientJson.toHttps(
                    obj.optString("img1v1Url", "").ifBlank { obj.optString("picUrl", "") }
                )
                add(
                    NeteaseArtist(
                        artistId = id,
                        name = obj.optString("name", "未知歌手"),
                        avatarUrl = pic,
                        albumCount = obj.optInt("albumSize", 0),
                        musicCount = obj.optInt("musicSize", 0)
                    )
                )
            }
        }
    }

    suspend fun getArtistTopSongs(
        artistId: Long,
        cookie: String = ""
    ): Result<List<Track>> = runCatching {
        val primaryResp = runCatching {
            postPlainApi("artist/top/song", mapOf("id" to artistId.toString()), cookie)
        }.getOrNull()

        val primarySongs = primaryResp?.body?.let { body ->
            runCatching { LenientJson.parseObject(body).optJSONArray("songs") }.getOrNull()
        }

        val songsArr = if (primarySongs != null && primarySongs.length() > 0) {
            primarySongs
        } else {
            val fallbackResp = postPlainApi("v1/artist/$artistId", emptyMap(), cookie)
            LenientJson.parseObject(fallbackResp.body).optJSONArray("hotSongs")
        } ?: return@runCatching emptyList()

        buildList(songsArr.length()) {
            for (i in 0 until songsArr.length()) {
                add(parseSongObject(songsArr.getJSONObject(i)))
            }
        }
    }

    suspend fun getLyrics(songId: Long, cookie: String = ""): Result<LyricsResult> = runCatching {
        val resp = postPlainApi(
            "song/lyric",
            mapOf(
                "id" to songId.toString(),
                "lv" to "-1",
                "tv" to "-1",
                "rv" to "-1"
            ),
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val lrc = json.optJSONObject("lrc")?.optString("lyric", "")?.takeIf { it.isNotBlank() }
        val tlyric = json.optJSONObject("tlyric")?.optString("lyric", "")?.takeIf { it.isNotBlank() }
        LyricsResult(lrc = lrc, translationLrc = tlyric)
    }

    // endregion

    // region Cloud-Synced Favorites & Playlist Mutations

    suspend fun likeSong(songId: Long, like: Boolean, cookie: String): Result<Boolean> = runCatching {
        val resp = postWeapi(
            "radio/like",
            JSONObject().apply {
                put("trackId", songId)
                put("like", like)
                put("alg", "itembased")
                put("time", 25)
            },
            cookie
        )
        LenientJson.parseObject(resp.body).optInt("code") == 200
    }

    suspend fun getLikedSongIds(uid: Long, cookie: String): Result<Set<Long>> = runCatching {
        if (uid <= 0L || cookie.isBlank()) return@runCatching emptySet()
        val resp = postWeapi(
            "song/like/get",
            JSONObject().apply { put("uid", uid) },
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val idsArr = json.optJSONArray("ids") ?: return@runCatching emptySet()
        buildSet(idsArr.length()) {
            for (i in 0 until idsArr.length()) {
                val id = idsArr.optLong(i, 0L)
                if (id > 0L) add(id)
            }
        }
    }

    suspend fun createOnlinePlaylist(
        name: String,
        isPrivate: Boolean,
        cookie: String
    ): Result<Long> = runCatching {
        require(cookie.isNotBlank()) { "请先登录网易云音乐账号" }
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "歌单名称不能为空" }

        val resp = postWeapi(
            "playlist/create",
            JSONObject().apply {
                put("name", cleanName)
                put("privacy", if (isPrivate) 10 else 0)
                put("type", "NORMAL")
            },
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val code = json.optInt("code", -1)
        require(code == 200) {
            val msg = json.optString("message").ifBlank { json.optString("msg") }
            when (code) {
                301 -> "登录已失效，请重新登录网易云账号"
                else -> msg.ifBlank { "创建网易云歌单失败 (code=$code)" }
            }
        }
        val createdId = json.optLong("id", 0L).takeIf { it > 0L }
            ?: json.optJSONObject("playlist")?.optLong("id", 0L)
            ?: 0L
        require(createdId > 0L) { "歌单创建成功但未返回歌单 ID" }
        createdId
    }

    suspend fun manipulatePlaylistTrack(
        playlistId: Long,
        songId: Long,
        add: Boolean,
        cookie: String
    ): Result<Unit> = runCatching {
        require(cookie.isNotBlank()) { "请先登录网易云音乐账号" }
        val op = if (add) "add" else "del"

        suspend fun sendRequest(idsJsonArray: String): JSONObject {
            val resp = postWeapi(
                "playlist/manipulate/tracks",
                JSONObject().apply {
                    put("op", op)
                    put("pid", playlistId)
                    put("trackIds", idsJsonArray)
                    put("imme", "true")
                },
                cookie
            )
            return LenientJson.parseObject(resp.body)
        }

        var json = sendRequest("[$songId]")
        var code = json.optInt("code", json.optInt("status", -1))
        if (code == 512) {
            json = sendRequest("[$songId,$songId]")
            code = json.optInt("code", json.optInt("status", -1))
        }

        when (code) {
            200 -> Unit
            502 -> error(if (add) "该歌曲已存在于目标歌单中" else "歌单中未找到该歌曲")
            301 -> error("登录已失效，请重新登录网易云账号")
            else -> {
                val msg = json.optString("message").ifBlank { json.optString("msg") }
                error(msg.ifBlank { if (add) "添加到网易云歌单失败 (code=$code)" else "从网易云歌单移除失败 (code=$code)" })
            }
        }
    }

    suspend fun deleteOnlinePlaylist(
        playlistId: Long,
        cookie: String
    ): Result<Unit> = runCatching {
        require(cookie.isNotBlank()) { "请先登录网易云音乐账号" }
        val resp = postWeapi(
            "playlist/remove",
            JSONObject().apply {
                put("ids", "[$playlistId]")
            },
            cookie
        )
        val json = LenientJson.parseObject(resp.body)
        val code = json.optInt("code", -1)
        require(code == 200) {
            val msg = json.optString("message").ifBlank { json.optString("msg") }
            msg.ifBlank { "删除网易云歌单失败 (code=$code)" }
        }
    }

    // endregion

    private fun parseSongObject(obj: JSONObject): Track {
        val id = obj.optLong("id")
        val title = obj.optString("name", "未知歌曲")
        val artistsArr = obj.optJSONArray("ar") ?: obj.optJSONArray("artists")
        val artist = buildString {
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    if (i > 0) append(" / ")
                    append(artistsArr.getJSONObject(i).optString("name", ""))
                }
            }
        }.ifBlank { "未知艺术家" }

        val albumObj = obj.optJSONObject("al") ?: obj.optJSONObject("album")
        val albumName = albumObj?.optString("name", "").orEmpty().ifBlank { "未知专辑" }
        val coverUrl = LenientJson.toHttps(albumObj?.optString("picUrl", "").orEmpty())
        val durationMs = obj.optLong("dt", obj.optLong("duration", 0L))
        val fee = obj.optInt("fee", 0)

        return Track(
            id = "netease_$id",
            rawId = id,
            source = AppMode.ONLINE,
            title = title,
            artist = artist,
            album = albumName,
            genre = "网易云音乐",
            durationMs = durationMs,
            mediaUri = "",
            artworkUri = coverUrl.takeIf { it.isNotBlank() },
            isFavorite = false,
            isVip = fee == 1
        )
    }
}
