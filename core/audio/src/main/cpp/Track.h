#pragma once

#include "WavIO.h"
#include "dsp/Biquad.h"
#include "dsp/Compressor.h"
#include "dsp/Freeverb.h"
#include "dsp/NoiseReducer.h"
#include "dsp/SmoothedValue.h"

#include <atomic>
#include <cstdint>
#include <vector>

namespace lyricdaw {

class Track {
public:
    Track(WavData wavData, int64_t offsetFrames, int32_t engineSampleRate);

    void setVolumeDb(float volumeDb) noexcept;
    void setPan(float pan) noexcept;
    void setMuted(bool muted) noexcept;
    void setSolo(bool solo) noexcept;
    void setOffsetFrames(int64_t offsetFrames) noexcept;

    void setNoiseReducer(bool enabled, float thresholdDb) noexcept;
    void setEq(float lowDb, float midDb, float highDb) noexcept;
    void setCompressor(
        bool enabled,
        float thresholdDb,
        float ratio,
        float attackMs,
        float releaseMs,
        float makeupDb
    ) noexcept;
    void setReverb(bool enabled, float roomSize, float damping, float wet) noexcept;

    bool isMuted() const noexcept { return mMuted.load(std::memory_order_relaxed); }
    bool isSolo() const noexcept { return mSolo.load(std::memory_order_relaxed); }

    /**
     * Real-time audio thread rendering: zero allocations, zero locks.
     */
    void renderAdd(
        int64_t startFrame,
        int32_t numFrames,
        float* scratchL,
        float* scratchR,
        float* mixL,
        float* mixR
    ) noexcept;

    float exchangePeak() noexcept {
        return mPeak.exchange(0.0f, std::memory_order_relaxed);
    }

    /**
     * Computes normalized peak envelope (0..1) across `buckets` slices.
     * Called off the audio thread.
     */
    std::vector<float> computeWaveform(int32_t buckets) const;

private:
    void updatePeak(float peak) noexcept;

    WavData mWav;
    int32_t mSampleRate;

    std::atomic<float> mVolumeDb{0.0f};
    std::atomic<float> mPan{0.0f};
    std::atomic<bool> mMuted{false};
    std::atomic<bool> mSolo{false};
    std::atomic<int64_t> mOffsetFrames{0};
    std::atomic<float> mPeak{0.0f};

    dsp::NoiseReducer mNoiseReducer;
    dsp::ThreeBandEq mEq;
    dsp::Compressor mCompressor;
    dsp::Freeverb mReverb;
    dsp::SmoothedValue mGainSmoother;
    dsp::SmoothedValue mPanSmoother;
};

} // namespace lyricdaw
