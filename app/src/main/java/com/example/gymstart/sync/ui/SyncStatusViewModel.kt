package com.example.gymstart.sync.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.core.network.ConnectivityObserver
import com.example.gymstart.sync.SyncStatusDao
import com.example.gymstart.sync.SyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SyncStatus(
    val online: Boolean = true,
    val isGuest: Boolean = false,
    val pending: Int = 0,
    val running: Boolean = false,
    val lastSuccess: Long? = null,
)

/**
 * Estado de conexión y respaldo para la barra "Sin conexión", Ajustes e Historial.
 * Además, mientras la app está abierta, pide sincronizar cuando hay cambios pendientes:
 * WorkManager espera a que vuelva la red y entonces los sube solo.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class SyncStatusViewModel @Inject constructor(
    authRepository: AuthRepository,
    connectivity: ConnectivityObserver,
    syncStatusDao: SyncStatusDao,
    private val scheduler: SyncWorker.Scheduler,
) : ViewModel() {

    private val user = authRepository.currentUserNow()
    private val uid = user?.uid ?: AuthRepository.GUEST_UID
    private val isGuest = user?.isGuest ?: true

    private val pending = if (isGuest) flowOf(0) else syncStatusDao.observePendingCount(uid)

    val status: StateFlow<SyncStatus> = combine(
        connectivity.isOnline,
        pending,
        if (isGuest) flowOf(false) else scheduler.isRunning,
    ) { online, pending, running ->
        SyncStatus(online, isGuest, pending, running, scheduler.lastSuccess(uid))
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SyncStatus(online = connectivity.isOnlineNow(), isGuest = isGuest),
    )

    init {
        if (!isGuest) {
            // Varios cambios seguidos (p. ej. al terminar un entrenamiento) se juntan en una sola subida.
            pending.distinctUntilChanged()
                .debounce(3_000)
                .filter { it > 0 }
                .onEach { scheduler.syncWhenOnline() }
                .launchIn(viewModelScope)
        }
    }
}
