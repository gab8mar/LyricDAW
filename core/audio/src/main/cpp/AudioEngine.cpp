#include "AudioEngine.h"

#include <android/log.h>
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstring>

namespace lyricdaw {

namespace {
constexpr const char* kLogTag = "LyricDAW";

inline float softClip(float x) noexcept {
    if (x > 1.5f) return 1.0f;
    if (x < -1.5f) return -1.0f;
    return std::tanh(x);
}
} // namespace

AudioEngine& AudioEngine::getInstance() {
    static AudioEngine instance;
    return instance;
}

AudioEngine::AudioEngine()
    : mInputCallback(*this),
      mScratchL(kScratchCapacity, 0.0f),
      mScratchR(kScratchCapacity, 0.0f),
      mMixL(kScratchCapacity, 0.0f),
      mMixR(kScratchCapacity, 0.0f) {
    for (auto& slot : mSlots) {
        slot.store(nullptr, std::memory_order_relaxed);
    }
}

AudioEngine::~AudioEngine() {
    closeStreams();
    clearTracks();
    std::lock_guard<std::mutex> lock(mControlMutex);
    for (const auto& entry : mRetired) {
        delete entry.ptr;
    }
    mRetired.clear();
}

void AudioEngine::reclaimRetiredLocked() {
    const uint64_t currentEpoch = mCallbackEpoch.load(std::memory_order_acquire);
    const bool streamStopped = !mOutputStreamRunning.load(std::memory_order_acquire);

    auto it = mRetired.begin();
    while (it != mRetired.end()) {
        if (streamStopped || currentEpoch > it->retireEpoch + 1) {
            delete it->ptr;
            it = mRetired.erase(it);
        } else {
            ++it;
        }
    }
}

void AudioEngine::retireTrackLocked(Track* ptr) {
    if (!ptr) return;
    const uint64_t epoch = mCallbackEpoch.load(std::memory_order_acquire);
    mRetired.push_back(RetiredTrack{ptr, epoch});
    reclaimRetiredLocked();
}

bool AudioEngine::openStreams() {
    std::lock_guard<std::mutex> lock(mControlMutex);
    mIntentionalClose.store(false, std::memory_order_release);
    reclaimRetiredLocked();
    if (mOutputStream && mOutputStreamRunning.load(std::memory_order_acquire)) {
        return true;
    }
    return openOutputStreamLocked();
}

bool AudioEngine::openOutputStreamLocked() {
    closeOutputStreamLocked();

    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Stereo)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(mOutputStream);
    if (result != oboe::Result::OK || !mOutputStream) {
        __android_log_print(
            ANDROID_LOG_ERROR,
            kLogTag,
            "Failed to open output stream: %s",
            oboe::convertToText(result)
        );
        mOutputStream.reset();
        return false;
    }

    const int32_t sampleRate = std::max(8000, mOutputStream->getSampleRate());
    mSampleRate.store(sampleRate, std::memory_order_release);

    const auto latRes = mOutputStream->calculateLatencyMillis();
    mDetectedOutputLatencyMs = latRes ? std::max(0.0, latRes.value()) : 15.0;

    __android_log_print(
        ANDROID_LOG_INFO,
        kLogTag,
        "Output stream opened: sr=%d, sharing=%s, perf=%s, latency=%.2fms",
        sampleRate,
        oboe::convertToText(mOutputStream->getSharingMode()),
        oboe::convertToText(mOutputStream->getPerformanceMode()),
        mDetectedOutputLatencyMs
    );

    result = mOutputStream->requestStart();
    if (result != oboe::Result::OK) {
        __android_log_print(
            ANDROID_LOG_ERROR,
            kLogTag,
            "Failed to start output stream: %s",
            oboe::convertToText(result)
        );
        mOutputStream->close();
        mOutputStream.reset();
        return false;
    }

    mOutputStreamRunning.store(true, std::memory_order_release);
    return true;
}

void AudioEngine::closeOutputStreamLocked() {
    mOutputStreamRunning.store(false, std::memory_order_release);
    if (mOutputStream) {
        mOutputStream->requestStop();
        mOutputStream->close();
        mOutputStream.reset();
    }
    reclaimRetiredLocked();
}

void AudioEngine::closeStreams() {
    std::lock_guard<std::mutex> lock(mControlMutex);
    mIntentionalClose.store(true, std::memory_order_release);
    mPlaying.store(false, std::memory_order_release);
    stopRecordingInternalLocked();
    closeOutputStreamLocked();
}

int32_t AudioEngine::loadTrack(const std::string& wavPath, int64_t offsetMs) {
    const int32_t targetSr = mSampleRate.load(std::memory_order_acquire);
    WavData wav;
    if (!readWavPcm16(wavPath, targetSr, wav)) {
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Failed to load WAV: %s", wavPath.c_str());
        return -1;
    }

    const int64_t offsetFrames = (offsetMs * static_cast<int64_t>(targetSr)) / 1000LL;
    auto* track = new Track(std::move(wav), offsetFrames, targetSr);

    std::lock_guard<std::mutex> lock(mControlMutex);
    reclaimRetiredLocked();
    for (int32_t i = 0; i < kMaxTracks; ++i) {
        Track* expected = nullptr;
        if (mSlots[i].compare_exchange_strong(expected, track, std::memory_order_acq_rel)) {
            return i;
        }
    }

    delete track;
    __android_log_print(ANDROID_LOG_WARN, kLogTag, "No free track slots available");
    return -1;
}

void AudioEngine::unloadTrack(int32_t handle) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    Track* old = mSlots[handle].exchange(nullptr, std::memory_order_acq_rel);
    retireTrackLocked(old);
}

void AudioEngine::clearTracks() {
    std::lock_guard<std::mutex> lock(mControlMutex);
    for (int32_t i = 0; i < kMaxTracks; ++i) {
        Track* old = mSlots[i].exchange(nullptr, std::memory_order_acq_rel);
        retireTrackLocked(old);
    }
}

void AudioEngine::setTrackVolumeDb(int32_t handle, float volumeDb) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setVolumeDb(volumeDb);
    }
}

void AudioEngine::setTrackPan(int32_t handle, float pan) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setPan(pan);
    }
}

void AudioEngine::setTrackMute(int32_t handle, bool muted) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setMuted(muted);
    }
}

void AudioEngine::setTrackSolo(int32_t handle, bool solo) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setSolo(solo);
    }
}

void AudioEngine::setTrackOffsetMs(int32_t handle, int64_t offsetMs) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        const int64_t frames = (offsetMs * static_cast<int64_t>(mSampleRate.load(std::memory_order_acquire))) / 1000LL;
        t->setOffsetFrames(frames);
    }
}

void AudioEngine::setTrackNoiseReducer(int32_t handle, bool enabled, float thresholdDb) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setNoiseReducer(enabled, thresholdDb);
    }
}

void AudioEngine::setTrackEq(int32_t handle, float lowDb, float midDb, float highDb) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setEq(lowDb, midDb, highDb);
    }
}

void AudioEngine::setTrackCompressor(
    int32_t handle,
    bool enabled,
    float thresholdDb,
    float ratio,
    float attackMs,
    float releaseMs,
    float makeupDb
) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setCompressor(enabled, thresholdDb, ratio, attackMs, releaseMs, makeupDb);
    }
}

void AudioEngine::setTrackReverb(int32_t handle, bool enabled, float roomSize, float damping, float wet) {
    if (handle < 0 || handle >= kMaxTracks) return;
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (Track* t = mSlots[handle].load(std::memory_order_acquire)) {
        t->setReverb(enabled, roomSize, damping, wet);
    }
}

void AudioEngine::play() {
    mPlaying.store(true, std::memory_order_release);
}

void AudioEngine::pause() {
    mPlaying.store(false, std::memory_order_release);
}

void AudioEngine::stop() {
    mPlaying.store(false, std::memory_order_release);
    mPlayheadFrames.store(0, std::memory_order_release);
}

void AudioEngine::seekToMs(int64_t positionMs) {
    const int64_t clampedMs = std::max<int64_t>(0, positionMs);
    const int64_t sr = static_cast<int64_t>(mSampleRate.load(std::memory_order_acquire));
    mPlayheadFrames.store((clampedMs * sr) / 1000LL, std::memory_order_release);
}

int64_t AudioEngine::getCurrentPositionMs() const noexcept {
    const int64_t frames = mPlayheadFrames.load(std::memory_order_acquire);
    const int64_t sr = std::max<int64_t>(1, mSampleRate.load(std::memory_order_acquire));
    return (frames * 1000LL) / sr;
}

void AudioEngine::updateAtomicMax(std::atomic<float>& target, float value) noexcept {
    float prev = target.load(std::memory_order_relaxed);
    while (value > prev && !target.compare_exchange_weak(prev, value, std::memory_order_relaxed)) {
    }
}

int32_t AudioEngine::getPeakLevels(float* out, int32_t maxLen) noexcept {
    if (!out || maxLen <= 0) return 0;
    const int32_t count = std::min(maxLen, kPeakArraySize);
    if (count >= 1) out[0] = mMasterPeakL.exchange(0.0f, std::memory_order_relaxed);
    if (count >= 2) out[1] = mMasterPeakR.exchange(0.0f, std::memory_order_relaxed);

    for (int32_t i = 0; i < kMaxTracks && (2 + i) < count; ++i) {
        Track* track = mSlots[i].load(std::memory_order_acquire);
        out[2 + i] = track ? track->exchangePeak() : 0.0f;
    }
    return count;
}

std::vector<float> AudioEngine::getTrackWaveform(int32_t handle, int32_t buckets) {
    if (handle < 0 || handle >= kMaxTracks || buckets <= 0) return {};
    std::lock_guard<std::mutex> lock(mControlMutex);
    Track* track = mSlots[handle].load(std::memory_order_acquire);
    if (!track) return {};
    return track->computeWaveform(buckets);
}

void AudioEngine::setLatencyCompensationMs(int32_t ms) noexcept {
    mManualLatencyMs.store(std::clamp(ms, -250, 250), std::memory_order_relaxed);
}

void AudioEngine::setBluetoothLiveMode(bool enabled) noexcept {
    mBluetoothLiveMode.store(enabled, std::memory_order_release);
}

bool AudioEngine::startRecording(const std::string& outputPath) {
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (mRecording.load(std::memory_order_acquire)) {
        return false;
    }

    if (!mOutputStream || !mOutputStreamRunning.load(std::memory_order_acquire)) {
        if (!openOutputStreamLocked()) {
            return false;
        }
    }

    const int32_t sampleRate = mSampleRate.load(std::memory_order_acquire);
    mRecordRing.allocate(static_cast<size_t>(sampleRate) * 8U);
    mRecordRing.reset();
    mDroppedRecSamples.store(0, std::memory_order_relaxed);

    if (!mWavWriter.open(outputPath, sampleRate, 1)) {
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Failed to open WavWriter: %s", outputPath.c_str());
        return false;
    }

    const bool btLive = mBluetoothLiveMode.load(std::memory_order_acquire);
    oboe::AudioStreamBuilder inBuilder;
    inBuilder.setDirection(oboe::Direction::Input)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(btLive ? oboe::SharingMode::Shared : oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::I16)
        ->setChannelCount(oboe::ChannelCount::Mono)
        ->setSampleRate(sampleRate)
        ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
        ->setInputPreset(btLive ? oboe::InputPreset::VoiceCommunication : oboe::InputPreset::Generic)
        ->setDataCallback(&mInputCallback)
        ->setErrorCallback(&mInputCallback);

    oboe::Result result = inBuilder.openStream(mInputStream);
    if (result != oboe::Result::OK || !mInputStream) {
        __android_log_print(
            ANDROID_LOG_ERROR,
            kLogTag,
            "Failed to open input stream: %s",
            oboe::convertToText(result)
        );
        mWavWriter.finalize();
        mInputStream.reset();
        return false;
    }

    const auto inLatRes = mInputStream->calculateLatencyMillis();
    mDetectedInputLatencyMs = inLatRes ? std::max(0.0, inLatRes.value()) : 15.0;

    __android_log_print(
        ANDROID_LOG_INFO,
        kLogTag,
        "Input stream opened: sr=%d, sharing=%s, perf=%s, latency=%.2fms",
        mInputStream->getSampleRate(),
        oboe::convertToText(mInputStream->getSharingMode()),
        oboe::convertToText(mInputStream->getPerformanceMode()),
        mDetectedInputLatencyMs
    );

    mWriterRunning.store(true, std::memory_order_release);
    mWriterThread = std::thread(&AudioEngine::writerThreadLoop, this);

    mRecordStartFrame.store(mPlayheadFrames.load(std::memory_order_acquire), std::memory_order_release);
    mRecording.store(true, std::memory_order_release);

    result = mInputStream->requestStart();
    if (result != oboe::Result::OK) {
        __android_log_print(
            ANDROID_LOG_ERROR,
            kLogTag,
            "Failed to start input stream: %s",
            oboe::convertToText(result)
        );
        stopRecordingInternalLocked();
        return false;
    }

    // Overdubbing: automatically begin playback if paused
    if (!mPlaying.load(std::memory_order_acquire)) {
        mPlaying.store(true, std::memory_order_release);
    }

    return true;
}

void AudioEngine::stopRecordingInternalLocked() {
    mRecording.store(false, std::memory_order_release);
    if (mInputStream) {
        mInputStream->requestStop();
        mInputStream->close();
        mInputStream.reset();
    }
    mWriterRunning.store(false, std::memory_order_release);
    if (mWriterThread.joinable()) {
        mWriterThread.join();
    }
    mWavWriter.finalize();
}

int64_t AudioEngine::stopRecording() {
    std::lock_guard<std::mutex> lock(mControlMutex);
    if (!mRecording.load(std::memory_order_acquire) && !mWriterThread.joinable()) {
        return -1;
    }

    stopRecordingInternalLocked();

    const uint64_t dropped = mDroppedRecSamples.load(std::memory_order_relaxed);
    if (dropped > 0) {
        __android_log_print(
            ANDROID_LOG_WARN,
            kLogTag,
            "Recording ring buffer dropped %llu samples",
            static_cast<unsigned long long>(dropped)
        );
    }

    const int64_t sr = std::max<int64_t>(1, mSampleRate.load(std::memory_order_acquire));
    const int64_t startMs = (mRecordStartFrame.load(std::memory_order_acquire) * 1000LL) / sr;
    const int64_t totalLatencyMs = static_cast<int64_t>(
        std::llround(mDetectedOutputLatencyMs + mDetectedInputLatencyMs)
    ) + static_cast<int64_t>(mManualLatencyMs.load(std::memory_order_relaxed));

    return std::max<int64_t>(0, startMs - std::max<int64_t>(0, totalLatencyMs));
}

void AudioEngine::writerThreadLoop() {
    std::array<int16_t, 2048> chunk{};
    while (mWriterRunning.load(std::memory_order_acquire)) {
        bool drained = false;
        while (true) {
            const size_t read = mRecordRing.read(chunk.data(), chunk.size());
            if (read == 0) break;
            drained = true;
            mWavWriter.writeSamples(chunk.data(), read);
        }
        if (!drained) {
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
        }
    }

    // Final drain after stream stopped
    while (true) {
        const size_t read = mRecordRing.read(chunk.data(), chunk.size());
        if (read == 0) break;
        mWavWriter.writeSamples(chunk.data(), read);
    }
}

oboe::DataCallbackResult AudioEngine::onAudioReady(
    oboe::AudioStream* /*audioStream*/,
    void* audioData,
    int32_t numFrames
) {
    auto* out = static_cast<float*>(audioData);
    if (!out || numFrames <= 0) {
        mCallbackEpoch.fetch_add(1, std::memory_order_release);
        return oboe::DataCallbackResult::Continue;
    }

    if (!mPlaying.load(std::memory_order_acquire)) {
        std::memset(out, 0, static_cast<size_t>(numFrames) * 2U * sizeof(float));
        mCallbackEpoch.fetch_add(1, std::memory_order_release);
        return oboe::DataCallbackResult::Continue;
    }

    Track* activeTracks[kMaxTracks]{};
    bool anySolo = false;
    for (int32_t i = 0; i < kMaxTracks; ++i) {
        Track* t = mSlots[i].load(std::memory_order_acquire);
        activeTracks[i] = t;
        if (t && t->isSolo()) {
            anySolo = true;
        }
    }

    int64_t playhead = mPlayheadFrames.load(std::memory_order_acquire);
    int32_t framesProcessed = 0;
    float blockMaxL = 0.0f;
    float blockMaxR = 0.0f;

    while (framesProcessed < numFrames) {
        const int32_t chunkFrames = std::min(numFrames - framesProcessed, kScratchCapacity);
        std::memset(mMixL.data(), 0, static_cast<size_t>(chunkFrames) * sizeof(float));
        std::memset(mMixR.data(), 0, static_cast<size_t>(chunkFrames) * sizeof(float));

        for (int32_t i = 0; i < kMaxTracks; ++i) {
            Track* t = activeTracks[i];
            if (!t) continue;
            const bool audible = !t->isMuted() && (!anySolo || t->isSolo());
            if (!audible) continue;

            t->renderAdd(
                playhead,
                chunkFrames,
                mScratchL.data(),
                mScratchR.data(),
                mMixL.data(),
                mMixR.data()
            );
        }

        float* chunkOut = out + static_cast<size_t>(framesProcessed) * 2U;
        for (int32_t f = 0; f < chunkFrames; ++f) {
            const float l = softClip(mMixL[static_cast<size_t>(f)]);
            const float r = softClip(mMixR[static_cast<size_t>(f)]);
            chunkOut[static_cast<size_t>(f) * 2U] = l;
            chunkOut[static_cast<size_t>(f) * 2U + 1U] = r;

            const float absL = std::abs(l);
            const float absR = std::abs(r);
            if (absL > blockMaxL) blockMaxL = absL;
            if (absR > blockMaxR) blockMaxR = absR;
        }

        playhead += chunkFrames;
        framesProcessed += chunkFrames;
    }

    mPlayheadFrames.store(playhead, std::memory_order_release);
    if (blockMaxL > 0.0f) updateAtomicMax(mMasterPeakL, blockMaxL);
    if (blockMaxR > 0.0f) updateAtomicMax(mMasterPeakR, blockMaxR);

    mCallbackEpoch.fetch_add(1, std::memory_order_release);
    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::onErrorAfterClose(oboe::AudioStream* /*audioStream*/, oboe::Result error) {
    __android_log_print(
        ANDROID_LOG_WARN,
        kLogTag,
        "Output stream disconnected (%s); scheduling reopen",
        oboe::convertToText(error)
    );
    mOutputStreamRunning.store(false, std::memory_order_release);

    if (!mIntentionalClose.load(std::memory_order_acquire)) {
        std::thread([this]() {
            if (!mIntentionalClose.load(std::memory_order_acquire)) {
                openStreams();
            }
        }).detach();
    }
}

oboe::DataCallbackResult AudioEngine::InputCallback::onAudioReady(
    oboe::AudioStream* /*audioStream*/,
    void* audioData,
    int32_t numFrames
) {
    if (!mEngine.mRecording.load(std::memory_order_acquire) || !audioData || numFrames <= 0) {
        return oboe::DataCallbackResult::Continue;
    }

    const auto* samples = static_cast<const int16_t*>(audioData);
    const size_t count = static_cast<size_t>(numFrames);
    const size_t written = mEngine.mRecordRing.write(samples, count);
    if (written < count) {
        mEngine.mDroppedRecSamples.fetch_add(count - written, std::memory_order_relaxed);
    }
    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::InputCallback::onErrorAfterClose(
    oboe::AudioStream* /*audioStream*/,
    oboe::Result error
) {
    __android_log_print(
        ANDROID_LOG_WARN,
        kLogTag,
        "Input stream error after close: %s",
        oboe::convertToText(error)
    );
}

} // namespace lyricdaw
