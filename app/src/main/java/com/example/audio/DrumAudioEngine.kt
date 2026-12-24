package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Procedural PCM synthesizer for hollow wooden kentongan slit drum sounds.
 * Uses zero bundled audio files and plays directly through AudioTrack.
 */
class DrumAudioEngine {
    private val sampleRate = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var isMuted: Boolean = false

    fun playHeadBonk() {
        if (isMuted) return
        scope.launch {
            val samples = generateWoodHit(
                durationSec = 0.24f,
                baseFreq = 490f,
                freqEnd = 330f,
                overtoneRatio = 1.92f,
                decay = 19f,
                clickAmount = 0.45f,
                volume = 0.72f,
            )
            playPcm(samples)
        }
    }

    fun playBellyTungTriple() {
        if (isMuted) return
        scope.launch {
            val singleLen = (sampleRate * 0.22f).toInt()
            val total = (sampleRate * 0.92f).toInt()
            val mix = FloatArray(total)

            // Three iconic "TUNG! TUNG! TUNG!" strikes with slight pitch variation
            val offsets = intArrayOf(0, (sampleRate * 0.19f).toInt(), (sampleRate * 0.38f).toInt())
            val freqs = floatArrayOf(182f, 194f, 174f)
            val gains = floatArrayOf(0.88f, 0.80f, 0.95f)

            for (i in offsets.indices) {
                val hit = generateWoodHitFloats(
                    durationSec = 0.38f,
                    baseFreq = freqs[i],
                    freqEnd = freqs[i] * 0.78f,
                    overtoneRatio = 2.34f,
                    decay = 9.5f,
                    clickAmount = 0.35f,
                    volume = gains[i],
                )
                val start = offsets[i]
                for (j in hit.indices) {
                    val idx = start + j
                    if (idx < total) mix[idx] += hit[j]
                }
            }
            // Add tiny hollow room echo for singleLen tail warmth
            val echoDelay = (sampleRate * 0.11f).toInt()
            for (i in echoDelay until total) {
                mix[i] += mix[i - echoDelay] * 0.14f
            }
            // Soft limiter to prevent clipping
            val pcm = ShortArray(total) { i ->
                (tanh(mix[i].toDouble()) * Short.MAX_VALUE * 0.9).toInt().toShort()
            }
            playPcm(pcm)
        }
    }

    fun playSingleTung() {
        if (isMuted) return
        scope.launch {
            val samples = generateWoodHit(
                durationSec = 0.36f,
                baseFreq = 185f,
                freqEnd = 148f,
                overtoneRatio = 2.28f,
                decay = 10f,
                clickAmount = 0.38f,
                volume = 0.88f,
            )
            playPcm(samples)
        }
    }

    fun playFootClack() {
        if (isMuted) return
        scope.launch {
            val total = (sampleRate * 0.34f).toInt()
            val mix = FloatArray(total)
            val first = generateWoodHitFloats(
                durationSec = 0.14f,
                baseFreq = 640f,
                freqEnd = 430f,
                overtoneRatio = 1.65f,
                decay = 28f,
                clickAmount = 0.5f,
                volume = 0.62f,
            )
            val second = generateWoodHitFloats(
                durationSec = 0.16f,
                baseFreq = 560f,
                freqEnd = 360f,
                overtoneRatio = 1.75f,
                decay = 24f,
                clickAmount = 0.48f,
                volume = 0.72f,
            )
            for (i in first.indices) if (i < total) mix[i] += first[i]
            val offset = (sampleRate * 0.10f).toInt()
            for (i in second.indices) if (offset + i < total) mix[offset + i] += second[i]
            val pcm = ShortArray(total) { i ->
                (tanh(mix[i].toDouble()) * Short.MAX_VALUE * 0.85).toInt().toShort()
            }
            playPcm(pcm)
        }
    }

    fun playHorrorSting() {
        if (isMuted) return
        scope.launch {
            val duration = 0.72f
            val total = (sampleRate * duration).toInt()
            val pcm = ShortArray(total)
            var phaseLow = 0.0
            var phaseTritone = 0.0
            var phaseHigh = 0.0
            for (i in 0 until total) {
                val t = i.toFloat() / sampleRate
                val env = (1f - exp(-t * 28f)) * exp(-t * 3.1f)
                phaseLow += 2.0 * PI * (68.0 - t * 14.0) / sampleRate
                phaseTritone += 2.0 * PI * (96.0 + sin(t * 22.0) * 3.0) / sampleRate
                phaseHigh += 2.0 * PI * (415.0 - t * 80.0) / sampleRate

                val raw = sin(phaseLow) * 0.55 +
                    sin(phaseTritone) * 0.35 +
                    sin(phaseHigh) * 0.16 * exp(-t * 5.0)
                val shaped = tanh(raw * 1.8) * env * 0.85
                pcm[i] = (shaped * Short.MAX_VALUE).toInt().toShort()
            }
            playPcm(pcm)
        }
    }

    fun playLoudPrankTung() {
        if (isMuted) return
        scope.launch {
            val duration = 0.95f
            val total = (sampleRate * duration).toInt()
            val mix = FloatArray(total)
            // Deep sub-boom + slamming kentongan drum body
            val boom = generateWoodHitFloats(
                durationSec = 0.90f,
                baseFreq = 128f,
                freqEnd = 62f,
                overtoneRatio = 2.65f,
                decay = 4.6f,
                clickAmount = 0.72f,
                volume = 1.2f,
            )
            val snap = generateWoodHitFloats(
                durationSec = 0.32f,
                baseFreq = 260f,
                freqEnd = 175f,
                overtoneRatio = 3.1f,
                decay = 11f,
                clickAmount = 0.65f,
                volume = 0.85f,
            )
            for (i in boom.indices) if (i < total) mix[i] += boom[i]
            for (i in snap.indices) if (i < total) mix[i] += snap[i]
            // Heavy reverberant double-slapback
            val d1 = (sampleRate * 0.14f).toInt()
            val d2 = (sampleRate * 0.29f).toInt()
            for (i in d1 until total) mix[i] += mix[i - d1] * 0.28f
            for (i in d2 until total) mix[i] += mix[i - d2] * 0.14f

            val pcm = ShortArray(total) { i ->
                (tanh(mix[i].toDouble() * 1.45) * Short.MAX_VALUE * 0.96).toInt().toShort()
            }
            playPcm(pcm)
        }
    }

    private fun generateWoodHit(
        durationSec: Float,
        baseFreq: Float,
        freqEnd: Float,
        overtoneRatio: Float,
        decay: Float,
        clickAmount: Float,
        volume: Float,
    ): ShortArray {
        val floats = generateWoodHitFloats(
            durationSec, baseFreq, freqEnd, overtoneRatio, decay, clickAmount, volume,
        )
        return ShortArray(floats.size) { i ->
            (tanh(floats[i].toDouble()) * Short.MAX_VALUE * 0.92).toInt().toShort()
        }
    }

    private fun generateWoodHitFloats(
        durationSec: Float,
        baseFreq: Float,
        freqEnd: Float,
        overtoneRatio: Float,
        decay: Float,
        clickAmount: Float,
        volume: Float,
    ): FloatArray {
        val count = (sampleRate * durationSec).toInt()
        val out = FloatArray(count)
        var phase1 = 0.0
        var phase2 = 0.0
        var phase3 = 0.0
        val rng = Random(42)

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val pitchDrop = exp(-t * 28f)
            val f1 = freqEnd + (baseFreq - freqEnd) * pitchDrop
            val f2 = f1 * overtoneRatio
            val f3 = f1 * 3.85f

            phase1 += 2.0 * PI * f1 / sampleRate
            phase2 += 2.0 * PI * f2 / sampleRate
            phase3 += 2.0 * PI * f3 / sampleRate

            val body = sin(phase1) * 0.68 +
                sin(phase2) * 0.28 * exp(-t * decay * 0.45f) +
                sin(phase3) * 0.12 * exp(-t * decay * 1.4f)

            // Crisp hardwood mallet strike transient
            val clickEnv = exp(-t * 260f)
            val click = (rng.nextFloat() * 2f - 1f) * clickEnv * clickAmount

            out[i] = (body.toFloat() * env + click) * volume
        }
        return out
    }

    private suspend fun playPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        val byteSize = samples.size * 2
        val minBuf = runCatching {
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        }.getOrDefault(byteSize).coerceAtLeast(byteSize)
        val bufferSize = maxOf(byteSize, minBuf)

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val audioFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                AudioTrack.Builder()
                    .setAudioAttributes(audioAttrs)
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            } else {
                AudioTrack(
                    audioAttrs,
                    audioFormat,
                    bufferSize,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE,
                )
            }
        } catch (_: Throwable) {
            return
        }

        try {
            val written = track.write(samples, 0, samples.size)
            if (written > 0) {
                track.play()
                val waitMs = ((samples.size.toFloat() / sampleRate) * 1000f).toLong() + 120L
                kotlinx.coroutines.delay(waitMs)
            }
        } catch (_: Throwable) {
            // Silently ignore transient audio device errors so playback never crashes the app
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
            }
            try {
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        scope.cancel()
    }
}
