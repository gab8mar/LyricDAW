package com.lyricdaw.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.lyricdaw.core.database.entity.LyricBlockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LyricBlockDao {
    @Query("SELECT * FROM lyric_blocks WHERE projectId = :projectId ORDER BY startMs ASC")
    fun observeByProject(projectId: String): Flow<List<LyricBlockEntity>>

    @Query("SELECT * FROM lyric_blocks WHERE id = :id")
    suspend fun getById(id: String): LyricBlockEntity?

    @Query("SELECT * FROM lyric_blocks WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<LyricBlockEntity>

    @Upsert
    suspend fun upsert(block: LyricBlockEntity)

    @Upsert
    suspend fun upsertAll(blocks: List<LyricBlockEntity>)

    @Query("DELETE FROM lyric_blocks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM lyric_blocks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM lyric_blocks WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: String)
}
