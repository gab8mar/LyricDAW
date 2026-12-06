package com.lyricdaw.core.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.lyricdaw.core.audio.analysis.AudioAnalysisResult
import com.lyricdaw.core.audio.analysis.MusicalKeyFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OboeAudioEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioEngine {

    private val _transportState = MutableStateFlow(TransportState())
    override val transportState: StateFlow<TransportState> = _transportState.asStateFlow()

    private val _lastForcedRecording = MutableStateFlow<RecordingResult?>(null)
    override val lastForcedRecording: StateFlow<RecordingResult?> = _lastForcedRecording.asStateFlow()

    private val peakScratch = FloatArray(PeakLevels.ARRAY_SIZE)
    private val trackPeakCache = FloatArray(PeakLevels.MAX_TRACKS)

    @Volatile
    private var activeRecordingFile: File? = null

    override fun openStreams(): Boolean {
        val opened = NativeAudioBridge.nativeOpenStreams()
        val sr = NativeAudioBridge.nativeGetSampleRate()
        _transportState.update {
            it.copy(
                isPlaying = NativeAudioBridge.nativeIsPlaying(),
                isRecording = NativeAudioBridge.nativeIsRecording(),
                sampleRate = if (sr > 0) sr else it.sampleRate
            )
        }
        return opened
    }

    override fun closeStreams() {
        NativeAudioBridge.nativeCloseStreams()
        _transportState.update {
            it.copy(isPlaying = false, isRecording = false)
        }
    }

    override fun loadTrack(wavFile: File, offsetMs: Long): TrackHandle {
        if (!wavFile.exists() || !wavFile.isFile) return TrackHandle.INVALID
        val raw = NativeAudioBridge.nativeLoadTrack(wavFile.absolutePath, offsetMs)
        return TrackHandle(raw)
    }

    override fun unloadTrack(handle: TrackHandle) {
        if (handle.isValid) {
            NativeAudioBridge.nativeUnloadTrack(handle.value)
        }
    }

    override fun clearTracks() {
        NativeAudioBridge.nativeClearTracks()
    }

    override fun setTrackVolumeDb(handle: TrackHandle, volumeDb: Float) {
        if (handle.isValid) {
            NativeAudioBridge.nativeSetTrackVolumeDb(handle.value, volumeDb)
        }
    }

    override fun setTrackPan(handle: TrackHandle, pan: Float) {
        if (handle.isValid) {
            NativeAudioBridge.nativeSetTrackPan(handle.value, pan)
        }
    }

    override fun setTrackMute(handle: TrackHandle, muted: Boolean) {
        if (handle.isValid) {
            NativeAudioBridge.nativeSetTrackMute(handle.value, muted)
        }
    }

    override fun setTrackSolo(handle: TrackHandle, solo: Boolean) {
        if (handle.isValid) {
            NativeAudioBridge.nativeSetTrackSolo(handle.value, solo)
        }
    }

    override fun setTrackOffsetMs(handle: TrackHandle, offsetMs: Long) {
        if (handle.isValid) {
            NativeAudioBridge.nativeSetTrackOffsetMs(handle.value, offsetMs)
        }
    }

    override fun applyFx(handle: TrackHandle, fx: TrackFxParams) {
        if (!handle.isValid) return
        NativeAudioBridge.nativeSetTrackNoiseReducer(
            handle = handle.value,
            enabled = fx.noiseReducerEnabled,
            thresholdDb = fx.noiseReducerThresholdDb
        )
        NativeAudioBridge.nativeSetTrackEq(
            handle = handle.value,
            lowDb = fx.eqLowDb,
            midDb = fx.eqMidDb,
            highDb = fx.eqHighDb
        )
        NativeAudioBridge.nativeSetTrackCompressor(
            handle = handle.value,
            enabled = fx.compressorEnabled,
            thresholdDb = fx.compressorThresholdDb,
            ratio = fx.compressorRatio,
            attackMs = fx.compressorAttackMs,
            releaseMs = fx.compressorReleaseMs,
            makeupDb = fx.compressorMakeupDb
        )
        NativeAudioBridge.nativeSetTrackReverb(
            handle = handle.value,
            enabled = fx.reverbEnabled,
            roomSize = fx.reverbRoomSize,
            damping = fx.reverbDamping,
            wet = fx.reverbWet
        )
    }

    override fun play() {
        NativeAudioBridge.nativePlay()
        _transportState.update { it.copy(isPlaying = true) }
    }

    override fun pause() {
        NativeAudioBridge.nativePause()
        _transportState.update { it.copy(isPlaying = false) }
    }

    override fun stop() {
        NativeAudioBridge.nativeStop()
        _transportState.update { it.copy(isPlaying = false) }
    }

    override fun seekToMs(positionMs: Long) {
        NativeAudioBridge.nativeSeekToMs(positionMs.coerceAtLeast(0L))
    }

    override fun currentPositionMs(): Long = NativeAudioBridge.nativeGetCurrentPositionMs()

    override fun readPeakLevels(): PeakLevels {
        val written = NativeAudioBridge.nativeGetPeakLevels(peakScratch)
        if (written <= 0) return PeakLevels()
        for (i in 0 until PeakLevels.MAX_TRACKS) {
            val idx = 2 + i
            trackPeakCache[i] = if (idx < written) peakScratch[idx] else 0f
        }
        return PeakLevels(
            masterLeft = peakScratch[0],
            masterRight = if (written > 1) peakScratch[1] else 0f,
            trackPeaks = trackPeakCache.copyOf()
        )
    }

    override fun computeWaveform(handle: TrackHandle, buckets: Int): FloatArray {
        if (!handle.isValid || buckets <= 0) return FloatArray(0)
        return NativeAudioBridge.nativeGetTrackWaveform(handle.value, buckets)
    }

    override fun analyzeWavFile(wavFile: File): AudioAnalysisResult? {
        if (!wavFile.exists() || !wavFile.isFile) return null
        val raw = NativeAudioBridge.nativeAnalyzeAudioFile(wavFile.absolutePath)
        return MusicalKeyFormatter.fromNativeArray(raw)
    }

    override fun startRecording(outputFile: File): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return false
        }

        outputFile.parentFile?.mkdirs()
        activeRecordingFile = outputFile
        val started = NativeAudioBridge.nativeStartRecording(outputFile.absolutePath)
        if (!started) {
            activeRecordingFile = null
            return false
        }
        _transportState.update {
            it.copy(
                isRecording = true,
                isPlaying = NativeAudioBridge.nativeIsPlaying()
            )
        }
        return true
    }

    override fun stopRecording(): RecordingResult? {
        val targetFile = activeRecordingFile
        val startMs = NativeAudioBridge.nativeStopRecording()
        activeRecordingFile = null
        _transportState.update { it.copy(isRecording = false) }

        if (targetFile == null || startMs < 0L) {
            return null
        }
        return RecordingResult(file = targetFile, startMs = startMs)
    }

    override fun setLatencyCompensationMs(latencyMs: Int) {
        NativeAudioBridge.nativeSetLatencyCompensationMs(latencyMs)
    }

    override fun setBluetoothLiveMode(enabled: Boolean) {
        NativeAudioBridge.nativeSetBluetoothLiveMode(enabled)
    }

    override fun clearForcedRecording() {
        _lastForcedRecording.value = null
    }

    override fun onHostStart() {
        openStreams()
    }

    override fun onHostPause() {
        if (NativeAudioBridge.nativeIsRecording()) {
            val forced = stopRecording()
            if (forced != null) {
                _lastForcedRecording.value = forced
            }
        }
        pause()
    }

    override fun onHostStop() {
        if (NativeAudioBridge.nativeIsRecording()) {
            val forced = stopRecording()
            if (forced != null) {
                _lastForcedRecording.value = forced
            }
        }
        closeStreams()
    }
}
