package com.groovedeck.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthesizes a subtle, tactile analog vinyl needle-drop sound effect
 * (soft stylus thump + brief delicate groove crackle) played when dropping the tonearm.
 */
object NeedleDropSfx {

    private const val SAMPLE_RATE = 44_100
    private val cachedPcm: ShortArray by lazy { generateNeedleDropPcm() }

    fun play(volume: Float = 0.7f) {
        val vol = volume.coerceIn(0.1f, 1f)
        Thread {
            val pcm = cachedPcm
            val scaled = ShortArray(pcm.size) { i ->
                (pcm[i] * vol).toInt().coerceIn(-32768, 32767).toShort()
            }
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(scaled.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@Thread

            try {
                track.write(scaled, 0, scaled.size)
                track.play()
                Thread.sleep(390L)
            } catch (_: Exception) {
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun generateNeedleDropPcm(): ShortArray {
        val durationSec = 0.36
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(4049)
        var lp = 0f
        var popDecay = 0f

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE

            // Warm damped stylus-on-vinyl low thump (78Hz -> 30Hz)
            val thumpFreq = 30.0 + 48.0 * exp(-t * 28.0)
            val thumpEnv = (t / 0.008).coerceIn(0.0, 1.0) * exp(-t * 17.5)
            val thump = sin(2.0 * PI * thumpFreq * t) * thumpEnv * 0.55

            // Delicate surface crackle & warm hiss fading cleanly
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.88f + white * 0.12f
            if (t > 0.03 && rng.nextFloat() < 0.0045f) {
                popDecay = (0.14f + rng.nextFloat() * 0.24f) * (if (rng.nextBoolean()) 1f else -1f)
            }
            popDecay *= 0.82f
            val tailFade = exp(-t * 4.5).toFloat()
            val crackle = (lp * 0.07f + popDecay * 0.28f) * tailFade

            val sample = (thump.toFloat() + crackle).coerceIn(-0.95f, 0.95f)
            out[i] = (sample * 32767f).toInt().toShort()
        }
        return out
    }
}
