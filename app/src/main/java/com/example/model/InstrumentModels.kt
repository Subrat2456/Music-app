package com.example.model

enum class InstrumentEngine {
    PIANO, FM, ORGAN, REED, BOWED, SITAR, PLUCK, WIND, BRASS, SYNTH, PAD, NOISE, PERCUSSION, SAMPLER
}

enum class NoteLabelMode(val displayName: String) {
    WESTERN("C D E F G A B"),
    SOLFEGE("Do Re Mi Fa Sol"),
    SARGAM("Sa Re Ga Ma Pa"),
    ODIA("ସା ରେ ଗା ମା ପା (Odia)"),
    MIDI("MIDI Numbers"),
    NONE("No Labels")
}

enum class PianoRange(val displayName: String, val startMidi: Int, val endMidi: Int) {
    FULL_88("88 Keys (A0 - C8)", 21, 108),
    OCT_3("3 Octaves (C3 - B5)", 48, 83),
    OCT_2("2 Octaves (C4 - B5)", 60, 83),
    OCT_1("1 Octave (C4 - C5)", 60, 72)
}

enum class PerformanceProfile(
    val id: String,
    val displayName: String,
    val maxVoices: Int,
    val reverbSize: Float
) {
    LITE("lite", "Lite Mode (Low RAM / 16v)", 16, 0.7f),
    STANDARD("standard", "Standard Mode (Mobile / 32v)", 32, 1.0f),
    STUDIO("studio", "Studio Mode (Tablet / 64v)", 64, 1.4f),
    PRO("pro", "Professional Mode (128v DSP)", 128, 1.8f);

    companion object {
        fun fromId(id: String): PerformanceProfile = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

data class InstrumentParams(
    var wave: String = "triangle", // sine, triangle, square, sawtooth, pulse
    var subWave: String? = null,
    var attack: Float = 0.02f,
    var decay: Float = 0.35f,
    var sustain: Float = 0.65f,
    var release: Float = 0.40f,
    var cutoff: Float = 6000f,
    var resonance: Float = 1.0f,
    var detuneCents: Float = 0f,
    var fmRatio: Float = 2f,
    var fmModIndex: Float = 2f,
    var breath: Float = 0f,
    var vibratoHz: Float = 0f,
    var jawari: Boolean = false,
    var drawbars: FloatArray? = null,
    var drumType: String = "tabla",
    var baseFreq: Float = 145f,
    var pitchDrop: Float = 1.45f
)

data class InstrumentDef(
    val id: String,
    val name: String,
    val category: String,
    var engine: InstrumentEngine,
    val params: InstrumentParams,
    val badge: String = "Synth"
)

data class StudioThemePalette(
    val id: String,
    val name: String,
    val bgApp: Int,
    val bgPanel: Int,
    val bgPanelAlt: Int,
    val bgCard: Int,
    val bgInput: Int,
    val border: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val accent: Int
)

object StudioThemes {
    val all: List<StudioThemePalette> = listOf(
        StudioThemePalette("dark", "Professional Dark", 0xFF0C0E14.toInt(), 0xFF131722.toInt(), 0xFF1A202E.toInt(), 0xFF1E2536.toInt(), 0xFF0A0C10.toInt(), 0xFF2A3347.toInt(), 0xFFF0F4FC.toInt(), 0xFF9AA7C2.toInt(), 0xFF62708C.toInt(), 0xFFF59E0B.toInt()),
        StudioThemePalette("amoled", "AMOLED Black", 0xFF000000.toInt(), 0xFF070709.toInt(), 0xFF0F1014.toInt(), 0xFF14161C.toInt(), 0xFF000000.toInt(), 0xFF1F222C.toInt(), 0xFFF0F4FC.toInt(), 0xFF9AA7C2.toInt(), 0xFF62708C.toInt(), 0xFF00E5FF.toInt()),
        StudioThemePalette("light", "Studio Light", 0xFFE9EDF5.toInt(), 0xFFF8FAFC.toInt(), 0xFFEEF2F8.toInt(), 0xFFFFFFFF.toInt(), 0xFFE2E8F0.toInt(), 0xFFCBD5E1.toInt(), 0xFF0F172A.toInt(), 0xFF475569.toInt(), 0xFF64748B.toInt(), 0xFFD97706.toInt()),
        StudioThemePalette("wooden", "Classic Wooden", 0xFF1C110A.toInt(), 0xFF29180E.toInt(), 0xFF362013.toInt(), 0xFF422717.toInt(), 0xFF170D07.toInt(), 0xFF5C3721.toInt(), 0xFFFDF3E7.toInt(), 0xFFD6B899.toInt(), 0xFF9E7B5A.toInt(), 0xFFEAB308.toInt()),
        StudioThemePalette("royal", "Royal Gold", 0xFF0D0A1A.toInt(), 0xFF151029.toInt(), 0xFF1E173B.toInt(), 0xFF271E4D.toInt(), 0xFF090712.toInt(), 0xFF3A2D6E.toInt(), 0xFFFAF5FF.toInt(), 0xFFC4B5FD.toInt(), 0xFF8B7EC8.toInt(), 0xFFFBBF24.toInt()),
        StudioThemePalette("midnight", "Midnight Blue", 0xFF060D1F.toInt(), 0xFF0B1633.toInt(), 0xFF11214A.toInt(), 0xFF172C61.toInt(), 0xFF040914.toInt(), 0xFF213C80.toInt(), 0xFFF0F4FC.toInt(), 0xFF9AA7C2.toInt(), 0xFF62708C.toInt(), 0xFF38BDF8.toInt()),
        StudioThemePalette("neon", "Neon Cyber", 0xFF090412.toInt(), 0xFF120824.toInt(), 0xFF1B0C36.toInt(), 0xFF241047.toInt(), 0xFF06020D.toInt(), 0xFF3F1C7A.toInt(), 0xFFF0F4FC.toInt(), 0xFFC4B5FD.toInt(), 0xFF8B7EC8.toInt(), 0xFFF43F5E.toInt()),
        StudioThemePalette("glass", "Glass Studio", 0xFF0B1320.toInt(), 0xFF141E30.toInt(), 0xFF1E2C46.toInt(), 0xFF263756.toInt(), 0xFF0A0F19.toInt(), 0xFF3B4D6B.toInt(), 0xFFF0F4FC.toInt(), 0xFF94A3B8.toInt(), 0xFF64748B.toInt(), 0xFF34D399.toInt())
    )

    fun byId(id: String): StudioThemePalette = all.firstOrNull { it.id == id } ?: all.first()
}

data class MidiNoteEvent(
    val timeMs: Long,
    val isNoteOn: Boolean,
    val midi: Int,
    val velocity: Float,
    val instrumentId: String
)

data class RecordedTake(
    val id: String,
    val name: String,
    val date: String,
    val durationSec: Float,
    val wavFilePath: String?,
    val midiEvents: List<MidiNoteEvent>
)

data class ImportedSample(
    val id: String,
    val name: String,
    val rootMidi: Int,
    val lowMidi: Int,
    val highMidi: Int,
    val samples: FloatArray,
    val sampleRate: Int
)

data class RagaDef(
    val name: String,
    val thaat: String,
    val aroha: String,
    val time: String,
    val notes: IntArray
)

data class AcademyLesson(
    val title: String,
    val description: String,
    val notes: IntArray
)

data class LogEntry(
    val time: String,
    val category: String,
    val message: String
)

enum class StudioScreen(val title: String) {
    DASHBOARD("Dashboard"),
    PIANO("Piano (88)"),
    HARMONIUM("Harmonium"),
    VIOLIN("Violin"),
    GUITAR("Guitar / Sitar"),
    FLUTE("Bansuri / Flute"),
    TABLA("Tabla / Mardala"),
    SYNTH("Synth Studio"),
    DAW("DAW & Roll"),
    INDIAN("Indian Classical"),
    ACADEMY("Academy"),
    TOOLS("Tools & AI"),
    PACKS("Sound Packs"),
    CREATOR("Custom Inst"),
    SETTINGS("Settings"),
    DIAGNOSTICS("Diagnostics")
}

enum class DockTab {
    SEQUENCER, MIXER, CHORDS, VISUALIZER, RECORDINGS
}
