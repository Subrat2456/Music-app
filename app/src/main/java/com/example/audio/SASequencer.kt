package com.example.audio

import com.example.model.InstrumentDef
import com.example.model.InstrumentEngine
import com.example.model.InstrumentParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SASequencer(private val audio: SAAudioEngine) {

    data class SeqTrack(
        val name: String,
        val midi: Int,
        var steps: IntArray
    )

    @Volatile var bpm: Int = 120
    @Volatile var isPlaying: Boolean = false
        private set
    @Volatile var metronomeOn: Boolean = false
    @Volatile var stepCount: Int = 16
        private set
    @Volatile var currentStep: Int = -1
        private set

    val tracks: List<SeqTrack> = listOf(
        SeqTrack("Kick / Bayan", 36, intArrayOf(1,0,0,0, 1,0,0,0, 1,0,0,0, 1,0,0,0)),
        SeqTrack("Snare / Na", 38, intArrayOf(0,0,0,0, 1,0,0,0, 0,0,0,0, 1,0,0,0)),
        SeqTrack("Hi-Hat / Tin", 42, intArrayOf(1,0,1,0, 1,0,1,0, 1,0,1,0, 1,0,1,0)),
        SeqTrack("Perc / Ta", 45, intArrayOf(0,0,1,0, 0,1,0,0, 0,0,1,0, 0,0,1,1))
    )

    private val drumInst = InstrumentDef(
        "seq_perc", "Sequencer Perc", "Percussion", InstrumentEngine.PERCUSSION,
        InstrumentParams(drumType = "tabla", baseFreq = 135f, decay = 0.34f)
    )
    private val metroAccentInst = InstrumentDef(
        "metro_hi", "Metronome Accent", "Percussion", InstrumentEngine.PERCUSSION,
        InstrumentParams(drumType = "woodblock", baseFreq = 1200f, decay = 0.06f)
    )
    private val metroTickInst = InstrumentDef(
        "metro_lo", "Metronome Tick", "Percussion", InstrumentEngine.PERCUSSION,
        InstrumentParams(drumType = "woodblock", baseFreq = 850f, decay = 0.06f)
    )

    private var job: Job? = null
    var onStepChanged: ((Int) -> Unit)? = null

    fun setStepCount(count: Int) {
        stepCount = count.coerceIn(6, 32)
        tracks.forEach { t ->
            if (t.steps.size < stepCount) {
                t.steps = t.steps.copyOf(stepCount)
            }
        }
    }

    fun toggleStep(trackIdx: Int, stepIdx: Int) {
        val t = tracks.getOrNull(trackIdx) ?: return
        if (stepIdx in t.steps.indices) {
            t.steps[stepIdx] = if (t.steps[stepIdx] == 0) 1 else 0
        }
    }

    fun clearAll() {
        tracks.forEach { it.steps.fill(0) }
    }

    fun randomize() {
        tracks.forEach { t ->
            for (i in 0 until stepCount) {
                t.steps[i] = if (Math.random() > 0.72) 1 else 0
            }
        }
    }

    fun loadTaalPreset(name: String) {
        val preset: Pair<Int, List<IntArray>>? = when (name) {
            "Teentaal (16)" -> 16 to listOf(
                intArrayOf(1,0,0,0, 1,0,0,0, 0,0,0,0, 1,0,0,0),
                intArrayOf(0,0,1,0, 0,0,1,0, 0,0,1,0, 0,0,1,0),
                intArrayOf(1,1,1,1, 1,1,1,1, 1,1,1,1, 1,1,1,1),
                intArrayOf(0,1,0,1, 0,1,0,1, 1,0,1,0, 0,1,0,1)
            )
            "Keharwa (8)" -> 8 to listOf(
                intArrayOf(1,0,0,0, 0,0,1,0),
                intArrayOf(0,0,1,0, 1,0,0,0),
                intArrayOf(1,1,1,1, 1,1,1,1),
                intArrayOf(0,1,0,1, 0,1,0,1)
            )
            "Dadra (6)" -> 6 to listOf(
                intArrayOf(1,0,0, 0,1,0),
                intArrayOf(0,1,0, 1,0,1),
                intArrayOf(1,1,1, 1,1,1),
                intArrayOf(0,0,1, 0,0,1)
            )
            "Rupak (7)" -> 7 to listOf(
                intArrayOf(0,0,0, 1,0, 1,0),
                intArrayOf(1,0,1, 0,1, 0,1),
                intArrayOf(1,1,1, 1,1, 1,1),
                intArrayOf(0,1,0, 0,1, 0,1)
            )
            "Jhaptal (10)" -> 10 to listOf(
                intArrayOf(1,0, 1,0,0, 0,0, 1,0,0),
                intArrayOf(0,1, 0,1,0, 1,0, 0,1,0),
                intArrayOf(1,1, 1,1,1, 1,1, 1,1,1),
                intArrayOf(0,0, 0,0,1, 0,1, 0,0,1)
            )
            "Odissi Mardala (16)" -> 16 to listOf(
                intArrayOf(1,0,0,1, 0,0,1,0, 1,0,0,0, 1,0,1,0),
                intArrayOf(0,1,0,0, 1,0,0,1, 0,1,0,1, 0,1,0,1),
                intArrayOf(1,0,1,0, 1,0,1,0, 1,0,1,0, 1,0,1,0),
                intArrayOf(0,0,1,1, 0,0,1,0, 0,1,1,0, 1,0,0,1)
            )
            else -> null
        }
        if (preset != null) {
            setStepCount(preset.first)
            tracks.forEachIndexed { idx, tr ->
                tr.steps = preset.second[idx].copyOf(maxOf(preset.first, tr.steps.size))
            }
        }
    }

    fun start(scope: CoroutineScope) {
        if (isPlaying) return
        audio.start()
        isPlaying = true
        job = scope.launch(Dispatchers.Default) {
            var step = 0
            while (isActive && isPlaying) {
                currentStep = step
                onStepChanged?.invoke(step)

                if (metronomeOn && step % 4 == 0) {
                    val accent = step == 0
                    audio.noteOn(
                        if (accent) 72 else 67,
                        if (accent) 0.55f else 0.32f,
                        if (accent) metroAccentInst else metroTickInst,
                        "metro_$step"
                    )
                }

                tracks.forEach { tr ->
                    if (step < tr.steps.size && tr.steps[step] == 1) {
                        audio.noteOn(tr.midi, 0.85f, drumInst, "seq_${tr.midi}_$step")
                    }
                }

                val stepMs = ((60000.0 / bpm.coerceIn(30, 300)) / 4.0).toLong().coerceAtLeast(35L)
                delay(stepMs)
                step = (step + 1) % stepCount
            }
        }
    }

    fun stop() {
        isPlaying = false
        job?.cancel()
        job = null
        currentStep = -1
        onStepChanged?.invoke(-1)
    }

    companion object {
        val taalPresetNames = listOf(
            "Teentaal (16)",
            "Keharwa (8)",
            "Dadra (6)",
            "Rupak (7)",
            "Jhaptal (10)",
            "Odissi Mardala (16)"
        )
    }
}
