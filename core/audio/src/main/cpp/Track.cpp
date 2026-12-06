#include "Track.h"

#include <algorithm>
#include <cmath>
#include <cstring>

namespace lyricdaw {

namespace {
constexpr float kInt16Scale = 1.0f / 32768.0f;
constexpr float kHalfPi = 1.57079632679489661923f;

inline float dbToLinear(float db) noexcept {
    if (db <= -60.0f) return 0.0f;
    return std::pow(10.0f, db / 20.0f);
}
} // namespace

Track::Track(WavData wavData, int64_t offsetFrames, int32_t engineSampleRate)
    : mWav(std::move(wavData)),
      mSampleRate(std::max(8000, engineSampleRate)),
      mOffsetFrames(offsetFrames),
      mReverb(static_cast<float>(std::max(8000, engineSampleRate))) {
    const float fs = static_cast<float>(mSampleRate);
    mNoiseReducer.prepare(fs);
    mEq.prepare(fs);
    mCompressor.prepare(fs);
    mGainSmoother.prepare(fs, 10.0f);
    mGainSmoother.reset(1.0f);
    mPanSmoother.prepare(fs, 10.0f);
    mPanSmoother.reset(0.0f);
}

void Track::setVolumeDb(float volumeDb) noexcept {
    mVolumeDb.store(std::clamp(volumeDb, -60.0f, 6.0f), std::memory_order_relaxed);
}

void Track::setPan(float pan) noexcept {
    mPan.store(std::clamp(pan, -1.0f, 1.0f), std::memory_order_relaxed);
}

void Track::setMuted(bool muted) noexcept {
    mMuted.store(muted, std::memory_order_relaxed);
}

void Track::setSolo(bool solo) noexcept {
    mSolo.store(solo, std::memory_order_relaxed);
}

void Track::setOffsetFrames(int64_t offsetFrames) noexcept {
    mOffsetFrames.store(offsetFrames, std::memory_order_relaxed);
}

void Track::setNoiseReducer(bool enabled, float thresholdDb) noexcept {
    mNoiseReducer.setParams(enabled, thresholdDb);
}

void Track::setEq(float lowDb, float midDb, float highDb) noexcept {
    mEq.setGainsDb(lowDb, midDb, highDb);
}

void Track::setCompressor(
    bool enabled,
    float thresholdDb,
    float ratio,
    float attackMs,
    float releaseMs,
    float makeupDb
) noexcept {
    mCompressor.setParams(enabled, thresholdDb, ratio, attackMs, releaseMs, makeupDb);
}

void Track::setReverb(bool enabled, float roomSize, float damping, float wet) noexcept {
    mReverb.setParams(enabled, roomSize, damping, wet);
}

void Track::updatePeak(float peak) noexcept {
    float prev = mPeak.load(std::memory_order_relaxed);
    while (peak > prev && !mPeak.compare_exchange_weak(prev, peak, std::memory_order_relaxed)) {
    }
}

void Track::renderAdd(
    int64_t startFrame,
    int32_t numFrames,
    float* scratchL,
    float* scratchR,
    float* mixL,
    float* mixR
) noexcept {
    if (numFrames <= 0 || mWav.numFrames <= 0) {
        return;
    }

    const int64_t offset = mOffsetFrames.load(std::memory_order_relaxed);
    const int64_t relStart = startFrame - offset;
    const int64_t relEnd = relStart + numFrames;

    // Outside track audio bounds
    if (relEnd <= 0 || relStart >= mWav.numFrames) {
        return;
    }

    std::memset(scratchL, 0, static_cast<size_t>(numFrames) * sizeof(float));
    std::memset(scratchR, 0, static_cast<size_t>(numFrames) * sizeof(float));

    const int32_t beginIdx = static_cast<int32_t>(std::max<int64_t>(0, -relStart));
    const int32_t endIdx = static_cast<int32_t>(std::min<int64_t>(numFrames, mWav.numFrames - relStart));

    const int16_t* data = mWav.samples.data();
    const int32_t channels = mWav.channels;

    if (channels == 1) {
        for (int32_t i = beginIdx; i < endIdx; ++i) {
            const float sample = static_cast<float>(data[relStart + i]) * kInt16Scale;
            scratchL[i] = sample;
            scratchR[i] = sample;
        }
    } else {
        for (int32_t i = beginIdx; i < endIdx; ++i) {
            const int64_t base = (relStart + i) * 2;
            scratchL[i] = static_cast<float>(data[base]) * kInt16Scale;
            scratchR[i] = static_cast<float>(data[base + 1]) * kInt16Scale;
        }
    }

    // Per-track real-time DSP chain: Noise Reducer -> 3-band EQ -> Compressor -> Freeverb
    mNoiseReducer.process(scratchL, scratchR, numFrames);
    mEq.process(scratchL, scratchR, numFrames);
    mCompressor.process(scratchL, scratchR, numFrames);
    mReverb.process(scratchL, scratchR, numFrames);

    mGainSmoother.setTarget(dbToLinear(mVolumeDb.load(std::memory_order_relaxed)));
    mPanSmoother.setTarget(mPan.load(std::memory_order_relaxed));

    float blockPeak = 0.0f;
    for (int32_t i = 0; i < numFrames; ++i) {
        const float gain = mGainSmoother.getNext();
        const float pan = mPanSmoother.getNext(); // -1..1
        const float angle = (pan + 1.0f) * 0.5f * kHalfPi;
        const float panL = std::cos(angle);
        const float panR = std::sin(angle);

        const float outL = scratchL[i] * gain * panL;
        const float outR = scratchR[i] * gain * panR;

        mixL[i] += outL;
        mixR[i] += outR;

        blockPeak = std::max(blockPeak, std::max(std::abs(outL), std::abs(outR)));
    }

    if (blockPeak > 0.0f) {
        updatePeak(blockPeak);
    }
}

std::vector<float> Track::computeWaveform(int32_t buckets) const {
    if (buckets <= 0) return {};
    std::vector<float> peaks(static_cast<size_t>(buckets), 0.0f);
    if (mWav.numFrames <= 0 || mWav.samples.empty()) {
        return peaks;
    }

    const int32_t channels = mWav.channels;
    const int64_t totalFrames = mWav.numFrames;
    for (int32_t b = 0; b < buckets; ++b) {
        const int64_t start = (b * totalFrames) / buckets;
        const int64_t end = std::max(start + 1, ((b + 1) * totalFrames) / buckets);
        const int64_t clampedEnd = std::min(end, totalFrames);

        float maxVal = 0.0f;
        for (int64_t f = start; f < clampedEnd; ++f) {
            if (channels == 1) {
                const float v = std::abs(static_cast<float>(mWav.samples[static_cast<size_t>(f)]) * kInt16Scale);
                if (v > maxVal) maxVal = v;
            } else {
                const size_t base = static_cast<size_t>(f) * 2;
                const float vL = std::abs(static_cast<float>(mWav.samples[base]) * kInt16Scale);
                const float vR = std::abs(static_cast<float>(mWav.samples[base + 1]) * kInt16Scale);
                const float v = std::max(vL, vR);
                if (v > maxVal) maxVal = v;
            }
        }
        peaks[static_cast<size_t>(b)] = std::clamp(maxVal, 0.0f, 1.0f);
    }
    return peaks;
}

} // namespace lyricdaw
