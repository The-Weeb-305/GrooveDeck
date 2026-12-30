package com.groovedeck.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.groovedeck.app.model.DemoSynthStyle
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Real-time variable-speed stereo PCM audio engine for Demo Mode.
 *
 * Synthesizes musical stereo vinyl loops per album/track and plays them through Android AudioTrack
 * using fractional resampling so touching, holding, pitch-shifting, or spinning the vinyl backward
 * produces genuine real-time DJ scratching, spin-up/spin-down pitch glide, and analog crackle.
 */
class VinylAudioEngine {

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val CHANNELS = 2
        private const val BUFFER_FRAMES = 512
    }

    private data class StereoLoop(
        val left: FloatArray,
        val right: FloatArray,
        val sampleCount: Int
    )

    private val running = AtomicBoolean(false)
    private val loopRef = AtomicReference<StereoLoop?>(null)
    private var audioThread: Thread? = null

    @Volatile
    private var targetPlaybackRate: Float = 0f

    @Volatile
    private var smoothedPlaybackRate: Float = 0f

    @Volatile
    private var crackleLevel: Float = 0.28f

    @Volatile
    private var masterVolume: Float = 0.85f

    @Volatile
    private var sampleCursor: Double = 0.0

    @Volatile
    private var isNeedleDown: Boolean = false

    @Volatile
    var vuLeft: Float = 0f
        private set

    @Volatile
    var vuRight: Float = 0f
        private set

    private var activeStyle: DemoSynthStyle? = null
    private var activeSeed: Int = -1

    fun loadTrack(style: DemoSynthStyle, bpm: Int, seed: Int, resetCursor: Boolean = true) {
        if (activeStyle == style && activeSeed == seed && loopRef.get() != null) {
            if (resetCursor) sampleCursor = 0.0
            return
        }
        activeStyle = style
        activeSeed = seed
        val synthesized = synthesizeLoop(style, bpm.coerceIn(70, 128), seed)
        loopRef.set(synthesized)
        if (resetCursor) {
            sampleCursor = 0.0
        }
    }

    fun setPlaybackParameters(
        playbackRate: Float,
        needleDown: Boolean,
        crackle: Float,
        volume: Float = 0.85f
    ) {
        targetPlaybackRate = if (needleDown) playbackRate.coerceIn(-4.5f, 4.5f) else 0f
        isNeedleDown = needleDown
        crackleLevel = crackle.coerceIn(0f, 1f)
        masterVolume = volume.coerceIn(0f, 1f)
    }

    fun seekToFraction(fraction: Float) {
        val loop = loopRef.get() ?: return
        val wrapped = ((fraction % 1f) + 1f) % 1f
        sampleCursor = wrapped.toDouble() * loop.sampleCount
    }

    fun start() {
        if (running.getAndSet(true)) return
        audioThread = Thread(::audioRenderLoop, "GrooveDeck-Audio").apply {
            priority = Thread.MAX_PRIORITY
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        audioThread?.interrupt()
        audioThread = null
        vuLeft = 0f
        vuRight = 0f
    }

    private fun audioRenderLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BUFFER_FRAMES * CHANNELS * 2 * 2)

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            running.set(false)
            return
        }

        val pcmBuffer = ShortArray(BUFFER_FRAMES * CHANNELS)
        val rng = Random(7741)
        var pinkState = 0f
        var crackleDecay = 0f

        try {
            audioTrack.play()
            while (running.get()) {
                val loop = loopRef.get()
                var sumSqL = 0.0
                var sumSqR = 0.0

                for (i in 0 until BUFFER_FRAMES) {
                    // Smooth rate changes slightly to prevent harsh clicks while keeping scratch snappy
                    val target = targetPlaybackRate
                    smoothedPlaybackRate += (target - smoothedPlaybackRate) * 0.015f
                    val rate = smoothedPlaybackRate

                    var outL = 0f
                    var outR = 0f

                    if (loop != null && isNeedleDown && abs(rate) > 0.002f) {
                        val n = loop.sampleCount
                        var cursor = sampleCursor % n
                        if (cursor < 0.0) cursor += n

                        val idx0 = floor(cursor).toInt() % n
                        val idx1 = (idx0 + 1) % n
                        val frac = (cursor - floor(cursor)).toFloat()

                        val sL = loop.left[idx0] * (1f - frac) + loop.left[idx1] * frac
                        val sR = loop.right[idx0] * (1f - frac) + loop.right[idx1] * frac

                        // Gain rolls off cleanly when near-stopped so holding platter feels damped
                        val speedGain = (abs(rate) * 2.4f).coerceIn(0f, 1f)
                        outL = sL * speedGain
                        outR = sR * speedGain

                        // Procedural vinyl surface hiss + warm crackle pops scaled by platter speed
                        val white = rng.nextFloat() * 2f - 1f
                        pinkState = pinkState * 0.94f + white * 0.06f
                        if (rng.nextFloat() < 0.00055f * (0.4f + crackleLevel) * abs(rate).coerceAtMost(2.5f)) {
                            crackleDecay = (0.18f + rng.nextFloat() * 0.35f) * (if (rng.nextBoolean()) 1f else -1f)
                        }
                        crackleDecay *= 0.84f
                        val surfaceNoise = (pinkState * 0.045f + crackleDecay * 0.32f) * crackleLevel * speedGain

                        outL += surfaceNoise
                        outR += surfaceNoise * 0.88f

                        sampleCursor = cursor + rate
                    } else if (isNeedleDown && abs(rate) <= 0.002f) {
                        // Quiet room tone when needle sits on stationary record
                        crackleDecay *= 0.8f
                    }

                    // Soft warm analog saturation limiter with master volume
                    val vol = masterVolume
                    outL = softClip(outL * 0.88f * vol)
                    outR = softClip(outR * 0.88f * vol)

                    sumSqL += (outL * outL).toDouble()
                    sumSqR += (outR * outR).toDouble()

                    pcmBuffer[i * 2] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    pcmBuffer[i * 2 + 1] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }

                val rmsL = sqrt(sumSqL / BUFFER_FRAMES).toFloat().coerceIn(0f, 1f)
                val rmsR = sqrt(sumSqR / BUFFER_FRAMES).toFloat().coerceIn(0f, 1f)
                vuLeft = vuLeft * 0.65f + (rmsL * 1.9f).coerceAtMost(1f) * 0.35f
                vuRight = vuRight * 0.65f + (rmsR * 1.9f).coerceAtMost(1f) * 0.35f

                audioTrack.write(pcmBuffer, 0, pcmBuffer.size)
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } finally {
            try {
                audioTrack.stop()
                audioTrack.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun softClip(x: Float): Float {
        return when {
            x > 1f -> 1f
            x < -1f -> -1f
            else -> x - (x * x * x) / 3f
        }
    }

    /**
     * Generates an 8-bar seamless stereo musical vinyl loop tailored to the album genre & track seed.
     */
    private fun synthesizeLoop(style: DemoSynthStyle, bpm: Int, seed: Int): StereoLoop {
        val beatsPerLoop = 16 // 4 bars of 4/4 for snappy loading & crisp musical loop
        val secondsPerBeat = 60.0 / bpm.toDouble()
        val totalSeconds = beatsPerLoop * secondsPerBeat
        val sampleCount = (totalSeconds * SAMPLE_RATE).toInt()
        val left = FloatArray(sampleCount)
        val right = FloatArray(sampleCount)

        // Pick distinct warm minor/major7 chord progressions per genre & seed
        val chords: Array<IntArray> = when (style) {
            DemoSynthStyle.JAZZ_HOP -> when (seed % 2) {
                0 -> arrayOf(
                    intArrayOf(50, 57, 60, 64, 67), // Dm9
                    intArrayOf(55, 59, 62, 65, 69), // G13
                    intArrayOf(48, 55, 59, 62, 64), // Cmaj9
                    intArrayOf(45, 52, 55, 59, 60)  // Am9
                )
                else -> arrayOf(
                    intArrayOf(53, 57, 60, 64, 67), // Fmaj9
                    intArrayOf(52, 55, 59, 62, 67), // Em7
                    intArrayOf(50, 53, 57, 60, 64), // Dm9
                    intArrayOf(48, 55, 59, 62, 67)  // Cmaj9
                )
            }
            DemoSynthStyle.SYNTHWAVE -> arrayOf(
                intArrayOf(45, 57, 60, 64, 67), // Am7
                intArrayOf(41, 53, 57, 60, 64), // Fmaj7
                intArrayOf(48, 55, 60, 64, 67), // C
                intArrayOf(43, 55, 59, 62, 67)  // G
            )
            DemoSynthStyle.LOFI_RAIN -> arrayOf(
                intArrayOf(51, 58, 62, 65, 67), // Ebmaj9
                intArrayOf(48, 55, 58, 62, 67), // Cm9
                intArrayOf(46, 53, 58, 62, 65), // Bbmaj7
                intArrayOf(44, 51, 56, 60, 63)  // Abmaj7
            )
            DemoSynthStyle.AMBIENT_DUB -> arrayOf(
                intArrayOf(43, 50, 55, 58, 62), // Gm7
                intArrayOf(43, 50, 55, 58, 62), // Gm7
                intArrayOf(48, 55, 58, 62, 67), // Cm9
                intArrayOf(46, 53, 58, 62, 65)  // Bbmaj7
            )
        }

        val melodyScale = chords[0].map { it + 12 }
        val rng = Random(seed * 997 + style.ordinal * 31)
        val melodyNotes = IntArray(32) { step ->
            if (step % 2 == 0 && rng.nextFloat() < 0.62f) {
                melodyScale[(step + seed + rng.nextInt(3)) % melodyScale.size]
            } else {
                -1
            }
        }

        val noiseRng = Random(seed * 1337 + 19)
        var lpFilterL = 0f
        var lpFilterR = 0f
        val filterAlpha = when (style) {
            DemoSynthStyle.LOFI_RAIN -> 0.22f
            DemoSynthStyle.AMBIENT_DUB -> 0.28f
            DemoSynthStyle.JAZZ_HOP -> 0.36f
            DemoSynthStyle.SYNTHWAVE -> 0.55f
        }

        val twoPi = 2.0 * PI
        val samplesPerBeat = secondsPerBeat * SAMPLE_RATE
        val samplesPerSixteenth = samplesPerBeat / 4.0

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val beatPos = i / samplesPerBeat
            val barIdx = (beatPos / 4.0).toInt().coerceIn(0, 3)
            val beatInBar = beatPos % 4.0
            val sixteenthIndex = (i / samplesPerSixteenth).toInt()
            val posInSixteenth = (i % samplesPerSixteenth) / SAMPLE_RATE
            val posInBarSec = (beatInBar * secondsPerBeat)

            val chord = chords[barIdx]

            // 1. Warm Electric Piano / Analog Poly-Synth Chords
            val chordAttack = (posInBarSec / 0.03).coerceIn(0.0, 1.0)
            val chordDecay = exp(-posInBarSec * if (style == DemoSynthStyle.SYNTHWAVE) 0.55 else 0.95)
            val chordEnv = (chordAttack * chordDecay).toFloat()
            val tremolo = 0.85f + 0.15f * sin(twoPi * 3.8 * t).toFloat()

            var padL = 0f
            var padR = 0f
            for (nIdx in 1 until chord.size) {
                val freq = midiToFreq(chord[nIdx])
                val detune = 1.0 + (nIdx - 2) * 0.0018
                val baseWave = when (style) {
                    DemoSynthStyle.SYNTHWAVE -> {
                        val ph = (t * freq * detune) % 1.0
                        ((ph * 2.0 - 1.0) * 0.45 + sin(twoPi * freq * t) * 0.55).toFloat()
                    }
                    else -> {
                        // Warm Rhodes FM tine + fundamental
                        (sin(twoPi * freq * t + 0.35 * sin(twoPi * freq * 2.0 * t) * chordDecay) * 0.85 +
                            sin(twoPi * freq * detune * t) * 0.15).toFloat()
                    }
                }
                val pan = if (nIdx % 2 == 0) 0.65f else 0.35f
                padL += baseWave * pan
                padR += baseWave * (1f - pan)
            }
            padL = (padL / 4f) * chordEnv * tremolo * 0.46f
            padR = (padR / 4f) * chordEnv * tremolo * 0.46f

            // 2. Deep Analog Bass
            val bassFreq = midiToFreq(chord[0] - 12)
            val bassStep = sixteenthIndex % 8
            val bassLocalSec = ((i % (samplesPerSixteenth * 2)) / SAMPLE_RATE)
            val bassActive = bassStep == 0 || bassStep == 3 || bassStep == 6
            val bassEnv = if (bassActive) exp(-bassLocalSec * 4.2).toFloat() else 0.15f
            val bassWave = (sin(twoPi * bassFreq * t) * 0.8 + sin(twoPi * bassFreq * 2.0 * t) * 0.2).toFloat() * bassEnv * 0.38f

            // 3. Lead / Arpeggio motif
            var leadL = 0f
            var leadR = 0f
            val melodyIdx = sixteenthIndex % melodyNotes.size
            val noteMidi = melodyNotes[melodyIdx]
            if (noteMidi > 0) {
                val leadFreq = midiToFreq(noteMidi)
                val leadEnv = exp(-posInSixteenth * 8.5).toFloat()
                val tone = (sin(twoPi * leadFreq * t) * 0.75 + sin(twoPi * leadFreq * 3.0 * t) * 0.18).toFloat() * leadEnv * 0.16f
                leadL = tone * 0.42f
                leadR = tone * 0.78f
            }

            // 4. Drums (Kick, Snare, Swung Hi-Hat)
            var drums = 0f
            val stepInBar = sixteenthIndex % 16
            // Kick on 0, 7 (syncopated), 10
            val isKick = when (style) {
                DemoSynthStyle.SYNTHWAVE -> stepInBar % 4 == 0
                DemoSynthStyle.AMBIENT_DUB -> stepInBar == 0 || stepInBar == 10
                else -> stepInBar == 0 || stepInBar == 7 || stepInBar == 10
            }
            if (isKick && posInSixteenth < 0.16) {
                val kickPitch = 52.0 + 95.0 * exp(-posInSixteenth * 34.0)
                val kickEnv = exp(-posInSixteenth * 16.0).toFloat()
                drums += sin(twoPi * kickPitch * posInSixteenth).toFloat() * kickEnv * 0.48f
            }

            // Snare on beats 2 and 4 (steps 4 & 12)
            if ((stepInBar == 4 || stepInBar == 12) && posInSixteenth < 0.14) {
                val snareNoise = (noiseRng.nextFloat() * 2f - 1f) * exp(-posInSixteenth * 22.0).toFloat()
                val snareBody = sin(twoPi * 190.0 * posInSixteenth).toFloat() * exp(-posInSixteenth * 30.0).toFloat()
                drums += (snareNoise * 0.24f + snareBody * 0.18f)
            }

            // Crisp hi-hat on eighth notes
            if (stepInBar % 2 == 0 && posInSixteenth < 0.045) {
                val hatAccent = if (stepInBar % 4 == 2) 0.10f else 0.055f
                val hat = (noiseRng.nextFloat() * 2f - 1f) * exp(-posInSixteenth * 75.0).toFloat() * hatAccent
                drums += hat
            }

            // Combine and warm analog low-pass filter
            val rawL = padL + bassWave + leadL + drums
            val rawR = padR + bassWave + leadR + drums
            lpFilterL += (rawL - lpFilterL) * filterAlpha
            lpFilterR += (rawR - lpFilterR) * filterAlpha

            // Short crossfade at loop boundaries so looping is 100% click-free
            val fadeSamples = 600
            val loopFade = when {
                i < fadeSamples -> i.toFloat() / fadeSamples
                i > sampleCount - fadeSamples -> (sampleCount - i).toFloat() / fadeSamples
                else -> 1f
            }

            left[i] = (lpFilterL * 0.85f + rawL * 0.15f) * loopFade
            right[i] = (lpFilterR * 0.85f + rawR * 0.15f) * loopFade
        }

        return StereoLoop(left = left, right = right, sampleCount = sampleCount)
    }

    private fun midiToFreq(midi: Int): Double {
        return 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
    }
}
