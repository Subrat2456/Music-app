package com.example

import com.example.audio.SAAudioEngine
import com.example.model.NoteLabelMode
import com.example.model.SAInstrumentRegistry
import com.example.model.SAMusicAssistant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun instrumentCatalogHasFull112PlusInstruments() {
        val registry = SAInstrumentRegistry()
        assertTrue("Expected >= 112 instruments, got ${registry.getAll().size}", registry.getAll().size >= 112)
        assertEquals("Grand Piano", registry.getById("grand_piano").name)
        assertEquals("Harmonium (Indian)", registry.getById("harmonium").name)
    }

    @Test
    fun midiFrequencyAndLabelsAreAccurate() {
        val engine = SAAudioEngine()
        assertEquals(440.0, engine.midiToFreq(69), 0.01)
        assertEquals("C4", SAMusicAssistant.getNoteLabel(60, NoteLabelMode.WESTERN))
        assertEquals("Sa", SAMusicAssistant.getNoteLabel(60, NoteLabelMode.SARGAM))
        assertEquals("ସା", SAMusicAssistant.getNoteLabel(60, NoteLabelMode.ODIA))
    }
}
