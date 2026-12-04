package com.example.gymstart.progress.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.core.util.toDateString
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.profile.domain.Units
import com.example.gymstart.sync.ui.SyncChip
import com.example.gymstart.workout.data.SessionEntity
import com.example.gymstart.workout.data.SetEntity
import com.example.gymstart.workout.data.WorkoutDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Una sesión terminada con sus series agrupadas por ejercicio. */
data class HistoryItem(
    val session: SessionEntity,
    val exercises: List<Pair<String, List<SetEntity>>>,
    val totalSets: Int,
    val volumeKg: Double,
    /** La sesión o alguna de sus series aún no se sube a Firestore. */
    val pendingSync: Boolean,
)

data class HistoryUi(
    val items: List<HistoryItem> = emptyList(),
    val units: Units = Units.KG,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    authRepository: AuthRepository,
    profileRepository: ProfileRepository,
    exerciseRepository: ExerciseRepository,
    workoutDao: WorkoutDao,
) : ViewModel() {

    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID

    val state: StateFlow<HistoryUi> = combine(
        workoutDao.observeFinishedSessions(uid),
        workoutDao.observeFinishedSets(uid),
        exerciseRepository.observeAll(),
        profileRepository.observe(uid).map { it?.units ?: Units.KG },
    ) { sessions, sets, exercises, units ->
        val names = exercises.associate { it.id to it.name }
        val setsBySession = sets.groupBy { it.sessionId }
        HistoryUi(
            units = units,
            items = sessions.map { s ->
                val sessionSets = setsBySession[s.id].orEmpty()
                HistoryItem(
                    session = s,
                    exercises = sessionSets.groupBy { it.exerciseId }
                        .map { (id, list) -> (names[id] ?: id) to list },
                    totalSets = sessionSets.size,
                    volumeKg = sessionSets.sumOf { it.weightKg * it.reps },
                    pendingSync = s.pendienteSync || sessionSets.any { it.pendienteSync },
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi())
}

@Composable
fun HistoryScreen(
    showSyncState: Boolean,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    if (state.items.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Aún no has terminado ningún entrenamiento.")
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Historial", style = MaterialTheme.typography.headlineSmall) }
        items(state.items, key = { it.session.id }) { item ->
            SessionCard(item, state.units, showSyncState)
        }
    }
}

@Composable
private fun SessionCard(item: HistoryItem, units: Units, showSyncState: Boolean) {
    var expanded by rememberSaveable(item.session.id) { mutableStateOf(false) }
    val factor = if (units == Units.LB) 2.20462 else 1.0
    val u = units.label
    val s = item.session
    val minutes = s.finishedAt?.let { ((it - s.startedAt) / 60_000).coerceAtLeast(1) }

    Card(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.dayName.ifBlank { "Entrenamiento" },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    s.startedAt.toDateString("dd MMM yyyy"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                buildString {
                    minutes?.let { append("$it min · ") }
                    append("${item.totalSets} series · ")
                    append("%.0f %s de volumen".format(item.volumeKg * factor, u))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (showSyncState) SyncChip(pending = item.pendingSync)

            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    item.exercises.forEach { (name, sets) ->
                        Text(name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            sets.joinToString("   ") { "%.1f%s × %d".format(it.weightKg * factor, u, it.reps) },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            if (!expanded) {
                Text(
                    "Toca para ver el detalle",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}