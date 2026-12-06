package com.lyricdaw.core.audio.timing

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicalTimeConverterTest {

    @Test
    fun `msPerBeat and msPerBar match standard tempos`() {
        assertEquals(500.0, MusicalTimeConverter.msPerBeat(120), 1e-6)
        assertEquals(2000.0, MusicalTimeConverter.msPerBar(120, 4), 1e-6)
        assertEquals(3000.0, MusicalTimeConverter.msPerBar(120, 6), 1e-6)
        assertEquals(1000.0, MusicalTimeConverter.msPerBeat(60), 1e-6)
    }

    @Test
    fun `beats and samples conversions round-trip accurately`() {
        assertEquals(1500L, MusicalTimeConverter.beatsToMs(3.0, 120))
        assertEquals(3.0, MusicalTimeConverter.msToBeats(1500L, 120), 1e-6)

        val samples = MusicalTimeConverter.msToSamples(1250L, 48_000)
        assertEquals(60_000L, samples)
        assertEquals(1250L, MusicalTimeConverter.samplesToMs(samples, 48_000))
    }

    @Test
    fun `barBeatAt computes 1-based bar beat and tick`() {
        assertEquals(BarBeat(1, 1, 0), MusicalTimeConverter.barBeatAt(0L, 120, 4))
        assertEquals(BarBeat(1, 2, 0), MusicalTimeConverter.barBeatAt(500L, 120, 4))
        assertEquals(BarBeat(2, 1, 0), MusicalTimeConverter.barBeatAt(2000L, 120, 4))
        assertEquals(BarBeat(1, 1, 480), MusicalTimeConverter.barBeatAt(250L, 120, 4))
    }

    @Test
    fun `snapToGrid snaps to nearest beat or eighth note`() {
        // 120 bpm: beat = 500ms, eighth = 250ms
        assertEquals(500L, MusicalTimeConverter.snapToGrid(420L, 120, subdivisionPerBeat = 1))
        assertEquals(0L, MusicalTimeConverter.snapToGrid(200L, 120, subdivisionPerBeat = 1))
        assertEquals(750L, MusicalTimeConverter.snapToGrid(710L, 120, subdivisionPerBeat = 2))
    }

    @Test
    fun `gridLinesMs emits expected markers across range`() {
        val lines = MusicalTimeConverter.gridLinesMs(
            rangeStartMs = 0L,
            rangeEndMs = 2000L,
            bpm = 120,
            numerator = 4,
            subdivisionPerBeat = 1
        )
        assertEquals(listOf(0L, 500L, 1000L, 1500L, 2000L), lines)
    }
}
