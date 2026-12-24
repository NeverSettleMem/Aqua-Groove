package com.aqua.groove

import com.aqua.groove.core.util.AquaEasterEgg
import com.aqua.groove.data.remote.NeteaseApiService
import com.aqua.groove.data.remote.NeteaseCrypto
import com.aqua.groove.domain.model.AquaAccentTheme
import com.aqua.groove.domain.model.PlaybackOrderMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class NeteaseCryptoTest {

    @Test
    fun aquaPaletteAndPlaybackOrder_haveExpectedStates() {
        assertEquals(10, AquaAccentTheme.entries.size)
        assertEquals("海洋蓝", AquaAccentTheme.AQUA_BLUE.displayName)
        assertEquals("蜜柑橙", AquaAccentTheme.MIKAN_ORANGE.displayName)
        assertEquals("露比粉", AquaAccentTheme.COTTON_ROSE.displayName)
        val firstGreeting = AquaEasterEgg.greetingForTapCount(1)
        assertEquals("渡边曜", firstGreeting.tag)
        assertTrue(firstGreeting.quote.contains("Yousoro"))
        assertTrue(AquaEasterEgg.greetingForTapCount(10).isSecretFinale)

        // Verify 3-tap playback order cycle covers all 3 modes cleanly
        val m1 = PlaybackOrderMode.REPEAT_ONE
        val m2 = m1.next()
        val m3 = m2.next()
        val m4 = m3.next()
        assertEquals(PlaybackOrderMode.REPEAT_ALL, m2)
        assertEquals(PlaybackOrderMode.SHUFFLE, m3)
        assertEquals(PlaybackOrderMode.REPEAT_ONE, m4)
    }

    @Test
    fun weapiEncrypt_producesValidBase64And256HexEncSecKey() {
        val payload = NeteaseCrypto.weapiEncrypt(
            jsonText = """{"type":1}""",
            fixedSecretKey = "0123456789abcdef"
        )

        val decoded = Base64.getDecoder().decode(payload.params)
        assertTrue("weapi params should be non-empty AES ciphertext", decoded.isNotEmpty())
        assertEquals("RSA-1024 encSecKey must be exactly 256 hex chars", 256, payload.encSecKey.length)
        assertTrue(payload.encSecKey.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun eapiEncrypt_roundTripsPlaintextStructure() {
        val apiPath = "/api/song/enhance/player/url/v1"
        val json = """{"ids":"[12345]","level":"exhigh","encodeType":"flac"}"""

        val hexUpper = NeteaseCrypto.eapiEncrypt(apiPath, json)
        assertTrue("eapi output must be uppercase hex", hexUpper.all { it in '0'..'9' || it in 'A'..'F' })
        assertTrue(hexUpper.length % 2 == 0)

        val encryptedBytes = ByteArray(hexUpper.length / 2) { i ->
            hexUpper.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec("e82ckenh8dichen8".toByteArray(), "AES"))
        val decrypted = String(cipher.doFinal(encryptedBytes), Charsets.UTF_8)

        val parts = decrypted.split("-36cd479b6b5-")
        assertEquals(3, parts.size)
        assertEquals(apiPath, parts[0])
        assertEquals(json, parts[1])
        assertEquals(
            NeteaseCrypto.md5HexLower("nobody${apiPath}use${json}md5forencrypt"),
            parts[2]
        )
    }

    @Test
    fun neteaseSearchSongs_artistsAndLyrics_returnRealResults() = runBlocking {
        assumeTrue(
            "Skipped live Netease API integration test in offline/default test runs. " +
                "Set RUN_LIVE_NETEASE_TESTS=true to run.",
            System.getenv("RUN_LIVE_NETEASE_TESTS").equals("true", ignoreCase = true)
        )
        val api = NeteaseApiService()
        val searchRes = api.searchSongs("晴天 周杰伦", limit = 5)
        assertTrue("Search should succeed: ${searchRes.exceptionOrNull()}", searchRes.isSuccess)
        val candidates = searchRes.getOrThrow()
        assertTrue("Expected non-empty search results", candidates.isNotEmpty())
        assertTrue(
            "Expected HD cover URL populated from v3/song/detail",
            candidates.any { it.coverUrl.startsWith("https://") }
        )

        val firstId = candidates.first().songId
        val lyricRes = api.getLyrics(firstId)
        assertTrue("Lyrics request should succeed: ${lyricRes.exceptionOrNull()}", lyricRes.isSuccess)
        assertTrue("Expected non-empty LRC text", !lyricRes.getOrThrow().lrc.isNullOrBlank())

        val artistRes = api.searchArtists("周杰伦", limit = 5)
        assertTrue("Artist search should succeed: ${artistRes.exceptionOrNull()}", artistRes.isSuccess)
        val artists = artistRes.getOrThrow()
        assertTrue("Expected non-empty artist search results", artists.isNotEmpty())

        val artistSongs = api.getArtistTopSongs(artists.first().artistId)
        assertTrue("Artist top songs should succeed: ${artistSongs.exceptionOrNull()}", artistSongs.isSuccess)
        assertTrue("Expected non-empty artist top songs", artistSongs.getOrThrow().isNotEmpty())
    }
}
