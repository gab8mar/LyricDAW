package com.lyricdaw.core.audio.analysis

import kotlin.math.roundToInt

data class AudioAnalysisResult(
    val bpm: Int,
    val musicalKey: String,
    val durationMs: Long,
    val confidence: Float
)

object MusicalKeyFormatter {
    private val NOTE_NAMES = listOf(
        "C", "C#", "D", "Eb", "E", "F",
        "F#", "G", "Ab", "A", "Bb", "B"
    )

    fun format(keyIndex: Int, isMinor: Boolean): String {
        val safeIndex = ((keyIndex % NOTE_NAMES.size) + NOTE_NAMES.size) % NOTE_NAMES.size
        val mode = if (isMinor) "Minor" else "Major"
        return "${NOTE_NAMES[safeIndex]} $mode"
    }

    fun fromNativeArray(values: FloatArray): AudioAnalysisResult? {
        if (values.size < 5) return null
        val bpm = values[0].roundToInt().coerceIn(40, 240)
        val keyIndex = values[1].roundToInt()
        val isMinor = values[2] >= 0.5f
        val durationMs = values[3].toLong().coerceAtLeast(0L)
        val confidence = values[4].coerceIn(0f, 1f)
        return AudioAnalysisResult(
            bpm = bpm,
            musicalKey = format(keyIndex, isMinor),
            durationMs = durationMs,
            confidence = confidence
        )
    }
}
