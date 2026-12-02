package com.example.gymstart.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.sync.SyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface StartState {
    data object Loading : StartState
    data object LoggedOut : StartState
    data class NeedsOnboarding(val uid: String) : StartState
    data class Ready(val uid: String) : StartState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AppStartViewModel @Inject constructor(
    authRepository: AuthRepository,
    profileRepository: ProfileRepository,
    exerciseRepository: ExerciseRepository,
    syncScheduler: SyncWorker.Scheduler,
) : ViewModel() {

    init {
        viewModelScope.launch { exerciseRepository.seedIfNeeded() }
    }

    val state: StateFlow<StartState> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(StartState.LoggedOut)
            else {
                // Al iniciar sesión, trae los datos de la nube (p. ej. en un teléfono nuevo).
                if (!user.isGuest) syncScheduler.syncNow()
                profileRepository.observe(user.uid).map { p ->
                    if (p == null || !p.acceptedTerms) StartState.NeedsOnboarding(user.uid)
                    else StartState.Ready(user.uid)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StartState.Loading)
}
