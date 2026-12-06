package com.lyricdaw.audio

import com.lyricdaw.core.audio.TrackFxParams
import com.lyricdaw.core.database.model.FxConfig

fun FxConfig.toTrackFxParams(): TrackFxParams = TrackFxParams(
    noiseReducerEnabled = noiseReducer.enabled,
    noiseReducerThresholdDb = noiseReducer.thresholdDb,
    eqLowDb = eq.lowGainDb,
    eqMidDb = eq.midGainDb,
    eqHighDb = eq.highGainDb,
    compressorEnabled = compressor.enabled,
    compressorThresholdDb = compressor.thresholdDb,
    compressorRatio = compressor.ratio,
    compressorAttackMs = compressor.attackMs,
    compressorReleaseMs = compressor.releaseMs,
    compressorMakeupDb = compressor.makeupDb,
    reverbEnabled = reverb.enabled,
    reverbRoomSize = reverb.roomSize,
    reverbDamping = reverb.damping,
    reverbWet = reverb.wet
)
