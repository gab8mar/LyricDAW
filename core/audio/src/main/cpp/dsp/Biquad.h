#pragma once

#include <algorithm>
#include <atomic>
#include <cmath>

namespace lyricdaw::dsp {

class StereoBiquad {
public:
    enum class Type {
        LowShelf,
        Peaking,
        HighShelf
    };

    void configure(Type type, float sampleRate, float freqHz, float qOrSlope, float gainDb) noexcept {
        const float fs = std::max(8000.0f, sampleRate);
        const float f0 = std::clamp(freqHz, 20.0f, fs * 0.45f);
        const float clampedGain = std::clamp(gainDb, -24.0f, 24.0f);

        const float a = std::pow(10.0f, clampedGain / 40.0f);
        const float w0 = 2.0f * kPi * f0 / fs;
        const float cosW0 = std::cos(w0);
        const float sinW0 = std::sin(w0);

        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
        float a0 = 1.0f, a1 = 0.0f, a2 = 0.0f;

        if (type == Type::Peaking) {
            const float q = std::max(0.1f, qOrSlope);
            const float alpha = sinW0 / (2.0f * q);
            b0 = 1.0f + alpha * a;
            b1 = -2.0f * cosW0;
            b2 = 1.0f - alpha * a;
            a0 = 1.0f + alpha / a;
            a1 = -2.0f * cosW0;
            a2 = 1.0f - alpha / a;
        } else {
            const float s = std::max(0.1f, qOrSlope);
            const float sqrtA = std::sqrt(a);
            const float alpha = (sinW0 * 0.5f) * std::sqrt((a + 1.0f / a) * (1.0f / s - 1.0f) + 2.0f);
            const float twoSqrtAAlpha = 2.0f * sqrtA * alpha;

            if (type == Type::LowShelf) {
                b0 = a * ((a + 1.0f) - (a - 1.0f) * cosW0 + twoSqrtAAlpha);
                b1 = 2.0f * a * ((a - 1.0f) - (a + 1.0f) * cosW0);
                b2 = a * ((a + 1.0f) - (a - 1.0f) * cosW0 - twoSqrtAAlpha);
                a0 = (a + 1.0f) + (a - 1.0f) * cosW0 + twoSqrtAAlpha;
                a1 = -2.0f * ((a - 1.0f) + (a + 1.0f) * cosW0);
                a2 = (a + 1.0f) + (a - 1.0f) * cosW0 - twoSqrtAAlpha;
            } else { // HighShelf
                b0 = a * ((a + 1.0f) + (a - 1.0f) * cosW0 + twoSqrtAAlpha);
                b1 = -2.0f * a * ((a - 1.0f) + (a + 1.0f) * cosW0);
                b2 = a * ((a + 1.0f) + (a - 1.0f) * cosW0 - twoSqrtAAlpha);
                a0 = (a + 1.0f) - (a - 1.0f) * cosW0 + twoSqrtAAlpha;
                a1 = 2.0f * ((a - 1.0f) - (a + 1.0f) * cosW0);
                a2 = (a + 1.0f) - (a - 1.0f) * cosW0 - twoSqrtAAlpha;
            }
        }

        const float invA0 = 1.0f / a0;
        mB0 = b0 * invA0;
        mB1 = b1 * invA0;
        mB2 = b2 * invA0;
        mA1 = a1 * invA0;
        mA2 = a2 * invA0;
    }

    void reset() noexcept {
        mZ1L = mZ2L = 0.0f;
        mZ1R = mZ2R = 0.0f;
    }

    void process(float* left, float* right, int32_t numFrames) noexcept {
        for (int32_t i = 0; i < numFrames; ++i) {
            const float xL = left[i];
            const float yL = mB0 * xL + mZ1L;
            mZ1L = mB1 * xL - mA1 * yL + mZ2L;
            mZ2L = mB2 * xL - mA2 * yL;
            left[i] = yL;

            const float xR = right[i];
            const float yR = mB0 * xR + mZ1R;
            mZ1R = mB1 * xR - mA1 * yR + mZ2R;
            mZ2R = mB2 * xR - mA2 * yR;
            right[i] = yR;
        }
    }

private:
    static constexpr float kPi = 3.14159265358979323846f;
    float mB0 = 1.0f, mB1 = 0.0f, mB2 = 0.0f;
    float mA1 = 0.0f, mA2 = 0.0f;
    float mZ1L = 0.0f, mZ2L = 0.0f;
    float mZ1R = 0.0f, mZ2R = 0.0f;
};

class ThreeBandEq {
public:
    void prepare(float sampleRate) noexcept {
        mSampleRate = std::max(8000.0f, sampleRate);
        mLow.reset();
        mMid.reset();
        mHigh.reset();
        updateCoefficients();
    }

    void setGainsDb(float lowDb, float midDb, float highDb) noexcept {
        mLowGainDb.store(std::clamp(lowDb, -24.0f, 24.0f), std::memory_order_relaxed);
        mMidGainDb.store(std::clamp(midDb, -24.0f, 24.0f), std::memory_order_relaxed);
        mHighGainDb.store(std::clamp(highDb, -24.0f, 24.0f), std::memory_order_relaxed);
        mDirty.store(true, std::memory_order_release);
    }

    void process(float* left, float* right, int32_t numFrames) noexcept {
        if (mDirty.exchange(false, std::memory_order_acq_rel)) {
            updateCoefficients();
        }
        if (mLowActive) mLow.process(left, right, numFrames);
        if (mMidActive) mMid.process(left, right, numFrames);
        if (mHighActive) mHigh.process(left, right, numFrames);
    }

private:
    void updateCoefficients() noexcept {
        const float lowDb = mLowGainDb.load(std::memory_order_relaxed);
        const float midDb = mMidGainDb.load(std::memory_order_relaxed);
        const float highDb = mHighGainDb.load(std::memory_order_relaxed);

        mLowActive = std::abs(lowDb) > 0.05f;
        mMidActive = std::abs(midDb) > 0.05f;
        mHighActive = std::abs(highDb) > 0.05f;

        mLow.configure(StereoBiquad::Type::LowShelf, mSampleRate, 200.0f, 1.0f, lowDb);
        mMid.configure(StereoBiquad::Type::Peaking, mSampleRate, 1000.0f, 0.9f, midDb);
        mHigh.configure(StereoBiquad::Type::HighShelf, mSampleRate, 6000.0f, 1.0f, highDb);
    }

    float mSampleRate = 48000.0f;
    std::atomic<float> mLowGainDb{0.0f};
    std::atomic<float> mMidGainDb{0.0f};
    std::atomic<float> mHighGainDb{0.0f};
    std::atomic<bool> mDirty{true};

    bool mLowActive = false;
    bool mMidActive = false;
    bool mHighActive = false;

    StereoBiquad mLow;
    StereoBiquad mMid;
    StereoBiquad mHigh;
};

} // namespace lyricdaw::dsp
