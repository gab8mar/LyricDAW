#pragma once

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>

namespace lyricdaw::dsp {

/**
 * Real-time zero-allocation vocal noise reducer:
 * 1) 2nd-order 85 Hz Butterworth high-pass filter (removes rumble, handling noise & car cabin hum)
 * 2) Soft-knee stereo-linked noise gate / downward expander
 * 3) Gentle 14 kHz 1-pole de-hiss low-pass filter
 */
class NoiseReducer {
public:
    void prepare(float sampleRate) noexcept {
        mSampleRate = std::max(8000.0f, sampleRate);
        mHpZ1L = mHpZ2L = mHpZ1R = mHpZ2R = 0.0f;
        mLpL = mLpR = 0.0f;
        mEnv = 0.0f;
        mGain = 1.0f;
        updateCoefficients();
    }

    void setParams(bool enabled, float thresholdDb) noexcept {
        mEnabled.store(enabled, std::memory_order_relaxed);
        mThresholdDb.store(std::clamp(thresholdDb, -60.0f, -15.0f), std::memory_order_relaxed);
        mDirty.store(true, std::memory_order_release);
    }

    void process(float* left, float* right, int32_t numFrames) noexcept {
        if (!mEnabled.load(std::memory_order_relaxed)) {
            return;
        }
        if (mDirty.exchange(false, std::memory_order_acq_rel)) {
            updateCoefficients();
        }

        const float thresh = mCachedThreshLin;
        const float floorGain = 0.016f; // -36 dB attenuation floor when gated
        const float lpAlpha = mLpAlpha;

        for (int32_t i = 0; i < numFrames; ++i) {
            // 1. 85 Hz High-Pass Biquad
            const float xL = left[i];
            const float hpL = mB0 * xL + mHpZ1L;
            mHpZ1L = mB1 * xL - mA1 * hpL + mHpZ2L;
            mHpZ2L = mB2 * xL - mA2 * hpL;

            const float xR = right[i];
            const float hpR = mB0 * xR + mHpZ1R;
            mHpZ1R = mB1 * xR - mA1 * hpR + mHpZ2R;
            mHpZ2R = mB2 * xR - mA2 * hpR;

            // 2. Envelope detector + soft-knee gate
            const float peak = std::max(std::abs(hpL), std::abs(hpR));
            const float envCoeff = (peak > mEnv) ? mEnvAttack : mEnvRelease;
            mEnv = envCoeff * mEnv + (1.0f - envCoeff) * peak;

            float targetGain = 1.0f;
            if (mEnv < thresh) {
                const float ratio = (thresh > 1e-6f) ? (mEnv / thresh) : 0.0f;
                const float softCurve = ratio * ratio;
                targetGain = floorGain + (1.0f - floorGain) * softCurve;
            }
            const float gateCoeff = (targetGain > mGain) ? mGateOpen : mGateClose;
            mGain = gateCoeff * mGain + (1.0f - gateCoeff) * targetGain;

            // 3. Gentle de-hiss low-pass
            mLpL += lpAlpha * ((hpL * mGain) - mLpL);
            mLpR += lpAlpha * ((hpR * mGain) - mLpR);

            left[i] = mLpL;
            right[i] = mLpR;
        }
    }

private:
    void updateCoefficients() noexcept {
        constexpr float kPi = 3.14159265358979323846f;
        const float f0 = 85.0f;
        const float q = 0.70710678f;
        const float w0 = 2.0f * kPi * f0 / mSampleRate;
        const float cosW0 = std::cos(w0);
        const float alpha = std::sin(w0) / (2.0f * q);
        const float invA0 = 1.0f / (1.0f + alpha);

        mB0 = ((1.0f + cosW0) * 0.5f) * invA0;
        mB1 = -(1.0f + cosW0) * invA0;
        mB2 = mB0;
        mA1 = (-2.0f * cosW0) * invA0;
        mA2 = (1.0f - alpha) * invA0;

        mCachedThreshLin = std::pow(10.0f, mThresholdDb.load(std::memory_order_relaxed) / 20.0f);
        mEnvAttack = std::exp(-1.0f / (0.003f * mSampleRate));
        mEnvRelease = std::exp(-1.0f / (0.090f * mSampleRate));
        mGateOpen = std::exp(-1.0f / (0.004f * mSampleRate));
        mGateClose = std::exp(-1.0f / (0.080f * mSampleRate));

        const float fcLp = std::min(14000.0f, mSampleRate * 0.42f);
        const float dt = 1.0f / mSampleRate;
        const float rc = 1.0f / (2.0f * kPi * fcLp);
        mLpAlpha = dt / (rc + dt);
    }

    float mSampleRate = 48000.0f;
    std::atomic<bool> mEnabled{true};
    std::atomic<float> mThresholdDb{-38.0f};
    std::atomic<bool> mDirty{true};

    float mB0 = 1.0f, mB1 = 0.0f, mB2 = 0.0f, mA1 = 0.0f, mA2 = 0.0f;
    float mHpZ1L = 0.0f, mHpZ2L = 0.0f, mHpZ1R = 0.0f, mHpZ2R = 0.0f;
    float mLpL = 0.0f, mLpR = 0.0f, mLpAlpha = 0.65f;

    float mCachedThreshLin = 0.0125f;
    float mEnvAttack = 0.99f, mEnvRelease = 0.999f;
    float mGateOpen = 0.99f, mGateClose = 0.999f;
    float mEnv = 0.0f;
    float mGain = 1.0f;
};

} // namespace lyricdaw::dsp
