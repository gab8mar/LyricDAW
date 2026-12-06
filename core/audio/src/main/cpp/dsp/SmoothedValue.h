#pragma once

#include <algorithm>
#include <cmath>

namespace lyricdaw::dsp {

class SmoothedValue {
public:
    void prepare(float sampleRate, float timeMs = 10.0f) noexcept {
        mSampleRate = std::max(1.0f, sampleRate);
        const float timeSec = std::max(0.0005f, timeMs * 0.001f);
        mCoeff = 1.0f - std::exp(-1.0f / (timeSec * mSampleRate));
    }

    void reset(float value) noexcept {
        mCurrent = value;
        mTarget = value;
    }

    void setTarget(float target) noexcept {
        mTarget = target;
    }

    float getNext() noexcept {
        mCurrent += (mTarget - mCurrent) * mCoeff;
        return mCurrent;
    }

    float getCurrent() const noexcept {
        return mCurrent;
    }

private:
    float mSampleRate = 48000.0f;
    float mCoeff = 0.01f;
    float mCurrent = 0.0f;
    float mTarget = 0.0f;
};

} // namespace lyricdaw::dsp
