#pragma once

#include <cstddef>
#include <cstdint>
#include <cstdio>
#include <string>
#include <vector>

namespace lyricdaw {

struct WavData {
    int32_t sampleRate = 48000;
    int32_t channels = 1;
    int64_t numFrames = 0;
    std::vector<int16_t> samples;
};

/**
 * Reads a PCM 16-bit WAV file (mono or stereo).
 * Resamples linearly to targetSampleRate if targetSampleRate > 0 and differs from file sampleRate.
 */
bool readWavPcm16(const std::string& path, int32_t targetSampleRate, WavData& out);

/**
 * Streams PCM 16-bit WAV samples to disk and patches RIFF/data headers on finalize().
 */
class WavWriter {
public:
    WavWriter() = default;
    ~WavWriter();

    WavWriter(const WavWriter&) = delete;
    WavWriter& operator=(const WavWriter&) = delete;

    bool open(const std::string& path, int32_t sampleRate, int32_t channels = 1);
    bool writeSamples(const int16_t* data, size_t sampleCount);
    bool finalize();
    bool isOpen() const noexcept { return mFile != nullptr; }

private:
    std::FILE* mFile = nullptr;
    uint32_t mDataBytes = 0;
    int32_t mSampleRate = 48000;
    int32_t mChannels = 1;
};

} // namespace lyricdaw
