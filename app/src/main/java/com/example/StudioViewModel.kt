package com.example

import android.app.Application
import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SAAudioEngine
import com.example.audio.SAMicPitchDetector
import com.example.audio.SASequencer
import com.example.model.DockTab
import com.example.model.ImportedSample
import com.example.model.InstrumentDef
import com.example.model.InstrumentEngine
import com.example.model.InstrumentParams
import com.example.model.LogEntry
import com.example.model.MidiNoteEvent
import com.example.model.NoteLabelMode
import com.example.model.PerformanceProfile
import com.example.model.PianoRange
import com.example.model.RecordedTake
import com.example.model.SAInstrumentRegistry
import com.example.model.SAMusicAssistant
import com.example.model.StudioScreen
import com.example.model.StudioThemePalette
import com.example.model.StudioThemes
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("sa_music_studio_prefs", Context.MODE_PRIVATE)
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val dateFmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)

    val registry = SAInstrumentRegistry()
    val audio = SAAudioEngine()
    val sequencer = SASequencer(audio)
    val assistant = SAMusicAssistant()
    val micTuner = SAMicPitchDetector()

    var splashDismissed: Boolean = false
    var activeScreen: StudioScreen = StudioScreen.PIANO
    var activeDock: DockTab = DockTab.SEQUENCER
    var dockExpanded: Boolean = false

    var currentInstrument: InstrumentDef = registry.getById("grand_piano")
    var secondaryInstrument: InstrumentDef = registry.getById("violin")
    var dualLayerEnabled: Boolean = false

    var selectedCategory: String = "All"
    var filterMode: String = "all" // all | fav | recent
    var searchQuery: String = ""
    var languageCode: String = "en" // en | hi | or
    var projectName: String = "Untitled Studio Session"

    // Piano display preferences
    var pianoRange: PianoRange = PianoRange.FULL_88
    var labelMode: NoteLabelMode = NoteLabelMode.WESTERN
    var pianoKeyWidthDp: Float = 42f
    var pianoScrollLocked: Boolean = true
    var highlightedNotes: Set<Int> = emptySet()

    // Theme
    var currentTheme: StudioThemePalette = StudioThemes.byId(prefs.getString("theme", "dark") ?: "dark")

    // Recording & MIDI
    var isRecording: Boolean = false
        private set
    var recordStartMs: Long = 0L
        private set
    val currentMidiEvents = mutableListOf<MidiNoteEvent>()
    val recordings = mutableListOf<RecordedTake>()

    // Diagnostics log
    val logs = mutableListOf<LogEntry>()
    private var mediaPlayer: MediaPlayer? = null

    init {
        val savedProfile = PerformanceProfile.fromId(prefs.getString("perf_profile", "standard") ?: "standard")
        audio.performanceProfile = savedProfile
        languageCode = prefs.getString("lang", "en") ?: "en"
        loadSavedFavorites()
        loadSavedCustomInstruments()
        loadExistingWavRecordings()

        audio.onNoteEvent = { isOn, midi, vel, instId ->
            if (isRecording) {
                currentMidiEvents.add(
                    MidiNoteEvent(
                        timeMs = System.currentTimeMillis() - recordStartMs,
                        isNoteOn = isOn,
                        midi = midi,
                        velocity = vel,
                        instrumentId = instId
                    )
                )
            }
        }
        addLog("System", "SA Music Studio Professional v1.0.0 ready (Native Kotlin + XML DSP)")
    }

    fun addLog(category: String, message: String) {
        logs.add(0, LogEntry(timeFmt.format(Date()), category, message))
        if (logs.size > 100) logs.removeAt(logs.lastIndex)
    }

    fun unlockAudio() {
        audio.start()
        splashDismissed = true
        addLog("AudioEngine", "Low-latency AudioTrack started @ ${SAAudioEngine.SAMPLE_RATE} Hz")
    }

    fun setTheme(themeId: String) {
        currentTheme = StudioThemes.byId(themeId)
        prefs.edit().putString("theme", themeId).apply()
        addLog("Theme", "Applied theme: ${currentTheme.name}")
    }

    fun setLanguage(lang: String) {
        languageCode = lang
        prefs.edit().putString("lang", lang).apply()
    }

    fun setPerformanceProfile(profile: PerformanceProfile) {
        audio.performanceProfile = profile
        prefs.edit().putString("perf_profile", profile.id).apply()
        addLog("Performance", "Profile set to ${profile.displayName}")
    }

    fun selectInstrument(id: String): StudioScreen? {
        val inst = registry.getById(id)
        currentInstrument = inst
        registry.markRecent(id)
        addLog("Instrument", "Selected ${inst.name}")
        return SAInstrumentRegistry.autoRouteScreenFor(id)
    }

    fun toggleFavorite(id: String) {
        registry.toggleFavorite(id)
        prefs.edit().putStringSet("favorites", registry.favorites.toSet()).apply()
    }

    fun triggerNoteOn(midi: Int, velocity: Float, pointerKey: String) {
        audio.noteOn(midi, velocity, currentInstrument, pointerKey)
        if (dualLayerEnabled) {
            audio.noteOn(midi, velocity * 0.85f, secondaryInstrument, "${pointerKey}_dual")
        }
    }

    fun triggerNoteOff(pointerKey: String) {
        audio.noteOff(pointerKey)
        if (dualLayerEnabled) {
            audio.noteOff("${pointerKey}_dual")
        }
    }

    fun startRecording() {
        if (isRecording) return
        audio.start()
        currentMidiEvents.clear()
        recordStartMs = System.currentTimeMillis()
        isRecording = true
        audio.startAudioRecording()
        addLog("Recorder", "Recording audio + MIDI started")
    }

    fun stopRecording(): RecordedTake? {
        if (!isRecording) return null
        isRecording = false
        val durationSec = ((System.currentTimeMillis() - recordStartMs) / 1000f).coerceAtLeast(0.1f)
        val recDir = File(getApplication<Application>().filesDir, "recordings").apply { mkdirs() }
        val id = "rec_${System.currentTimeMillis()}"
        val wavFile = File(recDir, "$id.wav")
        val saved = audio.stopAudioRecordingToWav(wavFile)
        val take = RecordedTake(
            id = id,
            name = "Take ${recordings.size + 1} (${"%.1f".format(durationSec)}s)",
            date = dateFmt.format(Date()),
            durationSec = durationSec,
            wavFilePath = if (saved) wavFile.absolutePath else null,
            midiEvents = currentMidiEvents.toList()
        )
        recordings.add(0, take)
        addLog("Recorder", "Saved ${take.name} (${take.midiEvents.size} MIDI events)")
        return take
    }

    fun playRecording(take: RecordedTake) {
        stopPlayback()
        val path = take.wavFilePath ?: return
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(path)
                prepare()
                start()
            }
            addLog("Playback", "Playing ${take.name}")
        } catch (t: Throwable) {
            addLog("Playback", "Unable to play WAV: ${t.message}")
        }
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Throwable) {}
        mediaPlayer = null
    }

    fun deleteRecording(take: RecordedTake) {
        take.wavFilePath?.let { File(it).delete() }
        recordings.removeAll { it.id == take.id }
    }

    fun renderOfflineDemoWav(): File? {
        val outDir = File(getApplication<Application>().filesDir, "exports").apply { mkdirs() }
        val file = File(outDir, "SA_Music_Studio_${System.currentTimeMillis()}.wav")
        val ok = audio.renderDemoToneWav(file, 2.5f)
        if (ok) addLog("Export", "Rendered 16-bit WAV: ${file.name}")
        return if (ok) file else null
    }

    fun saveCustomInstrument(name: String, engine: InstrumentEngine, wave: String): InstrumentDef {
        val def = InstrumentDef(
            id = "custom_${System.currentTimeMillis()}",
            name = name.ifBlank { "Subrat Custom Lead" },
            category = "Custom",
            engine = engine,
            params = InstrumentParams(wave = wave, attack = 0.02f, decay = 0.35f, sustain = 0.7f, release = 0.4f, cutoff = 5200f),
            badge = "Custom"
        )
        registry.addCustom(def)
        persistCustomInstruments()
        currentInstrument = def
        addLog("Creator", "Created custom instrument: ${def.name}")
        return def
    }

    fun exportProjectJson(): File? {
        return try {
            val outDir = File(getApplication<Application>().filesDir, "projects").apply { mkdirs() }
            val file = File(outDir, "SA_Studio_Project.samusic")
            val json = JSONObject().apply {
                put("format", "SA_MUSIC_PROJECT_V1")
                put("owner", "Subrat")
                put("name", projectName)
                put("bpm", sequencer.bpm)
                put("instrument", currentInstrument.id)
            }
            file.writeText(json.toString(2))
            addLog("Project", "Exported ${file.name}")
            file
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Imports a standard 16-bit PCM WAV file selected via Android Storage Access Framework (zero storage permissions).
     */
    fun importWavSampleFromUri(uri: Uri, rootMidi: Int, lowMidi: Int, highMidi: Int): ImportedSample? {
        val cr = getApplication<Application>().contentResolver
        val fileName = queryDisplayName(uri) ?: "Imported_Sample.wav"
        return try {
            val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (bytes.size < 44) return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val sampleRate = bb.getInt(24).coerceIn(8000, 96000)
            val channels = bb.getShort(22).toInt().coerceIn(1, 2)
            val dataOffset = 44
            val frameCount = (bytes.size - dataOffset) / (2 * channels)
            if (frameCount <= 16) return null

            val mono = FloatArray(frameCount.coerceAtMost(SAAudioEngine.SAMPLE_RATE * 10))
            var ptr = dataOffset
            for (i in mono.indices) {
                val sL = bb.getShort(ptr) / 32768f
                val sR = if (channels == 2) bb.getShort(ptr + 2) / 32768f else sL
                mono[i] = (sL + sR) * 0.5f
                ptr += 2 * channels
            }
            val smp = ImportedSample(
                id = "smp_${System.currentTimeMillis()}",
                name = fileName,
                rootMidi = rootMidi.coerceIn(0, 127),
                lowMidi = lowMidi.coerceIn(0, 127),
                highMidi = highMidi.coerceIn(0, 127),
                samples = mono,
                sampleRate = sampleRate
            )
            audio.importedSamples.add(smp)
            addLog("Sampler", "Imported sample $fileName ($sampleRate Hz, ${mono.size} frames)")
            smp
        } catch (t: Throwable) {
            addLog("Sampler", "WAV import failed (use 16-bit PCM WAV): ${t.message}")
            null
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadSavedFavorites() {
        val saved = prefs.getStringSet("favorites", emptySet()) ?: emptySet()
        registry.favorites.addAll(saved)
    }

    private fun persistCustomInstruments() {
        val arr = JSONArray()
        registry.getAll().filter { it.category == "Custom" }.forEach { inst ->
            arr.put(JSONObject().apply {
                put("id", inst.id)
                put("name", inst.name)
                put("engine", inst.engine.name)
                put("wave", inst.params.wave)
            })
        }
        prefs.edit().putString("custom_instruments", arr.toString()).apply()
    }

    private fun loadSavedCustomInstruments() {
        val raw = prefs.getString("custom_instruments", null) ?: return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val eng = runCatching { InstrumentEngine.valueOf(o.getString("engine")) }.getOrDefault(InstrumentEngine.SYNTH)
                registry.addCustom(
                    InstrumentDef(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        category = "Custom",
                        engine = eng,
                        params = InstrumentParams(wave = o.optString("wave", "sawtooth")),
                        badge = "Custom"
                    )
                )
            }
        } catch (_: Throwable) {}
    }

    private fun loadExistingWavRecordings() {
        val recDir = File(getApplication<Application>().filesDir, "recordings")
        if (!recDir.exists()) return
        recDir.listFiles { f -> f.extension == "wav" }
            ?.sortedByDescending { it.lastModified() }
            ?.forEachIndexed { idx, file ->
                val dur = ((file.length() - 44).coerceAtLeast(0L) / (SAAudioEngine.SAMPLE_RATE * 4f))
                recordings.add(
                    RecordedTake(
                        id = file.nameWithoutExtension,
                        name = "Saved Take ${idx + 1} (${"%.1f".format(dur)}s)",
                        date = dateFmt.format(Date(file.lastModified())),
                        durationSec = dur,
                        wavFilePath = file.absolutePath,
                        midiEvents = emptyList()
                    )
                )
            }
    }

    override fun onCleared() {
        super.onCleared()
        sequencer.stop()
        micTuner.stop()
        stopPlayback()
        audio.stopEngine()
    }
}
