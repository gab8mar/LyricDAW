package com.lyricdaw.core.database.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.lyricdaw.core.database.LyricDawDatabase
import com.lyricdaw.core.database.dao.LyricBlockDao
import com.lyricdaw.core.database.dao.ProjectDao
import com.lyricdaw.core.database.dao.TrackDao
import com.lyricdaw.core.database.mapper.toDomain
import com.lyricdaw.core.database.mapper.toEntity
import com.lyricdaw.core.database.storage.ProjectFileStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectZipBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: LyricDawDatabase,
    private val projectDao: ProjectDao,
    private val trackDao: TrackDao,
    private val lyricBlockDao: LyricBlockDao,
    private val fileStorage: ProjectFileStorage,
    private val json: Json
) {
    private val contentResolver: ContentResolver
        get() = context.contentResolver

    suspend fun export(projectId: String, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val rawOut = contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Cannot open target URI for writing: $targetUri")
            writeProjectZip(projectId, rawOut)
        }
    }

    suspend fun exportToFile(projectId: String, targetFile: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { out ->
                writeProjectZip(projectId, out)
            }
        }
    }

    private suspend fun writeProjectZip(projectId: String, rawOut: OutputStream) {
        val content = projectDao.getWithContent(projectId)?.toDomain(json)
            ?: throw IllegalStateException("Project not found: $projectId")

        val backup = content.toBackupDto()
        val manifestBytes = json.encodeToString(backup).toByteArray(Charsets.UTF_8)

        ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
            zos.putNextEntry(ZipEntry(ProjectBackup.MANIFEST_ENTRY_NAME))
            zos.write(manifestBytes)
            zos.closeEntry()

            val addedEntryNames = mutableSetOf<String>()
            for (track in content.tracks) {
                val audioFile = runCatching {
                    fileStorage.resolveRelative(projectId, track.filePath)
                }.getOrNull() ?: continue
                if (!audioFile.exists() || !audioFile.isFile) continue

                val entryName = "${ProjectFileStorage.AUDIO_SUBDIR}/${audioFile.name}"
                if (!addedEntryNames.add(entryName)) continue

                zos.putNextEntry(ZipEntry(entryName))
                audioFile.inputStream().buffered().use { input ->
                    input.copyTo(zos)
                }
                zos.closeEntry()
            }
        }
    }

    suspend fun import(sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val tempDir = File(fileStorage.cacheDir, "lyricdaw_import_${UUID.randomUUID()}")
        val newProjectId = UUID.randomUUID().toString()
        try {
            val result = runCatching {
                tempDir.mkdirs()

                val rawIn = contentResolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("Cannot open source URI for reading: $sourceUri")

                var manifestJson: String? = null
                val extractedWavFiles = mutableMapOf<String, File>()

                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            when {
                                entry.name == ProjectBackup.MANIFEST_ENTRY_NAME -> {
                                    manifestJson = readBoundedUtf8(zis, MAX_MANIFEST_BYTES)
                                }

                                else -> {
                                    val safeName = ZipEntryValidator.safeAudioFileName(entry.name)
                                    if (safeName != null) {
                                        val tempFile = File(tempDir, safeName)
                                        BufferedOutputStream(tempFile.outputStream()).use { out ->
                                            zis.copyTo(out)
                                        }
                                        extractedWavFiles[safeName] = tempFile
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }

                val rawManifest = manifestJson
                    ?: throw IllegalArgumentException("Missing ${ProjectBackup.MANIFEST_ENTRY_NAME} in archive")

                val backup = json.decodeFromString<ProjectBackup>(rawManifest)
                require(backup.formatVersion in 1..ProjectBackup.CURRENT_FORMAT_VERSION) {
                    "Unsupported backup formatVersion: ${backup.formatVersion}"
                }

                val now = System.currentTimeMillis()
                val newProject = backup.project.toDomain(newId = newProjectId, now = now)
                val destAudioDir = fileStorage.audioDir(newProjectId)
                destAudioDir.mkdirs()

                val trackIdMap = mutableMapOf<String, String>()
                val newTracks = backup.tracks.map { trackDto ->
                    val newTrackId = UUID.randomUUID().toString()
                    trackIdMap[trackDto.id] = newTrackId

                    val expectedFileName = File(trackDto.filePath).name
                    val extracted = extractedWavFiles[expectedFileName]
                    val finalFileName = if (extracted != null && extracted.exists()) {
                        val destRel = "${ProjectFileStorage.AUDIO_SUBDIR}/$expectedFileName"
                        val destFile = fileStorage.resolveRelative(newProjectId, destRel)
                        extracted.copyTo(destFile, overwrite = true)
                        destRel
                    } else {
                        trackDto.filePath
                    }

                    trackDto.toDomain(
                        newTrackId = newTrackId,
                        newProjectId = newProjectId,
                        resolvedRelativePath = finalFileName
                    )
                }

                val newLyrics = backup.lyrics.map { lyricDto ->
                    lyricDto.toDomain(
                        newBlockId = UUID.randomUUID().toString(),
                        newProjectId = newProjectId,
                        remappedTrackId = lyricDto.trackId?.let { oldId -> trackIdMap[oldId] }
                    )
                }

                database.withTransaction {
                    projectDao.upsert(newProject.toEntity())
                    if (newTracks.isNotEmpty()) {
                        trackDao.upsertAll(newTracks.map { it.toEntity(json) })
                    }
                    if (newLyrics.isNotEmpty()) {
                        lyricBlockDao.upsertAll(newLyrics.map { it.toEntity() })
                    }
                }

                newProjectId
            }

            if (result.isFailure) {
                fileStorage.deleteProject(newProjectId)
            }
            result
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun readBoundedUtf8(zis: ZipInputStream, maxBytes: Int): String {
        val baos = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zis.read(buffer)
            if (read <= 0) break
            total += read
            require(total <= maxBytes) { "project.json exceeds maximum allowed size ($maxBytes bytes)" }
            baos.write(buffer, 0, read)
        }
        return baos.toString(Charsets.UTF_8.name())
    }

    companion object {
        private const val MAX_MANIFEST_BYTES = 10 * 1024 * 1024
    }
}
