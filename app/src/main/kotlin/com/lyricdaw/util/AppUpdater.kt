package com.lyricdaw.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class UpdateInfo(
    val latestTag: String,
    val latestVersion: String,
    val isUpdateAvailable: Boolean,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long
)

@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun checkLatestRelease(currentVersion: String): Result<UpdateInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "LyricDAW-Android")
                }

                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        throw IllegalStateException("GitHub respondió HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name", "").ifBlank {
                        throw IllegalStateException("Release sin etiqueta válida")
                    }
                    val cleanLatest = tagName.trim().removePrefix("v").removePrefix("V")
                    val notes = json.optString("body", "").trim()

                    var apkUrl: String? = null
                    var apkSize = 0L
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val item = assets.getJSONObject(i)
                            val name = item.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = item.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                                apkSize = item.optLong("size", 0L)
                                break
                            }
                        }
                    }

                    UpdateInfo(
                        latestTag = tagName,
                        latestVersion = cleanLatest,
                        isUpdateAvailable = compareVersions(cleanLatest, currentVersion) > 0,
                        releaseNotes = notes,
                        apkDownloadUrl = apkUrl,
                        apkSizeBytes = apkSize
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
            val destFile = File(updatesDir, "LyricDAW-update.apk")
            if (destFile.exists()) destFile.delete()

            var currentUrl = downloadUrl
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 6) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "LyricDAW-Android")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IllegalStateException("Redirección sin destino")
                    }
                    currentUrl = location
                    redirects++
                } else {
                    break
                }
            }

            val activeConn = conn ?: throw IllegalStateException("No se pudo conectar")
            try {
                if (activeConn.responseCode !in 200..299) {
                    throw IllegalStateException("Error al descargar APK (HTTP ${activeConn.responseCode})")
                }
                val totalBytes = activeConn.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(16_384)
                BufferedInputStream(activeConn.inputStream).use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                require(destFile.length() > 0L) { "El APK descargado está vacío" }
                onProgress(1f)
                destFile
            } finally {
                activeConn.disconnect()
            }
        }
    }

    fun installApk(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    companion object {
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/gab8mar/LyricDAW/releases/latest"

        internal fun compareVersions(a: String, b: String): Int {
            val partsA = parseNumericParts(a)
            val partsB = parseNumericParts(b)
            val maxLen = maxOf(partsA.size, partsB.size)
            for (i in 0 until maxLen) {
                val va = partsA.getOrElse(i) { 0 }
                val vb = partsB.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }

        private fun parseNumericParts(version: String): List<Int> =
            version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
    }
}
