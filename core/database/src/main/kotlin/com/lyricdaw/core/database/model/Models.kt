package com.lyricdaw.core.database.model

import kotlinx.serialization.Serializable

data class TimeSignature(
    val numerator: Int,
    val denominator: Int
) {
    val displayText: String
        get() = "$numerator/$denominator"

    companion object {
        val FOUR_FOUR = TimeSignature(4, 4)
        val THREE_FOUR = TimeSignature(3, 4)
        val SIX_EIGHT = TimeSignature(6, 8)
        val SUPPORTED = listOf(FOUR_FOUR, THREE_FOUR, SIX_EIGHT)

        fun from(numerator: Int, denominator: Int): TimeSignature =
            TimeSignature(numerator, denominator)
    }
}

enum class LyricTag(val displayName: String) {
    INTRO("Intro"),
    VERSE("Verso"),
    PRE_CHORUS("Pre-Coro"),
    CHORUS("Coro"),
    BRIDGE("Puente"),
    OUTRO("Outro");

    companion object {
        fun fromString(raw: String?): LyricTag? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) ||
                    it.displayName.equals(raw, ignoreCase = true)
            }
        }
    }
}

@Serializable
data class EqConfig(
    val lowGainDb: Float = 0f,
    val midGainDb: Float = 0f,
    val highGainDb: Float = 0f
)

@Serializable
data class CompressorConfig(
    val enabled: Boolean = false,
    val thresholdDb: Float = -18f,
    val ratio: Float = 3f,
    val attackMs: Float = 10f,
    val releaseMs: Float = 120f,
    val makeupDb: Float = 0f
)

@Serializable
data class ReverbConfig(
    val enabled: Boolean = false,
    val roomSize: Float = 0.5f,
    val damping: Float = 0.5f,
    val wet: Float = 0.25f
)

@Serializable
data class NoiseReducerConfig(
    val enabled: Boolean = true,
    val thresholdDb: Float = -38f
)

@Serializable
data class FxConfig(
    val noiseReducer: NoiseReducerConfig = NoiseReducerConfig(),
    val eq: EqConfig = EqConfig(),
    val compressor: CompressorConfig = CompressorConfig(),
    val reverb: ReverbConfig = ReverbConfig()
)

enum class CreatorRole(val displayName: String) {
    SINGER("Cantante"),
    SONGWRITER("Compositor"),
    PRODUCER("Productor");

    companion object {
        fun fromString(raw: String?): CreatorRole? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull {
                it.name.equals(raw.trim(), ignoreCase = true) ||
                    it.displayName.equals(raw.trim(), ignoreCase = true)
            }
        }
    }
}

data class UserProfile(
    val username: String,
    val googleEmail: String? = null,
    val avatarPath: String? = null,
    val isSignedIn: Boolean = true,
    val roles: Set<CreatorRole>,
    val createdAt: Long
) {
    init {
        require(username.isNotBlank()) { "Username cannot be blank" }
        require(roles.isNotEmpty()) { "At least one role is required" }
    }
}

data class VirtualStudio(
    val id: String,
    val name: String,
    val ownerUsername: String,
    val isPublic: Boolean = true,
    val createdAt: Long
)

data class StudioMember(
    val id: String,
    val studioId: String,
    val username: String,
    val role: CreatorRole,
    val canEdit: Boolean = true,
    val addedAt: Long
)

data class VirtualStudioWithMembers(
    val studio: VirtualStudio,
    val members: List<StudioMember>
)

data class Project(
    val id: String,
    val title: String,
    val bpm: Int = DEFAULT_BPM,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val musicalKey: String? = null,
    val studioId: String? = null,
    val sampleRate: Int = DEFAULT_SAMPLE_RATE,
    val createdAt: Long,
    val updatedAt: Long
) {
    init {
        require(bpm in BPM_RANGE) { "BPM must be in $BPM_RANGE, got $bpm" }
        require(sampleRate > 0) { "Sample rate must be positive, got $sampleRate" }
        require(timeSignature.numerator > 0 && timeSignature.denominator > 0) {
            "Invalid time signature: ${timeSignature.displayText}"
        }
    }

    companion object {
        val BPM_RANGE = 40..240
        const val DEFAULT_BPM = 120
        const val DEFAULT_SAMPLE_RATE = 48000
    }
}

data class Track(
    val id: String,
    val projectId: String,
    val name: String,
    /** Relative path inside filesDir/projects/{projectId}/, e.g. "audio/<uuid>.wav". */
    val filePath: String,
    val startOffsetMs: Long = 0L,
    val volumeDb: Float = 0f,
    val pan: Float = 0f,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val fx: FxConfig = FxConfig(),
    val orderIndex: Int = 0
) {
    init {
        require(volumeDb in VOLUME_DB_RANGE) {
            "volumeDb must be in $VOLUME_DB_RANGE, got $volumeDb"
        }
        require(pan in PAN_RANGE) {
            "pan must be in $PAN_RANGE, got $pan"
        }
    }

    companion object {
        val VOLUME_DB_RANGE = -60f..6f
        val PAN_RANGE = -1f..1f
    }
}

data class LyricBlock(
    val id: String,
    val projectId: String,
    val trackId: String? = null,
    val text: String,
    val startMs: Long,
    val durationMs: Long,
    val sectionTag: LyricTag? = null
) {
    init {
        require(startMs >= 0L) { "startMs must be >= 0, got $startMs" }
        require(durationMs > 0L) { "durationMs must be > 0, got $durationMs" }
    }

    val endMs: Long
        get() = startMs + durationMs
}

data class ProjectWithContent(
    val project: Project,
    val tracks: List<Track>,
    val lyrics: List<LyricBlock>
)
