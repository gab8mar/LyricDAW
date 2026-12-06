package com.lyricdaw.core.database.backup

import com.lyricdaw.core.database.model.CompressorConfig
import com.lyricdaw.core.database.model.EqConfig
import com.lyricdaw.core.database.model.FxConfig
import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.LyricTag
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.ProjectWithContent
import com.lyricdaw.core.database.model.ReverbConfig
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.Track
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectBackupSerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    @Test
    fun `round trip serialization preserves project, tracks, fx, and lyrics`() {
        val original = ProjectWithContent(
            project = Project(
                id = "proj-1",
                title = "Balada Nocturna",
                bpm = 96,
                timeSignature = TimeSignature.SIX_EIGHT,
                musicalKey = "F# Minor",
                sampleRate = 48000,
                createdAt = 1000L,
                updatedAt = 2000L
            ),
            tracks = listOf(
                Track(
                    id = "trk-1",
                    projectId = "proj-1",
                    name = "Voz Principal",
                    filePath = "audio/vocal_1.wav",
                    startOffsetMs = 500L,
                    volumeDb = -2.5f,
                    pan = -0.2f,
                    isMuted = false,
                    isSolo = true,
                    fx = FxConfig(
                        eq = EqConfig(lowGainDb = -3f, midGainDb = 2f, highGainDb = 1.5f),
                        compressor = CompressorConfig(
                            enabled = true,
                            thresholdDb = -16f,
                            ratio = 4f,
                            attackMs = 8f,
                            releaseMs = 100f,
                            makeupDb = 3f
                        ),
                        reverb = ReverbConfig(
                            enabled = true,
                            roomSize = 0.65f,
                            damping = 0.4f,
                            wet = 0.3f
                        )
                    ),
                    orderIndex = 0
                )
            ),
            lyrics = listOf(
                LyricBlock(
                    id = "lyr-1",
                    projectId = "proj-1",
                    trackId = "trk-1",
                    text = "Caminando bajo la lluvia",
                    startMs = 1200L,
                    durationMs = 3400L,
                    sectionTag = LyricTag.VERSE
                ),
                LyricBlock(
                    id = "lyr-2",
                    projectId = "proj-1",
                    trackId = null,
                    text = "Coro final",
                    startMs = 5000L,
                    durationMs = 4000L,
                    sectionTag = LyricTag.CHORUS
                )
            )
        )

        val dto = original.toBackupDto()
        val encoded = json.encodeToString(dto)
        val decoded = json.decodeFromString<ProjectBackup>(encoded)

        assertEquals(ProjectBackup.CURRENT_FORMAT_VERSION, decoded.formatVersion)
        assertEquals("Balada Nocturna", decoded.project.title)
        assertEquals(96, decoded.project.bpm)
        assertEquals(6, decoded.project.timeSignatureNumerator)
        assertEquals(8, decoded.project.timeSignatureDenominator)
        assertEquals("F# Minor", decoded.project.musicalKey)
        assertEquals(1, decoded.tracks.size)
        assertEquals(decoded.tracks.first().fxConfig, original.tracks.first().fx)
        assertEquals(2, decoded.lyrics.size)

        val mappedDomainBlock = decoded.lyrics[1].toDomain(
            newBlockId = "new-lyr-2",
            newProjectId = "new-proj",
            remappedTrackId = null
        )
        assertNull(mappedDomainBlock.trackId)
        assertEquals(LyricTag.CHORUS, mappedDomainBlock.sectionTag)
    }
}
