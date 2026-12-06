#include "WavIO.h"

#include <algorithm>
#include <cmath>
#include <cstring>

namespace lyricdaw {

namespace {
inline uint16_t readU16LE(const uint8_t* p) noexcept {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

inline uint32_t readU32LE(const uint8_t* p) noexcept {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

inline void writeU16LE(uint8_t* p, uint16_t v) noexcept {
    p[0] = static_cast<uint8_t>(v & 0xFF);
    p[1] = static_cast<uint8_t>((v >> 8) & 0xFF);
}

inline void writeU32LE(uint8_t* p, uint32_t v) noexcept {
    p[0] = static_cast<uint8_t>(v & 0xFF);
    p[1] = static_cast<uint8_t>((v >> 8) & 0xFF);
    p[2] = static_cast<uint8_t>((v >> 16) & 0xFF);
    p[3] = static_cast<uint8_t>((v >> 24) & 0xFF);
}

void resampleLinearPcm16(
    const std::vector<int16_t>& src,
    int32_t channels,
    int32_t srcRate,
    int32_t dstRate,
    std::vector<int16_t>& dst
) {
    const int64_t srcFrames = static_cast<int64_t>(src.size()) / channels;
    if (srcFrames <= 0 || srcRate <= 0 || dstRate <= 0) {
        dst.clear();
        return;
    }

    const double ratio = static_cast<double>(dstRate) / static_cast<double>(srcRate);
    const int64_t dstFrames = std::max<int64_t>(1, static_cast<int64_t>(std::llround(srcFrames * ratio)));
    dst.resize(static_cast<size_t>(dstFrames) * channels);

    const double step = static_cast<double>(srcRate) / static_cast<double>(dstRate);
    for (int64_t i = 0; i < dstFrames; ++i) {
        const double srcPos = i * step;
        const int64_t idx0 = std::min<int64_t>(static_cast<int64_t>(srcPos), srcFrames - 1);
        const int64_t idx1 = std::min<int64_t>(idx0 + 1, srcFrames - 1);
        const double frac = srcPos - static_cast<double>(idx0);

        for (int32_t ch = 0; ch < channels; ++ch) {
            const float s0 = static_cast<float>(src[static_cast<size_t>(idx0) * channels + ch]);
            const float s1 = static_cast<float>(src[static_cast<size_t>(idx1) * channels + ch]);
            const float interp = s0 + static_cast<float>(frac) * (s1 - s0);
            const int32_t clamped = std::clamp(static_cast<int32_t>(std::lround(interp)), -32768, 32767);
            dst[static_cast<size_t>(i) * channels + ch] = static_cast<int16_t>(clamped);
        }
    }
}
} // namespace

bool readWavPcm16(const std::string& path, int32_t targetSampleRate, WavData& out) {
    std::FILE* f = std::fopen(path.c_str(), "rb");
    if (!f) return false;

    uint8_t riffHeader[12]{};
    if (std::fread(riffHeader, 1, 12, f) != 12) {
        std::fclose(f);
        return false;
    }

    if (std::memcmp(riffHeader, "RIFF", 4) != 0 || std::memcmp(riffHeader + 8, "WAVE", 4) != 0) {
        std::fclose(f);
        return false;
    }

    bool foundFmt = false;
    bool foundData = false;
    uint16_t audioFormat = 0;
    uint16_t numChannels = 0;
    uint32_t fileSampleRate = 0;
    uint16_t bitsPerSample = 0;
    std::vector<int16_t> rawSamples;

    uint8_t chunkHeader[8]{};
    while (std::fread(chunkHeader, 1, 8, f) == 8) {
        const uint32_t chunkSize = readU32LE(chunkHeader + 4);
        if (std::memcmp(chunkHeader, "fmt ", 4) == 0) {
            if (chunkSize < 16) {
                std::fclose(f);
                return false;
            }
            uint8_t fmtBuf[16]{};
            if (std::fread(fmtBuf, 1, 16, f) != 16) {
                std::fclose(f);
                return false;
            }
            audioFormat = readU16LE(fmtBuf);
            numChannels = readU16LE(fmtBuf + 2);
            fileSampleRate = readU32LE(fmtBuf + 4);
            bitsPerSample = readU16LE(fmtBuf + 14);
            foundFmt = true;

            if (chunkSize > 16) {
                std::fseek(f, static_cast<long>(chunkSize - 16), SEEK_CUR);
            }
        } else if (std::memcmp(chunkHeader, "data", 4) == 0) {
            if (!foundFmt || audioFormat != 1 || bitsPerSample != 16 ||
                (numChannels != 1 && numChannels != 2) || fileSampleRate == 0) {
                std::fclose(f);
                return false;
            }
            const size_t sampleCount = chunkSize / sizeof(int16_t);
            rawSamples.resize(sampleCount);
            if (sampleCount > 0) {
                const size_t readCount = std::fread(rawSamples.data(), sizeof(int16_t), sampleCount, f);
                if (readCount != sampleCount) {
                    rawSamples.resize(readCount);
                }
            }
            foundData = true;
            // Continue or break; breaking is safe once both fmt and data are found
            break;
        } else {
            std::fseek(f, static_cast<long>(chunkSize), SEEK_CUR);
        }

        if (chunkSize & 1U) {
            std::fseek(f, 1L, SEEK_CUR);
        }
    }

    std::fclose(f);

    if (!foundFmt || !foundData) {
        return false;
    }

    out.channels = static_cast<int32_t>(numChannels);
    if (targetSampleRate > 0 && static_cast<int32_t>(fileSampleRate) != targetSampleRate) {
        resampleLinearPcm16(
            rawSamples,
            out.channels,
            static_cast<int32_t>(fileSampleRate),
            targetSampleRate,
            out.samples
        );
        out.sampleRate = targetSampleRate;
    } else {
        out.samples = std::move(rawSamples);
        out.sampleRate = static_cast<int32_t>(fileSampleRate);
    }

    out.numFrames = static_cast<int64_t>(out.samples.size()) / out.channels;
    return true;
}

WavWriter::~WavWriter() {
    if (mFile) {
        finalize();
    }
}

bool WavWriter::open(const std::string& path, int32_t sampleRate, int32_t channels) {
    if (mFile) {
        finalize();
    }
    if (sampleRate <= 0 || (channels != 1 && channels != 2)) {
        return false;
    }

    mFile = std::fopen(path.c_str(), "wb");
    if (!mFile) {
        return false;
    }

    mSampleRate = sampleRate;
    mChannels = channels;
    mDataBytes = 0;

    uint8_t header[44]{};
    std::memcpy(header, "RIFF", 4);
    writeU32LE(header + 4, 36);
    std::memcpy(header + 8, "WAVE", 4);
    std::memcpy(header + 12, "fmt ", 4);
    writeU32LE(header + 16, 16);
    writeU16LE(header + 20, 1); // PCM
    writeU16LE(header + 22, static_cast<uint16_t>(channels));
    writeU32LE(header + 24, static_cast<uint32_t>(sampleRate));
    const uint32_t byteRate = static_cast<uint32_t>(sampleRate * channels * 2);
    writeU32LE(header + 28, byteRate);
    writeU16LE(header + 32, static_cast<uint16_t>(channels * 2));
    writeU16LE(header + 34, 16);
    std::memcpy(header + 36, "data", 4);
    writeU32LE(header + 40, 0);

    if (std::fwrite(header, 1, 44, mFile) != 44) {
        std::fclose(mFile);
        mFile = nullptr;
        return false;
    }
    return true;
}

bool WavWriter::writeSamples(const int16_t* data, size_t sampleCount) {
    if (!mFile || !data || sampleCount == 0) {
        return mFile != nullptr;
    }
    const size_t written = std::fwrite(data, sizeof(int16_t), sampleCount, mFile);
    mDataBytes += static_cast<uint32_t>(written * sizeof(int16_t));
    return written == sampleCount;
}

bool WavWriter::finalize() {
    if (!mFile) {
        return false;
    }

    const uint32_t riffSize = 36U + mDataBytes;
    uint8_t buf[4]{};

    std::fseek(mFile, 4L, SEEK_SET);
    writeU32LE(buf, riffSize);
    std::fwrite(buf, 1, 4, mFile);

    std::fseek(mFile, 40L, SEEK_SET);
    writeU32LE(buf, mDataBytes);
    std::fwrite(buf, 1, 4, mFile);

    std::fflush(mFile);
    std::fclose(mFile);
    mFile = nullptr;
    return true;
}

} // namespace lyricdaw
