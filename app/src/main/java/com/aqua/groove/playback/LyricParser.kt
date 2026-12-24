package com.aqua.groove.playback

import com.aqua.groove.domain.model.LyricLine
import java.io.File

/**
 * Lightweight, allocation-conscious LRC parser supporting multi-timestamp lines,
 * millisecond/centisecond timestamps, sidecar .lrc files, and synchronized Chinese translations.
 */
object LyricParser {

    private val TIME_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(rawLrc: String?, rawTranslation: String? = null): List<LyricLine> {
        if (rawLrc.isNullOrBlank()) return emptyList()

        val mainEntries = parseSingle(rawLrc)
        if (mainEntries.isEmpty()) return emptyList()

        val translationEntries = if (!rawTranslation.isNullOrBlank()) parseSingle(rawTranslation) else emptyList()
        if (translationEntries.isEmpty()) {
            return mainEntries.map { LyricLine(timeMs = it.first, text = it.second) }
        }

        // Two-pointer alignment matching translation lines within 350ms
        var transIdx = 0
        return mainEntries.map { (timeMs, text) ->
            while (transIdx + 1 < translationEntries.size &&
                translationEntries[transIdx + 1].first <= timeMs + 350L &&
                kotlin.math.abs(translationEntries[transIdx + 1].first - timeMs) <=
                kotlin.math.abs(translationEntries[transIdx].first - timeMs)
            ) {
                transIdx++
            }
            val matchedTrans = translationEntries.getOrNull(transIdx)
                ?.takeIf { kotlin.math.abs(it.first - timeMs) <= 350L }
                ?.second
                ?.takeIf { it.isNotBlank() && it != text }

            LyricLine(timeMs = timeMs, text = text, translation = matchedTrans)
        }
    }

    private fun parseSingle(raw: String): List<Pair<Long, String>> {
        val entries = mutableListOf<Pair<Long, String>>()
        raw.lineSequence().forEach { line ->
            val matches = TIME_TAG_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(TIME_TAG_REGEX, "").trim()
            if (text.isBlank()) return@forEach

            matches.forEach { match ->
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                entries += (min * 60_000L + sec * 1_000L + millis) to text
            }
        }
        return entries.sortedBy { it.first }
    }

    /**
     * Looks for a matching .lrc file sitting next to a local audio file (e.g. Song.flac -> Song.lrc).
     */
    fun loadSidecarLrc(audioFilePath: String?): String? {
        if (audioFilePath.isNullOrBlank()) return null
        return runCatching {
            val dotIdx = audioFilePath.lastIndexOf('.')
            if (dotIdx <= 0) return null
            val lrcFile = File(audioFilePath.substring(0, dotIdx) + ".lrc")
            if (lrcFile.exists() && lrcFile.canRead() && lrcFile.length() <= 512 * 1024) {
                lrcFile.readText(Charsets.UTF_8)
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * O(log n) binary search for the active lyric line index at [positionMs].
     */
    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
