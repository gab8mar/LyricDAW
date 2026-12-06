package com.lyricdaw.ui.home

import android.net.Uri
import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.model.VirtualStudioWithMembers

sealed interface StudioFilter {
    data object All : StudioFilter
    data object Personal : StudioFilter
    data class Studio(val studioId: String) : StudioFilter
}

data class HomeUiState(
    val profile: UserProfile? = null,
    val studios: List<VirtualStudioWithMembers> = emptyList(),
    val projects: List<Project> = emptyList(),
    val activeFilter: StudioFilter = StudioFilter.All,
    val isLoading: Boolean = true,
    val isCreatingProject: Boolean = false,
    val showCreateDialog: Boolean = false,
    val showCreateStudioDialog: Boolean = false,
    val showInviteDialog: Boolean = false,
    val showEditProfileDialog: Boolean = false,
    val manageStudioId: String? = null,
    val renameTarget: Project? = null,
    val moveTarget: Project? = null,
    val copyTarget: Project? = null,
    val pendingOpenProjectId: String? = null,
    val message: String? = null
)

sealed interface HomeIntent {
    data class SelectFilter(val filter: StudioFilter) : HomeIntent

    data object ShowCreateDialog : HomeIntent
    data object DismissCreateDialog : HomeIntent
    data class CreateProject(
        val title: String,
        val bpm: Int,
        val timeSignature: TimeSignature,
        val studioId: String?,
        val optionalAudioUri: Uri?
    ) : HomeIntent

    data object ShowCreateStudioDialog : HomeIntent
    data object DismissCreateStudioDialog : HomeIntent
    data class CreateStudio(val name: String) : HomeIntent
    data class DeleteStudio(val studioId: String) : HomeIntent

    data class OpenManageStudio(val studioId: String) : HomeIntent
    data object DismissManageStudio : HomeIntent
    data object OpenInviteDialog : HomeIntent
    data object DismissInviteDialog : HomeIntent
    data class InviteUser(
        val studioId: String?,
        val newStudioName: String?,
        val username: String,
        val role: CreatorRole
    ) : HomeIntent
    data class AddStudioMember(
        val studioId: String,
        val username: String,
        val role: CreatorRole
    ) : HomeIntent
    data class RemoveStudioMember(val memberId: String) : HomeIntent

    data object OpenEditProfile : HomeIntent
    data object DismissEditProfile : HomeIntent
    data class UpdateProfile(val username: String, val roles: Set<CreatorRole>) : HomeIntent
    data class UpdateProfilePhoto(val imageUri: Uri) : HomeIntent
    data object SignOut : HomeIntent

    data class RequestRename(val project: Project) : HomeIntent
    data object DismissRenameDialog : HomeIntent
    data class RenameProject(val projectId: String, val newTitle: String) : HomeIntent

    data class RequestMove(val project: Project) : HomeIntent
    data object DismissMoveDialog : HomeIntent
    data class MoveProjectToStudio(val projectId: String, val targetStudioId: String?) : HomeIntent

    data class RequestCopy(val project: Project) : HomeIntent
    data object DismissCopyDialog : HomeIntent
    data class CopyProjectToStudio(val projectId: String, val targetStudioId: String?) : HomeIntent

    data class DeleteProject(val projectId: String) : HomeIntent
    data class ExportProject(val projectId: String, val targetUri: Uri) : HomeIntent
    data class ImportProject(val sourceUri: Uri) : HomeIntent
    data object NavigationConsumed : HomeIntent
    data object MessageShown : HomeIntent
}
