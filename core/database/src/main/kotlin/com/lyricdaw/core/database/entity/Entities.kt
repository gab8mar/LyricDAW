package com.lyricdaw.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "projects",
    indices = [
        Index(value = ["updatedAt"])
    ]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val bpm: Int = 120,
    val timeSignatureNumerator: Int = 4,
    val timeSignatureDenominator: Int = 4,
    val musicalKey: String? = null,
    val sampleRate: Int = 48000,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "tracks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"])
    ]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val filePath: String,
    val startOffsetMs: Long = 0L,
    val volumeDb: Float = 0f,
    val pan: Float = 0f,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val fxConfigJson: String,
    val orderIndex: Int = 0
)

@Entity(
    tableName = "lyric_blocks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["trackId"]),
        Index(value = ["projectId", "startMs"])
    ]
)
data class LyricBlockEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val trackId: String? = null,
    val text: String,
    val startMs: Long,
    val durationMs: Long,
    val sectionTag: String? = null
)

data class ProjectWithContentRelation(
    @Embedded val project: ProjectEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val tracks: List<TrackEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val lyrics: List<LyricBlockEntity>
)
