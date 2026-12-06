package com.lyricdaw.core.audio

import com.lyricdaw.core.audio.analysis.AudioAnalysisResult
import kotlinx.coroutines.flow.StateFlow
import java.io.File

@JvmInline
value class TrackHandle(val value: Int) {
    val isValid: Boolean
        get() = value >= 0

    companion object {
        val INVALID = TrackHandle(-1)
    }
}

data class TransportState(
    val isPlaying: Boolean = false,
    val isRecording: Boolean = false,
    val sampleRate: Int = 48000
)

data class PeakLevels(
    val masterLeft: Float = 0f,
    val masterRight: Float = 0f,
    val trackPeaks: FloatArray = FloatArray(MAX_TRACKS)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PeakLevels) return false
        return masterLeft == other.masterLeft &&
            masterRight == other.masterRight &&
            trackPeaks.contentEquals(other.trackPeaks)
    }

    override fun hashCode(): Int {
        var result = masterLeft.hashCode()
        result = 31 * result + masterRight.hashCode()
        result = 31 * result + trackPeaks.contentHashCode()
        return result
    }

    companion object {
        const val MAX_TRACKS = 16
        const val ARRAY_SIZE = 2 + MAX_TRACKS
    }
}

data class RecordingResult(
    val file: File,
    val startMs: Long
)

data class TrackFxParams(
    val noiseReducerEnabled: Boolean = true,
    val noiseReducerThresholdDb: Float = -38f,
    val eqLowDb: Float = 0f,
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val compressorEnabled: Boolean = false,
    val compressorThresholdDb: Float = -18f,
    val compressorRatio: Float = 3f,
    val compressorAttackMs: Float = 10f,
    val compressorReleaseMs: Float = 120f,
    val compressorMakeupDb: Float = 0f,
    val reverbEnabled: Boolean = false,
    val reverbRoomSize: Float = 0.5f,
    val reverbDamping: Float = 0.5f,
    val reverbWet: Float = 0.25f
)

interface AudioEngine {
    val transportState: StateFlow<TransportState>
    val lastForcedRecording: StateFlow<RecordingResult?>

    fun openStreams(): Boolean
    fun closeStreams()

    fun loadTrack(wavFile: File, offsetMs: Long = 0L): TrackHandle
    fun unloadTrack(handle: TrackHandle)
    fun clearTracks()

    fun setTrackVolumeDb(handle: TrackHandle, volumeDb: Float)
    fun setTrackPan(handle: TrackHandle, pan: Float)
    fun setTrackMute(handle: TrackHandle, muted: Boolean)
    fun setTrackSolo(handle: TrackHandle, solo: Boolean)
    fun setTrackOffsetMs(handle: TrackHandle, offsetMs: Long)
    fun applyFx(handle: TrackHandle, fx: TrackFxParams)

    fun play()
    fun pause()
    fun stop()
    fun seekToMs(positionMs: Long)

    fun currentPositionMs(): Long
    fun readPeakLevels(): PeakLevels
    fun computeWaveform(handle: TrackHandle, buckets: Int): FloatArray
    fun analyzeWavFile(wavFile: File): AudioAnalysisResult?

    fun startRecording(outputFile: File): Boolean
    fun stopRecording(): RecordingResult?
    fun setLatencyCompensationMs(latencyMs: Int)
    fun setBluetoothLiveMode(enabled: Boolean)
    fun clearForcedRecording()

    fun onHostStart()
    fun onHostPause()
    fun onHostStop()
}
