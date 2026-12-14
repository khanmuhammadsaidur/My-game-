package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural neon-arcade synthesizer for continuous speed-modulated engine rumble
 * and crisp PCM sound effects without external audio asset files.
 */
class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var engineJob: Job? = null

    @Volatile
    private var sfxEnabled: Boolean = true

    @Volatile
    private var engineEnabled: Boolean = true

    @Volatile
    private var engineActive: Boolean = false

    @Volatile
    private var speedNormalized: Float = 0.2f

    @Volatile
    private var nitroActive: Boolean = false

    private val sampleRate = 22050

    // Pre-synthesized PCM buffers
    private val coinSfx: ShortArray by lazy { synthesizeCoin() }
    private val gemSfx: ShortArray by lazy { synthesizeGem() }
    private val nitroSfx: ShortArray by lazy { synthesizeNitro() }
    private val swipeSfx: ShortArray by lazy { synthesizeSwipe() }
    private val nearMissSfx: ShortArray by lazy { synthesizeNearMiss() }
    private val crashSfx: ShortArray by lazy { synthesizeCrash() }
    private val rewardSfx: ShortArray by lazy { synthesizeReward() }
    private val tickSfx: ShortArray by lazy { synthesizeTick() }
    private val clickSfx: ShortArray by lazy { synthesizeClick() }

    fun updateSettings(sound: Boolean, engine: Boolean) {
        sfxEnabled = sound
        engineEnabled = engine && sound
        if (!engineEnabled) {
            stopEngine()
        }
    }

    fun startEngine() {
        if (!engineEnabled || !sfxEnabled) return
        if (engineActive && engineJob?.isActive == true) return
        engineActive = true
        engineJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            runCatching { track.play() }
            val chunkSize = 512
            val buffer = ShortArray(chunkSize)
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0

            try {
                while (isActive && engineActive && engineEnabled && sfxEnabled) {
                    val spd = speedNormalized.coerceIn(0f, 1.5f)
                    val boostMult = if (nitroActive) 1.32 else 1.0
                    val baseFreq = (54.0 + spd * 115.0) * boostMult
                    val amp = if (nitroActive) 0.19 else (0.11 + spd * 0.05)

                    for (i in 0 until chunkSize) {
                        phase1 += 2.0 * PI * baseFreq / sampleRate
                        phase2 += 2.0 * PI * (baseFreq * 2.0) / sampleRate
                        phase3 += 2.0 * PI * (baseFreq * 3.01) / sampleRate
                        if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                        if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI
                        if (phase3 > 2.0 * PI) phase3 -= 2.0 * PI

                        // Warm sawtooth-like harmonic engine blend
                        val raw = sin(phase1) * 0.55 +
                            sin(phase2) * 0.28 +
                            sin(phase3) * 0.17
                        val jetNoise = if (nitroActive) (Random.nextFloat() * 2f - 1f) * 0.18 else 0.0
                        val sample = ((raw * amp + jetNoise) * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i] = sample.toShort()
                    }
                    track.write(buffer, 0, chunkSize)
                }
            } catch (_: Throwable) {
                // Ignore audio thread shutdown errors cleanly
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun updateEngineTelemetry(speedNorm: Float, isNitro: Boolean) {
        speedNormalized = speedNorm
        nitroActive = isNitro
    }

    fun stopEngine() {
        engineActive = false
        engineJob?.cancel()
        engineJob = null
    }

    fun playCoin() = playBuffer(coinSfx, volume = 0.55f)
    fun playGem() = playBuffer(gemSfx, volume = 0.65f)
    fun playNitro() = playBuffer(nitroSfx, volume = 0.7f)
    fun playSwipe() = playBuffer(swipeSfx, volume = 0.38f)
    fun playNearMiss() = playBuffer(nearMissSfx, volume = 0.55f)
    fun playCrash() = playBuffer(crashSfx, volume = 0.85f)
    fun playReward() = playBuffer(rewardSfx, volume = 0.7f)
    fun playWheelTick() = playBuffer(tickSfx, volume = 0.4f)
    fun playClick() = playBuffer(clickSfx, volume = 0.3f)

    private fun playBuffer(samples: ShortArray, volume: Float) {
        if (!sfxEnabled) return
        scope.launch {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.setVolume(volume)
                track.play()
                val durationMs = (samples.size * 1000L / sampleRate) + 40L
                kotlinx.coroutines.delay(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesizeCoin(): ShortArray {
        val count = (sampleRate * 0.14).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val freq = if (t < 0.055) 987.77 else 1318.51
            val env = (1.0 - t / 0.14)
            (sin(2.0 * PI * freq * t) * env * 0.45 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeGem(): ShortArray {
        val count = (sampleRate * 0.24).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val freq = when {
                t < 0.07 -> 1174.66
                t < 0.14 -> 1567.98
                else -> 2093.00
            }
            val env = (1.0 - t / 0.24)
            val shimmer = sin(2.0 * PI * freq * t) * 0.7 + sin(2.0 * PI * freq * 1.5 * t) * 0.3
            (shimmer * env * 0.45 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeNitro(): ShortArray {
        val count = (sampleRate * 0.32).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val sweepFreq = 120.0 + (t / 0.32) * 520.0
            val env = sin(PI * (t / 0.32))
            val tone = sin(2.0 * PI * sweepFreq * t) * 0.55
            val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.45
            ((tone + noise) * env * 0.55 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeSwipe(): ShortArray {
        val count = (sampleRate * 0.07).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val freq = 360.0 + (t / 0.07) * 260.0
            val env = (1.0 - t / 0.07)
            (sin(2.0 * PI * freq * t) * env * 0.32 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeNearMiss(): ShortArray {
        val count = (sampleRate * 0.18).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val freq = 880.0 - (t / 0.18) * 240.0
            val env = (1.0 - t / 0.18)
            (sin(2.0 * PI * freq * t) * env * 0.42 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeCrash(): ShortArray {
        val count = (sampleRate * 0.45).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = (1.0 - t / 0.45).let { it * it }
            val boom = sin(2.0 * PI * (110.0 - t * 140.0).coerceAtLeast(35.0) * t) * 0.55
            val crunch = (Random.nextDouble() * 2.0 - 1.0) * 0.65
            ((boom + crunch) * env * 0.65 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeReward(): ShortArray {
        val count = (sampleRate * 0.36).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val freq = when {
                t < 0.10 -> 523.25
                t < 0.20 -> 659.25
                else -> 1046.50
            }
            val env = (1.0 - t / 0.36)
            (sin(2.0 * PI * freq * t) * env * 0.5 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeTick(): ShortArray {
        val count = (sampleRate * 0.025).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = (1.0 - t / 0.025)
            (sin(2.0 * PI * 1400.0 * t) * env * 0.35 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthesizeClick(): ShortArray {
        val count = (sampleRate * 0.035).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = (1.0 - t / 0.035)
            (sin(2.0 * PI * 720.0 * t) * env * 0.3 * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
