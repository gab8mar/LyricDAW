package com.lyricdaw.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val username: String,
    val googleEmail: String? = null,
    val avatarPath: String? = null,
    val isSignedIn: Boolean = true,
    val rolesCsv: String,
    val createdAt: Long
)

@Entity(tableName = "virtual_studios")
data class VirtualStudioEntity(
    @PrimaryKey val id: String,
    val name: String,
    val ownerUsername: String,
    val isPublic: Boolean = true,
    val createdAt: Long
)

@Entity(
    tableName = "studio_members",
    foreignKeys = [
        ForeignKey(
            entity = VirtualStudioEntity::class,
            parentColumns = ["id"],
            childColumns = ["studioId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studioId"])
    ]
)
data class StudioMemberEntity(
    @PrimaryKey val id: String,
    val studioId: String,
    val username: String,
    val role: String,
    val canEdit: Boolean = true,
    val addedAt: Long
)

data class VirtualStudioWithMembersRelation(
    @Embedded val studio: VirtualStudioEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "studioId"
    )
    val members: List<StudioMemberEntity>
)

@Entity(
    tableName = "projects",
    foreignKeys = [
        ForeignKey(
            entity = VirtualStudioEntity::class,
            parentColumns = ["id"],
            childColumns = ["studioId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["updatedAt"]),
        Index(value = ["studioId"])
    ]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val bpm: Int = 120,
    val timeSignatureNumerator: Int = 4,
    val timeSignatureDenominator: Int = 4,
    val musicalKey: String? = null,
    val studioId: String? = null,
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
