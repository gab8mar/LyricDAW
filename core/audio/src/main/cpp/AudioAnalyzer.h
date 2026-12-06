#pragma once

#include <cstdint>
#include <string>

namespace lyricdaw {

struct AnalysisResult {
    int32_t bpm = 120;
    int32_t keyIndex = 0; // 0 = C, 1 = C#, ..., 11 = B
    bool isMinor = false;
    int64_t durationMs = 0;
    float confidence = 0.0f;
    bool valid = false;
};

/**
 * Analyzes a PCM16 WAV file off the audio thread to estimate tempo (BPM),
 * musical key (Krumhansl-Schmuckler chromagram correlation), and duration.
 */
AnalysisResult analyzeWavFile(const std::string& wavPath);

} // namespace lyricdaw
