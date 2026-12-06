package com.lyricdaw.core.database.storage

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectFileStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val projectsRoot: File
        get() = File(context.filesDir, "projects")

    val cacheDir: File
        get() = context.cacheDir

    fun projectDir(projectId: String): File {
        require(projectId.isNotBlank() && !projectId.contains('/') && !projectId.contains('\\') && !projectId.contains("..")) {
            "Invalid projectId: $projectId"
        }
        return File(projectsRoot, projectId)
    }

    fun audioDir(projectId: String): File = File(projectDir(projectId), AUDIO_SUBDIR)

    fun resolveRelative(projectId: String, relativePath: String): File {
        val base = projectDir(projectId).canonicalFile
        val target = File(base, relativePath).canonicalFile
        val basePath = base.path
        val targetPath = target.path
        require(targetPath == basePath || targetPath.startsWith(basePath + File.separator)) {
            "Path escapes project directory: $relativePath"
        }
        return target
    }

    fun newRecordingRelativePath(): String = "$AUDIO_SUBDIR/${UUID.randomUUID()}.wav"

    fun newRecordingFile(projectId: String): Pair<String, File> {
        val dir = audioDir(projectId)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val relPath = newRecordingRelativePath()
        return relPath to resolveRelative(projectId, relPath)
    }

    fun deleteFile(projectId: String, relativePath: String): Boolean {
        val file = runCatching { resolveRelative(projectId, relativePath) }.getOrNull() ?: return false
        return if (file.exists()) file.delete() else false
    }

    fun deleteProject(projectId: String): Boolean {
        val dir = runCatching { projectDir(projectId) }.getOrNull() ?: return false
        return if (dir.exists()) dir.deleteRecursively() else true
    }

    companion object {
        const val AUDIO_SUBDIR = "audio"
    }
}
