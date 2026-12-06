package com.lyricdaw.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.lyricdaw.core.database.entity.ProjectEntity
import com.lyricdaw.core.database.entity.ProjectWithContentRelation
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeWithContent(id: String): Flow<ProjectWithContentRelation?>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getWithContent(id: String): ProjectWithContentRelation?

    @Upsert
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE projects SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touch(id: String, updatedAt: Long)

    @Query("UPDATE projects SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, title: String, updatedAt: Long)

    @Query("UPDATE projects SET bpm = :bpm, musicalKey = :musicalKey, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMusicalMetadata(id: String, bpm: Int, musicalKey: String?, updatedAt: Long)

    @Query("UPDATE projects SET studioId = :studioId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun moveToStudio(id: String, studioId: String?, updatedAt: Long)
}
