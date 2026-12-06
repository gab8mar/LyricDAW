package com.lyricdaw.core.audio

internal object NativeAudioBridge {
    init {
        System.loadLibrary("lyricdaw_audio")
    }

    @JvmStatic
    external fun nativeOpenStreams(): Boolean

    @JvmStatic
    external fun nativeCloseStreams()

    @JvmStatic
    external fun nativeLoadTrack(wavPath: String, offsetMs: Long): Int

    @JvmStatic
    external fun nativeUnloadTrack(handle: Int)

    @JvmStatic
    external fun nativeClearTracks()

    @JvmStatic
    external fun nativeSetTrackVolumeDb(handle: Int, volumeDb: Float)

    @JvmStatic
    external fun nativeSetTrackPan(handle: Int, pan: Float)

    @JvmStatic
    external fun nativeSetTrackMute(handle: Int, muted: Boolean)

    @JvmStatic
    external fun nativeSetTrackSolo(handle: Int, solo: Boolean)

    @JvmStatic
    external fun nativeSetTrackOffsetMs(handle: Int, offsetMs: Long)

    @JvmStatic
    external fun nativeSetTrackNoiseReducer(handle: Int, enabled: Boolean, thresholdDb: Float)

    @JvmStatic
    external fun nativeSetTrackEq(handle: Int, lowDb: Float, midDb: Float, highDb: Float)

    @JvmStatic
    external fun nativeSetTrackCompressor(
        handle: Int,
        enabled: Boolean,
        thresholdDb: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        makeupDb: Float
    )

    @JvmStatic
    external fun nativeSetTrackReverb(
        handle: Int,
        enabled: Boolean,
        roomSize: Float,
        damping: Float,
        wet: Float
    )

    @JvmStatic
    external fun nativePlay()

    @JvmStatic
    external fun nativePause()

    @JvmStatic
    external fun nativeStop()

    @JvmStatic
    external fun nativeSeekToMs(positionMs: Long)

    @JvmStatic
    external fun nativeIsPlaying(): Boolean

    @JvmStatic
    external fun nativeGetCurrentPositionMs(): Long

    @JvmStatic
    external fun nativeGetPeakLevels(outArray: FloatArray): Int

    @JvmStatic
    external fun nativeStartRecording(outputPath: String): Boolean

    @JvmStatic
    external fun nativeStopRecording(): Long

    @JvmStatic
    external fun nativeIsRecording(): Boolean

    @JvmStatic
    external fun nativeSetLatencyCompensationMs(latencyMs: Int)

    @JvmStatic
    external fun nativeSetBluetoothLiveMode(enabled: Boolean)

    @JvmStatic
    external fun nativeGetSampleRate(): Int

    @JvmStatic
    external fun nativeGetTrackWaveform(handle: Int, buckets: Int): FloatArray

    @JvmStatic
    external fun nativeAnalyzeAudioFile(wavPath: String): FloatArray
}
