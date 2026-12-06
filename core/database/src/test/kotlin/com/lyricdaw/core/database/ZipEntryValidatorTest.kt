package com.lyricdaw.core.database.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZipEntryValidatorTest {

    @Test
    fun `accepts valid wav entry under audio directory`() {
        assertEquals("take_01.wav", ZipEntryValidator.safeAudioFileName("audio/take_01.wav"))
        assertEquals("VOCAL.WAV", ZipEntryValidator.safeAudioFileName("audio/VOCAL.WAV"))
    }

    @Test
    fun `rejects traversal, nested paths, absolute paths, and non-wav files`() {
        assertNull(ZipEntryValidator.safeAudioFileName("../evil.wav"))
        assertNull(ZipEntryValidator.safeAudioFileName("audio/../evil.wav"))
        assertNull(ZipEntryValidator.safeAudioFileName("/audio/take.wav"))
        assertNull(ZipEntryValidator.safeAudioFileName("audio/sub/take.wav"))
        assertNull(ZipEntryValidator.safeAudioFileName("audio\\take.wav"))
        assertNull(ZipEntryValidator.safeAudioFileName("audio/take.mp3"))
        assertNull(ZipEntryValidator.safeAudioFileName("audio/.hidden.wav"))
        assertNull(ZipEntryValidator.safeAudioFileName("take.wav"))
        assertNull(ZipEntryValidator.safeAudioFileName(""))
    }
}
