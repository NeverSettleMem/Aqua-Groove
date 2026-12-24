package com.aqua.groove

import com.aqua.groove.playback.LyricParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricParserTest {

    @Test
    fun parse_supportsMultiTimestampsAndChineseTranslations() {
        val lrc = """
            [ti:Aozora Jumping Heart]
            [00:05.20]Mita koto nai yume no kidou
            [00:10.50][00:40.00]Oikakete
        """.trimIndent()

        val translation = """
            [00:05.25]追寻前所未见的梦想轨迹
            [00:10.50]一路追赶
            [00:40.00]一路追赶
        """.trimIndent()

        val parsed = LyricParser.parse(lrc, translation)
        assertEquals(3, parsed.size)

        assertEquals(5200L, parsed[0].timeMs)
        assertEquals("Mita koto nai yume no kidou", parsed[0].text)
        assertEquals("追寻前所未见的梦想轨迹", parsed[0].translation)

        assertEquals(10500L, parsed[1].timeMs)
        assertEquals("Oikakete", parsed[1].text)
        assertEquals("一路追赶", parsed[1].translation)

        assertEquals(40000L, parsed[2].timeMs)
        assertEquals("Oikakete", parsed[2].text)
    }

    @Test
    fun findActiveIndex_binarySearchHandlesBoundaries() {
        val parsed = LyricParser.parse(
            """
            [00:02.00]Line 1
            [00:08.50]Line 2
            [00:15.00]Line 3
            """.trimIndent()
        )
        assertEquals(-1, LyricParser.findActiveIndex(parsed, 1500L))
        assertEquals(0, LyricParser.findActiveIndex(parsed, 2000L))
        assertEquals(0, LyricParser.findActiveIndex(parsed, 8499L))
        assertEquals(1, LyricParser.findActiveIndex(parsed, 8500L))
        assertEquals(2, LyricParser.findActiveIndex(parsed, 99999L))
        assertNull(parsed[0].translation)
    }
}
