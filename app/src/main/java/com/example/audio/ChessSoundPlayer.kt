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
 * Synthesized wooden chess piece sound player with pre-cached PCM buffers,
 * serialized playback thread, and optional haptic feedback.
 */
object ChessSoundPlayer {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "chess-sound").apply { isDaemon = true }
    }

    var soundEnabled = true
    var moveEnabled = true
    var captureEnabled = true
    var checkEnabled = true
    var hapticsEnabled = true

    // Pre-synthesized crisp wooden & feedback waveforms
    private val movePcm by lazy { synthesizeWoodKnock(baseHz = 210.0, overHz = 520.0, durationSec = 0.095, noiseAmp = 0.35, gain = 0.90) }
    private val capturePcm by lazy { synthesizeCaptureKnock() }
    private val castlePcm by lazy { concatWithGap(movePcm, movePcm, gapMs = 95) }
    private val checkPcm by lazy { synthesizeCheck() }
    private val promotePcm by lazy { synthesizeChord(listOf(523.25, 659.25, 783.99), 0.14, 0.78) }
    private val successPcm by lazy { synthesizeArpeggio(listOf(523.25, 659.25, 783.99), noteSec = 0.09, gapMs = 18, gain = 0.72) }
    private val wrongPcm by lazy { synthesizeArpeggio(listOf(210.0, 165.0), noteSec = 0.11, gapMs = 25, gain = 0.78) }
    private val gameOverPcm by lazy { synthesizeArpeggio(listOf(392.0, 329.63, 261.63), noteSec = 0.14, gapMs = 30, gain = 0.72) }

    fun playMove(
        context: Context,
        isCapture: Boolean = false,
        isCheck: Boolean = false,
        isCastle: Boolean = false,
        isPromotion: Boolean = false
    ) {
        if (hapticsEnabled) {
            vibrate(context, when {
                isCheck -> 36L
                isCapture -> 26L
                isCastle -> 22L
                else -> 14L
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
        if (hapticsEnabled) vibrate(context, 30L)
        if (!soundEnabled) return
        enqueue(successPcm)
    }

    fun playWrong(context: Context) {
        if (hapticsEnabled) vibrate(context, 42L)
        if (!soundEnabled) return
        enqueue(wrongPcm)
    }

    fun playGameOver(context: Context) {
        if (hapticsEnabled) vibrate(context, 45L)
        if (!soundEnabled) return
        enqueue(gameOverPcm)
    }

    fun playTest(context: Context) {
        vibrate(context, 22L)
        enqueue(concatWithGap(movePcm, capturePcm, gapMs = 140))
    }

    private fun enqueue(samples: ShortArray) {
        executor.execute {
            var track: AudioTrack? = null
            try {
                val byteSize = samples.size * 2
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
                    .setBufferSizeInBytes(byteSize.coerceAtLeast(AudioTrack.getMinBufferSize(
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / SAMPLE_RATE
                Thread.sleep((durationMs + 110L).coerceAtLeast(150L))
            } catch (_: Exception) {
                // Ignore audio errors on headless/muted environments
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }
    }

    private fun synthesizeWoodKnock(
        baseHz: Double,
        overHz: Double,
        durationSec: Double,
        noiseAmp: Double,
        gain: Double
    ): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(42)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val bodyEnv = exp(-t * 34.0)
            val clickEnv = exp(-t * 140.0)
            val body = sin(2.0 * PI * baseHz * t) * 0.65 + sin(2.0 * PI * overHz * t) * 0.35
            val click = (rng.nextDouble() * 2.0 - 1.0) * clickEnv * noiseAmp
            val v = (body * bodyEnv + click) * gain
            out[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeCaptureKnock(): ShortArray {
        val hit1 = synthesizeWoodKnock(baseHz = 165.0, overHz = 690.0, durationSec = 0.08, noiseAmp = 0.52, gain = 0.96)
        val hit2 = synthesizeWoodKnock(baseHz = 285.0, overHz = 820.0, durationSec = 0.075, noiseAmp = 0.42, gain = 0.88)
        return concatWithGap(hit1, hit2, gapMs = 28)
    }

    private fun synthesizeCheck(): ShortArray {
        val knock = synthesizeWoodKnock(baseHz = 220.0, overHz = 560.0, durationSec = 0.09, noiseAmp = 0.32, gain = 0.85)
        val count = (SAMPLE_RATE * 0.22).toInt()
        val chime = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 12.0)
            val w = sin(2.0 * PI * 880.0 * t) * 0.55 + sin(2.0 * PI * 1320.0 * t) * 0.30 + sin(2.0 * PI * 1760.0 * t) * 0.15
            chime[i] = ((w * env * 0.72).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        val total = maxOf(knock.size, chime.size)
        val out = ShortArray(total)
        for (i in 0 until total) {
            val a = if (i < knock.size) knock[i].toInt() else 0
            val b = if (i < chime.size) chime[i].toInt() else 0
            out[i] = (a + b).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeChord(freqs: List<Double>, durationSec: Double, gain: Double): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 14.0)
            var sum = 0.0
            for (f in freqs) sum += sin(2.0 * PI * f * t)
            sum /= freqs.size.coerceAtLeast(1)
            out[i] = ((sum * env * gain).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeArpeggio(freqs: List<Double>, noteSec: Double, gapMs: Int, gain: Double): ShortArray {
        var acc = ShortArray(0)
        freqs.forEachIndexed { idx, f ->
            val count = (SAMPLE_RATE * noteSec).toInt()
            val note = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = (t / 0.006).coerceIn(0.0, 1.0)
                val env = attack * exp(-t * 16.0)
                val wave = sin(2.0 * PI * f * t) * 0.72 + sin(2.0 * PI * (f * 2.0) * t) * 0.28
                note[i] = ((wave * env * gain).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            acc = if (idx == 0) note else concatWithGap(acc, note, gapMs)
        }
        return acc
    }

    private fun concatWithGap(a: ShortArray, b: ShortArray, gapMs: Int): ShortArray {
        val gapSamples = (SAMPLE_RATE * gapMs) / 1000
        val out = ShortArray(a.size + gapSamples + b.size)
        System.arraycopy(a, 0, out, 0, a.size)
        System.arraycopy(b, 0, out, a.size + gapSamples, b.size)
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
