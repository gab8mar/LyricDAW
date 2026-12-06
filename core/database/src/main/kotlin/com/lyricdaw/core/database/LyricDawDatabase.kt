package com.lyricdaw.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.lyricdaw.core.database.dao.LyricBlockDao
import com.lyricdaw.core.database.dao.ProjectDao
import com.lyricdaw.core.database.dao.TrackDao
import com.lyricdaw.core.database.dao.UserProfileDao
import com.lyricdaw.core.database.dao.VirtualStudioDao
import com.lyricdaw.core.database.entity.Converters
import com.lyricdaw.core.database.entity.LyricBlockEntity
import com.lyricdaw.core.database.entity.ProjectEntity
import com.lyricdaw.core.database.entity.StudioMemberEntity
import com.lyricdaw.core.database.entity.TrackEntity
import com.lyricdaw.core.database.entity.UserProfileEntity
import com.lyricdaw.core.database.entity.VirtualStudioEntity

@Database(
    entities = [
        UserProfileEntity::class,
        VirtualStudioEntity::class,
        StudioMemberEntity::class,
        ProjectEntity::class,
        TrackEntity::class,
        LyricBlockEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class LyricDawDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun virtualStudioDao(): VirtualStudioDao
    abstract fun projectDao(): ProjectDao
    abstract fun trackDao(): TrackDao
    abstract fun lyricBlockDao(): LyricBlockDao
}
