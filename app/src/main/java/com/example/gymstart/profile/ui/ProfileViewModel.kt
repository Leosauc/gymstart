package com.example.gymstart.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Goal
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile
import com.example.gymstart.profile.domain.Units
import com.example.gymstart.sync.SyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Compartido por el cuestionario inicial (Onboarding) y Ajustes. */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val syncScheduler: SyncWorker.Scheduler,
) : ViewModel() {

    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID
    val isGuest = authRepository.currentUserNow()?.isGuest ?: true

    private val _profile = MutableStateFlow(Profile(uid = uid))
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    init {
        viewModelScope.launch {
            profileRepository.get(uid)?.let { saved -> _profile.value = saved }
        }
    }

    fun setName(v: String) = _profile.update { it.copy(name = v) }
    fun setGoal(v: Goal) = _profile.update { it.copy(goal = v) }
    fun setLevel(v: Level) = _profile.update { it.copy(level = v) }
    fun setDays(v: Int) = _profile.update { it.copy(daysPerWeek = v.coerceIn(2, 6)) }
    fun setMinutes(v: Int) = _profile.update { it.copy(sessionMinutes = v) }
    fun setEquipment(v: Equipment) = _profile.update { it.copy(equipment = v) }
    fun toggleInjury(v: Injury) = _profile.update {
        it.copy(injuries = if (v in it.injuries) it.injuries - v else it.injuries + v)
    }
    fun setAcceptedTerms(v: Boolean) = _profile.update { it.copy(acceptedTerms = v) }

    fun setUnits(v: Units) { _profile.update { it.copy(units = v) }; save() }
    fun setNotifications(v: Boolean) { _profile.update { it.copy(notificationsEnabled = v) }; save() }

    fun save(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            profileRepository.save(_profile.value)
            onDone()
        }
    }

    /** "Respaldo": fuerza una sincronización inmediata con la nube. */
    fun backupNow() = syncScheduler.syncNow()

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }
}
