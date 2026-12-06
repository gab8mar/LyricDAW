#include "dsp/Freeverb.h"

#include <algorithm>
#include <cmath>

namespace lyricdaw::dsp {

namespace {
constexpr float kFixedGain = 0.015f;
constexpr float kScaleRoom = 0.28f;
constexpr float kOffsetRoom = 0.70f;
constexpr float kScaleDamp = 0.40f;
constexpr int kStereoSpread = 23;

constexpr std::array<int, 8> kCombTunings = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
constexpr std::array<int, 4> kAllpassTunings = {556, 441, 341, 225};
} // namespace

Freeverb::Freeverb(float sampleRate) {
    const double scale = std::max(8000.0, static_cast<double>(sampleRate)) / 44100.0;
    for (int i = 0; i < kNumCombs; ++i) {
        const size_t sizeL = static_cast<size_t>(std::llround(kCombTunings[i] * scale));
        const size_t sizeR = static_cast<size_t>(std::llround((kCombTunings[i] + kStereoSpread) * scale));
        mCombL[i].resize(sizeL);
        mCombR[i].resize(sizeR);
    }
    for (int i = 0; i < kNumAllpasses; ++i) {
        const size_t sizeL = static_cast<size_t>(std::llround(kAllpassTunings[i] * scale));
        const size_t sizeR = static_cast<size_t>(std::llround((kAllpassTunings[i] + kStereoSpread) * scale));
        mAllpassL[i].resize(sizeL);
        mAllpassR[i].resize(sizeR);
    }
    updateInternalParams();
}

void Freeverb::setParams(bool enabled, float roomSize, float damping, float wet) noexcept {
    mEnabled.store(enabled, std::memory_order_relaxed);
    mRoomSize.store(std::clamp(roomSize, 0.0f, 1.0f), std::memory_order_relaxed);
    mDamping.store(std::clamp(damping, 0.0f, 1.0f), std::memory_order_relaxed);
    mWet.store(std::clamp(wet, 0.0f, 1.0f), std::memory_order_relaxed);
    mDirty.store(true, std::memory_order_release);
}

void Freeverb::updateInternalParams() noexcept {
    mFeedback = (mRoomSize.load(std::memory_order_relaxed) * kScaleRoom) + kOffsetRoom;
    mDamp1 = mDamping.load(std::memory_order_relaxed) * kScaleDamp;
    mDamp2 = 1.0f - mDamp1;
}

void Freeverb::process(float* left, float* right, int32_t numFrames) noexcept {
    if (!mEnabled.load(std::memory_order_relaxed)) {
        return;
    }
    const float wet = mWet.load(std::memory_order_relaxed);
    if (wet < 0.001f) {
        return;
    }
    if (mDirty.exchange(false, std::memory_order_acq_rel)) {
        updateInternalParams();
    }

    const float dry = 1.0f - wet;

    for (int32_t i = 0; i < numFrames; ++i) {
        const float inL = left[i];
        const float inR = right[i];
        const float monoIn = (inL + inR) * kFixedGain;

        float outL = 0.0f;
        float outR = 0.0f;
        for (int c = 0; c < kNumCombs; ++c) {
            outL += mCombL[c].process(monoIn, mFeedback, mDamp1, mDamp2);
            outR += mCombR[c].process(monoIn, mFeedback, mDamp1, mDamp2);
        }

        for (int a = 0; a < kNumAllpasses; ++a) {
            outL = mAllpassL[a].process(outL);
            outR = mAllpassR[a].process(outR);
        }

        left[i] = (inL * dry) + (outL * wet);
        right[i] = (inR * dry) + (outR * wet);
    }
}

} // namespace lyricdaw::dsp
