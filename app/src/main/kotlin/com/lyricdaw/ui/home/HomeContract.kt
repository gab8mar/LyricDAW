package com.lyricdaw.ui.home

import android.net.Uri
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.TimeSignature

data class HomeUiState(
    val projects: List<Project> = emptyList(),
    val isLoading: Boolean = true,
    val showCreateDialog: Boolean = false,
    val renameTarget: Project? = null,
    val message: String? = null
)

sealed interface HomeIntent {
    data object ShowCreateDialog : HomeIntent
    data object DismissCreateDialog : HomeIntent
    data class CreateProject(
        val title: String,
        val bpm: Int,
        val timeSignature: TimeSignature
    ) : HomeIntent

    data class RequestRename(val project: Project) : HomeIntent
    data object DismissRenameDialog : HomeIntent
    data class RenameProject(val projectId: String, val newTitle: String) : HomeIntent
    data class DuplicateProject(val projectId: String) : HomeIntent
    data class DeleteProject(val projectId: String) : HomeIntent
    data class ExportProject(val projectId: String, val targetUri: Uri) : HomeIntent
    data class ImportProject(val sourceUri: Uri) : HomeIntent
    data object MessageShown : HomeIntent
}
