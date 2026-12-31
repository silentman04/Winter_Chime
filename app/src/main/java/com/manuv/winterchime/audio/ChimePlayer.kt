package com.manuv.winterchime.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.manuv.winterchime.data.ChimeSound
import com.manuv.winterchime.data.OutputMode
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight PCM synthesizer for warm, unobtrusive chimes.
 * Plays via USAGE_NOTIFICATION and transient ducking so other media apps are not paused.
 */
object ChimePlayer {

    private const val SAMPLE_RATE = 44100

    private data class Note(
        val freqHz: Double,
        val startSec: Double,
        val durationSec: Double,
        val amplitude: Double,
        val isTriangle: Boolean = false
    )

    fun playFeedback(context: Context, sound: ChimeSound, outputMode: OutputMode) {
        when (outputMode) {
            OutputMode.SOUND -> play(context, sound)
            OutputMode.HAPTIC_ONLY -> playHaptic(context)
            OutputMode.SOUND_AND_HAPTIC -> {
                playHaptic(context)
                play(context, sound)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun playHaptic(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (!vibrator.hasVibrator()) return

        val timings = longArrayOf(0L, 75L, 120L, 75L)
        val effect = if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, intArrayOf(0, 95, 0, 120), -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
        vibrator.vibrate(effect)
    }

    fun play(context: Context, sound: ChimeSound) {
        val notes = when (sound) {
            ChimeSound.WARM_BELL -> listOf(
                Note(523.25, 0.00, 1.35, 0.32),
                Note(1046.50, 0.00, 0.70, 0.07),
                Note(659.25, 0.20, 1.55, 0.32),
                Note(1318.50, 0.20, 0.75, 0.06)
            )
            ChimeSound.SOFT_MARIMBA -> listOf(
                Note(392.00, 0.00, 0.45, 0.36, isTriangle = true),
                Note(587.33, 0.16, 0.55, 0.34, isTriangle = true)
            )
            ChimeSound.WINTER_FROST -> listOf(
                Note(659.25, 0.00, 1.05, 0.24),
                Note(830.61, 0.14, 1.15, 0.24),
                Note(987.77, 0.28, 1.45, 0.26)
            )
        }

        val totalSec = notes.maxOf { it.startSec + it.durationSec } + 0.05
        val totalSamples = (totalSec * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0
            for (note in notes) {
                val localT = t - note.startSec
                if (localT >= 0.0 && localT <= note.durationSec) {
                    val attack = (localT / 0.02).coerceAtMost(1.0)
                    val decay = exp(-4.5 * (localT / note.durationSec))
                    val wave = if (note.isTriangle) {
                        val phase = (localT * note.freqHz) % 1.0
                        1.0 - 4.0 * kotlin.math.abs(phase - 0.5)
                    } else {
                        sin(2.0 * PI * note.freqHz * localT)
                    }
                    mix += wave * note.amplitude * attack * decay
                }
            }
            val clamped = (mix * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = clamped.toShort()
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .build()
        audioManager.requestAudioFocus(focusRequest)

        val bufferBytes = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((totalSec * 1000).toLong() + 100L)
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
            audioManager.abandonAudioFocusRequest(focusRequest)
        }
    }
}
