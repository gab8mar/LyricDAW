package com.lyricdaw.core.database.repository

import com.lyricdaw.core.database.dao.UserProfileDao
import com.lyricdaw.core.database.dao.VirtualStudioDao
import com.lyricdaw.core.database.mapper.toDomain
import com.lyricdaw.core.database.mapper.toEntity
import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.model.StudioMember
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.model.VirtualStudio
import com.lyricdaw.core.database.model.VirtualStudioWithMembers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserStudioRepositoryImpl @Inject constructor(
    private val userProfileDao: UserProfileDao,
    private val virtualStudioDao: VirtualStudioDao
) : UserStudioRepository {

    override fun observeProfile(): Flow<UserProfile?> =
        userProfileDao.observeProfile().map { it?.toDomain() }

    override suspend fun getProfile(): UserProfile? =
        userProfileDao.getProfile()?.toDomain()

    override suspend fun saveProfile(
        username: String,
        googleEmail: String?,
        roles: Set<CreatorRole>
    ) {
        val cleanName = username.trim()
        require(cleanName.isNotEmpty()) { "El nombre de usuario no puede estar vacío" }
        require(roles.isNotEmpty()) { "Selecciona al menos un rol" }
        val existing = userProfileDao.getProfile()
        val profile = UserProfile(
            username = cleanName,
            googleEmail = googleEmail?.trim()?.takeIf { it.isNotEmpty() },
            avatarPath = existing?.avatarPath,
            isSignedIn = true,
            roles = roles,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        userProfileDao.upsert(profile.toEntity())
    }

    override suspend fun updateAvatar(avatarPath: String?) {
        userProfileDao.updateAvatarPath(avatarPath)
    }

    override suspend fun signOut() {
        userProfileDao.setSignedIn(false)
    }

    override fun observeStudios(): Flow<List<VirtualStudioWithMembers>> =
        virtualStudioDao.observeAllWithMembers().map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun createStudio(
        name: String,
        ownerUsername: String,
        isPublic: Boolean
    ): String {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "El nombre del estudio no puede estar vacío" }
        val id = UUID.randomUUID().toString()
        val studio = VirtualStudio(
            id = id,
            name = cleanName,
            ownerUsername = ownerUsername.trim().ifEmpty { "Creador" },
            isPublic = isPublic,
            createdAt = System.currentTimeMillis()
        )
        virtualStudioDao.upsertStudio(studio.toEntity())
        return id
    }

    override suspend fun setStudioVisibility(studioId: String, isPublic: Boolean) {
        virtualStudioDao.setStudioVisibility(studioId, isPublic)
    }

    override suspend fun deleteStudio(studioId: String) {
        virtualStudioDao.deleteStudioById(studioId)
    }

    override suspend fun addMember(
        studioId: String,
        username: String,
        role: CreatorRole,
        canEdit: Boolean
    ) {
        val cleanUser = username.trim()
        require(cleanUser.isNotEmpty()) { "Ingresa el usuario del colaborador" }
        val member = StudioMember(
            id = UUID.randomUUID().toString(),
            studioId = studioId,
            username = cleanUser,
            role = role,
            canEdit = canEdit,
            addedAt = System.currentTimeMillis()
        )
        virtualStudioDao.upsertMember(member.toEntity())
    }

    override suspend fun removeMember(memberId: String) {
        virtualStudioDao.deleteMemberById(memberId)
    }
}
