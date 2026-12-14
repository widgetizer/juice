package com.juice.battery.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthesizes soft, delicate bubble sounds procedurally in memory.
 * Strictly respects device ringer silent/vibrate mode.
 */
class JuiceAudioEngine(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 44100

    fun playConnectEruption(enabled: Boolean) {
        if (!enabled || isDeviceMuted()) return
        playSweep(320.0, 680.0, 0.14, 0.12f, 0L)
        playSweep(420.0, 860.0, 0.12, 0.10f, 60L)
        playSweep(510.0, 1020.0, 0.11, 0.08f, 130L)
    }

    fun playDisconnectBloop(enabled: Boolean) {
        if (!enabled || isDeviceMuted()) return
        playSweep(520.0, 210.0, 0.18, 0.12f, 0L)
    }

    fun playDelicateBubble(enabled: Boolean) {
        if (!enabled || isDeviceMuted()) return
        val base = 420.0 + Random.nextDouble() * 260.0
        playSweep(base, base * 1.45, 0.065, 0.05f, 0L)
    }

    private fun isDeviceMuted(): Boolean {
        val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return mode != AudioManager.RINGER_MODE_NORMAL
    }

    private fun playSweep(startFreq: Double, endFreq: Double, durationSec: Double, gain: Float, delayMs: Long) {
        executor.execute {
            if (delayMs > 0) Thread.sleep(delayMs)
            val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val freq = startFreq + (endFreq - startFreq) * (t * t)
                phase += 2.0 * PI * freq / sampleRate
                val env = sin(PI * t) * (1.0 - 0.35 * t)
                val sample = (sin(phase) * env * gain * Short.MAX_VALUE).toInt()
                pcm[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }

            runCatching {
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((durationSec * 1000).toLong() + 40L)
                track.release()
            }
        }
    }
}
