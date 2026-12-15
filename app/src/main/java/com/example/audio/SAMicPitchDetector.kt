package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.model.NoteLabelMode
import com.example.model.SAMusicAssistant
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Real-time microphone chromatic pitch detector using AudioRecord + autocorrelation.
 * Only started after explicit user tap and RECORD_AUDIO runtime permission grant.
 */
class SAMicPitchDetector {
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    val isRunning: Boolean get() = running.get()

    @SuppressLint("MissingPermission")
    fun start(a4Hz: Float = 440f, onPitchUpdate: (String) -> Unit) {
        if (running.getAndSet(true)) return
        thread = Thread({
            val sampleRate = 44100
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (_: Throwable) {
                running.set(false)
                onPitchUpdate("Mic unavailable")
                return@Thread
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                running.set(false)
                onPitchUpdate("Mic init failed")
                return@Thread
            }

            val buffer = ShortArray(2048)
            try {
                recorder.startRecording()
                onPitchUpdate("Listening… Play or sing a note")
                while (running.get()) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 512) {
                        val freq = estimatePitch(buffer, read, sampleRate)
                        if (freq > 55f && freq < 1600f) {
                            val midiFloat = 69.0 + 12.0 * (ln(freq / a4Hz.toDouble()) / ln(2.0))
                            val midi = midiFloat.roundToInt().coerceIn(21, 108)
                            val cents = ((midiFloat - midi) * 100.0).roundToInt()
                            val noteName = SAMusicAssistant.getNoteLabel(midi, NoteLabelMode.WESTERN)
                            val sign = if (cents >= 0) "+" else ""
                            onPitchUpdate("$noteName  •  ${"%.1f".format(freq)} Hz ($sign${cents}c)")
                        }
                    }
                }
            } catch (_: Throwable) {
                onPitchUpdate("Mic stopped")
            } finally {
                try {
                    recorder.stop()
                    recorder.release()
                } catch (_: Throwable) {}
                running.set(false)
            }
        }, "SAMicPitchThread").apply { start() }
    }

    fun stop() {
        running.set(false)
        try {
            thread?.join(250)
        } catch (_: InterruptedException) {}
        thread = null
    }

    private fun estimatePitch(pcm: ShortArray, len: Int, sampleRate: Int): Float {
        var rms = 0.0
        for (i in 0 until len) {
            val v = pcm[i] / 32768.0
            rms += v * v
        }
        rms = sqrt(rms / len)
        if (rms < 0.015) return -1f

        val minLag = sampleRate / 1200
        val maxLag = minOf(len / 2, sampleRate / 65)
        var bestLag = -1
        var bestCorr = 0.0

        for (lag in minLag..maxLag) {
            var corr = 0.0
            var i = 0
            while (i < len - lag) {
                corr += (pcm[i].toDouble() * pcm[i + lag].toDouble())
                i += 2
            }
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }
        return if (bestLag > 0) sampleRate.toFloat() / bestLag else -1f
    }
}
