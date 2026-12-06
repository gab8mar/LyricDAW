package com.lyricdaw.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricdaw.core.database.backup.ProjectZipBackup
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val projectZipBackup: ProjectZipBackup
) : ViewModel() {

    private data class LocalState(
        val showCreateDialog: Boolean = false,
        val renameTarget: Project? = null,
        val message: String? = null
    )

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<HomeUiState> = combine(
        projectRepository.observeProjects(),
        localState
    ) { projects, local ->
        HomeUiState(
            projects = projects,
            isLoading = false,
            showCreateDialog = local.showCreateDialog,
            renameTarget = local.renameTarget,
            message = local.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(isLoading = true)
    )

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.ShowCreateDialog -> {
                localState.update { it.copy(showCreateDialog = true) }
            }

            HomeIntent.DismissCreateDialog -> {
                localState.update { it.copy(showCreateDialog = false) }
            }

            is HomeIntent.CreateProject -> {
                viewModelScope.launch {
                    runCatching {
                        projectRepository.createProject(
                            title = intent.title,
                            bpm = intent.bpm,
                            timeSignature = intent.timeSignature
                        )
                    }.onSuccess {
                        localState.update {
                            it.copy(
                                showCreateDialog = false,
                                message = "Borrador creado"
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(message = error.message ?: "Error al crear proyecto")
                        }
                    }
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

            is HomeIntent.DuplicateProject -> {
                viewModelScope.launch {
                    runCatching {
                        projectRepository.duplicateProject(intent.projectId)
                    }.onSuccess {
                        localState.update { it.copy(message = "Proyecto duplicado") }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(message = error.message ?: "Error al duplicar")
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
                            localState.update { it.copy(message = "Proyecto importado") }
                        }
                        .onFailure { error ->
                            localState.update {
                                it.copy(message = error.message ?: "Error al importar .zip")
                            }
                        }
                }
            }

            HomeIntent.MessageShown -> {
                localState.update { it.copy(message = null) }
            }
        }
    }
}
