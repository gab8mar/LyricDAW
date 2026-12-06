#pragma once

#include <array>
#include <atomic>
#include <cstdint>
#include <vector>

namespace lyricdaw::dsp {

/**
 * Classic Jezar Freeverb stereo algorithmic reverb.
 * All delay buffers are allocated in the constructor / prepare() off the audio thread.
 * process() performs zero heap allocations and zero locks.
 */
class Freeverb {
public:
    explicit Freeverb(float sampleRate = 48000.0f);

    void setParams(bool enabled, float roomSize, float damping, float wet) noexcept;
    void process(float* left, float* right, int32_t numFrames) noexcept;

private:
    struct CombFilter {
        std::vector<float> buffer;
        size_t index = 0;
        float filterStore = 0.0f;

        void resize(size_t size) {
            buffer.assign(std::max<size_t>(1, size), 0.0f);
            index = 0;
            filterStore = 0.0f;
        }

        inline float process(float input, float feedback, float damp1, float damp2) noexcept {
            const float output = buffer[index];
            filterStore = (output * damp2) + (filterStore * damp1);
            buffer[index] = input + (filterStore * feedback);
            if (++index >= buffer.size()) index = 0;
            return output;
        }
    };

    struct AllpassFilter {
        std::vector<float> buffer;
        size_t index = 0;

        void resize(size_t size) {
            buffer.assign(std::max<size_t>(1, size), 0.0f);
            index = 0;
        }

        inline float process(float input) noexcept {
            const float bufOut = buffer[index];
            const float output = -input + bufOut;
            buffer[index] = input + (bufOut * 0.5f);
            if (++index >= buffer.size()) index = 0;
            return output;
        }
    };

    static constexpr int kNumCombs = 8;
    static constexpr int kNumAllpasses = 4;

    void updateInternalParams() noexcept;

    std::array<CombFilter, kNumCombs> mCombL;
    std::array<CombFilter, kNumCombs> mCombR;
    std::array<AllpassFilter, kNumAllpasses> mAllpassL;
    std::array<AllpassFilter, kNumAllpasses> mAllpassR;

    std::atomic<bool> mEnabled{false};
    std::atomic<float> mRoomSize{0.5f};
    std::atomic<float> mDamping{0.5f};
    std::atomic<float> mWet{0.25f};
    std::atomic<bool> mDirty{true};

    float mFeedback = 0.84f;
    float mDamp1 = 0.2f;
    float mDamp2 = 0.8f;
};

} // namespace lyricdaw::dsp
