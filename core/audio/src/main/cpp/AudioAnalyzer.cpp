#include "AudioAnalyzer.h"
#include "WavIO.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <vector>

namespace lyricdaw {

namespace {
constexpr double kPi = 3.14159265358979323846;
constexpr float kInt16Scale = 1.0f / 32768.0f;

constexpr std::array<double, 12> kMajorProfile = {
    6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88
};

constexpr std::array<double, 12> kMinorProfile = {
    6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17
};

int32_t estimateBpm(const std::vector<float>& mono, int32_t sampleRate) {
    if (mono.size() < static_cast<size_t>(sampleRate) * 2U) {
        return 120;
    }

    const int32_t hop = std::max(1, sampleRate / 100); // ~10ms per envelope frame
    const double envRate = static_cast<double>(sampleRate) / static_cast<double>(hop);
    const size_t numEnv = mono.size() / static_cast<size_t>(hop);
    if (numEnv < 40) {
        return 120;
    }

    std::vector<float> energy(numEnv, 0.0f);
    float prevX = 0.0f;
    float prevY = 0.0f;

    for (size_t k = 0; k < numEnv; ++k) {
        double sumSq = 0.0;
        const size_t base = k * static_cast<size_t>(hop);
        for (int32_t i = 0; i < hop; ++i) {
            const float x = mono[base + static_cast<size_t>(i)];
            const float hp = x - prevX + 0.96f * prevY;
            prevX = x;
            prevY = hp;
            sumSq += static_cast<double>(hp) * static_cast<double>(hp);
        }
        energy[k] = static_cast<float>(std::sqrt(sumSq / static_cast<double>(hop)));
    }

    std::vector<float> onset(numEnv, 0.0f);
    double meanOnset = 0.0;
    for (size_t k = 1; k < numEnv; ++k) {
        const float diff = std::max(0.0f, energy[k] - energy[k - 1]);
        onset[k] = diff;
        meanOnset += static_cast<double>(diff);
    }
    meanOnset /= static_cast<double>(numEnv);
    for (float& v : onset) {
        v -= static_cast<float>(meanOnset);
    }

    const int32_t minLag = std::max(1, static_cast<int32_t>(std::llround(60.0 * envRate / 200.0)));
    const int32_t maxLag = std::min<int32_t>(
        static_cast<int32_t>(numEnv / 2),
        static_cast<int32_t>(std::llround(60.0 * envRate / 60.0))
    );
    if (minLag >= maxLag) {
        return 120;
    }

    int32_t bestLag = minLag;
    double bestScore = -1e30;

    for (int32_t lag = minLag; lag <= maxLag; ++lag) {
        double sum = 0.0;
        const size_t limit = numEnv - static_cast<size_t>(lag);
        for (size_t i = 0; i < limit; ++i) {
            sum += static_cast<double>(onset[i]) * static_cast<double>(onset[i + static_cast<size_t>(lag)]);
        }
        const double normCorr = sum / static_cast<double>(std::max<size_t>(1, limit));
        const double candBpm = 60.0 * envRate / static_cast<double>(lag);
        const double diff = (candBpm - 115.0) / 45.0;
        const double prior = std::exp(-0.5 * diff * diff);
        const double score = normCorr * prior;
        if (score > bestScore) {
            bestScore = score;
            bestLag = lag;
        }
    }

    const int32_t bpm = static_cast<int32_t>(std::llround(60.0 * envRate / static_cast<double>(bestLag)));
    return std::clamp(bpm, 40, 240);
}

double pearsonCorrelation(const std::array<double, 12>& x, const std::array<double, 12>& y, int32_t shift) {
    double meanX = 0.0;
    double meanY = 0.0;
    for (int i = 0; i < 12; ++i) {
        meanX += x[static_cast<size_t>(i)];
        meanY += y[static_cast<size_t>(i)];
    }
    meanX /= 12.0;
    meanY /= 12.0;

    double num = 0.0;
    double denX = 0.0;
    double denY = 0.0;
    for (int i = 0; i < 12; ++i) {
        const double dx = x[static_cast<size_t>((i + shift) % 12)] - meanX;
        const double dy = y[static_cast<size_t>(i)] - meanY;
        num += dx * dy;
        denX += dx * dx;
        denY += dy * dy;
    }

    const double denom = std::sqrt(denX * denY);
    if (denom <= 1e-12) return 0.0;
    return num / denom;
}

void estimateKey(
    const std::vector<float>& mono,
    int32_t sampleRate,
    int32_t& outKeyIndex,
    bool& outIsMinor,
    float& outConfidence
) {
    constexpr size_t kFrameSize = 4096;
    if (mono.size() < kFrameSize) {
        outKeyIndex = 0;
        outIsMinor = false;
        outConfidence = 0.0f;
        return;
    }

    std::vector<float> hann(kFrameSize, 0.0f);
    for (size_t i = 0; i < kFrameSize; ++i) {
        hann[i] = static_cast<float>(0.5 * (1.0 - std::cos((2.0 * kPi * static_cast<double>(i)) /
                                                            static_cast<double>(kFrameSize - 1))));
    }

    constexpr int32_t kMinMidi = 36; // C2
    constexpr int32_t kMaxMidi = 83; // B5
    constexpr int32_t kNumNotes = kMaxMidi - kMinMidi + 1;
    std::array<double, kNumNotes> coeffs{};
    for (int32_t n = 0; n < kNumNotes; ++n) {
        const int32_t midi = kMinMidi + n;
        const double freq = 440.0 * std::pow(2.0, static_cast<double>(midi - 69) / 12.0);
        const double omega = 2.0 * kPi * freq / static_cast<double>(sampleRate);
        coeffs[static_cast<size_t>(n)] = 2.0 * std::cos(omega);
    }

    std::array<double, 12> chroma{};
    std::vector<float> windowed(kFrameSize, 0.0f);

    for (size_t start = 0; start + kFrameSize <= mono.size(); start += kFrameSize) {
        double frameSq = 0.0;
        for (size_t i = 0; i < kFrameSize; ++i) {
            const float s = mono[start + i];
            frameSq += static_cast<double>(s) * static_cast<double>(s);
            windowed[i] = s * hann[i];
        }
        const double rms = std::sqrt(frameSq / static_cast<double>(kFrameSize));
        if (rms < 1e-4) {
            continue;
        }

        for (int32_t n = 0; n < kNumNotes; ++n) {
            const double coeff = coeffs[static_cast<size_t>(n)];
            double q1 = 0.0;
            double q2 = 0.0;
            for (size_t i = 0; i < kFrameSize; ++i) {
                const double q0 = coeff * q1 - q2 + static_cast<double>(windowed[i]);
                q2 = q1;
                q1 = q0;
            }
            const double power = q1 * q1 + q2 * q2 - q1 * q2 * coeff;
            if (power > 0.0) {
                const int32_t pitchClass = (kMinMidi + n) % 12;
                chroma[static_cast<size_t>(pitchClass)] += std::sqrt(power);
            }
        }
    }

    double chromaSum = 0.0;
    for (double v : chroma) chromaSum += v;
    if (chromaSum <= 1e-9) {
        outKeyIndex = 0;
        outIsMinor = false;
        outConfidence = 0.0f;
        return;
    }
    for (double& v : chroma) v /= chromaSum;

    double bestCorr = -2.0;
    int32_t bestKey = 0;
    bool bestMinor = false;

    for (int32_t key = 0; key < 12; ++key) {
        const double corrMajor = pearsonCorrelation(chroma, kMajorProfile, key);
        if (corrMajor > bestCorr) {
            bestCorr = corrMajor;
            bestKey = key;
            bestMinor = false;
        }

        const double corrMinor = pearsonCorrelation(chroma, kMinorProfile, key);
        if (corrMinor > bestCorr) {
            bestCorr = corrMinor;
            bestKey = key;
            bestMinor = true;
        }
    }

    outKeyIndex = bestKey;
    outIsMinor = bestMinor;
    outConfidence = static_cast<float>(std::clamp((bestCorr + 1.0) * 0.5, 0.0, 1.0));
}
} // namespace

AnalysisResult analyzeWavFile(const std::string& wavPath) {
    WavData wav;
    if (!readWavPcm16(wavPath, 0, wav) || wav.numFrames <= 0 || wav.sampleRate <= 0) {
        return {};
    }

    AnalysisResult result;
    result.durationMs = (wav.numFrames * 1000LL) / static_cast<int64_t>(wav.sampleRate);

    const int64_t maxFrames = std::min<int64_t>(
        wav.numFrames,
        static_cast<int64_t>(wav.sampleRate) * 90LL
    );
    std::vector<float> mono(static_cast<size_t>(maxFrames), 0.0f);

    if (wav.channels == 1) {
        for (int64_t i = 0; i < maxFrames; ++i) {
            mono[static_cast<size_t>(i)] =
                static_cast<float>(wav.samples[static_cast<size_t>(i)]) * kInt16Scale;
        }
    } else {
        for (int64_t i = 0; i < maxFrames; ++i) {
            const size_t base = static_cast<size_t>(i) * 2U;
            const float l = static_cast<float>(wav.samples[base]) * kInt16Scale;
            const float r = static_cast<float>(wav.samples[base + 1U]) * kInt16Scale;
            mono[static_cast<size_t>(i)] = 0.5f * (l + r);
        }
    }

    result.bpm = estimateBpm(mono, wav.sampleRate);
    estimateKey(mono, wav.sampleRate, result.keyIndex, result.isMinor, result.confidence);
    result.valid = true;
    return result;
}

} // namespace lyricdaw
