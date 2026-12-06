package com.lyricdaw.ui.home

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricdaw.BuildConfig
import com.lyricdaw.core.audio.AudioEngine
import com.lyricdaw.core.audio.export.MixTrackInput
import com.lyricdaw.core.audio.export.Mp4VideoExporter
import com.lyricdaw.core.audio.export.OfflineWavMixer
import com.lyricdaw.core.audio.importer.AudioImporter
import com.lyricdaw.core.database.backup.ProjectZipBackup
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.Track
import com.lyricdaw.core.database.repository.ProjectRepository
import com.lyricdaw.core.database.repository.UserStudioRepository
import com.lyricdaw.core.database.storage.ProjectFileStorage
import com.lyricdaw.ui.studio.PendingShare
import com.lyricdaw.util.AppUpdater
import com.lyricdaw.util.UpdateInfo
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
    private val audioEngine: AudioEngine,
    private val mp4VideoExporter: Mp4VideoExporter,
    private val appUpdater: AppUpdater
) : ViewModel() {

    private data class LocalState(
        val activeFilter: StudioFilter = StudioFilter.All,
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
            isExporting = local.isExporting,
            exportError = local.exportError,
            showCreateDialog = local.showCreateDialog,
            showCreateStudioDialog = local.showCreateStudioDialog,
            showStudiosHubDialog = local.showStudiosHubDialog,
            showInviteDialog = local.showInviteDialog,
            showEditProfileDialog = local.showEditProfileDialog,
            showUpdateDialog = local.showUpdateDialog,
            showSupportDialog = local.showSupportDialog,
            isCheckingUpdate = local.isCheckingUpdate,
            isDownloadingUpdate = local.isDownloadingUpdate,
            updateProgress = local.updateProgress,
            updateInfo = local.updateInfo,
            updateError = local.updateError,
            pendingInstallApk = local.pendingInstallApk,
            manageStudioId = local.manageStudioId,
            renameTarget = local.renameTarget,
            moveTarget = local.moveTarget,
            copyTarget = local.copyTarget,
            shareTarget = local.shareTarget,
            pendingShare = local.pendingShare,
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
            is HomeIntent.SelectFilter -> localState.update { it.copy(activeFilter = intent.filter) }
            HomeIntent.ShowCreateDialog -> localState.update { it.copy(showCreateDialog = true) }
            HomeIntent.DismissCreateDialog -> localState.update { it.copy(showCreateDialog = false) }
            is HomeIntent.CreateProject -> createProjectAndOpen(intent)

            HomeIntent.ShowCreateStudioDialog -> localState.update { it.copy(showCreateStudioDialog = true) }
            HomeIntent.DismissCreateStudioDialog -> localState.update { it.copy(showCreateStudioDialog = false) }
            is HomeIntent.CreateStudio -> {
                viewModelScope.launch {
                    val owner = uiState.value.profile?.username ?: "Creador"
                    runCatching {
                        userStudioRepository.createStudio(intent.name, owner, intent.isPublic)
                    }.onSuccess { newStudioId ->
                        localState.update {
                            it.copy(
                                showCreateStudioDialog = false,
                                activeFilter = StudioFilter.Studio(newStudioId),
                                message = if (intent.isPublic) {
                                    "Estudio público creado"
                                } else {
                                    "Estudio privado creado"
                                }
                            )
                        }
                    }.onFailure { err ->
                        localState.update {
                            it.copy(message = err.message ?: "Error al crear estudio")
                        }
                    }
                }
            }

            is HomeIntent.SetStudioVisibility -> {
                viewModelScope.launch {
                    userStudioRepository.setStudioVisibility(intent.studioId, intent.isPublic)
                    localState.update {
                        it.copy(
                            message = if (intent.isPublic) {
                                "Estudio cambiado a Público (colaborativo)"
                            } else {
                                "Estudio cambiado a Privado"
                            }
                        )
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

            HomeIntent.OpenStudiosHub -> localState.update { it.copy(showStudiosHubDialog = true) }
            HomeIntent.DismissStudiosHub -> localState.update { it.copy(showStudiosHubDialog = false) }

            is HomeIntent.OpenManageStudio -> localState.update { it.copy(manageStudioId = intent.studioId) }
            HomeIntent.DismissManageStudio -> localState.update { it.copy(manageStudioId = null) }
            HomeIntent.OpenInviteDialog -> localState.update { it.copy(showInviteDialog = true) }
            HomeIntent.DismissInviteDialog -> localState.update { it.copy(showInviteDialog = false) }

            is HomeIntent.InviteUser -> {
                viewModelScope.launch {
                    runCatching {
                        val owner = uiState.value.profile?.username ?: "Creador"
                        val targetStudioId = intent.studioId ?: userStudioRepository.createStudio(
                            name = intent.newStudioName?.trim().orEmpty().ifEmpty { "Estudio Colaborativo" },
                            ownerUsername = owner,
                            isPublic = true
                        )
                        userStudioRepository.addMember(
                            studioId = targetStudioId,
                            username = intent.username,
                            role = intent.role,
                            canEdit = intent.canEdit
                        )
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
                        userStudioRepository.addMember(
                            studioId = intent.studioId,
                            username = intent.username,
                            role = intent.role,
                            canEdit = intent.canEdit
                        )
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

            HomeIntent.OpenEditProfile -> localState.update { it.copy(showEditProfileDialog = true) }
            HomeIntent.DismissEditProfile -> localState.update { it.copy(showEditProfileDialog = false) }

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

            HomeIntent.OpenUpdateDialog -> {
                localState.update { it.copy(showUpdateDialog = true, updateError = null) }
                checkUpdates()
            }

            HomeIntent.DismissUpdateDialog -> {
                localState.update { it.copy(showUpdateDialog = false) }
            }

            HomeIntent.CheckForUpdates -> checkUpdates()

            HomeIntent.DownloadAndInstallUpdate -> downloadAndInstall()

            HomeIntent.InstallApkHandled -> {
                localState.update { it.copy(pendingInstallApk = null) }
            }

            HomeIntent.OpenSupportDialog -> {
                localState.update { it.copy(showSupportDialog = true) }
            }

            HomeIntent.DismissSupportDialog -> {
                localState.update { it.copy(showSupportDialog = false) }
            }

            is HomeIntent.RequestRename -> localState.update { it.copy(renameTarget = intent.project) }
            HomeIntent.DismissRenameDialog -> localState.update { it.copy(renameTarget = null) }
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

            is HomeIntent.RequestMove -> localState.update { it.copy(moveTarget = intent.project) }
            HomeIntent.DismissMoveDialog -> localState.update { it.copy(moveTarget = null) }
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

            is HomeIntent.RequestCopy -> localState.update { it.copy(copyTarget = intent.project) }
            HomeIntent.DismissCopyDialog -> localState.update { it.copy(copyTarget = null) }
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

            is HomeIntent.RequestShare -> {
                localState.update { it.copy(shareTarget = intent.project, exportError = null) }
            }
            HomeIntent.DismissShareDialog -> {
                localState.update { it.copy(shareTarget = null, exportError = null) }
            }
            is HomeIntent.ShareProjectZip -> shareZip(intent.projectId)
            is HomeIntent.SaveProjectZipLocal -> saveZipLocal(intent.projectId, intent.targetUri)
            is HomeIntent.ShareProjectAudio -> shareAudio(intent.projectId)
            is HomeIntent.SaveProjectAudioLocal -> saveAudioLocal(intent.projectId, intent.targetUri)
            is HomeIntent.ShareProjectMp4 -> shareMp4(intent.projectId, intent.imageUri)
            is HomeIntent.SaveProjectMp4Local -> saveMp4Local(intent.projectId, intent.imageUri, intent.targetUri)
            HomeIntent.ShareHandled -> localState.update { it.copy(pendingShare = null) }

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

            HomeIntent.NavigationConsumed -> localState.update { it.copy(pendingOpenProjectId = null) }
            HomeIntent.MessageShown -> localState.update { it.copy(message = null) }
        }
    }

    private fun shareZip(projectId: String) {
        viewModelScope.launch {
            localState.update { it.copy(isExporting = true, exportError = null) }
            val project = projectRepository.getProject(projectId)?.project
            val safeName = safeName(project?.title)
            val outZip = File(exportCacheDir(), "$safeName.zip")
            projectZipBackup.exportToFile(projectId, outZip)
                .onSuccess {
                    localState.update {
                        it.copy(
                            isExporting = false,
                            shareTarget = null,
                            pendingShare = PendingShare(
                                file = outZip,
                                mimeType = "application/zip",
                                chooserTitle = "Compartir proyecto ${project?.title ?: "LyricDAW"}"
                            )
                        )
                    }
                }
                .onFailure { err ->
                    localState.update {
                        it.copy(
                            isExporting = false,
                            exportError = err.message ?: "No se pudo exportar en .zip"
                        )
                    }
                }
        }
    }

    private fun saveZipLocal(projectId: String, targetUri: Uri) {
        viewModelScope.launch {
            localState.update { it.copy(isExporting = true, exportError = null) }
            projectZipBackup.export(projectId, targetUri)
                .onSuccess {
                    localState.update {
                        it.copy(
                            isExporting = false,
                            shareTarget = null,
                            message = "Proyecto guardado en .zip"
                        )
                    }
                }
                .onFailure { err ->
                    localState.update {
                        it.copy(
                            isExporting = false,
                            exportError = err.message ?: "No se pudo guardar .zip"
                        )
                    }
                }
        }
    }

    private fun shareAudio(projectId: String) {
        viewModelScope.launch {
            localState.update { it.copy(isExporting = true, exportError = null) }
            val content = projectRepository.getProject(projectId)
            val safeName = safeName(content?.project?.title)
            val outWav = File(exportCacheDir(), "$safeName.wav")
            bounceProjectMix(projectId, outWav)
                .onSuccess {
                    localState.update {
                        it.copy(
                            isExporting = false,
                            shareTarget = null,
                            pendingShare = PendingShare(
                                file = outWav,
                                mimeType = "audio/wav",
                                chooserTitle = "Compartir audio ${content?.project?.title ?: "LyricDAW"}"
                            )
                        )
                    }
                }
                .onFailure { err ->
                    localState.update {
                        it.copy(
                            isExporting = false,
                            exportError = err.message ?: "No se pudo generar el audio"
                        )
                    }
                }
        }
    }

    private fun saveAudioLocal(projectId: String, targetUri: Uri) {
        viewModelScope.launch {
            localState.update { it.copy(isExporting = true, exportError = null) }
            val tempWav = File(exportCacheDir(), "temp_home_wav_${System.currentTimeMillis()}.wav")
            val result = bounceProjectMix(projectId, tempWav).mapCatching {
                withContext(Dispatchers.IO) {
                    val outStream = context.contentResolver.openOutputStream(targetUri)
                        ?: throw IllegalStateException("No se pudo abrir el archivo de destino")
                    outStream.use { out -> tempWav.inputStream().use { it.copyTo(out) } }
                }
            }
            tempWav.delete()
            result.onSuccess {
                localState.update {
                    it.copy(isExporting = false, shareTarget = null, message = "Audio guardado en dispositivo")
                }
            }.onFailure { err ->
                localState.update {
                    it.copy(isExporting = false, exportError = err.message ?: "No se pudo guardar el audio")
                }
            }
        }
    }

    private fun shareMp4(projectId: String, imageUri: Uri?) {
        viewModelScope.launch {
            localState.update { it.copy(isExporting = true, exportError = null) }
            val content = projectRepository.getProject(projectId)
            val safeName = safeName(content?.project?.title)
            val tempWav = File(exportCacheDir(), "temp_home_mp4_${System.currentTimeMillis()}.wav")
            val outMp4 = File(exportCacheDir(), "$safeName.mp4")

            val result = bounceProjectMix(projectId, tempWav).mapCatching {
                mp4VideoExporter.exportAudioWithImageToMp4(
                    wavFile = tempWav,
                    imageUri = imageUri,
                    titleOverlay = content?.project?.title ?: "LyricDAW",
                    outputMp4File = outMp4
                ).getOrThrow()
            }
            tempWav.delete()

            result.onSuccess {
                localState.update {
                    it.copy(
                        isExporting = false,
                        shareTarget = null,
                        pendingShare = PendingShare(
                            file = outMp4,
                            mimeType = "video/mp4",
                            chooserTitle = "Compartir video ${content?.project?.title ?: "LyricDAW"}"
                        )
                    )
                }
            }.onFailure { err ->
                localState.update {
                    it.copy(isExporting = false, exportError = err.message ?: "No se pudo generar el MP4")
                }
            }
        }
    }

    private fun saveMp4Local(projectId: String, imageUri: Uri?, targetUri: Uri) {
        viewModelScope.launch {
            localState.update { it.copy(isExporting = true, exportError = null) }
            val content = projectRepository.getProject(projectId)
            val tempWav = File(exportCacheDir(), "temp_home_mp4_w_${System.currentTimeMillis()}.wav")
            val tempMp4 = File(exportCacheDir(), "temp_home_mp4_o_${System.currentTimeMillis()}.mp4")

            val result = bounceProjectMix(projectId, tempWav).mapCatching {
                mp4VideoExporter.exportAudioWithImageToMp4(
                    wavFile = tempWav,
                    imageUri = imageUri,
                    titleOverlay = content?.project?.title ?: "LyricDAW",
                    outputMp4File = tempMp4
                ).getOrThrow()
                withContext(Dispatchers.IO) {
                    val outStream = context.contentResolver.openOutputStream(targetUri)
                        ?: throw IllegalStateException("No se pudo abrir el destino MP4")
                    outStream.use { out -> tempMp4.inputStream().use { it.copyTo(out) } }
                }
            }
            tempWav.delete()
            tempMp4.delete()

            result.onSuccess {
                localState.update {
                    it.copy(isExporting = false, shareTarget = null, message = "Video MP4 guardado en dispositivo")
                }
            }.onFailure { err ->
                localState.update {
                    it.copy(isExporting = false, exportError = err.message ?: "No se pudo guardar el MP4")
                }
            }
        }
    }

    private suspend fun bounceProjectMix(projectId: String, outFile: File): Result<Long> {
        val content = projectRepository.getProject(projectId)
            ?: return Result.failure(IllegalStateException("Proyecto no encontrado"))
        val inputs = withContext(Dispatchers.IO) {
            content.tracks.mapNotNull { track ->
                val wav = runCatching { fileStorage.resolveRelative(projectId, track.filePath) }.getOrNull()
                    ?: return@mapNotNull null
                MixTrackInput(
                    wavFile = wav,
                    startOffsetMs = track.startOffsetMs,
                    volumeDb = track.volumeDb,
                    pan = track.pan,
                    isMuted = track.isMuted,
                    isSolo = track.isSolo,
                    noiseReducerEnabled = track.fx.noiseReducer.enabled,
                    noiseReducerThresholdDb = track.fx.noiseReducer.thresholdDb
                )
            }
        }
        return OfflineWavMixer.bounceToWav(
            tracks = inputs,
            outputWavFile = outFile,
            targetSampleRate = content.project.sampleRate
        )
    }

    private fun exportCacheDir(): File = File(context.cacheDir, "exports").apply {
        if (!exists()) mkdirs()
    }

    private fun safeName(title: String?): String =
        (title ?: "LyricDAW").replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "LyricDAW" }

    private fun checkUpdates() {
        viewModelScope.launch {
            localState.update { it.copy(isCheckingUpdate = true, updateError = null) }
            appUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)
                .onSuccess { info ->
                    localState.update {
                        it.copy(isCheckingUpdate = false, updateInfo = info)
                    }
                }
                .onFailure { err ->
                    localState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateError = err.message ?: "No se pudo consultar GitHub Releases"
                        )
                    }
                }
        }
    }

    private fun downloadAndInstall() {
        val url = localState.value.updateInfo?.apkDownloadUrl ?: return
        viewModelScope.launch {
            localState.update {
                it.copy(isDownloadingUpdate = true, updateProgress = 0f, updateError = null)
            }
            appUpdater.downloadApk(url) { progress ->
                localState.update { it.copy(updateProgress = progress) }
            }.onSuccess { apkFile ->
                localState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateProgress = 1f,
                        pendingInstallApk = apkFile
                    )
                }
            }.onFailure { err ->
                localState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateError = err.message ?: "Error al descargar la actualización"
                    )
                }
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
