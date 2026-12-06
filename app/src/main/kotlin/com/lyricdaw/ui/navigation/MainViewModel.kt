package com.lyricdaw.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.repository.UserStudioRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface StartupState {
    data object Loading : StartupState
    data object NeedsOnboarding : StartupState
    data class Ready(val profile: UserProfile) : StartupState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    userStudioRepository: UserStudioRepository
) : ViewModel() {

    val startupState: StateFlow<StartupState> = userStudioRepository.observeProfile()
        .map { profile ->
            if (profile == null || !profile.isSignedIn) {
                StartupState.NeedsOnboarding
            } else {
                StartupState.Ready(profile)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = StartupState.Loading
        )
}
