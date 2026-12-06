package com.lyricdaw.core.database.repository

import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.model.VirtualStudioWithMembers
import kotlinx.coroutines.flow.Flow

interface UserStudioRepository {
    fun observeProfile(): Flow<UserProfile?>
    suspend fun getProfile(): UserProfile?
    suspend fun saveProfile(
        username: String,
        googleEmail: String? = null,
        roles: Set<CreatorRole>
    )
    suspend fun updateAvatar(avatarPath: String?)
    suspend fun signOut()

    fun observeStudios(): Flow<List<VirtualStudioWithMembers>>
    suspend fun createStudio(name: String, ownerUsername: String, isPublic: Boolean = true): String
    suspend fun setStudioVisibility(studioId: String, isPublic: Boolean)
    suspend fun deleteStudio(studioId: String)
    suspend fun addMember(
        studioId: String,
        username: String,
        role: CreatorRole,
        canEdit: Boolean = true
    )
    suspend fun removeMember(memberId: String)
}
