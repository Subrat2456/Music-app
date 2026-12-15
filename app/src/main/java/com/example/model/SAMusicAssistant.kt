package com.example.model

import kotlin.random.Random

class SAMusicAssistant {
    val scales: Map<String, IntArray> = linkedMapOf(
        "Major (Bilawal)" to intArrayOf(0, 2, 4, 5, 7, 9, 11),
        "Natural Minor (Asavari)" to intArrayOf(0, 2, 3, 5, 7, 8, 10),
        "Yaman (Lydian)" to intArrayOf(0, 2, 4, 6, 7, 9, 11),
        "Bhairav" to intArrayOf(0, 1, 4, 5, 7, 8, 11),
        "Bhairavi (Phrygian)" to intArrayOf(0, 1, 3, 5, 7, 8, 10),
        "Kafi (Dorian)" to intArrayOf(0, 2, 3, 5, 7, 9, 10),
        "Khamaj (Mixolydian)" to intArrayOf(0, 2, 4, 5, 7, 9, 10),
        "Marwa" to intArrayOf(0, 1, 4, 6, 7, 9, 11),
        "Purvi" to intArrayOf(0, 1, 4, 6, 7, 8, 11),
        "Todi" to intArrayOf(0, 1, 3, 6, 7, 8, 11),
        "Pentatonic Major (Bhupali)" to intArrayOf(0, 2, 4, 7, 9),
        "Pentatonic Minor (Malkauns)" to intArrayOf(0, 3, 5, 8, 10)
    )

    val ragas: List<RagaDef> = listOf(
        RagaDef("Raga Yaman", "Kalyan", "N R G M# D N S'", "Evening", intArrayOf(60, 62, 64, 66, 67, 69, 71, 72)),
        RagaDef("Raga Bhairav", "Bhairav", "S r G M P d N S'", "Morning", intArrayOf(60, 61, 64, 65, 67, 68, 71, 72)),
        RagaDef("Raga Bhairavi", "Bhairavi", "S r g M P d n S'", "All Time / Finale", intArrayOf(60, 61, 63, 65, 67, 68, 70, 72)),
        RagaDef("Raga Bhupali", "Kalyan", "S R G P D S'", "Night", intArrayOf(60, 62, 64, 67, 69, 72)),
        RagaDef("Raga Malkauns", "Bhairavi", "S g M d n S'", "Midnight", intArrayOf(60, 63, 65, 68, 70, 72)),
        RagaDef("Raga Kafi", "Kafi", "S R g M P D n S'", "Late Evening", intArrayOf(60, 62, 63, 65, 67, 69, 70, 72)),
        RagaDef("Raga Todi", "Todi", "S r g M# P d N S'", "Late Morning", intArrayOf(60, 61, 63, 66, 67, 68, 71, 72)),
        RagaDef("Odissi Raga Saveri", "Bhairav", "S r M P d S'", "Odissi Classical", intArrayOf(60, 61, 65, 67, 68, 72))
    )

    val lessons: List<AcademyLesson> = listOf(
        AcademyLesson("Level 1: C Major Scale & Sargam", "Guided scale highlighting and ear training", intArrayOf(60, 62, 64, 65, 67, 69, 71, 72)),
        AcademyLesson("Level 2: Major & Minor Triads", "Essential triads for song accompaniment", intArrayOf(60, 64, 67, 60, 63, 67)),
        AcademyLesson("Level 3: Raga Yaman Alankar", "Classical evening melody pattern practice", intArrayOf(60, 62, 64, 62, 64, 66, 64, 66, 67)),
        AcademyLesson("Level 4: Odissi Swara Practice", "Traditional Odissi classical intervals", intArrayOf(60, 61, 64, 65, 67, 68, 71, 72))
    )

    fun generateProgression(rootMidi: Int = 60, style: String = "Pop / Cinematic"): List<IntArray> {
        val templates = mapOf(
            "Pop / Cinematic" to listOf(intArrayOf(0, 4, 7), intArrayOf(7, 11, 14), intArrayOf(9, 12, 16), intArrayOf(5, 9, 12)),
            "Jazz ii-V-I" to listOf(intArrayOf(2, 5, 9, 12), intArrayOf(7, 11, 14, 17), intArrayOf(0, 4, 7, 11), intArrayOf(9, 12, 16, 19)),
            "Indian Modal (Yaman)" to listOf(intArrayOf(0, 4, 7), intArrayOf(2, 6, 9), intArrayOf(4, 7, 11), intArrayOf(0, 4, 7)),
            "Emotional Ballad" to listOf(intArrayOf(9, 12, 16), intArrayOf(5, 9, 12), intArrayOf(0, 4, 7), intArrayOf(7, 11, 14))
        )
        val prog = templates[style] ?: templates["Pop / Cinematic"]!!
        return prog.map { intervals -> IntArray(intervals.size) { rootMidi + intervals[it] } }
    }

    fun generateMelody(rootMidi: Int = 60, scaleName: String = "Yaman (Lydian)", length: Int = 8): IntArray {
        val intervals = scales[scaleName] ?: scales["Major (Bilawal)"]!!
        val notes = IntArray(length)
        var idx = 0
        for (i in 0 until length) {
            val step = Random.nextInt(-1, 2)
            idx = (idx + step).coerceIn(0, intervals.lastIndex)
            notes[i] = rootMidi + intervals[idx]
        }
        return notes
    }

    companion object {
        private val WESTERN = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        private val SOLFEGE = arrayOf("Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")
        private val SARGAM = arrayOf("Sa", "re", "Re", "ga", "Ga", "Ma", "Ma#", "Pa", "dha", "Dha", "ni", "Ni")
        private val ODIA = arrayOf("ସା", "ରେ♭", "ରେ", "ଗା♭", "ଗା", "ମା", "ମା#", "ପା", "ଧା♭", "ଧା", "ନି♭", "ନି")

        fun getNoteLabel(midi: Int, mode: NoteLabelMode): String {
            val idx = ((midi % 12) + 12) % 12
            val oct = (midi / 12) - 1
            return when (mode) {
                NoteLabelMode.NONE -> ""
                NoteLabelMode.MIDI -> midi.toString()
                NoteLabelMode.WESTERN -> "${WESTERN[idx]}$oct"
                NoteLabelMode.SOLFEGE -> SOLFEGE[idx]
                NoteLabelMode.SARGAM -> SARGAM[idx]
                NoteLabelMode.ODIA -> ODIA[idx]
            }
        }
    }
}
