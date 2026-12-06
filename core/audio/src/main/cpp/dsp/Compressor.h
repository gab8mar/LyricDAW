#pragma once

#include <algorithm>
#include <atomic>
#include <cmath>

namespace lyricdaw::dsp {

class Compressor {
public:
    void prepare(float sampleRate) noexcept {
        mSampleRate = std::max(8000.0f, sampleRate);
        mEnvelope = 0.0f;
        updateCoefficients();
    }

    void setParams(
        bool enabled,
        float thresholdDb,
        float ratio,
        float attackMs,
        float releaseMs,
        float makeupDb
    ) noexcept {
        mEnabled.store(enabled, std::memory_order_relaxed);
        mThresholdDb.store(std::clamp(thresholdDb, -60.0f, 0.0f), std::memory_order_relaxed);
        mRatio.store(std::clamp(ratio, 1.0f, 20.0f), std::memory_order_relaxed);
        mAttackMs.store(std::clamp(attackMs, 0.5f, 200.0f), std::memory_order_relaxed);
        mReleaseMs.store(std::clamp(releaseMs, 10.0f, 1000.0f), std::memory_order_relaxed);
        mMakeupDb.store(std::clamp(makeupDb, -12.0f, 24.0f), std::memory_order_relaxed);
        mDirty.store(true, std::memory_order_release);
    }

    void process(float* left, float* right, int32_t numFrames) noexcept {
        if (!mEnabled.load(std::memory_order_relaxed)) {
            return;
        }
        if (mDirty.exchange(false, std::memory_order_acq_rel)) {
            updateCoefficients();
        }

        const float threshDb = mCachedThresholdDb;
        const float invRatioMinusOne = 1.0f - (1.0f / mCachedRatio);
        const float makeupLin = mCachedMakeupLin;

        for (int32_t i = 0; i < numFrames; ++i) {
            const float peak = std::max(std::abs(left[i]), std::abs(right[i]));
            const float coeff = (peak > mEnvelope) ? mAttackCoeff : mReleaseCoeff;
            mEnvelope = coeff * mEnvelope + (1.0f - coeff) * peak;

            float gain = makeupLin;
            if (mEnvelope > 1e-6f) {
                const float envDb = 20.0f * std::log10(mEnvelope);
                if (envDb > threshDb) {
                    const float gainReductionDb = (envDb - threshDb) * invRatioMinusOne;
                    gain *= std::pow(10.0f, -gainReductionDb / 20.0f);
                }
            }

            left[i] *= gain;
            right[i] *= gain;
        }
    }

private:
    void updateCoefficients() noexcept {
        mCachedThresholdDb = mThresholdDb.load(std::memory_order_relaxed);
        mCachedRatio = std::max(1.0f, mRatio.load(std::memory_order_relaxed));
        const float attackSec = mAttackMs.load(std::memory_order_relaxed) * 0.001f;
        const float releaseSec = mReleaseMs.load(std::memory_order_relaxed) * 0.001f;
        mAttackCoeff = std::exp(-1.0f / (attackSec * mSampleRate));
        mReleaseCoeff = std::exp(-1.0f / (releaseSec * mSampleRate));
        mCachedMakeupLin = std::pow(10.0f, mMakeupDb.load(std::memory_order_relaxed) / 20.0f);
    }

    float mSampleRate = 48000.0f;
    std::atomic<bool> mEnabled{false};
    std::atomic<float> mThresholdDb{-18.0f};
    std::atomic<float> mRatio{3.0f};
    std::atomic<float> mAttackMs{10.0f};
    std::atomic<float> mReleaseMs{120.0f};
    std::atomic<float> mMakeupDb{0.0f};
    std::atomic<bool> mDirty{true};

    float mCachedThresholdDb = -18.0f;
    float mCachedRatio = 3.0f;
    float mAttackCoeff = 0.99f;
    float mReleaseCoeff = 0.999f;
    float mCachedMakeupLin = 1.0f;
    float mEnvelope = 0.0f;
};

} // namespace lyricdaw::dsp
