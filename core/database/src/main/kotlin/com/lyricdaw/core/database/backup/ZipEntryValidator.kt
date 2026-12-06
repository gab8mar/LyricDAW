package com.lyricdaw.core.database.backup

object ZipEntryValidator {
    private const val AUDIO_PREFIX = "audio/"

    /**
     * Validates a ZIP entry path for audio assets.
     * Accepts only single-segment `.wav` filenames directly under `audio/`,
     * rejecting path traversal (`..`), backslashes, absolute paths, and non-WAV extensions.
     */
    fun safeAudioFileName(entryName: String): String? {
        if (entryName.isBlank()) return null
        if (entryName.startsWith("/") || entryName.startsWith("\\")) return null
        if (entryName.contains('\\') || entryName.contains("..")) return null
        if (!entryName.startsWith(AUDIO_PREFIX)) return null

        val fileName = entryName.removePrefix(AUDIO_PREFIX)
        if (fileName.isEmpty() || fileName.contains('/')) return null
        if (fileName.startsWith(".")) return null
        if (!fileName.endsWith(".wav", ignoreCase = true)) return null

        return fileName
    }
}
