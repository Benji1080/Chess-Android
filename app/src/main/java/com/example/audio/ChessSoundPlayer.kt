package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Clean, warm, Chess.com-inspired synthesized piece sound player.
 * Uses 44.1 kHz pre-cached PCM buffers with soft fade edges for crisp,
 * click-free wooden taps, captures, checks, castles, and subtle feedback chimes.
 */
object ChessSoundPlayer {
    private const val SAMPLE_RATE = 44100
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "chess-sound").apply { isDaemon = true }
    }

    var soundEnabled = true
    var moveEnabled = true
    var captureEnabled = true
    var checkEnabled = true
    var hapticsEnabled = true

    // Clean, short, rounded Chess.com-like wooden taps & warm UI chimes
    private val movePcm by lazy { synthesizeSoftWoodTap(startHz = 215.0, endHz = 112.0, bodyHz = 360.0, durationSec = 0.068, tapAmt = 0.22, gain = 0.88) }
    private val capturePcm by lazy { synthesizeCrispCapture() }
    private val castlePcm by lazy {
        val first = synthesizeSoftWoodTap(startHz = 210.0, endHz = 108.0, bodyHz = 340.0, durationSec = 0.062, tapAmt = 0.20, gain = 0.84)
        val second = synthesizeSoftWoodTap(startHz = 248.0, endHz = 132.0, bodyHz = 410.0, durationSec = 0.056, tapAmt = 0.22, gain = 0.72)
        concatWithGap(first, second, gapMs = 88)
    }
    private val checkPcm by lazy { synthesizeCleanCheck() }
    private val promotePcm by lazy { synthesizeWarmInterval(523.25, 783.99, noteSec = 0.095, overlapMs = 42, gain = 0.60) }
    private val successPcm by lazy { synthesizeWarmInterval(659.25, 880.0, noteSec = 0.115, overlapMs = 52, gain = 0.56) }
    private val wrongPcm by lazy { synthesizeMutedWrong() }
    private val gameOverPcm by lazy { synthesizeGentleGameOver() }

    fun playMove(
        context: Context,
        isCapture: Boolean = false,
        isCheck: Boolean = false,
        isCastle: Boolean = false,
        isPromotion: Boolean = false
    ) {
        if (hapticsEnabled) {
            vibrate(context, when {
                isCheck -> 28L
                isCapture -> 20L
                isCastle -> 18L
                else -> 12L
            })
        }
        if (!soundEnabled) return
        val pcm = when {
            isCheck && checkEnabled -> checkPcm
            isPromotion && moveEnabled -> promotePcm
            isCapture && captureEnabled -> capturePcm
            isCastle && moveEnabled -> castlePcm
            moveEnabled -> movePcm
            else -> return
        }
        enqueue(pcm)
    }

    fun playSuccess(context: Context) {
        if (hapticsEnabled) vibrate(context, 24L)
        if (!soundEnabled) return
        enqueue(successPcm)
    }

    fun playWrong(context: Context) {
        if (hapticsEnabled) vibrate(context, 32L)
        if (!soundEnabled) return
        enqueue(wrongPcm)
    }

    fun playGameOver(context: Context) {
        if (hapticsEnabled) vibrate(context, 34L)
        if (!soundEnabled) return
        enqueue(gameOverPcm)
    }

    fun playTest(context: Context) {
        vibrate(context, 18L)
        enqueue(concatWithGap(movePcm, capturePcm, gapMs = 170))
    }

    private fun enqueue(samples: ShortArray) {
        executor.execute {
            var track: AudioTrack? = null
            try {
                val byteSize = samples.size * 2
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(byteSize.coerceAtLeast(minBuf))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / SAMPLE_RATE
                Thread.sleep((durationMs + 55L).coerceAtLeast(95L))
            } catch (_: Exception) {
                // Ignore audio errors on headless/muted environments
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }
    }

    /**
     * Rounded, hollow wooden board tap inspired by Chess.com's move sound:
     * gentle downward pitch sweep + muted woody overtone + low-passed micro transient.
     */
    private fun synthesizeSoftWoodTap(
        startHz: Double,
        endHz: Double,
        bodyHz: Double,
        durationSec: Double,
        tapAmt: Double,
        gain: Double
    ): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = FloatArray(count)
        val rng = Random(1337)
        var phase = 0.0
        var bodyPhase = 0.0
        var lp1 = 0.0
        var lp2 = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = endHz + (startHz - endHz) * exp(-t * 68.0)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            bodyPhase += 2.0 * PI * bodyHz / SAMPLE_RATE

            val attack = (t / 0.0018).coerceIn(0.0, 1.0)
            val env = attack * exp(-t * 52.0)
            val bodyEnv = attack * exp(-t * 82.0)

            // Smooth 2-pole low-pass filtered impulse for warm wood grain (no harsh hiss)
            val rawNoise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 210.0)
            lp1 += 0.28 * (rawNoise - lp1)
            lp2 += 0.22 * (lp1 - lp2)

            val tone = sin(phase) * 0.78 + sin(bodyPhase) * 0.22
            out[i] = ((tone * env + lp2 * tapAmt * 1.9) * gain).toFloat()
        }
        return toSmoothPcm(out)
    }

    /**
     * Clean, snappy capture clack: brighter wood snap meeting a muted board thock.
     */
    private fun synthesizeCrispCapture(): ShortArray {
        val clack = synthesizeSoftWoodTap(startHz = 360.0, endHz = 168.0, bodyHz = 620.0, durationSec = 0.052, tapAmt = 0.34, gain = 0.90)
        val settle = synthesizeSoftWoodTap(startHz = 185.0, endHz = 96.0, bodyHz = 290.0, durationSec = 0.068, tapAmt = 0.16, gain = 0.76)
        return mixWithOffset(clack, settle, offsetMs = 19)
    }

    /**
     * Clean wooden move tap layered with a warm, understated marimba ping.
     */
    private fun synthesizeCleanCheck(): ShortArray {
        val tap = synthesizeSoftWoodTap(startHz = 228.0, endHz = 118.0, bodyHz = 385.0, durationSec = 0.066, tapAmt = 0.24, gain = 0.84)
        val pingCount = (SAMPLE_RATE * 0.19).toInt()
        val ping = FloatArray(pingCount)
        for (i in 0 until pingCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = (t / 0.004).coerceIn(0.0, 1.0)
            val env = attack * exp(-t * 16.5)
            val w = sin(2.0 * PI * 659.25 * t) * 0.82 + sin(2.0 * PI * 1318.5 * t) * 0.18
            ping[i] = (w * env * 0.44).toFloat()
        }
        return mixWithOffset(tap, toSmoothPcm(ping), offsetMs = 0)
    }

    private fun synthesizeWarmInterval(
        f1: Double,
        f2: Double,
        noteSec: Double,
        overlapMs: Int,
        gain: Double
    ): ShortArray {
        val n1 = synthesizeMarimbaNote(f1, noteSec, gain * 0.92)
        val n2 = synthesizeMarimbaNote(f2, noteSec * 1.35, gain)
        return mixWithOffset(n1, n2, offsetMs = ((noteSec * 1000).toInt() - overlapMs).coerceAtLeast(35))
    }

    private fun synthesizeMutedWrong(): ShortArray {
        val n1 = synthesizeMarimbaNote(196.0, 0.095, 0.50)
        val n2 = synthesizeMarimbaNote(155.56, 0.13, 0.46)
        return mixWithOffset(n1, n2, offsetMs = 78)
    }

    private fun synthesizeGentleGameOver(): ShortArray {
        val n1 = synthesizeMarimbaNote(392.0, 0.16, 0.52)
        val n2 = synthesizeMarimbaNote(329.63, 0.16, 0.48)
        val n3 = synthesizeMarimbaNote(261.63, 0.24, 0.46)
        return mixWithOffset(mixWithOffset(n1, n2, offsetMs = 110), n3, offsetMs = 220)
    }

    private fun synthesizeMarimbaNote(freq: Double, durationSec: Double, gain: Double): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = FloatArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = (t / 0.0045).coerceIn(0.0, 1.0)
            val env = attack * exp(-t * 14.5)
            val overEnv = attack * exp(-t * 36.0)
            val w = sin(2.0 * PI * freq * t) * 0.84 + sin(2.0 * PI * (freq * 2.0) * t) * 0.16 * overEnv / env.coerceAtLeast(0.01)
            out[i] = (w * env * gain).toFloat()
        }
        return toSmoothPcm(out)
    }

    private fun toSmoothPcm(src: FloatArray): ShortArray {
        val out = ShortArray(src.size)
        val fadeIn = (SAMPLE_RATE * 0.0012).toInt().coerceAtLeast(1)
        val fadeOut = (SAMPLE_RATE * 0.0045).toInt().coerceAtLeast(1)
        for (i in src.indices) {
            var env = 1.0f
            if (i < fadeIn) env = i.toFloat() / fadeIn
            val rem = src.size - 1 - i
            if (rem < fadeOut) env = minOf(env, rem.toFloat() / fadeOut)
            val v = (src[i] * env).coerceIn(-0.98f, 0.98f)
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun concatWithGap(a: ShortArray, b: ShortArray, gapMs: Int): ShortArray {
        val gapSamples = (SAMPLE_RATE * gapMs) / 1000
        val out = ShortArray(a.size + gapSamples + b.size)
        System.arraycopy(a, 0, out, 0, a.size)
        System.arraycopy(b, 0, out, a.size + gapSamples, b.size)
        return out
    }

    private fun mixWithOffset(a: ShortArray, b: ShortArray, offsetMs: Int): ShortArray {
        val offset = (SAMPLE_RATE * offsetMs) / 1000
        val total = maxOf(a.size, offset + b.size)
        val out = ShortArray(total)
        for (i in 0 until total) {
            val s1 = if (i < a.size) a[i].toInt() else 0
            val s2 = if (i >= offset && i - offset < b.size) b[i - offset].toInt() else 0
            out[i] = (s1 + s2).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun vibrate(context: Context, ms: Long) {
        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vib?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
            // ignore
        }
    }
}
