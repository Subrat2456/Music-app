package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.example.model.ImportedSample
import com.example.model.InstrumentDef
import com.example.model.InstrumentEngine
import com.example.model.PerformanceProfile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Low-latency native Android AudioTrack polyphonic DSP engine.
 * Supports 13 synthesis engines, user PCM sampling, ADSR, resonant low-pass filter,
 * 3-band EQ, stereo delay, algorithmic reverb, drive saturation, limiter, live metering,
 * and real-time 16-bit PCM WAV recording.
 */
class SAAudioEngine {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val TWO_PI = (2.0 * PI)
        private const val BLOCK_FRAMES = 256
    }

    private enum class EnvStage { ATTACK, DECAY, SUSTAIN, RELEASE, DONE }

    private class Voice(
        val key: String,
        val midi: Int,
        val engine: InstrumentEngine,
        val baseFreq: Double,
        val velocity: Float,
        val wave: String,
        val subWave: String?,
        val detuneRatio: Double,
        val fmRatio: Double,
        val fmModIndex: Double,
        val breath: Float,
        val vibratoHz: Float,
        val jawari: Boolean,
        val drawbars: FloatArray?,
        val drumType: String,
        val pitchDrop: Double,
        val attack: Float,
        val decay: Float,
        val sustain: Float,
        val release: Float,
        val voiceCutoff: Float,
        val sampleData: ImportedSample? = null,
        val sampleRateRatio: Double = 1.0
    ) {
        var phase1 = 0.0
        var phase2 = 0.0
        var modPhase = 0.0
        var lfoPhase = 0.0
        var samplePos = 0.0
        var ageSec = 0.0
        var envLevel = 0.0f
        var stage = EnvStage.ATTACK
        var lpState = 0.0f
        var sustained = false
        var startSeq = 0L
        var noiseSeed = (System.nanoTime() xor midi.toLong()).toInt()

        fun nextNoise(): Float {
            noiseSeed = noiseSeed * 1664525 + 1013904223
            return ((noiseSeed shr 8) and 0xFFFF) / 32768f - 1f
        }
    }

    // Engine DSP parameters (volatile for lock-free audio thread reads)
    @Volatile var masterVol: Float = 0.85f
    @Volatile var octaveShift: Int = 0
    @Volatile var transpose: Int = 0
    @Volatile var fineTuneCents: Int = 0
    @Volatile var stereoPan: Float = 0.0f // -1..1
    @Volatile var a4Tuning: Float = 440f

    @Volatile var globalAttack: Float = 0.02f
    @Volatile var globalDecay: Float = 0.25f
    @Volatile var globalSustain: Float = 0.65f
    @Volatile var globalRelease: Float = 0.40f
    @Volatile var useGlobalAdsrOverride: Boolean = false

    @Volatile var filterCutoff: Float = 14000f
    @Volatile var filterResonance: Float = 1.0f
    @Volatile var eqLowDb: Float = 0f
    @Volatile var eqMidDb: Float = 0f
    @Volatile var eqHighDb: Float = 0f

    @Volatile var reverbMix: Float = 0.25f
    @Volatile var delayMix: Float = 0.15f
    @Volatile var chorusMix: Float = 0.0f
    @Volatile var driveAmount: Float = 0.0f
    @Volatile var sustainPedal: Boolean = false
    @Volatile var performanceProfile: PerformanceProfile = PerformanceProfile.STANDARD

    // Live diagnostics & visualization outputs
    @Volatile var peakLeft: Float = 0f
        private set
    @Volatile var peakRight: Float = 0f
        private set
    val waveformBuffer = FloatArray(128)
    val spectrumBins = FloatArray(32)

    val importedSamples = CopyOnWriteArrayList<ImportedSample>()

    private val voices = ConcurrentHashMap<String, Voice>()
    private var voiceCounterSeq = 0L
    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    // Delay & Reverb state
    private val delaySize = (SAMPLE_RATE * 0.32f).toInt()
    private val delayBufL = FloatArray(delaySize)
    private val delayBufR = FloatArray(delaySize)
    private var delayIdx = 0

    // 4-comb Schroeder reverb buffers
    private val combDelays = intArrayOf(1557, 1617, 1491, 1422)
    private val combBufL = Array(4) { FloatArray(combDelays[it]) }
    private val combBufR = Array(4) { FloatArray(combDelays[it] + 23) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)

    // Master filter & EQ filter states
    private var lp1L = 0f; private var lp2L = 0f
    private var lp1R = 0f; private var lp2R = 0f
    private var eqLowL = 0f; private var eqLowR = 0f
    private var eqHighL = 0f; private var eqHighR = 0f

    // Real-time WAV capture
    private val isRecordingAudio = AtomicBoolean(false)
    private val recLock = Any()
    private var recPcmStream: ByteArrayOutputStream? = null

    var onNoteEvent: ((isNoteOn: Boolean, midi: Int, velocity: Float, instId: String) -> Unit)? = null

    val activeVoiceCount: Int
        get() = voices.size

    val isStarted: Boolean
        get() = running.get()

    fun start() {
        if (running.getAndSet(true)) return
        audioThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            runAudioLoop()
        }, "SAAudioEngineThread").apply { start() }
    }

    fun stopEngine() {
        running.set(false)
        try {
            audioThread?.join(400)
        } catch (_: InterruptedException) {}
        audioThread = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {}
        audioTrack = null
        voices.clear()
    }

    fun midiToFreq(midiNote: Int): Double {
        val shifted = midiNote + (octaveShift * 12) + transpose
        return a4Tuning.toDouble() * 2.0.pow((shifted - 69.0) / 12.0 + fineTuneCents / 1200.0)
    }

    fun noteOn(
        midiNote: Int,
        velocity: Float,
        instrument: InstrumentDef,
        voiceKey: String? = null,
        gainScale: Float = 1.0f
    ): String {
        if (!running.get()) start()
        val key = voiceKey ?: "${instrument.id}_$midiNote"
        val maxV = performanceProfile.maxVoices

        // Voice stealing if polyphony limit reached
        if (voices.size >= maxV && !voices.containsKey(key)) {
            val oldest = voices.values.minByOrNull { it.startSeq }
            if (oldest != null) voices.remove(oldest.key)
        }

        val p = instrument.params
        val vel = (velocity * gainScale).coerceIn(0.05f, 1.0f)
        val freq = midiToFreq(midiNote)

        val atk = max(0.003f, if (useGlobalAdsrOverride) globalAttack else p.attack)
        val dec = max(0.02f, if (useGlobalAdsrOverride) globalDecay else p.decay)
        val sus = max(0.001f, if (useGlobalAdsrOverride) globalSustain else p.sustain)
        val rel = max(0.03f, if (useGlobalAdsrOverride) globalRelease else p.release)

        // Check imported sample mapping
        val matchedSample = if (instrument.engine == InstrumentEngine.SAMPLER || instrument.badge == "Sampled") {
            importedSamples.firstOrNull { midiNote in it.lowMidi..it.highMidi }
        } else null

        val sampleRatio = if (matchedSample != null) {
            val semitones = (midiNote + octaveShift * 12 + transpose) - matchedSample.rootMidi
            (matchedSample.sampleRate.toDouble() / SAMPLE_RATE.toDouble()) * 2.0.pow(semitones / 12.0)
        } else 1.0

        val v = Voice(
            key = key,
            midi = midiNote,
            engine = if (matchedSample != null) InstrumentEngine.SAMPLER else instrument.engine,
            baseFreq = freq,
            velocity = vel,
            wave = p.wave,
            subWave = p.subWave,
            detuneRatio = 2.0.pow(p.detuneCents / 1200.0),
            fmRatio = p.fmRatio.toDouble(),
            fmModIndex = p.fmModIndex.toDouble(),
            breath = p.breath,
            vibratoHz = p.vibratoHz,
            jawari = p.jawari,
            drawbars = p.drawbars,
            drumType = p.drumType,
            pitchDrop = p.pitchDrop.toDouble(),
            attack = atk,
            decay = dec,
            sustain = sus,
            release = rel,
            voiceCutoff = p.cutoff,
            sampleData = matchedSample,
            sampleRateRatio = sampleRatio
        ).apply {
            startSeq = ++voiceCounterSeq
        }

        voices[key] = v
        onNoteEvent?.invoke(true, midiNote, velocity, instrument.id)
        return key
    }

    fun noteOff(voiceKey: String, immediate: Boolean = false) {
        val v = voices[voiceKey] ?: return
        if (sustainPedal && !immediate) {
            v.sustained = true
            return
        }
        if (immediate) {
            voices.remove(voiceKey)
        } else {
            v.stage = EnvStage.RELEASE
        }
        onNoteEvent?.invoke(false, v.midi, 0f, "")
    }

    fun setSustain(enabled: Boolean) {
        sustainPedal = enabled
        if (!enabled) {
            voices.values.forEach { v ->
                if (v.sustained) {
                    v.sustained = false
                    v.stage = EnvStage.RELEASE
                }
            }
        }
    }

    fun panic() {
        voices.clear()
        delayBufL.fill(0f)
        delayBufR.fill(0f)
        combBufL.forEach { it.fill(0f) }
        combBufR.forEach { it.fill(0f) }
    }

    fun startAudioRecording() {
        synchronized(recLock) {
            recPcmStream = ByteArrayOutputStream(SAMPLE_RATE * 4 * 10)
            isRecordingAudio.set(true)
        }
    }

    fun stopAudioRecordingToWav(outputFile: File): Boolean {
        val rawBytes: ByteArray
        synchronized(recLock) {
            isRecordingAudio.set(false)
            rawBytes = recPcmStream?.toByteArray() ?: ByteArray(0)
            recPcmStream = null
        }
        if (rawBytes.isEmpty()) return false
        return writeWavFile(outputFile, rawBytes, SAMPLE_RATE, 2)
    }

    fun renderDemoToneWav(outputFile: File, durationSec: Float = 2.5f): Boolean {
        val totalFrames = (SAMPLE_RATE * durationSec).toInt()
        val buf = ByteBuffer.allocate(totalFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
        val notes = doubleArrayOf(261.63, 329.63, 392.0, 523.25)
        for (i in 0 until totalFrames) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 1.4).toFloat() * 0.35f
            var sum = 0.0
            for (f in notes) {
                sum += sin(TWO_PI * f * t) * 0.25
            }
            val s = (sum * env).coerceIn(-0.98, 0.98)
            val pcm = (s * 32767.0).toInt().toShort()
            buf.putShort(pcm)
            buf.putShort(pcm)
        }
        return writeWavFile(outputFile, buf.array(), SAMPLE_RATE, 2)
    }

    private fun writeWavFile(file: File, pcmData: ByteArray, sampleRate: Int, channels: Int): Boolean {
        return try {
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            val byteRate = sampleRate * channels * 2
            header.put("RIFF".toByteArray())
            header.putInt(36 + pcmData.size)
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1) // PCM
            header.putShort(channels.toShort())
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort((channels * 2).toShort())
            header.putShort(16)
            header.put("data".toByteArray())
            header.putInt(pcmData.size)

            FileOutputStream(file).use { fos ->
                fos.write(header.array())
                fos.write(pcmData)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BLOCK_FRAMES * 4 * 2)

        val builder = AudioTrack.Builder()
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
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBufBytes)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        val track = try {
            builder.build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }
        audioTrack = track
        track.play()

        val pcmShorts = ShortArray(BLOCK_FRAMES * 2)
        val recBytes = ByteArray(BLOCK_FRAMES * 4)
        val dt = 1.0 / SAMPLE_RATE

        while (running.get()) {
            var blockPeakL = 0f
            var blockPeakR = 0f

            val vol = masterVol
            val pan = stereoPan.coerceIn(-1f, 1f)
            val panGainL = cos((pan + 1f) * 0.25f * PI).toFloat()
            val panGainR = sin((pan + 1f) * 0.25f * PI).toFloat()
            val revMix = reverbMix
            val delMix = delayMix
            val drv = driveAmount
            val chMix = chorusMix
            val cutoffNorm = (filterCutoff / (SAMPLE_RATE * 0.45f)).coerceIn(0.015f, 0.96f)
            val resFeedback = ((filterResonance - 1f) / 15f).coerceIn(0f, 0.72f)
            val lowGain = 10f.pow(eqLowDb / 20f) - 1f
            val midGain = 10f.pow(eqMidDb / 20f) - 1f
            val highGain = 10f.pow(eqHighDb / 20f) - 1f

            val activeList = voices.values.toList()

            for (i in 0 until BLOCK_FRAMES) {
                var mixSample = 0f

                for (idx in activeList.indices) {
                    val v = activeList[idx]
                    val s = renderVoiceSample(v, dt, chMix)
                    mixSample += s
                    if (v.stage == EnvStage.DONE) {
                        voices.remove(v.key, v)
                    }
                }

                // Scale slightly for headroom with polyphony
                var dryL = mixSample * 0.48f
                var dryR = dryL

                // Global resonant low-pass filter (2-pole)
                val fbL = (lp1L - lp2L) * resFeedback
                lp1L += cutoffNorm * (dryL - lp1L + fbL)
                lp2L += cutoffNorm * (lp1L - lp2L)
                dryL = lp2L

                val fbR = (lp1R - lp2R) * resFeedback
                lp1R += cutoffNorm * (dryR - lp1R + fbR)
                lp2R += cutoffNorm * (lp1R - lp2R)
                dryR = lp2R

                // Drive / Warmth saturation
                if (drv > 0.01f) {
                    val driveGain = 1f + drv * 6f
                    dryL = tanh((dryL * driveGain).toDouble()).toFloat()
                    dryR = tanh((dryR * driveGain).toDouble()).toFloat()
                }

                // 3-Band EQ (state-variable style low/high split)
                eqLowL += 0.03f * (dryL - eqLowL)
                eqHighL += 0.35f * (dryL - eqHighL)
                val midL = eqHighL - eqLowL
                val hiL = dryL - eqHighL
                dryL += eqLowL * lowGain + midL * midGain + hiL * highGain

                eqLowR += 0.03f * (dryR - eqLowR)
                eqHighR += 0.35f * (dryR - eqHighR)
                val midR = eqHighR - eqLowR
                val hiR = dryR - eqHighR
                dryR += eqLowR * lowGain + midR * midGain + hiR * highGain

                // Stereo Delay Send
                val dOutL = delayBufL[delayIdx]
                val dOutR = delayBufR[delayIdx]
                delayBufL[delayIdx] = dryL + dOutR * 0.36f
                delayBufR[delayIdx] = dryR + dOutL * 0.34f
                delayIdx = (delayIdx + 1) % delaySize

                // Schroeder Stereo Comb Reverb Send
                var rSumL = 0f
                var rSumR = 0f
                if (revMix > 0.005f) {
                    val decayCoeff = (0.72f + 0.08f * performanceProfile.reverbSize).coerceAtMost(0.84f)
                    for (c in 0 until 4) {
                        val biL = combIdxL[c]
                        val outL = combBufL[c][biL]
                        combBufL[c][biL] = dryL * 0.4f + outL * decayCoeff
                        combIdxL[c] = (biL + 1) % combBufL[c].size
                        rSumL += outL

                        val biR = combIdxR[c]
                        val outR = combBufR[c][biR]
                        combBufR[c][biR] = dryR * 0.4f + outR * decayCoeff
                        combIdxR[c] = (biR + 1) % combBufR[c].size
                        rSumR += outR
                    }
                    rSumL *= 0.25f
                    rSumR *= 0.25f
                }

                // Combine Dry + Delay + Reverb + Pan + Master Volume + Soft Limiter
                val outL = tanh(((dryL + dOutL * delMix + rSumL * revMix) * panGainL * vol * 1.414f).toDouble()).toFloat()
                val outR = tanh(((dryR + dOutR * delMix + rSumR * revMix) * panGainR * vol * 1.414f).toDouble()).toFloat()

                val aL = abs(outL)
                val aR = abs(outR)
                if (aL > blockPeakL) blockPeakL = aL
                if (aR > blockPeakR) blockPeakR = aR

                if (i < waveformBuffer.size) {
                    waveformBuffer[i] = (outL + outR) * 0.5f
                }

                val sL = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                val sR = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                pcmShorts[i * 2] = sL
                pcmShorts[i * 2 + 1] = sR

                if (isRecordingAudio.get()) {
                    val b = i * 4
                    recBytes[b] = (sL.toInt() and 0xFF).toByte()
                    recBytes[b + 1] = ((sL.toInt() shr 8) and 0xFF).toByte()
                    recBytes[b + 2] = (sR.toInt() and 0xFF).toByte()
                    recBytes[b + 3] = ((sR.toInt() shr 8) and 0xFF).toByte()
                }
            }

            peakLeft = max(blockPeakL, peakLeft * 0.82f)
            peakRight = max(blockPeakR, peakRight * 0.82f)
            updateSpectrumBins()

            if (isRecordingAudio.get()) {
                synchronized(recLock) {
                    recPcmStream?.write(recBytes, 0, recBytes.size)
                }
            }

            track.write(pcmShorts, 0, pcmShorts.size)
        }
    }

    private fun updateSpectrumBins() {
        // Lightweight DFT energy across 32 log-spaced display bins for smooth 60fps visualizer
        val n = waveformBuffer.size
        for (b in spectrumBins.indices) {
            val k = 1 + b
            var re = 0f
            var im = 0f
            val step = (TWO_PI * k / n)
            var idx = 0
            while (idx < n) {
                val sample = waveformBuffer[idx]
                val ang = step * idx
                re += sample * cos(ang).toFloat()
                im += sample * sin(ang).toFloat()
                idx += 2
            }
            val mag = (kotlin.math.sqrt(re * re + im * im) / 14f).coerceIn(0f, 1f)
            spectrumBins[b] = max(mag, spectrumBins[b] * 0.78f)
        }
    }

    private fun renderVoiceSample(v: Voice, dt: Double, chorusAmt: Float): Float {
        v.ageSec += dt

        // Percussion one-shot synthesis
        if (v.engine == InstrumentEngine.PERCUSSION) {
            val decay = max(0.06f, v.decay)
            if (v.ageSec > decay * 1.4) {
                v.stage = EnvStage.DONE
                return 0f
            }
            val env = exp(-v.ageSec / (decay * 0.35)).toFloat()
            val noteMod = v.midi % 12
            val isMetallic = v.drumType == "cymbal" || v.drumType == "shaker" || v.drumType == "tambourine" ||
                    noteMod == 6 || noteMod == 8 || noteMod == 10

            if (isMetallic) {
                val n = v.nextNoise()
                val ring = sin(TWO_PI * (v.baseFreq * 3.17) * v.ageSec).toFloat() * 0.3f
                return (n * 0.7f + ring) * env * v.velocity
            }

            val base = v.baseFreq.coerceIn(45.0, 1200.0)
            val instFreq = base * (1.0 + (v.pitchDrop - 1.0) * exp(-v.ageSec / 0.032))
            v.phase1 += TWO_PI * instFreq * dt
            val body = if (v.drumType == "woodblock" || v.drumType == "cowbell") {
                triangle(v.phase1)
            } else {
                sin(v.phase1).toFloat()
            }
            val syahi = if (v.drumType == "tabla" || v.drumType == "mardala" || v.drumType == "mridangam") {
                v.phase2 += TWO_PI * (instFreq * 2.02) * dt
                triangle(v.phase2) * 0.42f * exp(-v.ageSec / (decay * 0.25)).toFloat()
            } else 0f
            val click = if (v.ageSec < 0.008) v.nextNoise() * 0.35f else 0f
            return (body + syahi + click) * env * v.velocity * 1.25f
        }

        // ADSR envelope progression
        when (v.stage) {
            EnvStage.ATTACK -> {
                v.envLevel += (dt / v.attack).toFloat()
                if (v.envLevel >= 1f) {
                    v.envLevel = 1f
                    v.stage = EnvStage.DECAY
                }
            }
            EnvStage.DECAY -> {
                val target = v.sustain
                v.envLevel -= ((1f - target) * dt / v.decay).toFloat()
                if (v.envLevel <= target) {
                    v.envLevel = target
                    v.stage = EnvStage.SUSTAIN
                }
            }
            EnvStage.SUSTAIN -> {
                if (v.engine == InstrumentEngine.PIANO || v.engine == InstrumentEngine.PLUCK || v.engine == InstrumentEngine.SITAR) {
                    v.envLevel *= (1f - (dt * 0.45).toFloat())
                    if (v.envLevel < 0.0005f) {
                        v.stage = EnvStage.DONE
                        return 0f
                    }
                }
            }
            EnvStage.RELEASE -> {
                v.envLevel -= (max(0.05f, v.envLevel) * dt / v.release).toFloat()
                if (v.envLevel <= 0.0008f) {
                    v.envLevel = 0f
                    v.stage = EnvStage.DONE
                    return 0f
                }
            }
            EnvStage.DONE -> return 0f
        }

        // Imported User Sample Playback
        if (v.engine == InstrumentEngine.SAMPLER && v.sampleData != null) {
            val buf = v.sampleData.samples
            val pos = v.samplePos.toInt()
            if (pos >= buf.size - 1) {
                v.stage = EnvStage.DONE
                return 0f
            }
            val frac = (v.samplePos - pos).toFloat()
            val sample = buf[pos] * (1f - frac) + buf[pos + 1] * frac
            v.samplePos += v.sampleRateRatio
            return sample * v.envLevel * v.velocity * 1.4f
        }

        // Vibrato / Chorus pitch modulation
        var freq = v.baseFreq
        if (v.vibratoHz > 0.1f || chorusAmt > 0.05f) {
            val rate = if (v.vibratoHz > 0.1f) v.vibratoHz.toDouble() else 5.2
            v.lfoPhase += TWO_PI * rate * dt
            val depth = 0.005 + chorusAmt * 0.012
            freq *= (1.0 + sin(v.lfoPhase) * depth)
        }

        val raw: Float = when (v.engine) {
            InstrumentEngine.FM -> {
                v.modPhase += TWO_PI * freq * v.fmRatio * dt
                val modDecay = exp(-v.ageSec / max(0.08f, v.decay)).toDouble()
                val mod = sin(v.modPhase) * v.fmModIndex * v.velocity * modDecay
                v.phase1 += TWO_PI * freq * dt
                sin(v.phase1 + mod).toFloat()
            }
            InstrumentEngine.ORGAN -> {
                v.phase1 += TWO_PI * freq * dt
                val bars = v.drawbars ?: floatArrayOf(1f, 0.8f, 0.6f, 0.4f)
                val mults = doubleArrayOf(0.5, 1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 6.0)
                var sum = 0f
                for (b in bars.indices) {
                    val amp = bars[b]
                    if (amp > 0.04f && b < mults.size) {
                        sum += sin(v.phase1 * mults[b]).toFloat() * amp * 0.25f
                    }
                }
                sum
            }
            InstrumentEngine.PIANO -> {
                v.phase1 += TWO_PI * freq * dt
                v.phase2 += TWO_PI * freq * v.detuneRatio * dt
                val hDecay = exp(-v.ageSec * 2.2).toFloat()
                val p1 = sin(v.phase1).toFloat() * 0.58f +
                        sin(v.phase1 * 2.0).toFloat() * 0.26f * hDecay +
                        sin(v.phase1 * 3.0).toFloat() * 0.14f * hDecay +
                        triangle(v.phase2) * 0.18f
                val hammer = if (v.ageSec < 0.012) v.nextNoise() * 0.22f * v.velocity else 0f
                p1 + hammer
            }
            InstrumentEngine.NOISE -> {
                v.nextNoise() * 0.65f
            }
            else -> {
                v.phase1 += TWO_PI * freq * dt
                var s = oscSample(v.wave, v.phase1)
                if (v.subWave != null || v.jawari || v.detuneRatio != 1.0) {
                    val ratio = if (v.jawari) 1.0025 else v.detuneRatio
                    v.phase2 += TWO_PI * freq * ratio * dt
                    val subType = v.subWave ?: if (v.jawari) "sawtooth" else "sine"
                    val subMix = if (v.jawari) 0.55f else 0.42f
                    s = s * 0.68f + oscSample(subType, v.phase2) * subMix
                }
                if (v.breath > 0.01f) {
                    s += v.nextNoise() * v.breath * 0.35f
                }
                s
            }
        }

        // Per-voice brightness low-pass filter
        val vCut = ((v.voiceCutoff * (0.55f + 0.55f * v.velocity)) / (SAMPLE_RATE * 0.45f)).coerceIn(0.02f, 0.95f)
        v.lpState += vCut * (raw - v.lpState)
        return v.lpState * v.envLevel * v.velocity
    }

    private fun oscSample(wave: String, phase: Double): Float {
        val norm = ((phase / TWO_PI) - floor(phase / TWO_PI)).toFloat()
        return when (wave) {
            "sine" -> sin(phase).toFloat()
            "square" -> if (norm < 0.5f) 0.75f else -0.75f
            "pulse" -> if (norm < 0.28f) 0.8f else -0.6f
            "sawtooth" -> (2f * norm - 1f) * 0.8f
            else -> triangle(phase)
        }
    }

    private fun triangle(phase: Double): Float {
        val norm = ((phase / TWO_PI) - floor(phase / TWO_PI)).toFloat()
        return 4f * abs(norm - 0.5f) - 1f
    }
}
