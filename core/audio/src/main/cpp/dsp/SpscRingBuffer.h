#pragma once

#include <algorithm>
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <vector>

namespace lyricdaw::dsp {

/**
 * Lock-free Single-Producer / Single-Consumer ring buffer for PCM16 samples.
 * Capacity is rounded up to a power of two in allocate() (never called on audio thread).
 */
class SpscRingBuffer {
public:
    void allocate(size_t minCapacity) {
        size_t cap = 1;
        while (cap < minCapacity) {
            cap <<= 1;
        }
        mBuffer.assign(cap, 0);
        mMask = cap - 1;
        mWritePos.store(0, std::memory_order_relaxed);
        mReadPos.store(0, std::memory_order_relaxed);
    }

    void reset() noexcept {
        mWritePos.store(0, std::memory_order_relaxed);
        mReadPos.store(0, std::memory_order_relaxed);
    }

    size_t write(const int16_t* data, size_t count) noexcept {
        if (mBuffer.empty() || count == 0) return 0;

        const size_t writePos = mWritePos.load(std::memory_order_relaxed);
        const size_t readPos = mReadPos.load(std::memory_order_acquire);
        const size_t capacity = mBuffer.size();
        const size_t used = writePos - readPos;
        const size_t available = (capacity >= used) ? (capacity - used) : 0;
        const size_t toWrite = std::min(count, available);
        if (toWrite == 0) return 0;

        const size_t startIdx = writePos & mMask;
        const size_t firstPart = std::min(toWrite, capacity - startIdx);
        std::memcpy(mBuffer.data() + startIdx, data, firstPart * sizeof(int16_t));
        if (toWrite > firstPart) {
            std::memcpy(mBuffer.data(), data + firstPart, (toWrite - firstPart) * sizeof(int16_t));
        }

        mWritePos.store(writePos + toWrite, std::memory_order_release);
        return toWrite;
    }

    size_t read(int16_t* out, size_t maxCount) noexcept {
        if (mBuffer.empty() || maxCount == 0) return 0;

        const size_t readPos = mReadPos.load(std::memory_order_relaxed);
        const size_t writePos = mWritePos.load(std::memory_order_acquire);
        const size_t available = writePos - readPos;
        const size_t toRead = std::min(maxCount, available);
        if (toRead == 0) return 0;

        const size_t capacity = mBuffer.size();
        const size_t startIdx = readPos & mMask;
        const size_t firstPart = std::min(toRead, capacity - startIdx);
        std::memcpy(out, mBuffer.data() + startIdx, firstPart * sizeof(int16_t));
        if (toRead > firstPart) {
            std::memcpy(out + firstPart, mBuffer.data(), (toRead - firstPart) * sizeof(int16_t));
        }

        mReadPos.store(readPos + toRead, std::memory_order_release);
        return toRead;
    }

private:
    std::vector<int16_t> mBuffer;
    size_t mMask = 0;
    std::atomic<size_t> mWritePos{0};
    std::atomic<size_t> mReadPos{0};
};

} // namespace lyricdaw::dsp
