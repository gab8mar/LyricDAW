package com.lyricdaw.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.lyricdaw.core.database.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfile(): UserProfileEntity?

    @Upsert
    suspend fun upsert(profile: UserProfileEntity)

    @Query("UPDATE user_profile SET isSignedIn = :signedIn WHERE id = 1")
    suspend fun setSignedIn(signedIn: Boolean)

    @Query("UPDATE user_profile SET avatarPath = :avatarPath WHERE id = 1")
    suspend fun updateAvatarPath(avatarPath: String?)
}
