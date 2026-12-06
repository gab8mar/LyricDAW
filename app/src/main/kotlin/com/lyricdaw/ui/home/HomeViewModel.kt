package com.lyricdaw.ui.home

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricdaw.core.audio.AudioEngine
import com.lyricdaw.core.audio.importer.AudioImporter
import com.lyricdaw.core.database.backup.ProjectZipBackup
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.Track
import com.lyricdaw.core.database.repository.ProjectRepository
import com.lyricdaw.core.database.repository.UserStudioRepository
import com.lyricdaw.core.database.storage.ProjectFileStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectRepository: ProjectRepository,
    private val userStudioRepository: UserStudioRepository,
    private val projectZipBackup: ProjectZipBackup,
    private val fileStorage: ProjectFileStorage,
    private val audioImporter: AudioImporter,
    private val audioEngine: AudioEngine
) : ViewModel() {

    private data class LocalState(
        val activeFilter: StudioFilter = StudioFilter.All,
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

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<HomeUiState> = combine(
        userStudioRepository.observeProfile(),
        userStudioRepository.observeStudios(),
        projectRepository.observeProjects(),
        localState
    ) { profile, studios, projects, local ->
        HomeUiState(
            profile = profile,
            studios = studios,
            projects = projects,
            activeFilter = local.activeFilter,
            isLoading = false,
            isCreatingProject = local.isCreatingProject,
            showCreateDialog = local.showCreateDialog,
            showCreateStudioDialog = local.showCreateStudioDialog,
            showInviteDialog = local.showInviteDialog,
            showEditProfileDialog = local.showEditProfileDialog,
            manageStudioId = local.manageStudioId,
            renameTarget = local.renameTarget,
            moveTarget = local.moveTarget,
            copyTarget = local.copyTarget,
            pendingOpenProjectId = local.pendingOpenProjectId,
            message = local.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(isLoading = true)
    )

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            is HomeIntent.SelectFilter -> {
                localState.update { it.copy(activeFilter = intent.filter) }
            }

            HomeIntent.ShowCreateDialog -> {
                localState.update { it.copy(showCreateDialog = true) }
            }

            HomeIntent.DismissCreateDialog -> {
                localState.update { it.copy(showCreateDialog = false) }
            }

            is HomeIntent.CreateProject -> createProjectAndOpen(intent)

            HomeIntent.ShowCreateStudioDialog -> {
                localState.update { it.copy(showCreateStudioDialog = true) }
            }

            HomeIntent.DismissCreateStudioDialog -> {
                localState.update { it.copy(showCreateStudioDialog = false) }
            }

            is HomeIntent.CreateStudio -> {
                viewModelScope.launch {
                    val owner = uiState.value.profile?.username ?: "Creador"
                    runCatching {
                        userStudioRepository.createStudio(intent.name, owner)
                    }.onSuccess { newStudioId ->
                        localState.update {
                            it.copy(
                                showCreateStudioDialog = false,
                                activeFilter = StudioFilter.Studio(newStudioId),
                                message = "Estudio virtual creado"
                            )
                        }
                    }.onFailure { err ->
                        localState.update {
                            it.copy(message = err.message ?: "Error al crear estudio")
                        }
                    }
                }
            }

            is HomeIntent.DeleteStudio -> {
                viewModelScope.launch {
                    runCatching {
                        userStudioRepository.deleteStudio(intent.studioId)
                    }.onSuccess {
                        localState.update {
                            it.copy(
                                manageStudioId = null,
                                activeFilter = StudioFilter.All,
                                message = "Estudio eliminado (sus proyectos pasaron a Personal)"
                            )
                        }
                    }.onFailure { err ->
                        localState.update {
                            it.copy(message = err.message ?: "No se pudo eliminar el estudio")
                        }
                    }
                }
            }

            is HomeIntent.OpenManageStudio -> {
                localState.update { it.copy(manageStudioId = intent.studioId) }
            }

            HomeIntent.DismissManageStudio -> {
                localState.update { it.copy(manageStudioId = null) }
            }

            HomeIntent.OpenInviteDialog -> {
                localState.update { it.copy(showInviteDialog = true) }
            }

            HomeIntent.DismissInviteDialog -> {
                localState.update { it.copy(showInviteDialog = false) }
            }

            is HomeIntent.InviteUser -> {
                viewModelScope.launch {
                    runCatching {
                        val owner = uiState.value.profile?.username ?: "Creador"
                        val targetStudioId = intent.studioId ?: userStudioRepository.createStudio(
                            name = intent.newStudioName?.trim().orEmpty().ifEmpty { "Estudio Colaborativo" },
                            ownerUsername = owner
                        )
                        userStudioRepository.addMember(targetStudioId, intent.username, intent.role)
                    }.onSuccess {
                        localState.update {
                            it.copy(
                                showInviteDialog = false,
                                message = "Usuario invitado al estudio"
                            )
                        }
                    }.onFailure { err ->
                        localState.update {
                            it.copy(message = err.message ?: "No se pudo invitar al usuario")
                        }
                    }
                }
            }

            is HomeIntent.AddStudioMember -> {
                viewModelScope.launch {
                    runCatching {
                        userStudioRepository.addMember(intent.studioId, intent.username, intent.role)
                    }.onSuccess {
                        localState.update { it.copy(message = "Colaborador agregado") }
                    }.onFailure { err ->
                        localState.update { it.copy(message = err.message ?: "Error al agregar usuario") }
                    }
                }
            }

            is HomeIntent.RemoveStudioMember -> {
                viewModelScope.launch {
                    userStudioRepository.removeMember(intent.memberId)
                }
            }

            HomeIntent.OpenEditProfile -> {
                localState.update { it.copy(showEditProfileDialog = true) }
            }

            HomeIntent.DismissEditProfile -> {
                localState.update { it.copy(showEditProfileDialog = false) }
            }

            is HomeIntent.UpdateProfile -> {
                viewModelScope.launch {
                    runCatching {
                        val currentEmail = uiState.value.profile?.googleEmail
                        userStudioRepository.saveProfile(
                            username = intent.username,
                            googleEmail = currentEmail,
                            roles = intent.roles
                        )
                    }.onSuccess {
                        localState.update {
                            it.copy(showEditProfileDialog = false, message = "Perfil actualizado")
                        }
                    }.onFailure { err ->
                        localState.update {
                            it.copy(message = err.message ?: "Error al actualizar perfil")
                        }
                    }
                }
            }

            is HomeIntent.UpdateProfilePhoto -> {
                viewModelScope.launch {
                    runCatching {
                        val oldPath = uiState.value.profile?.avatarPath
                        val avatarFile = File(context.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(intent.imageUri)?.use { input ->
                                avatarFile.outputStream().use { out -> input.copyTo(out) }
                            } ?: throw IllegalStateException("No se pudo leer la imagen")
                            if (!oldPath.isNullOrBlank()) {
                                runCatching { File(oldPath).delete() }
                            }
                        }
                        userStudioRepository.updateAvatar(avatarFile.absolutePath)
                    }.onSuccess {
                        localState.update { it.copy(message = "Foto de perfil actualizada") }
                    }.onFailure { err ->
                        localState.update { it.copy(message = err.message ?: "No se pudo cambiar la foto") }
                    }
                }
            }

            HomeIntent.SignOut -> {
                viewModelScope.launch {
                    userStudioRepository.signOut()
                }
            }

            is HomeIntent.RequestRename -> {
                localState.update { it.copy(renameTarget = intent.project) }
            }

            HomeIntent.DismissRenameDialog -> {
                localState.update { it.copy(renameTarget = null) }
            }

            is HomeIntent.RenameProject -> {
                viewModelScope.launch {
                    runCatching {
                        projectRepository.renameProject(intent.projectId, intent.newTitle)
                    }.onSuccess {
                        localState.update {
                            it.copy(renameTarget = null, message = "Proyecto renombrado")
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(message = error.message ?: "Error al renombrar")
                        }
                    }
                }
            }

            is HomeIntent.RequestMove -> {
                localState.update { it.copy(moveTarget = intent.project) }
            }

            HomeIntent.DismissMoveDialog -> {
                localState.update { it.copy(moveTarget = null) }
            }

            is HomeIntent.MoveProjectToStudio -> {
                viewModelScope.launch {
                    runCatching {
                        projectRepository.moveProjectToStudio(intent.projectId, intent.targetStudioId)
                    }.onSuccess {
                        localState.update {
                            it.copy(moveTarget = null, message = "Proyecto movido de estudio")
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(message = error.message ?: "Error al mover proyecto")
                        }
                    }
                }
            }

            is HomeIntent.RequestCopy -> {
                localState.update { it.copy(copyTarget = intent.project) }
            }

            HomeIntent.DismissCopyDialog -> {
                localState.update { it.copy(copyTarget = null) }
            }

            is HomeIntent.CopyProjectToStudio -> {
                viewModelScope.launch {
                    runCatching {
                        projectRepository.duplicateProject(
                            projectId = intent.projectId,
                            targetStudioId = intent.targetStudioId,
                            useSourceStudio = false
                        )
                    }.onSuccess {
                        localState.update {
                            it.copy(copyTarget = null, message = "Proyecto copiado")
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(message = error.message ?: "Error al copiar proyecto")
                        }
                    }
                }
            }

            is HomeIntent.DeleteProject -> {
                viewModelScope.launch {
                    runCatching {
                        projectRepository.deleteProject(intent.projectId)
                    }.onSuccess {
                        localState.update { it.copy(message = "Proyecto eliminado") }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(message = error.message ?: "Error al eliminar")
                        }
                    }
                }
            }

            is HomeIntent.ExportProject -> {
                viewModelScope.launch {
                    projectZipBackup.export(intent.projectId, intent.targetUri)
                        .onSuccess {
                            localState.update { it.copy(message = "Proyecto exportado en .zip") }
                        }
                        .onFailure { error ->
                            localState.update {
                                it.copy(message = error.message ?: "Error al exportar .zip")
                            }
                        }
                }
            }

            is HomeIntent.ImportProject -> {
                viewModelScope.launch {
                    projectZipBackup.import(intent.sourceUri)
                        .onSuccess {
                            localState.update { it.copy(message = "Proyecto importado en Personal") }
                        }
                        .onFailure { error ->
                            localState.update {
                                it.copy(message = error.message ?: "Error al importar .zip")
                            }
                        }
                }
            }

            HomeIntent.NavigationConsumed -> {
                localState.update { it.copy(pendingOpenProjectId = null) }
            }

            HomeIntent.MessageShown -> {
                localState.update { it.copy(message = null) }
            }
        }
    }

    private fun createProjectAndOpen(intent: HomeIntent.CreateProject) {
        viewModelScope.launch {
            localState.update { it.copy(isCreatingProject = true) }
            runCatching {
                val newProjectId = projectRepository.createProject(
                    title = intent.title,
                    bpm = intent.bpm,
                    timeSignature = intent.timeSignature,
                    studioId = intent.studioId
                )

                val audioUri = intent.optionalAudioUri
                if (audioUri != null) {
                    val trackName = resolveDisplayName(audioUri)
                    val (relPath, destFile) = withContext(Dispatchers.IO) {
                        fileStorage.newRecordingFile(newProjectId)
                    }
                    val importResult = audioImporter.importToWav(audioUri, destFile)
                    if (importResult.isSuccess) {
                        val track = Track(
                            id = UUID.randomUUID().toString(),
                            projectId = newProjectId,
                            name = trackName,
                            filePath = relPath,
                            orderIndex = 0
                        )
                        projectRepository.upsertTrack(track)

                        val analysis = withContext(Dispatchers.Default) {
                            audioEngine.analyzeWavFile(destFile)
                        }
                        if (analysis != null) {
                            projectRepository.updateMusicalMetadata(
                                projectId = newProjectId,
                                bpm = analysis.bpm,
                                musicalKey = analysis.musicalKey
                            )
                        }
                    }
                }
                newProjectId
            }.onSuccess { newProjectId ->
                localState.update {
                    it.copy(
                        isCreatingProject = false,
                        showCreateDialog = false,
                        pendingOpenProjectId = newProjectId
                    )
                }
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isCreatingProject = false,
                        message = error.message ?: "Error al crear proyecto"
                    )
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
        return name?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Pista"
    }
}
