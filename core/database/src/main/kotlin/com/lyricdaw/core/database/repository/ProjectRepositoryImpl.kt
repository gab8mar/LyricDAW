package com.lyricdaw.core.database.repository

import androidx.room.withTransaction
import com.lyricdaw.core.database.LyricDawDatabase
import com.lyricdaw.core.database.dao.LyricBlockDao
import com.lyricdaw.core.database.dao.ProjectDao
import com.lyricdaw.core.database.dao.TrackDao
import com.lyricdaw.core.database.mapper.toDomain
import com.lyricdaw.core.database.mapper.toEntity
import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.ProjectWithContent
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.Track
import com.lyricdaw.core.database.storage.ProjectFileStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class ProjectRepositoryImpl @Inject constructor(
    private val database: LyricDawDatabase,
    private val projectDao: ProjectDao,
    private val trackDao: TrackDao,
    private val lyricBlockDao: LyricBlockDao,
    private val fileStorage: ProjectFileStorage,
    private val json: Json
) : ProjectRepository {

    override fun observeProjects(): Flow<List<Project>> =
        projectDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeProject(projectId: String): Flow<ProjectWithContent?> =
        projectDao.observeWithContent(projectId).map { relation -> relation?.toDomain(json) }

    override suspend fun getProject(projectId: String): ProjectWithContent? =
        projectDao.getWithContent(projectId)?.toDomain(json)

    override suspend fun createProject(
        title: String,
        bpm: Int,
        timeSignature: TimeSignature,
        sampleRate: Int,
        studioId: String?
    ): String {
        val sanitizedTitle = title.trim().ifEmpty { "Sin título" }
        val now = System.currentTimeMillis()
        val project = Project(
            id = UUID.randomUUID().toString(),
            title = sanitizedTitle,
            bpm = bpm,
            timeSignature = timeSignature,
            studioId = studioId,
            sampleRate = sampleRate,
            createdAt = now,
            updatedAt = now
        )
        withContext(Dispatchers.IO) {
            fileStorage.audioDir(project.id).mkdirs()
        }
        projectDao.upsert(project.toEntity())
        return project.id
    }

    override suspend fun updateProject(project: Project) {
        val updated = project.copy(
            title = project.title.trim().ifEmpty { "Sin título" },
            updatedAt = System.currentTimeMillis()
        )
        projectDao.upsert(updated.toEntity())
    }

    override suspend fun updateMusicalMetadata(projectId: String, bpm: Int, musicalKey: String?) {
        val clampedBpm = bpm.coerceIn(Project.BPM_RANGE)
        projectDao.updateMusicalMetadata(
            id = projectId,
            bpm = clampedBpm,
            musicalKey = musicalKey,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun renameProject(projectId: String, newTitle: String) {
        val sanitized = newTitle.trim()
        require(sanitized.isNotEmpty()) { "Project title cannot be blank" }
        projectDao.rename(projectId, sanitized, System.currentTimeMillis())
    }

    override suspend fun moveProjectToStudio(projectId: String, targetStudioId: String?) {
        projectDao.moveToStudio(projectId, targetStudioId, System.currentTimeMillis())
    }

    override suspend fun duplicateProject(
        projectId: String,
        targetStudioId: String?,
        useSourceStudio: Boolean
    ): String {
        val source = getProject(projectId)
            ?: throw IllegalArgumentException("Project not found: $projectId")
        val newProjectId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        val copiedProject = source.project.copy(
            id = newProjectId,
            title = "${source.project.title} (copia)",
            studioId = if (useSourceStudio) source.project.studioId else targetStudioId,
            createdAt = now,
            updatedAt = now
        )

        val trackIdMap = mutableMapOf<String, String>()
        val copiedTracks = mutableListOf<Track>()

        return try {
            withContext(Dispatchers.IO) {
                fileStorage.audioDir(newProjectId).mkdirs()
                for (track in source.tracks) {
                    val newTrackId = UUID.randomUUID().toString()
                    trackIdMap[track.id] = newTrackId

                    val srcFile = fileStorage.resolveRelative(projectId, track.filePath)
                    val newRelPath = if (srcFile.exists()) {
                        val destRel = fileStorage.newRecordingRelativePath()
                        val destFile = fileStorage.resolveRelative(newProjectId, destRel)
                        destFile.parentFile?.mkdirs()
                        srcFile.copyTo(destFile, overwrite = true)
                        destRel
                    } else {
                        track.filePath
                    }

                    copiedTracks += track.copy(
                        id = newTrackId,
                        projectId = newProjectId,
                        filePath = newRelPath
                    )
                }
            }

            val copiedLyrics = source.lyrics.map { block ->
                block.copy(
                    id = UUID.randomUUID().toString(),
                    projectId = newProjectId,
                    trackId = block.trackId?.let { oldTrackId -> trackIdMap[oldTrackId] }
                )
            }

            database.withTransaction {
                projectDao.upsert(copiedProject.toEntity())
                if (copiedTracks.isNotEmpty()) {
                    trackDao.upsertAll(copiedTracks.map { it.toEntity(json) })
                }
                if (copiedLyrics.isNotEmpty()) {
                    lyricBlockDao.upsertAll(copiedLyrics.map { it.toEntity() })
                }
            }

            newProjectId
        } catch (t: Throwable) {
            withContext(Dispatchers.IO) {
                fileStorage.deleteProject(newProjectId)
            }
            throw t
        }
    }

    override suspend fun deleteProject(projectId: String) {
        projectDao.deleteById(projectId)
        withContext(Dispatchers.IO) {
            fileStorage.deleteProject(projectId)
        }
    }

    override suspend fun upsertTrack(track: Track) {
        database.withTransaction {
            trackDao.upsert(track.toEntity(json))
            projectDao.touch(track.projectId, System.currentTimeMillis())
        }
    }

    override suspend fun deleteTrack(trackId: String) {
        val existing = trackDao.getById(trackId) ?: return
        database.withTransaction {
            trackDao.deleteById(trackId)
            projectDao.touch(existing.projectId, System.currentTimeMillis())
        }
        withContext(Dispatchers.IO) {
            fileStorage.deleteFile(existing.projectId, existing.filePath)
        }
    }

    override suspend fun upsertLyricBlock(block: LyricBlock) {
        database.withTransaction {
            lyricBlockDao.upsert(block.toEntity())
            projectDao.touch(block.projectId, System.currentTimeMillis())
        }
    }

    override suspend fun deleteLyricBlocks(blockIds: List<String>) {
        if (blockIds.isEmpty()) return
        val existing = lyricBlockDao.getByIds(blockIds)
        if (existing.isEmpty()) return
        val affectedProjects = existing.map { it.projectId }.distinct()
        val now = System.currentTimeMillis()
        database.withTransaction {
            lyricBlockDao.deleteByIds(blockIds)
            for (pid in affectedProjects) {
                projectDao.touch(pid, now)
            }
        }
    }

    override suspend fun replaceLyrics(projectId: String, blocks: List<LyricBlock>) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            lyricBlockDao.deleteByProject(projectId)
            if (blocks.isNotEmpty()) {
                lyricBlockDao.upsertAll(blocks.map { it.toEntity() })
            }
            projectDao.touch(projectId, now)
        }
    }

    override suspend fun splitLyricBlock(
        blockId: String,
        splitAtMs: Long
    ): Pair<LyricBlock, LyricBlock>? {
        val entity = lyricBlockDao.getById(blockId) ?: return null
        val block = entity.toDomain()
        if (splitAtMs <= block.startMs || splitAtMs >= block.endMs) return null

        val ratio = (splitAtMs - block.startMs).toDouble() / block.durationMs.toDouble()
        val (firstText, secondText) = splitTextAtNearestWhitespace(block.text, ratio)

        val first = block.copy(
            durationMs = splitAtMs - block.startMs,
            text = firstText
        )
        val second = block.copy(
            id = UUID.randomUUID().toString(),
            startMs = splitAtMs,
            durationMs = block.endMs - splitAtMs,
            text = secondText
        )

        database.withTransaction {
            lyricBlockDao.upsertAll(listOf(first.toEntity(), second.toEntity()))
            projectDao.touch(block.projectId, System.currentTimeMillis())
        }
        return first to second
    }

    override suspend fun mergeLyricBlocks(firstId: String, secondId: String): LyricBlock? {
        if (firstId == secondId) return null
        val firstEntity = lyricBlockDao.getById(firstId) ?: return null
        val secondEntity = lyricBlockDao.getById(secondId) ?: return null
        if (firstEntity.projectId != secondEntity.projectId) return null

        val firstDomain = firstEntity.toDomain()
        val secondDomain = secondEntity.toDomain()
        val (earlier, later) = if (firstDomain.startMs <= secondDomain.startMs) {
            firstDomain to secondDomain
        } else {
            secondDomain to firstDomain
        }

        val mergedEnd = maxOf(earlier.endMs, later.endMs)
        val mergedText = listOf(earlier.text.trim(), later.text.trim())
            .filter { it.isNotEmpty() }
            .joinToString(separator = "\n")

        val merged = earlier.copy(
            durationMs = (mergedEnd - earlier.startMs).coerceAtLeast(1L),
            text = mergedText,
            trackId = earlier.trackId ?: later.trackId,
            sectionTag = earlier.sectionTag ?: later.sectionTag
        )

        database.withTransaction {
            lyricBlockDao.upsert(merged.toEntity())
            lyricBlockDao.deleteById(later.id)
            projectDao.touch(merged.projectId, System.currentTimeMillis())
        }
        return merged
    }

    internal companion object {
        fun splitTextAtNearestWhitespace(text: String, ratio: Double): Pair<String, String> {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return "" to ""
            val targetIndex = (trimmed.length * ratio.coerceIn(0.0, 1.0)).toInt()
                .coerceIn(0, trimmed.length)

            val whitespaceIndices = trimmed.indices.filter { trimmed[it].isWhitespace() }
            if (whitespaceIndices.isEmpty()) {
                val cut = targetIndex.coerceIn(1, trimmed.length).let {
                    if (trimmed.length <= 1) trimmed.length else it
                }
                return trimmed.substring(0, cut).trim() to trimmed.substring(cut).trim()
            }

            val bestWs = whitespaceIndices.minBy { abs(it - targetIndex) }
            val left = trimmed.substring(0, bestWs).trim()
            val right = trimmed.substring(bestWs + 1).trim()
            return left to right
        }
    }
}
