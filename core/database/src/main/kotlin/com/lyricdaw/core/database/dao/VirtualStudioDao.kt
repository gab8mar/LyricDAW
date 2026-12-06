package com.lyricdaw.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.lyricdaw.core.database.entity.StudioMemberEntity
import com.lyricdaw.core.database.entity.VirtualStudioEntity
import com.lyricdaw.core.database.entity.VirtualStudioWithMembersRelation
import kotlinx.coroutines.flow.Flow

@Dao
interface VirtualStudioDao {
    @Transaction
    @Query("SELECT * FROM virtual_studios ORDER BY createdAt ASC")
    fun observeAllWithMembers(): Flow<List<VirtualStudioWithMembersRelation>>

    @Upsert
    suspend fun upsertStudio(studio: VirtualStudioEntity)

    @Query("DELETE FROM virtual_studios WHERE id = :studioId")
    suspend fun deleteStudioById(studioId: String)

    @Query("UPDATE virtual_studios SET isPublic = :isPublic WHERE id = :studioId")
    suspend fun setStudioVisibility(studioId: String, isPublic: Boolean)

    @Upsert
    suspend fun upsertMember(member: StudioMemberEntity)

    @Query("DELETE FROM studio_members WHERE id = :memberId")
    suspend fun deleteMemberById(memberId: String)
}
