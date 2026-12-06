package com.lyricdaw.core.audio.sfx

import com.lyricdaw.core.audio.export.OfflineWavMixer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SoundEffectGeneratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `generates valid PCM16 WAV files for all presets`() = runTest {
        for (preset in SoundEffectPreset.entries) {
            val file = File(tempFolder.root, "${preset.id}.wav")
            val result = SoundEffectGenerator.generateWav(preset, file, sampleRate = 48_000)
            assertTrue("Preset ${preset.id} failed", result.isSuccess)
            val parsed = OfflineWavMixer.readWavPcm16(file)
            assertNotNull("Parsed null for ${preset.id}", parsed)
            assertEquals(48_000, parsed!!.sampleRate)
            assertEquals(1, parsed.channels)
            assertTrue(parsed.numFrames > 0)
        }
    }
}
