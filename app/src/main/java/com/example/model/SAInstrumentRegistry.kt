package com.example.model

class SAInstrumentRegistry {
    private val instruments = mutableListOf<InstrumentDef>()
    val favorites = mutableSetOf<String>()
    val recent = mutableListOf<String>()

    init {
        buildCatalog()
    }

    private fun add(
        id: String,
        name: String,
        category: String,
        engine: InstrumentEngine,
        params: InstrumentParams,
        badge: String = "Synth"
    ) {
        instruments.add(InstrumentDef(id, name, category, engine, params, badge))
    }

    fun addCustom(def: InstrumentDef) {
        instruments.removeAll { it.id == def.id }
        instruments.add(def)
    }

    fun getAll(): List<InstrumentDef> = instruments

    fun getById(id: String): InstrumentDef = instruments.firstOrNull { it.id == id } ?: instruments.first()

    fun getCategories(): List<String> = listOf("All") + instruments.map { it.category }.distinct()

    fun toggleFavorite(id: String) {
        if (!favorites.remove(id)) favorites.add(id)
    }

    fun markRecent(id: String) {
        recent.remove(id)
        recent.add(0, id)
        if (recent.size > 14) recent.removeAt(recent.lastIndex)
    }

    private fun buildCatalog() {
        // 1. Piano & Keyboard (18)
        add("grand_piano", "Grand Piano", "Piano & Keyboard", InstrumentEngine.PIANO, InstrumentParams(wave = "triangle", subWave = "sine", attack = 0.008f, decay = 1.4f, sustain = 0.18f, release = 0.55f, cutoff = 6200f))
        add("concert_grand", "Concert Grand Piano", "Piano & Keyboard", InstrumentEngine.PIANO, InstrumentParams(wave = "triangle", subWave = "sine", attack = 0.006f, decay = 1.8f, sustain = 0.22f, release = 0.75f, cutoff = 7600f))
        add("baby_grand", "Baby Grand Piano", "Piano & Keyboard", InstrumentEngine.PIANO, InstrumentParams(wave = "triangle", subWave = "sine", attack = 0.01f, decay = 1.2f, sustain = 0.15f, release = 0.45f, cutoff = 5200f))
        add("upright_piano", "Upright Piano", "Piano & Keyboard", InstrumentEngine.PIANO, InstrumentParams(wave = "triangle", subWave = "square", attack = 0.012f, decay = 1.0f, sustain = 0.14f, release = 0.4f, cutoff = 4400f, detuneCents = 3f))
        add("classical_piano", "Classical Piano", "Piano & Keyboard", InstrumentEngine.PIANO, InstrumentParams(wave = "sine", subWave = "triangle", attack = 0.01f, decay = 1.5f, sustain = 0.2f, release = 0.6f, cutoff = 5800f))
        add("digital_piano", "Digital Piano", "Piano & Keyboard", InstrumentEngine.FM, InstrumentParams(fmRatio = 2f, fmModIndex = 1.8f, attack = 0.005f, decay = 1.1f, sustain = 0.25f, release = 0.45f, cutoff = 8000f))
        add("electric_piano", "Electric Piano", "Piano & Keyboard", InstrumentEngine.FM, InstrumentParams(fmRatio = 1f, fmModIndex = 2.2f, attack = 0.008f, decay = 1.3f, sustain = 0.3f, release = 0.5f, cutoff = 4800f))
        add("rhodes_piano", "Rhodes-style Piano", "Piano & Keyboard", InstrumentEngine.FM, InstrumentParams(fmRatio = 14f, fmModIndex = 1.1f, attack = 0.01f, decay = 1.6f, sustain = 0.35f, release = 0.6f, cutoff = 3600f, vibratoHz = 4.5f))
        add("wurlitzer_piano", "Wurlitzer-style Piano", "Piano & Keyboard", InstrumentEngine.FM, InstrumentParams(fmRatio = 3f, fmModIndex = 2.6f, attack = 0.008f, decay = 0.9f, sustain = 0.28f, release = 0.35f, cutoff = 4200f))
        add("honky_tonk", "Honky Tonk Piano", "Piano & Keyboard", InstrumentEngine.PIANO, InstrumentParams(wave = "sawtooth", subWave = "triangle", attack = 0.008f, decay = 1.1f, sustain = 0.15f, release = 0.4f, cutoff = 4600f, detuneCents = 14f))
        add("harpsichord", "Harpsichord", "Piano & Keyboard", InstrumentEngine.PLUCK, InstrumentParams(wave = "sawtooth", attack = 0.003f, decay = 0.65f, sustain = 0.05f, release = 0.2f, cutoff = 9500f))
        add("celesta", "Celesta", "Piano & Keyboard", InstrumentEngine.FM, InstrumentParams(fmRatio = 4f, fmModIndex = 1.4f, attack = 0.004f, decay = 0.95f, sustain = 0.08f, release = 0.5f, cutoff = 10000f))
        add("church_organ", "Church Organ", "Piano & Keyboard", InstrumentEngine.ORGAN, InstrumentParams(drawbars = floatArrayOf(1f, 0.8f, 1f, 0.7f, 0.6f, 0.5f, 0.4f, 0.3f), attack = 0.06f, decay = 0.2f, sustain = 0.95f, release = 0.45f, cutoff = 6500f))
        add("electric_organ", "Electric Organ", "Piano & Keyboard", InstrumentEngine.ORGAN, InstrumentParams(drawbars = floatArrayOf(1f, 1f, 0.9f, 0.2f, 0.6f, 0.1f, 0.4f, 0.3f), attack = 0.015f, decay = 0.1f, sustain = 0.92f, release = 0.15f, cutoff = 7200f))
        add("accordion", "Accordion", "Piano & Keyboard", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.04f, decay = 0.15f, sustain = 0.88f, release = 0.22f, cutoff = 4200f, detuneCents = 7f))
        add("harmonium_kb", "Harmonium (Keyboard)", "Piano & Keyboard", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.045f, decay = 0.2f, sustain = 0.9f, release = 0.28f, cutoff = 3400f, detuneCents = 5f))
        add("melodica", "Melodica", "Piano & Keyboard", InstrumentEngine.REED, InstrumentParams(wave = "square", subWave = "sawtooth", attack = 0.03f, decay = 0.15f, sustain = 0.85f, release = 0.18f, cutoff = 3900f))
        add("clavinet", "Clavinet", "Piano & Keyboard", InstrumentEngine.PLUCK, InstrumentParams(wave = "pulse", attack = 0.003f, decay = 0.45f, sustain = 0.12f, release = 0.14f, cutoff = 6800f))

        // 2. Indian Instruments (29)
        add("harmonium", "Harmonium (Indian)", "Indian", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.05f, decay = 0.2f, sustain = 0.92f, release = 0.3f, cutoff = 3200f, detuneCents = 6f))
        add("tabla", "Tabla", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "tabla", baseFreq = 145f, pitchDrop = 1.45f, decay = 0.42f))
        add("dholak", "Dholak", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "dholak", baseFreq = 115f, pitchDrop = 1.6f, decay = 0.48f))
        add("dhol", "Dhol", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "dhol", baseFreq = 85f, pitchDrop = 1.8f, decay = 0.55f))
        add("mardala", "Mardala (Odissi)", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "mardala", baseFreq = 128f, pitchDrop = 1.5f, decay = 0.52f))
        add("mridangam", "Mridangam", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "mridangam", baseFreq = 132f, pitchDrop = 1.4f, decay = 0.46f))
        add("pakhawaj", "Pakhawaj", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "pakhawaj", baseFreq = 105f, pitchDrop = 1.55f, decay = 0.58f))
        add("sitar", "Sitar", "Indian", InstrumentEngine.SITAR, InstrumentParams(wave = "sawtooth", attack = 0.012f, decay = 1.9f, sustain = 0.22f, release = 0.7f, cutoff = 5800f, jawari = true))
        add("veena", "Saraswati Veena", "Indian", InstrumentEngine.SITAR, InstrumentParams(wave = "sawtooth", attack = 0.018f, decay = 2.2f, sustain = 0.28f, release = 0.8f, cutoff = 4500f, jawari = true))
        add("rudra_veena", "Rudra Veena", "Indian", InstrumentEngine.SITAR, InstrumentParams(wave = "sawtooth", attack = 0.025f, decay = 2.6f, sustain = 0.32f, release = 0.95f, cutoff = 3400f, jawari = true))
        add("sarod", "Sarod", "Indian", InstrumentEngine.PLUCK, InstrumentParams(wave = "triangle", subWave = "sawtooth", attack = 0.008f, decay = 1.4f, sustain = 0.15f, release = 0.45f, cutoff = 4200f))
        add("sarangi", "Sarangi", "Indian", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", attack = 0.11f, decay = 0.3f, sustain = 0.88f, release = 0.4f, cutoff = 3600f, vibratoHz = 5.5f))
        add("santoor", "Santoor", "Indian", InstrumentEngine.PLUCK, InstrumentParams(wave = "triangle", subWave = "sine", attack = 0.003f, decay = 1.75f, sustain = 0.1f, release = 0.65f, cutoff = 8400f, detuneCents = 4f))
        add("tanpura", "Tanpura", "Indian", InstrumentEngine.SITAR, InstrumentParams(wave = "sawtooth", attack = 0.08f, decay = 3.4f, sustain = 0.55f, release = 1.2f, cutoff = 3800f, jawari = true))
        add("bansuri", "Bansuri", "Indian", InstrumentEngine.WIND, InstrumentParams(wave = "sine", breath = 0.14f, attack = 0.07f, decay = 0.2f, sustain = 0.9f, release = 0.32f, cutoff = 3100f, vibratoHz = 4.8f))
        add("shehnai", "Shehnai", "Indian", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.04f, decay = 0.2f, sustain = 0.92f, release = 0.25f, cutoff = 4600f, vibratoHz = 5.2f))
        add("esraj", "Esraj", "Indian", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", attack = 0.09f, decay = 0.25f, sustain = 0.85f, release = 0.38f, cutoff = 3900f))
        add("dilruba", "Dilruba", "Indian", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", attack = 0.095f, decay = 0.28f, sustain = 0.86f, release = 0.4f, cutoff = 3750f))
        add("ektara", "Ektara", "Indian", InstrumentEngine.PLUCK, InstrumentParams(wave = "sawtooth", attack = 0.01f, decay = 1.1f, sustain = 0.12f, release = 0.35f, cutoff = 3500f))
        add("dotara", "Dotara", "Indian", InstrumentEngine.PLUCK, InstrumentParams(wave = "triangle", attack = 0.008f, decay = 0.95f, sustain = 0.1f, release = 0.3f, cutoff = 4600f))
        add("manjira", "Manjira", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "cymbal", baseFreq = 2800f, decay = 0.65f))
        add("kanjira", "Kanjira", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "tambourine", baseFreq = 210f, decay = 0.32f))
        add("ghatam", "Ghatam", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "ghatam", baseFreq = 195f, pitchDrop = 1.25f, decay = 0.35f))
        add("nadaswaram", "Nadaswaram", "Indian", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", attack = 0.035f, decay = 0.2f, sustain = 0.94f, release = 0.25f, cutoff = 5200f))
        add("khartal", "Khartal", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "woodblock", baseFreq = 1150f, decay = 0.14f))
        add("kartal", "Kartal", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "cymbal", baseFreq = 2200f, decay = 0.42f))
        add("khanjani", "Khanjani", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "tambourine", baseFreq = 240f, decay = 0.28f))
        add("nagara", "Nagara", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "timpani", baseFreq = 95f, pitchDrop = 1.35f, decay = 0.65f))
        add("duff", "Duff / Dafli", "Indian", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "dholak", baseFreq = 130f, pitchDrop = 1.4f, decay = 0.38f))

        // 3. String Instruments (15)
        add("violin", "Violin", "Strings", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", attack = 0.08f, decay = 0.2f, sustain = 0.9f, release = 0.32f, cutoff = 5200f, vibratoHz = 5.5f))
        add("viola", "Viola", "Strings", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", attack = 0.09f, decay = 0.22f, sustain = 0.9f, release = 0.35f, cutoff = 4100f, vibratoHz = 5.0f))
        add("cello", "Cello", "Strings", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", attack = 0.11f, decay = 0.25f, sustain = 0.92f, release = 0.42f, cutoff = 3200f, vibratoHz = 4.5f))
        add("double_bass", "Double Bass", "Strings", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", subWave = "sine", attack = 0.12f, decay = 0.3f, sustain = 0.9f, release = 0.45f, cutoff = 1800f))
        add("acoustic_guitar", "Acoustic Guitar", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "triangle", subWave = "sawtooth", attack = 0.006f, decay = 1.35f, sustain = 0.14f, release = 0.38f, cutoff = 5400f))
        add("classical_guitar", "Classical Guitar (Nylon)", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "sine", subWave = "triangle", attack = 0.009f, decay = 1.45f, sustain = 0.16f, release = 0.42f, cutoff = 3600f))
        add("electric_guitar", "Electric Guitar (Clean)", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "sawtooth", attack = 0.005f, decay = 1.6f, sustain = 0.35f, release = 0.4f, cutoff = 4800f))
        add("bass_guitar", "Bass Guitar", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "triangle", subWave = "sine", attack = 0.008f, decay = 1.1f, sustain = 0.28f, release = 0.3f, cutoff = 1900f))
        add("twelve_string", "Twelve-String Guitar", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "sawtooth", subWave = "triangle", attack = 0.006f, decay = 1.5f, sustain = 0.18f, release = 0.45f, cutoff = 6800f, detuneCents = 8f))
        add("ukulele", "Ukulele", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "triangle", attack = 0.005f, decay = 0.85f, sustain = 0.08f, release = 0.25f, cutoff = 5800f))
        add("mandolin", "Mandolin", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "sawtooth", attack = 0.004f, decay = 0.75f, sustain = 0.08f, release = 0.22f, cutoff = 7200f, detuneCents = 5f))
        add("banjo", "Banjo", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "square", attack = 0.003f, decay = 0.65f, sustain = 0.06f, release = 0.18f, cutoff = 7600f))
        add("harp", "Concert Harp", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "sine", subWave = "triangle", attack = 0.01f, decay = 2.1f, sustain = 0.12f, release = 0.75f, cutoff = 6200f))
        add("resonator_guitar", "Resonator Guitar", "Strings", InstrumentEngine.PLUCK, InstrumentParams(wave = "sawtooth", attack = 0.005f, decay = 1.25f, sustain = 0.15f, release = 0.35f, cutoff = 6100f))
        add("fiddle", "Folk Fiddle", "Strings", InstrumentEngine.BOWED, InstrumentParams(wave = "sawtooth", attack = 0.045f, decay = 0.18f, sustain = 0.88f, release = 0.24f, cutoff = 6000f))

        // 4. Wind Instruments (18)
        add("classical_flute", "Classical Flute", "Wind", InstrumentEngine.WIND, InstrumentParams(wave = "sine", breath = 0.12f, attack = 0.055f, decay = 0.15f, sustain = 0.9f, release = 0.28f, cutoff = 4200f, vibratoHz = 5.0f))
        add("bamboo_flute", "Bamboo Flute", "Wind", InstrumentEngine.WIND, InstrumentParams(wave = "sine", breath = 0.16f, attack = 0.065f, decay = 0.18f, sustain = 0.9f, release = 0.3f, cutoff = 3400f))
        add("piccolo", "Piccolo", "Wind", InstrumentEngine.WIND, InstrumentParams(wave = "sine", breath = 0.1f, attack = 0.04f, decay = 0.12f, sustain = 0.9f, release = 0.2f, cutoff = 7500f))
        add("clarinet", "Clarinet", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "square", attack = 0.045f, decay = 0.18f, sustain = 0.9f, release = 0.25f, cutoff = 3200f))
        add("bass_clarinet", "Bass Clarinet", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "square", subWave = "sine", attack = 0.06f, decay = 0.22f, sustain = 0.9f, release = 0.32f, cutoff = 2100f))
        add("alto_sax", "Alto Saxophone", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.04f, decay = 0.2f, sustain = 0.88f, release = 0.24f, cutoff = 4200f, vibratoHz = 4.8f))
        add("tenor_sax", "Tenor Saxophone", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.05f, decay = 0.22f, sustain = 0.88f, release = 0.28f, cutoff = 3400f, vibratoHz = 4.4f))
        add("soprano_sax", "Soprano Saxophone", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "sawtooth", attack = 0.035f, decay = 0.18f, sustain = 0.88f, release = 0.22f, cutoff = 5100f))
        add("trumpet", "Trumpet", "Wind", InstrumentEngine.BRASS, InstrumentParams(wave = "sawtooth", attack = 0.035f, decay = 0.2f, sustain = 0.86f, release = 0.2f, cutoff = 5600f))
        add("trombone", "Trombone", "Wind", InstrumentEngine.BRASS, InstrumentParams(wave = "sawtooth", attack = 0.055f, decay = 0.24f, sustain = 0.88f, release = 0.26f, cutoff = 3400f))
        add("french_horn", "French Horn", "Wind", InstrumentEngine.BRASS, InstrumentParams(wave = "sawtooth", subWave = "triangle", attack = 0.075f, decay = 0.28f, sustain = 0.88f, release = 0.34f, cutoff = 2800f))
        add("tuba", "Tuba", "Wind", InstrumentEngine.BRASS, InstrumentParams(wave = "sawtooth", subWave = "sine", attack = 0.085f, decay = 0.3f, sustain = 0.9f, release = 0.38f, cutoff = 1600f))
        add("oboe", "Oboe", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "pulse", attack = 0.04f, decay = 0.18f, sustain = 0.9f, release = 0.22f, cutoff = 4800f))
        add("bassoon", "Bassoon", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "pulse", subWave = "sawtooth", attack = 0.055f, decay = 0.22f, sustain = 0.88f, release = 0.28f, cutoff = 2500f))
        add("harmonica", "Harmonica", "Wind", InstrumentEngine.REED, InstrumentParams(wave = "square", subWave = "sawtooth", attack = 0.03f, decay = 0.15f, sustain = 0.88f, release = 0.18f, cutoff = 4500f, detuneCents = 5f))
        add("recorder", "Recorder", "Wind", InstrumentEngine.WIND, InstrumentParams(wave = "sine", breath = 0.08f, attack = 0.035f, decay = 0.12f, sustain = 0.88f, release = 0.18f, cutoff = 4600f))
        add("pan_flute", "Pan Flute", "Wind", InstrumentEngine.WIND, InstrumentParams(wave = "sine", breath = 0.22f, attack = 0.06f, decay = 0.2f, sustain = 0.85f, release = 0.32f, cutoff = 3600f))
        add("ocarina", "Ocarina", "Wind", InstrumentEngine.WIND, InstrumentParams(wave = "sine", breath = 0.05f, attack = 0.04f, decay = 0.12f, sustain = 0.9f, release = 0.22f, cutoff = 3200f))

        // 5. Percussion Instruments (21)
        val percDefs = listOf(
            Triple("acoustic_drums", "Acoustic Drum Kit", Triple("kit", 110f, 0.35f)),
            Triple("electronic_drums", "Electronic Drum Kit", Triple("ekit", 90f, 0.30f)),
            Triple("jazz_drums", "Jazz Drum Kit", Triple("kit", 125f, 0.38f)),
            Triple("rock_drums", "Rock Drum Kit", Triple("kit", 95f, 0.42f)),
            Triple("conga", "Conga", Triple("conga", 185f, 0.34f)),
            Triple("bongo", "Bongo", Triple("bongo", 260f, 0.24f)),
            Triple("cajon", "Cajon", Triple("dholak", 105f, 0.32f)),
            Triple("handpan", "Handpan", Triple("handpan", 220f, 1.6f)),
            Triple("xylophone", "Xylophone", Triple("mallet", 520f, 0.35f)),
            Triple("marimba", "Marimba", Triple("mallet", 260f, 0.55f)),
            Triple("vibraphone", "Vibraphone", Triple("mallet", 330f, 1.3f)),
            Triple("glockenspiel", "Glockenspiel", Triple("mallet", 880f, 0.9f)),
            Triple("triangle", "Triangle", Triple("cymbal", 3400f, 1.1f)),
            Triple("tambourine", "Tambourine", Triple("tambourine", 280f, 0.35f)),
            Triple("cymbals", "Orchestral Cymbals", Triple("cymbal", 1900f, 1.4f)),
            Triple("gong", "Tam-Tam Gong", Triple("gong", 140f, 2.8f)),
            Triple("timpani", "Timpani", Triple("timpani", 110f, 0.95f)),
            Triple("bells", "Tubular Bells", Triple("bell", 440f, 1.8f)),
            Triple("cowbell", "Cowbell", Triple("cowbell", 580f, 0.25f)),
            Triple("shaker", "Shaker", Triple("shaker", 4500f, 0.14f)),
            Triple("woodblock", "Woodblock", Triple("woodblock", 920f, 0.14f))
        )
        percDefs.forEach { (id, name, cfg) ->
            add(id, name, "Percussion", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = cfg.first, baseFreq = cfg.second, decay = cfg.third))
        }

        // 6. Electronic & Synthesizers (15)
        add("analog_synth", "Analog Synthesizer", "Electronic", InstrumentEngine.SYNTH, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.02f, decay = 0.35f, sustain = 0.7f, release = 0.4f, cutoff = 3800f, resonance = 4f, detuneCents = 8f))
        add("digital_synth", "Digital Synthesizer", "Electronic", InstrumentEngine.FM, InstrumentParams(fmRatio = 3f, fmModIndex = 3.2f, attack = 0.01f, decay = 0.4f, sustain = 0.65f, release = 0.45f, cutoff = 7500f))
        add("fm_synth", "FM Synthesizer", "Electronic", InstrumentEngine.FM, InstrumentParams(fmRatio = 7f, fmModIndex = 4.5f, attack = 0.008f, decay = 0.5f, sustain = 0.5f, release = 0.5f, cutoff = 8200f))
        add("wavetable_synth", "Wavetable Synthesizer", "Electronic", InstrumentEngine.SYNTH, InstrumentParams(wave = "pulse", subWave = "sawtooth", attack = 0.03f, decay = 0.4f, sustain = 0.75f, release = 0.5f, cutoff = 5200f, resonance = 5f))
        add("subtractive_synth", "Subtractive Synthesizer", "Electronic", InstrumentEngine.SYNTH, InstrumentParams(wave = "sawtooth", attack = 0.015f, decay = 0.3f, sustain = 0.6f, release = 0.35f, cutoff = 2600f, resonance = 6f))
        add("additive_synth", "Additive Synthesizer", "Electronic", InstrumentEngine.ORGAN, InstrumentParams(drawbars = floatArrayOf(1f, 0.7f, 0.5f, 0.8f, 0.3f, 0.6f, 0.2f, 0.4f), attack = 0.02f, decay = 0.3f, sustain = 0.75f, release = 0.4f, cutoff = 8000f))
        add("granular_synth", "Granular Texture Synth", "Electronic", InstrumentEngine.PAD, InstrumentParams(wave = "triangle", subWave = "sine", attack = 0.35f, decay = 0.8f, sustain = 0.85f, release = 1.2f, cutoff = 4400f, detuneCents = 16f))
        add("bass_synth", "Sub & Acid Bass Synth", "Electronic", InstrumentEngine.SYNTH, InstrumentParams(wave = "sawtooth", subWave = "sine", attack = 0.006f, decay = 0.28f, sustain = 0.45f, release = 0.2f, cutoff = 1400f, resonance = 7f))
        add("lead_synth", "Supersaw Lead Synth", "Electronic", InstrumentEngine.SYNTH, InstrumentParams(wave = "sawtooth", subWave = "sawtooth", attack = 0.012f, decay = 0.25f, sustain = 0.8f, release = 0.3f, cutoff = 6800f, detuneCents = 14f))
        add("pad_synth", "Warm Analog Pad", "Electronic", InstrumentEngine.PAD, InstrumentParams(wave = "sawtooth", subWave = "triangle", attack = 0.45f, decay = 0.6f, sustain = 0.88f, release = 1.3f, cutoff = 2600f, detuneCents = 11f))
        add("drum_machine", "808/909 Drum Machine", "Electronic", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "ekit", baseFreq = 65f, decay = 0.45f))
        add("beat_pad", "MPC Beat Pad", "Electronic", InstrumentEngine.PERCUSSION, InstrumentParams(drumType = "ekit", baseFreq = 80f, decay = 0.35f))
        add("launchpad", "Launchpad Trigger Synth", "Electronic", InstrumentEngine.SYNTH, InstrumentParams(wave = "square", attack = 0.005f, decay = 0.25f, sustain = 0.5f, release = 0.25f, cutoff = 5500f))
        add("arpeggiator", "Arpeggiator Pluck", "Electronic", InstrumentEngine.SYNTH, InstrumentParams(wave = "sawtooth", attack = 0.005f, decay = 0.22f, sustain = 0.2f, release = 0.2f, cutoff = 4800f, resonance = 4f))
        add("sampler_inst", "User Sample Instrument", "Electronic", InstrumentEngine.SAMPLER, InstrumentParams(attack = 0.01f, decay = 0.3f, sustain = 0.85f, release = 0.35f, cutoff = 16000f), badge = "Sampler")

        // 7. Ensemble, Choir & Ambient (8)
        add("choir", "Symphonic Choir", "Ensemble & Ambient", InstrumentEngine.PAD, InstrumentParams(wave = "sawtooth", subWave = "sine", attack = 0.28f, decay = 0.4f, sustain = 0.9f, release = 0.85f, cutoff = 2400f, detuneCents = 9f))
        add("vocal_textures", "Ethereal Vocal Textures", "Ensemble & Ambient", InstrumentEngine.PAD, InstrumentParams(wave = "triangle", subWave = "sine", attack = 0.4f, decay = 0.5f, sustain = 0.88f, release = 1.1f, cutoff = 2900f, detuneCents = 12f))
        add("orchestral_ensemble", "Full Orchestral Ensemble", "Ensemble & Ambient", InstrumentEngine.PAD, InstrumentParams(wave = "sawtooth", subWave = "square", attack = 0.18f, decay = 0.35f, sustain = 0.9f, release = 0.75f, cutoff = 4500f, detuneCents = 10f))
        add("cinematic_strings", "Cinematic String Section", "Ensemble & Ambient", InstrumentEngine.PAD, InstrumentParams(wave = "sawtooth", subWave = "triangle", attack = 0.22f, decay = 0.4f, sustain = 0.92f, release = 0.8f, cutoff = 4200f, detuneCents = 12f))
        add("ambient_pads", "Deep Space Ambient Pad", "Ensemble & Ambient", InstrumentEngine.PAD, InstrumentParams(wave = "sine", subWave = "triangle", attack = 0.65f, decay = 0.8f, sustain = 0.9f, release = 1.6f, cutoff = 2100f, detuneCents = 15f))
        add("nature_sounds", "Wind & Ocean Synth", "Ensemble & Ambient", InstrumentEngine.NOISE, InstrumentParams(attack = 0.5f, decay = 0.8f, sustain = 0.85f, release = 1.4f, cutoff = 1200f, resonance = 3f))
        add("meditation_sounds", "Tibetan Singing Bowl", "Ensemble & Ambient", InstrumentEngine.FM, InstrumentParams(fmRatio = 2.756f, fmModIndex = 1.5f, attack = 0.08f, decay = 3.2f, sustain = 0.25f, release = 1.8f, cutoff = 3600f))
        add("electronic_sfx", "Sci-Fi Sweep & FX", "Ensemble & Ambient", InstrumentEngine.FM, InstrumentParams(fmRatio = 5.5f, fmModIndex = 6.0f, attack = 0.05f, decay = 0.8f, sustain = 0.4f, release = 0.7f, cutoff = 7000f))
    }

    companion object {
        fun autoRouteScreenFor(instrumentId: String): StudioScreen? = when (instrumentId) {
            "harmonium" -> StudioScreen.HARMONIUM
            "violin", "viola", "cello", "sarangi", "esraj" -> StudioScreen.VIOLIN
            "acoustic_guitar", "classical_guitar", "electric_guitar", "sitar", "veena" -> StudioScreen.GUITAR
            "bansuri", "classical_flute", "bamboo_flute" -> StudioScreen.FLUTE
            "tabla", "mardala", "dholak", "mridangam" -> StudioScreen.TABLA
            else -> null
        }
    }
}
