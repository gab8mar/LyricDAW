package com.lyricdaw.core.audio.timing

import kotlin.math.floor
import kotlin.math.roundToLong

data class BarBeat(
    val bar: Int,
    val beat: Int,
    val tick: Int
)

object MusicalTimeConverter {

    const val DEFAULT_TICKS_PER_BEAT = 960

    fun msPerBeat(bpm: Int): Double {
        require(bpm > 0) { "BPM must be positive, got $bpm" }
        return 60_000.0 / bpm.toDouble()
    }

    fun msPerBar(bpm: Int, numerator: Int): Double {
        require(numerator > 0) { "Time signature numerator must be positive, got $numerator" }
        return msPerBeat(bpm) * numerator.toDouble()
    }

    fun beatsToMs(beats: Double, bpm: Int): Long {
        require(beats >= 0.0) { "beats must be non-negative, got $beats" }
        return (beats * msPerBeat(bpm)).roundToLong()
    }

    fun msToBeats(ms: Long, bpm: Int): Double {
        require(ms >= 0L) { "ms must be non-negative, got $ms" }
        return ms.toDouble() / msPerBeat(bpm)
    }

    fun msToSamples(ms: Long, sampleRate: Int): Long {
        require(sampleRate > 0) { "sampleRate must be positive, got $sampleRate" }
        return (ms.toDouble() * sampleRate.toDouble() / 1_000.0).roundToLong()
    }

    fun samplesToMs(samples: Long, sampleRate: Int): Long {
        require(sampleRate > 0) { "sampleRate must be positive, got $sampleRate" }
        return (samples.toDouble() * 1_000.0 / sampleRate.toDouble()).roundToLong()
    }

    /**
     * Converts a millisecond position to 1-based (bar, beat, tick).
     */
    fun barBeatAt(
        ms: Long,
        bpm: Int,
        numerator: Int,
        ticksPerBeat: Int = DEFAULT_TICKS_PER_BEAT
    ): BarBeat {
        require(ms >= 0L) { "ms must be non-negative, got $ms" }
        require(numerator > 0) { "numerator must be positive, got $numerator" }
        require(ticksPerBeat > 0) { "ticksPerBeat must be positive, got $ticksPerBeat" }

        val totalBeats = msToBeats(ms, bpm)
        val totalWholeBeats = floor(totalBeats).toLong()
        val bar = (totalWholeBeats / numerator).toInt() + 1
        val beat = (totalWholeBeats % numerator).toInt() + 1
        val fractionalBeat = totalBeats - totalWholeBeats.toDouble()
        val tick = (fractionalBeat * ticksPerBeat).roundToLong().toInt()
            .coerceIn(0, ticksPerBeat - 1)

        return BarBeat(bar = bar, beat = beat, tick = tick)
    }

    /**
     * Snaps a timestamp in milliseconds to the nearest grid line defined by
     * `subdivisionPerBeat` (e.g. 1 = quarter note, 2 = eighth note, 4 = sixteenth note).
     */
    fun snapToGrid(ms: Long, bpm: Int, subdivisionPerBeat: Int = 1): Long {
        require(subdivisionPerBeat > 0) {
            "subdivisionPerBeat must be positive, got $subdivisionPerBeat"
        }
        val clampedMs = ms.coerceAtLeast(0L)
        val stepMs = msPerBeat(bpm) / subdivisionPerBeat.toDouble()
        val snappedStep = (clampedMs.toDouble() / stepMs).roundToLong()
        return (snappedStep.toDouble() * stepMs).roundToLong()
    }

    /**
     * Generates grid line timestamps (ms) in `[rangeStartMs, rangeEndMs]`.
     */
    fun gridLinesMs(
        rangeStartMs: Long,
        rangeEndMs: Long,
        bpm: Int,
        numerator: Int,
        subdivisionPerBeat: Int = 1
    ): List<Long> {
        require(numerator > 0) { "numerator must be positive, got $numerator" }
        require(subdivisionPerBeat > 0) {
            "subdivisionPerBeat must be positive, got $subdivisionPerBeat"
        }
        if (rangeEndMs < rangeStartMs) return emptyList()

        val start = rangeStartMs.coerceAtLeast(0L)
        val stepMs = msPerBeat(bpm) / subdivisionPerBeat.toDouble()
        val firstIndex = kotlin.math.ceil(start.toDouble() / stepMs).toLong().coerceAtLeast(0L)
        val lastIndex = floor(rangeEndMs.toDouble() / stepMs).toLong()
        if (lastIndex < firstIndex) return emptyList()

        val result = ArrayList<Long>((lastIndex - firstIndex + 1).toInt().coerceAtMost(10_000))
        var idx = firstIndex
        while (idx <= lastIndex) {
            result += (idx.toDouble() * stepMs).roundToLong()
            idx++
        }
        return result
    }
}
