package com.aqua.groove

import com.aqua.groove.data.remote.LenientJson
import org.junit.Assert.assertEquals
import org.junit.Test

class LenientJsonTest {

    @Test
    fun parseObject_handlesDuplicateKeysLastWriteWins() {
        // Mirrors Netease /api/search/get responses containing duplicate "alias" keys
        val raw = """
            {
              "code": 200,
              "result": {
                "songs": [
                  {
                    "id": 186016,
                    "name": "晴天",
                    "alias": ["Album Version"],
                    "alias": ["Classic Track"]
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = LenientJson.parseObject(raw)
        assertEquals(200, parsed.getInt("code"))
        val song = parsed.getJSONObject("result").getJSONArray("songs").getJSONObject(0)
        assertEquals(186016L, song.getLong("id"))
        assertEquals("Classic Track", song.getJSONArray("alias").getString(0))
    }

    @Test
    fun toHttps_upgradesHttpUrlsOnly() {
        assertEquals("https://p1.music.126.net/a.jpg", LenientJson.toHttps("http://p1.music.126.net/a.jpg"))
        assertEquals("https://p1.music.126.net/a.jpg", LenientJson.toHttps("https://p1.music.126.net/a.jpg"))
        assertEquals("", LenientJson.toHttps(""))
    }
}
