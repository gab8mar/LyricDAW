package com.lyricdaw.core.audio.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicalKeyFormatterTest {

    @Test
    fun `formats pitch class and mode accurately`() {
        assertEquals("C Major", MusicalKeyFormatter.format(0, isMinor = false))
        assertEquals("A Minor", MusicalKeyFormatter.format(9, isMinor = true))
        assertEquals("F# Minor", MusicalKeyFormatter.format(6, isMinor = true))
        assertEquals("Bb Major", MusicalKeyFormatter.format(10, isMinor = false))
        assertEquals("C Major", MusicalKeyFormatter.format(12, isMinor = false))
    }

    @Test
    fun `parses native analysis array and clamps ranges`() {
        val parsed = MusicalKeyFormatter.fromNativeArray(
            floatArrayOf(128f, 9f, 1f, 185000f, 0.87f)
        )
        assertEquals(
            AudioAnalysisResult(
                bpm = 128,
                musicalKey = "A Minor",
                durationMs = 185_000L,
                confidence = 0.87f
            ),
            parsed
        )
        assertNull(MusicalKeyFormatter.fromNativeArray(floatArrayOf(120f)))
    }
}
