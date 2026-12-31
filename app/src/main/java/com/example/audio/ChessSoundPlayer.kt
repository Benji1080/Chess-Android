package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight synthesized wooden chess piece click/capture/check sound player
 * with optional subtle haptic vibration.
 */
object ChessSoundPlayer {
    private val scope = CoroutineScope(Dispatchers.Default)
    var soundEnabled = true
    var moveEnabled = true
    var captureEnabled = true
    var checkEnabled = true
    var hapticsEnabled = true

    fun playMove(context: Context, isCapture: Boolean, isCheck: Boolean) {
        if (hapticsEnabled) vibrate(context, if (isCheck) 35L else if (isCapture) 24L else 12L)
        if (!soundEnabled) return
        when {
            isCheck && checkEnabled -> playTone(620.0, 0.085, 0.45)
            isCapture && captureEnabled -> playTone(220.0, 0.075, 0.52)
            moveEnabled -> playTone(310.0, 0.055, 0.36)
        }
    }

    fun playSuccess(context: Context) {
        if (hapticsEnabled) vibrate(context, 30L)
        if (!soundEnabled) return
        playTone(523.25, 0.09, 0.35)
    }

    private fun playTone(freqHz: Double, durationSec: Double, volume: Double) {
        scope.launch {
            try {
                val sampleRate = 22050
                val count = (sampleRate * durationSec).toInt()
                val samples = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 36.0)
                    val wave = sin(2.0 * PI * freqHz * t) * 0.7 + sin(2.0 * PI * (freqHz * 1.9) * t) * 0.3
                    samples[i] = (wave * env * volume * Short.MAX_VALUE).toInt().toShort()
                }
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
                track.play()
                Thread.sleep((durationSec * 1000).toLong() + 40L)
                track.release()
            } catch (_: Exception) {
                // Ignore audio output errors in headless/muted environments
            }
        }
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
