package com.aqua.groove.core.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Immutable
import com.aqua.groove.domain.model.AquaAccentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

@Immutable
data class AquaGreeting(
    val tag: String,
    val quote: String,
    val accentColorHex: Long,
    val isSecretFinale: Boolean = false
)

/**
 * Playful wave-emblem Easter-egg engine restoring the original 9 iconic catchphrases
 * plus the 10th-tap "0 -> 1" finale and lightweight synthesized celesta chime.
 */
object AquaEasterEgg {

    private val waveNotes = listOf(
        AquaGreeting("渡边曜", "全速前进——Yousoro~! ⛵", AquaAccentTheme.SAILOR_SKY.seedColorHex),
        AquaGreeting("高海千歌", "想要闪耀！一起从 0 走向 1 吧！🍊", AquaAccentTheme.MIKAN_ORANGE.seedColorHex),
        AquaGreeting("樱内梨子", "梨子激光 Beam~♪ 🌸", AquaAccentTheme.SAKURA_PINK.seedColorHex),
        AquaGreeting("松浦果南", "今天也要充满活力，ハグしよ？🐬", AquaAccentTheme.EMERALD_GREEN.seedColorHex),
        AquaGreeting("黑泽黛雅", "ぶっぶーですわ！认真听歌哦 🌺", AquaAccentTheme.CRIMSON_RED.seedColorHex),
        AquaGreeting("津岛善子", "堕天吧，我的小恶魔！😈", AquaAccentTheme.TWILIGHT_GRAY.seedColorHex),
        AquaGreeting("国木田花丸", "这就是未来 zura～！🌻", AquaAccentTheme.SUNFLOWER_GOLD.seedColorHex),
        AquaGreeting("小原鞠莉", "It's joke~ Shiny!! ✨", AquaAccentTheme.ELEGANT_VIOLET.seedColorHex),
        AquaGreeting("黑泽露比", "がんばルビィ！加油露比！🍭", AquaAccentTheme.COTTON_ROSE.seedColorHex)
    )

    private val secretFinale = AquaGreeting(
        tag = "Aqua",
        quote = "0 から 1 へ！Sunshine!! 🌊✨",
        accentColorHex = AquaAccentTheme.AQUA_BLUE.seedColorHex,
        isSecretFinale = true
    )

    fun greetingForTapCount(tapCount: Int): AquaGreeting {
        if (tapCount > 0 && tapCount % 10 == 0) return secretFinale
        val index = ((tapCount - 1).coerceAtLeast(0)) % waveNotes.size
        return waveNotes[index]
    }

    suspend fun playSparkleChime(isFinale: Boolean) = withContext(Dispatchers.Default) {
        runCatching {
            val sampleRate = 22050
            val notes = if (isFinale) {
                doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
            } else {
                doubleArrayOf(783.99, 1046.50)
            }
            val noteGapSec = 0.085
            val tailSec = 0.24
            val totalDurationSec = notes.size * noteGapSec + tailSec
            val totalSamples = (sampleRate * totalDurationSec).toInt()
            val pcm = ShortArray(totalSamples)

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                var sample = 0.0
                for (nIdx in notes.indices) {
                    val noteStart = nIdx * noteGapSec
                    val dt = t - noteStart
                    if (dt >= 0.0) {
                        val freq = notes[nIdx]
                        val env = exp(-dt * 11.5) * (1.0 - exp(-dt * 180.0))
                        val wave = sin(2.0 * PI * freq * dt) + 0.28 * sin(2.0 * PI * freq * 2.0 * dt)
                        sample += wave * env * 0.22
                    }
                }
                pcm[i] = (sample.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                delay((totalDurationSec * 1000).toLong() + 40L)
                track.stop()
            } finally {
                track.release()
            }
        }
    }
}
