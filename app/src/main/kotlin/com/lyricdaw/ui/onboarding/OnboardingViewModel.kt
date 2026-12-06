package com.lyricdaw.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.repository.UserStudioRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val selectedRoles: Set<CreatorRole> = emptySet(),
    val username: String = "",
    val linkGoogleAccount: Boolean = false,
    val googleEmail: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userStudioRepository: UserStudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val existing = userStudioRepository.getProfile()
            if (existing != null) {
                _uiState.update {
                    it.copy(
                        selectedRoles = existing.roles,
                        username = existing.username,
                        linkGoogleAccount = !existing.googleEmail.isNullOrBlank(),
                        googleEmail = existing.googleEmail.orEmpty()
                    )
                }
            }
        }
    }

    fun toggleRole(role: CreatorRole) {
        _uiState.update { state ->
            val updated = if (role in state.selectedRoles) {
                state.selectedRoles - role
            } else {
                state.selectedRoles + role
            }
            state.copy(selectedRoles = updated, errorMessage = null)
        }
    }

    fun updateUsername(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun toggleGoogleLink(enabled: Boolean) {
        _uiState.update { it.copy(linkGoogleAccount = enabled, errorMessage = null) }
    }

    fun updateGoogleEmail(value: String) {
        _uiState.update { state ->
            val autoName = if (state.username.isBlank() && value.contains('@')) {
                value.substringBefore('@')
            } else {
                state.username
            }
            state.copy(
                googleEmail = value,
                username = autoName,
                errorMessage = null
            )
        }
    }

    fun submit(onCompleted: () -> Unit) {
        val current = _uiState.value
        if (current.selectedRoles.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Selecciona al menos un rol (Cantante, Compositor o Productor)") }
            return
        }
        val cleanEmail = current.googleEmail.trim().takeIf { current.linkGoogleAccount && it.isNotEmpty() }
        if (current.linkGoogleAccount && (cleanEmail == null || !cleanEmail.contains('@'))) {
            _uiState.update { it.copy(errorMessage = "Ingresa un correo de Google válido para enlazar") }
            return
        }
        val resolvedUsername = current.username.trim().ifEmpty {
            cleanEmail?.substringBefore('@').orEmpty()
        }
        if (resolvedUsername.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Ingresa un nombre de usuario o enlaza tu cuenta Google") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            runCatching {
                userStudioRepository.saveProfile(
                    username = resolvedUsername,
                    googleEmail = cleanEmail,
                    roles = current.selectedRoles
                )
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false) }
                onCompleted()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "No se pudo guardar tu perfil"
                    )
                }
            }
        }
    }
}
