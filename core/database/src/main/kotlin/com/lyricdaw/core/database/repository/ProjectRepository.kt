package com.lyricdaw.core.database.repository

import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.ProjectWithContent
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.Track
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun observeProjects(): Flow<List<Project>>

    fun observeProject(projectId: String): Flow<ProjectWithContent?>

    suspend fun getProject(projectId: String): ProjectWithContent?

    suspend fun createProject(
        title: String,
        bpm: Int = Project.DEFAULT_BPM,
        timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
        sampleRate: Int = Project.DEFAULT_SAMPLE_RATE,
        studioId: String? = null
    ): String

    suspend fun updateProject(project: Project)

    suspend fun updateMusicalMetadata(projectId: String, bpm: Int, musicalKey: String?)

    suspend fun renameProject(projectId: String, newTitle: String)

    suspend fun moveProjectToStudio(projectId: String, targetStudioId: String?)

    suspend fun duplicateProject(
        projectId: String,
        targetStudioId: String? = null,
        useSourceStudio: Boolean = true
    ): String

    suspend fun deleteProject(projectId: String)

    suspend fun upsertTrack(track: Track)

    suspend fun deleteTrack(trackId: String)

    suspend fun upsertLyricBlock(block: LyricBlock)

    suspend fun deleteLyricBlocks(blockIds: List<String>)

    suspend fun replaceLyrics(projectId: String, blocks: List<LyricBlock>)

    suspend fun splitLyricBlock(blockId: String, splitAtMs: Long): Pair<LyricBlock, LyricBlock>?

    suspend fun mergeLyricBlocks(firstId: String, secondId: String): LyricBlock?
}
