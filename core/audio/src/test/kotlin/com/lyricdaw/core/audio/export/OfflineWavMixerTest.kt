package com.lyricdaw.core.audio.export

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OfflineWavMixerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `bounceToWav mixes tracks into stereo PCM16 WAV`() = runTest {
        val track1 = tempFolder.newFile("t1.wav")
        writeMonoWav(track1, sampleRate = 48_000, frames = 24_000, sampleVal = 8000)

        val outFile = File(tempFolder.root, "mix.wav")
        val result = OfflineWavMixer.bounceToWav(
            tracks = listOf(MixTrackInput(wavFile = track1, volumeDb = 0f, pan = 0f)),
            outputWavFile = outFile,
            targetSampleRate = 48_000
        )

        assertTrue(result.isSuccess)
        assertEquals(500L, result.getOrThrow())
        val parsed = OfflineWavMixer.readWavPcm16(outFile)
        assertNotNull(parsed)
        assertEquals(48_000, parsed!!.sampleRate)
        assertEquals(2, parsed.channels)
        assertEquals(24_000, parsed.numFrames)
    }

    private fun writeMonoWav(file: File, sampleRate: Int, frames: Int, sampleVal: Short) {
        val dataBytes = frames * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        val pcm = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) { pcm.putShort(sampleVal) }

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcm.array())
        }
    }
}
