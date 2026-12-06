package com.lyricdaw.core.database.mapper

import com.lyricdaw.core.database.entity.LyricBlockEntity
import com.lyricdaw.core.database.entity.ProjectEntity
import com.lyricdaw.core.database.entity.ProjectWithContentRelation
import com.lyricdaw.core.database.entity.StudioMemberEntity
import com.lyricdaw.core.database.entity.TrackEntity
import com.lyricdaw.core.database.entity.UserProfileEntity
import com.lyricdaw.core.database.entity.VirtualStudioEntity
import com.lyricdaw.core.database.entity.VirtualStudioWithMembersRelation
import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.model.FxConfig
import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.LyricTag
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.ProjectWithContent
import com.lyricdaw.core.database.model.StudioMember
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.Track
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.model.VirtualStudio
import com.lyricdaw.core.database.model.VirtualStudioWithMembers
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

fun UserProfileEntity.toDomain(): UserProfile {
    val parsedRoles = rolesCsv.split(',')
        .mapNotNull { CreatorRole.fromString(it) }
        .toSet()
        .ifEmpty { setOf(CreatorRole.SONGWRITER) }
    return UserProfile(
        username = username,
        googleEmail = googleEmail,
        avatarPath = avatarPath,
        isSignedIn = isSignedIn,
        roles = parsedRoles,
        createdAt = createdAt
    )
}

fun UserProfile.toEntity(): UserProfileEntity = UserProfileEntity(
    id = 1,
    username = username,
    googleEmail = googleEmail,
    avatarPath = avatarPath,
    isSignedIn = isSignedIn,
    rolesCsv = roles.joinToString(",") { it.name },
    createdAt = createdAt
)

fun VirtualStudioEntity.toDomain(): VirtualStudio = VirtualStudio(
    id = id,
    name = name,
    ownerUsername = ownerUsername,
    isPublic = isPublic,
    createdAt = createdAt
)

fun VirtualStudio.toEntity(): VirtualStudioEntity = VirtualStudioEntity(
    id = id,
    name = name,
    ownerUsername = ownerUsername,
    isPublic = isPublic,
    createdAt = createdAt
)

fun StudioMemberEntity.toDomain(): StudioMember = StudioMember(
    id = id,
    studioId = studioId,
    username = username,
    role = CreatorRole.fromString(role) ?: CreatorRole.SONGWRITER,
    canEdit = canEdit,
    addedAt = addedAt
)

fun StudioMember.toEntity(): StudioMemberEntity = StudioMemberEntity(
    id = id,
    studioId = studioId,
    username = username,
    role = role.name,
    canEdit = canEdit,
    addedAt = addedAt
)

fun VirtualStudioWithMembersRelation.toDomain(): VirtualStudioWithMembers =
    VirtualStudioWithMembers(
        studio = studio.toDomain(),
        members = members.map { it.toDomain() }.sortedBy { it.addedAt }
    )

fun ProjectEntity.toDomain(): Project = Project(
    id = id,
    title = title,
    bpm = bpm.coerceIn(Project.BPM_RANGE),
    timeSignature = TimeSignature.from(timeSignatureNumerator, timeSignatureDenominator),
    musicalKey = musicalKey,
    studioId = studioId,
    sampleRate = sampleRate,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Project.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    title = title,
    bpm = bpm,
    timeSignatureNumerator = timeSignature.numerator,
    timeSignatureDenominator = timeSignature.denominator,
    musicalKey = musicalKey,
    studioId = studioId,
    sampleRate = sampleRate,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun TrackEntity.toDomain(json: Json): Track {
    val parsedFx = runCatching {
        if (fxConfigJson.isBlank()) FxConfig() else json.decodeFromString<FxConfig>(fxConfigJson)
    }.getOrDefault(FxConfig())

    return Track(
        id = id,
        projectId = projectId,
        name = name,
        filePath = filePath,
        startOffsetMs = startOffsetMs,
        volumeDb = volumeDb.coerceIn(Track.VOLUME_DB_RANGE),
        pan = pan.coerceIn(Track.PAN_RANGE),
        isMuted = isMuted,
        isSolo = isSolo,
        fx = parsedFx,
        orderIndex = orderIndex
    )
}

fun Track.toEntity(json: Json): TrackEntity = TrackEntity(
    id = id,
    projectId = projectId,
    name = name,
    filePath = filePath,
    startOffsetMs = startOffsetMs,
    volumeDb = volumeDb,
    pan = pan,
    isMuted = isMuted,
    isSolo = isSolo,
    fxConfigJson = json.encodeToString(fx),
    orderIndex = orderIndex
)

fun LyricBlockEntity.toDomain(): LyricBlock = LyricBlock(
    id = id,
    projectId = projectId,
    trackId = trackId,
    text = text,
    startMs = startMs.coerceAtLeast(0L),
    durationMs = durationMs.coerceAtLeast(1L),
    sectionTag = LyricTag.fromString(sectionTag)
)

fun LyricBlock.toEntity(): LyricBlockEntity = LyricBlockEntity(
    id = id,
    projectId = projectId,
    trackId = trackId,
    text = text,
    startMs = startMs,
    durationMs = durationMs,
    sectionTag = sectionTag?.name
)

fun ProjectWithContentRelation.toDomain(json: Json): ProjectWithContent = ProjectWithContent(
    project = project.toDomain(),
    tracks = tracks.map { it.toDomain(json) }.sortedBy { it.orderIndex },
    lyrics = lyrics.map { it.toDomain() }.sortedBy { it.startMs }
)
