package com.lyricdaw.ui.home

import android.net.Uri
import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.model.VirtualStudioWithMembers
import com.lyricdaw.ui.studio.PendingShare
import com.lyricdaw.util.UpdateInfo
import java.io.File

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
    val isExporting: Boolean = false,
    val exportError: String? = null,
    val showCreateDialog: Boolean = false,
    val showCreateStudioDialog: Boolean = false,
    val showStudiosHubDialog: Boolean = false,
    val showInviteDialog: Boolean = false,
    val showEditProfileDialog: Boolean = false,
    val showUpdateDialog: Boolean = false,
    val showSupportDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateProgress: Float = 0f,
    val updateInfo: UpdateInfo? = null,
    val updateError: String? = null,
    val pendingInstallApk: File? = null,
    val manageStudioId: String? = null,
    val renameTarget: Project? = null,
    val moveTarget: Project? = null,
    val copyTarget: Project? = null,
    val shareTarget: Project? = null,
    val pendingShare: PendingShare? = null,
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
    data class CreateStudio(val name: String, val isPublic: Boolean) : HomeIntent
    data class SetStudioVisibility(val studioId: String, val isPublic: Boolean) : HomeIntent
    data class DeleteStudio(val studioId: String) : HomeIntent

    data object OpenStudiosHub : HomeIntent
    data object DismissStudiosHub : HomeIntent

    data class OpenManageStudio(val studioId: String) : HomeIntent
    data object DismissManageStudio : HomeIntent
    data object OpenInviteDialog : HomeIntent
    data object DismissInviteDialog : HomeIntent
    data class InviteUser(
        val studioId: String?,
        val newStudioName: String?,
        val username: String,
        val role: CreatorRole,
        val canEdit: Boolean
    ) : HomeIntent
    data class AddStudioMember(
        val studioId: String,
        val username: String,
        val role: CreatorRole,
        val canEdit: Boolean
    ) : HomeIntent
    data class RemoveStudioMember(val memberId: String) : HomeIntent

    data object OpenEditProfile : HomeIntent
    data object DismissEditProfile : HomeIntent
    data class UpdateProfile(val username: String, val roles: Set<CreatorRole>) : HomeIntent
    data class UpdateProfilePhoto(val imageUri: Uri) : HomeIntent
    data object SignOut : HomeIntent

    data object OpenUpdateDialog : HomeIntent
    data object DismissUpdateDialog : HomeIntent
    data object CheckForUpdates : HomeIntent
    data object DownloadAndInstallUpdate : HomeIntent
    data object InstallApkHandled : HomeIntent
    data object OpenSupportDialog : HomeIntent
    data object DismissSupportDialog : HomeIntent

    data class RequestRename(val project: Project) : HomeIntent
    data object DismissRenameDialog : HomeIntent
    data class RenameProject(val projectId: String, val newTitle: String) : HomeIntent

    data class RequestMove(val project: Project) : HomeIntent
    data object DismissMoveDialog : HomeIntent
    data class MoveProjectToStudio(val projectId: String, val targetStudioId: String?) : HomeIntent

    data class RequestCopy(val project: Project) : HomeIntent
    data object DismissCopyDialog : HomeIntent
    data class CopyProjectToStudio(val projectId: String, val targetStudioId: String?) : HomeIntent

    data class RequestShare(val project: Project) : HomeIntent
    data object DismissShareDialog : HomeIntent
    data class ShareProjectZip(val projectId: String) : HomeIntent
    data class SaveProjectZipLocal(val projectId: String, val targetUri: Uri) : HomeIntent
    data class ShareProjectAudio(val projectId: String) : HomeIntent
    data class SaveProjectAudioLocal(val projectId: String, val targetUri: Uri) : HomeIntent
    data class ShareProjectMp4(val projectId: String, val imageUri: Uri?) : HomeIntent
    data class SaveProjectMp4Local(val projectId: String, val imageUri: Uri?, val targetUri: Uri) : HomeIntent
    data object ShareHandled : HomeIntent

    data class DeleteProject(val projectId: String) : HomeIntent
    data class ImportProject(val sourceUri: Uri) : HomeIntent
    data object NavigationConsumed : HomeIntent
    data object MessageShown : HomeIntent
}
