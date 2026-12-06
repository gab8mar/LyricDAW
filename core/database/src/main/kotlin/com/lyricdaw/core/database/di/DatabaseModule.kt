package com.lyricdaw.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lyricdaw.core.database.LyricDawDatabase
import com.lyricdaw.core.database.dao.LyricBlockDao
import com.lyricdaw.core.database.dao.ProjectDao
import com.lyricdaw.core.database.dao.TrackDao
import com.lyricdaw.core.database.repository.ProjectRepository
import com.lyricdaw.core.database.repository.ProjectRepositoryImpl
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

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN musicalKey TEXT DEFAULT NULL")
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
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()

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
