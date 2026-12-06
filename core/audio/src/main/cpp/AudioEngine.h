#pragma once

#include "Track.h"
#include "WavIO.h"
#include "dsp/SpscRingBuffer.h"

#include <array>
#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <thread>
#include <vector>
#include <oboe/Oboe.h>

namespace lyricdaw {

/**
 * Singleton low-latency multitrack audio engine powered by Google Oboe.
 *
 * Thread-safety & real-time guarantees (RNF-03):
 * - Audio callbacks (`onAudioReady` for output and input) perform ZERO heap allocations,
 *   ZERO mutex acquisitions (not even try_lock), ZERO logging, and ZERO file I/O.
 * - Track lifecycle uses an RCU-style lock-free slot table (`mSlots`) paired with
 *   `mCallbackEpoch` incremented by the output callback at the end of every block.
 *   Control threads mutate `mSlots` under `mControlMutex`, retire replaced `Track*`
 *   pointers with the observed epoch, and delete them only once the audio thread
 *   has advanced past `retireEpoch + 1` (or when the output stream is stopped).
 */
class AudioEngine : public oboe::AudioStreamDataCallback,
                    public oboe::AudioStreamErrorCallback {
public:
    static constexpr int32_t kMaxTracks = 16;
    static constexpr int32_t kPeakArraySize = 2 + kMaxTracks; // masterL, masterR, track0..15

    static AudioEngine& getInstance();

    AudioEngine(const AudioEngine&) = delete;
    AudioEngine& operator=(const AudioEngine&) = delete;

    bool openStreams();
    void closeStreams();

    int32_t loadTrack(const std::string& wavPath, int64_t offsetMs);
    void unloadTrack(int32_t handle);
    void clearTracks();

    void setTrackVolumeDb(int32_t handle, float volumeDb);
    void setTrackPan(int32_t handle, float pan);
    void setTrackMute(int32_t handle, bool muted);
    void setTrackSolo(int32_t handle, bool solo);
    void setTrackOffsetMs(int32_t handle, int64_t offsetMs);
    void setTrackNoiseReducer(int32_t handle, bool enabled, float thresholdDb);
    void setTrackEq(int32_t handle, float lowDb, float midDb, float highDb);
    void setTrackCompressor(
        int32_t handle,
        bool enabled,
        float thresholdDb,
        float ratio,
        float attackMs,
        float releaseMs,
        float makeupDb
    );
    void setTrackReverb(int32_t handle, bool enabled, float roomSize, float damping, float wet);

    void play();
    void pause();
    void stop();
    void seekToMs(int64_t positionMs);

    bool isPlaying() const noexcept { return mPlaying.load(std::memory_order_acquire); }
    int64_t getCurrentPositionMs() const noexcept;
    int32_t getSampleRate() const noexcept { return mSampleRate.load(std::memory_order_acquire); }

    /**
     * Copies [masterL, masterR, track0..track15] into `out` and resets peaks atomically.
     * Returns number of floats written.
     */
    int32_t getPeakLevels(float* out, int32_t maxLen) noexcept;

    std::vector<float> getTrackWaveform(int32_t handle, int32_t buckets);

    bool startRecording(const std::string& outputPath);
    int64_t stopRecording();
    bool isRecording() const noexcept { return mRecording.load(std::memory_order_acquire); }
    void setLatencyCompensationMs(int32_t ms) noexcept;
    void setBluetoothLiveMode(bool enabled) noexcept;

    // oboe::AudioStreamDataCallback
    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* audioStream,
        void* audioData,
        int32_t numFrames
    ) override;

    // oboe::AudioStreamErrorCallback
    void onErrorAfterClose(oboe::AudioStream* audioStream, oboe::Result error) override;

private:
    AudioEngine();
    ~AudioEngine() override;

    class InputCallback : public oboe::AudioStreamDataCallback,
                          public oboe::AudioStreamErrorCallback {
    public:
        explicit InputCallback(AudioEngine& engine) : mEngine(engine) {}
        oboe::DataCallbackResult onAudioReady(
            oboe::AudioStream* audioStream,
            void* audioData,
            int32_t numFrames
        ) override;
        void onErrorAfterClose(oboe::AudioStream* audioStream, oboe::Result error) override;

    private:
        AudioEngine& mEngine;
    };

    struct RetiredTrack {
        Track* ptr;
        uint64_t retireEpoch;
    };

    void reclaimRetiredLocked();
    void retireTrackLocked(Track* ptr);
    bool openOutputStreamLocked();
    void closeOutputStreamLocked();
    void stopRecordingInternalLocked();
    void writerThreadLoop();
    static void updateAtomicMax(std::atomic<float>& target, float value) noexcept;

    static constexpr int32_t kScratchCapacity = 4096;

    std::mutex mControlMutex;
    std::shared_ptr<oboe::AudioStream> mOutputStream;
    std::shared_ptr<oboe::AudioStream> mInputStream;
    InputCallback mInputCallback;

    std::array<std::atomic<Track*>, kMaxTracks> mSlots{};
    std::vector<RetiredTrack> mRetired;
    std::atomic<uint64_t> mCallbackEpoch{0};
    std::atomic<bool> mOutputStreamRunning{false};
    std::atomic<bool> mIntentionalClose{false};

    // Preallocated scratch & mix buffers used exclusively by the output audio thread.
    std::vector<float> mScratchL;
    std::vector<float> mScratchR;
    std::vector<float> mMixL;
    std::vector<float> mMixR;

    std::atomic<int32_t> mSampleRate{48000};
    std::atomic<bool> mPlaying{false};
    std::atomic<int64_t> mPlayheadFrames{0};
    std::atomic<float> mMasterPeakL{0.0f};
    std::atomic<float> mMasterPeakR{0.0f};

    // Recording / Overdub state
    std::atomic<bool> mRecording{false};
    std::atomic<bool> mWriterRunning{false};
    std::atomic<int64_t> mRecordStartFrame{0};
    std::atomic<int32_t> mManualLatencyMs{0};
    std::atomic<bool> mBluetoothLiveMode{false};
    std::atomic<uint64_t> mDroppedRecSamples{0};
    double mDetectedOutputLatencyMs = 0.0;
    double mDetectedInputLatencyMs = 0.0;

    dsp::SpscRingBuffer mRecordRing;
    WavWriter mWavWriter;
    std::thread mWriterThread;
};

} // namespace lyricdaw
