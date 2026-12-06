package com.lyricdaw.core.database.backup

import com.lyricdaw.core.database.model.FxConfig
import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.LyricTag
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.ProjectWithContent
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.Track
import kotlinx.serialization.Serializable

@Serializable
data class ProjectBackup(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val project: ProjectBackupDto,
    val tracks: List<TrackBackupDto> = emptyList(),
    val lyrics: List<LyricBlockBackupDto> = emptyList()
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
        const val MANIFEST_ENTRY_NAME = "project.json"
    }
}

@Serializable
data class ProjectBackupDto(
    val id: String,
    val title: String,
    val bpm: Int = Project.DEFAULT_BPM,
    val timeSignatureNumerator: Int = 4,
    val timeSignatureDenominator: Int = 4,
    val musicalKey: String? = null,
    val sampleRate: Int = Project.DEFAULT_SAMPLE_RATE,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class TrackBackupDto(
    val id: String,
    val name: String,
    val filePath: String,
    val startOffsetMs: Long = 0L,
    val volumeDb: Float = 0f,
    val pan: Float = 0f,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val fxConfig: FxConfig = FxConfig(),
    val orderIndex: Int = 0
)

@Serializable
data class LyricBlockBackupDto(
    val id: String,
    val trackId: String? = null,
    val text: String,
    val startMs: Long,
    val durationMs: Long,
    val sectionTag: String? = null
)

fun ProjectWithContent.toBackupDto(): ProjectBackup = ProjectBackup(
    formatVersion = ProjectBackup.CURRENT_FORMAT_VERSION,
    project = ProjectBackupDto(
        id = project.id,
        title = project.title,
        bpm = project.bpm,
        timeSignatureNumerator = project.timeSignature.numerator,
        timeSignatureDenominator = project.timeSignature.denominator,
        musicalKey = project.musicalKey,
        sampleRate = project.sampleRate,
        createdAt = project.createdAt,
        updatedAt = project.updatedAt
    ),
    tracks = tracks.map { track ->
        TrackBackupDto(
            id = track.id,
            name = track.name,
            filePath = track.filePath,
            startOffsetMs = track.startOffsetMs,
            volumeDb = track.volumeDb,
            pan = track.pan,
            isMuted = track.isMuted,
            isSolo = track.isSolo,
            fxConfig = track.fx,
            orderIndex = track.orderIndex
        )
    },
    lyrics = lyrics.map { block ->
        LyricBlockBackupDto(
            id = block.id,
            trackId = block.trackId,
            text = block.text,
            startMs = block.startMs,
            durationMs = block.durationMs,
            sectionTag = block.sectionTag?.name
        )
    }
)

fun ProjectBackupDto.toDomain(newId: String, now: Long): Project = Project(
    id = newId,
    title = title.trim().ifEmpty { "Proyecto importado" },
    bpm = bpm.coerceIn(Project.BPM_RANGE),
    timeSignature = TimeSignature.from(
        numerator = timeSignatureNumerator.coerceAtLeast(1),
        denominator = timeSignatureDenominator.coerceAtLeast(1)
    ),
    musicalKey = musicalKey,
    sampleRate = if (sampleRate > 0) sampleRate else Project.DEFAULT_SAMPLE_RATE,
    createdAt = now,
    updatedAt = now
)

fun TrackBackupDto.toDomain(
    newTrackId: String,
    newProjectId: String,
    resolvedRelativePath: String
): Track = Track(
    id = newTrackId,
    projectId = newProjectId,
    name = name,
    filePath = resolvedRelativePath,
    startOffsetMs = startOffsetMs,
    volumeDb = volumeDb.coerceIn(Track.VOLUME_DB_RANGE),
    pan = pan.coerceIn(Track.PAN_RANGE),
    isMuted = isMuted,
    isSolo = isSolo,
    fx = fxConfig,
    orderIndex = orderIndex
)

fun LyricBlockBackupDto.toDomain(
    newBlockId: String,
    newProjectId: String,
    remappedTrackId: String?
): LyricBlock = LyricBlock(
    id = newBlockId,
    projectId = newProjectId,
    trackId = remappedTrackId,
    text = text,
    startMs = startMs.coerceAtLeast(0L),
    durationMs = durationMs.coerceAtLeast(1L),
    sectionTag = LyricTag.fromString(sectionTag)
)
