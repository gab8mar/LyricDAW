package com.lyricdaw.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lyricdaw.core.database.LyricDawDatabase
import com.lyricdaw.core.database.dao.LyricBlockDao
import com.lyricdaw.core.database.dao.ProjectDao
import com.lyricdaw.core.database.dao.TrackDao
import com.lyricdaw.core.database.dao.UserProfileDao
import com.lyricdaw.core.database.dao.VirtualStudioDao
import com.lyricdaw.core.database.repository.ProjectRepository
import com.lyricdaw.core.database.repository.ProjectRepositoryImpl
import com.lyricdaw.core.database.repository.UserStudioRepository
import com.lyricdaw.core.database.repository.UserStudioRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {

    @Binds
    @Singleton
    abstract fun bindProjectRepository(impl: ProjectRepositoryImpl): ProjectRepository

    @Binds
    @Singleton
    abstract fun bindUserStudioRepository(impl: UserStudioRepositoryImpl): UserStudioRepository

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN musicalKey TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_profile` (
                        `id` INTEGER NOT NULL,
                        `username` TEXT NOT NULL,
                        `googleEmail` TEXT,
                        `rolesCsv` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `virtual_studios` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `ownerUsername` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_members` (
                        `id` TEXT NOT NULL,
                        `studioId` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`studioId`) REFERENCES `virtual_studios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_studio_members_studioId` ON `studio_members` (`studioId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `projects_new` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `bpm` INTEGER NOT NULL,
                        `timeSignatureNumerator` INTEGER NOT NULL,
                        `timeSignatureDenominator` INTEGER NOT NULL,
                        `musicalKey` TEXT,
                        `studioId` TEXT,
                        `sampleRate` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`studioId`) REFERENCES `virtual_studios`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `projects_new` (
                        `id`, `title`, `bpm`, `timeSignatureNumerator`, `timeSignatureDenominator`,
                        `musicalKey`, `studioId`, `sampleRate`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`, `title`, `bpm`, `timeSignatureNumerator`, `timeSignatureDenominator`,
                        `musicalKey`, NULL, `sampleRate`, `createdAt`, `updatedAt`
                    FROM `projects`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `projects`")
                db.execSQL("ALTER TABLE `projects_new` RENAME TO `projects`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_updatedAt` ON `projects` (`updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_studioId` ON `projects` (`studioId`)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `avatarPath` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `isSignedIn` INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `virtual_studios` ADD COLUMN `isPublic` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `studio_members` ADD COLUMN `canEdit` INTEGER NOT NULL DEFAULT 1")
            }
        }

        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): LyricDawDatabase =
            Room.databaseBuilder(
                context,
                LyricDawDatabase::class.java,
                "lyricdaw.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .fallbackToDestructiveMigration()
                .build()

        @Provides
        fun provideUserProfileDao(database: LyricDawDatabase): UserProfileDao =
            database.userProfileDao()

        @Provides
        fun provideVirtualStudioDao(database: LyricDawDatabase): VirtualStudioDao =
            database.virtualStudioDao()

        @Provides
        fun provideProjectDao(database: LyricDawDatabase): ProjectDao = database.projectDao()

        @Provides
        fun provideTrackDao(database: LyricDawDatabase): TrackDao = database.trackDao()

        @Provides
        fun provideLyricBlockDao(database: LyricDawDatabase): LyricBlockDao = database.lyricBlockDao()

        @Provides
        @Singleton
        fun provideJson(): Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }
    }
}
