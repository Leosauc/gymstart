package com.example.gymstart.progress.ui

import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.profile.domain.Units
import com.example.gymstart.progress.domain.ProgressionEngine
import com.example.gymstart.progress.domain.Recommendation
import com.example.gymstart.progress.domain.SessionPerformance
import com.example.gymstart.progress.domain.SetPerformance
import com.example.gymstart.workout.data.WorkoutDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import com.example.gymstart.progress.domain.formatWeight

data class ProgressUi(
    val trained: List<Exercise> = emptyList(),
    val selected: Exercise? = null,
    val units: Units = Units.KG,
    /** Una entrada por sesión, de la más antigua a la más reciente (en kg). */
    val volume: List<Double> = emptyList(),
    val topWeight: List<Double> = emptyList(),
    val estimated1RM: List<Double> = emptyList(),
    val recommendation: Recommendation = Recommendation.NoData,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressViewModel @Inject constructor(
    authRepository: AuthRepository,
    profileRepository: ProfileRepository,
    exerciseRepository: ExerciseRepository,
    private val workoutDao: WorkoutDao,
) : ViewModel() {

    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID
    private val selectedId = MutableStateFlow<String?>(null)

    private val trained = combine(
        workoutDao.observeTrainedExerciseIds(uid),
        exerciseRepository.observeAll(),
    ) { ids, all -> all.filter { it.id in ids } }

    val state: StateFlow<ProgressUi> = combine(
        trained,
        selectedId,
        profileRepository.observe(uid).map { it?.units ?: Units.KG },
    ) { list, sel, units -> Triple(list, list.firstOrNull { it.id == sel } ?: list.firstOrNull(), units) }
        .flatMapLatest { (list, selected, units) ->
            if (selected == null) flowOf(ProgressUi(trained = list, units = units))
            else workoutDao.observeHistory(uid, selected.id).map { sets ->
                // Room las devuelve de la más reciente a la más antigua.
                val sessionsNewestFirst = sets.groupBy { it.sessionId }.values.map { s ->
                    SessionPerformance(s.map { SetPerformance(it.weightKg, it.reps, it.rir) })
                }
                val first = sets.firstOrNull()
                val chrono = sessionsNewestFirst.reversed()
                ProgressUi(
                    trained = list,
                    selected = selected,
                    units = units,
                    volume = chrono.map(ProgressionEngine::volume),
                    topWeight = chrono.map { it.topWeight },
                    estimated1RM = chrono.map(ProgressionEngine::bestEstimated1RM),
                    recommendation = if (first == null) Recommendation.NoData
                    else ProgressionEngine.recommend(
                        sessionsNewestFirst, first.targetRepMin, first.targetRepMax,
                        plateStepKg = ProgressionEngine.plateStepKg(units),
                    ),
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUi())

    fun select(id: String) { selectedId.value = id }
}

@Composable
fun ProgressScreen(
    onOpenHistory: () -> Unit,
    onOpenPhotos: () -> Unit,
    viewModel: ProgressViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val factor = if (s.units == Units.LB) 2.20462 else 1.0
    val u = s.units.label

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Progreso", style = MaterialTheme.typography.headlineSmall)
        OutlinedButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth()) {
            Text("Ver historial de entrenamientos")
        }
        OutlinedButton(onClick = onOpenPhotos, modifier = Modifier.fillMaxWidth()) {
            Text("📸 Fotos de progreso")
        }
        if (s.trained.isEmpty()) {
            Text("Aún no tienes entrenamientos registrados.")
            return@Column
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(s.trained, key = { it.id }) { e ->
                FilterChip(s.selected?.id == e.id, { viewModel.select(e.id) }, { Text(e.name) })
            }
        }
        Card {
            Text(s.recommendation.message(s.units), Modifier.padding(12.dp))
        }
        val bestWeight = s.topWeight.maxOrNull() ?: 0.0
        if (bestWeight > 0.0) {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("🏆 Tus récords", style = MaterialTheme.typography.titleMedium)
                    Text("Peso máximo: ${formatWeight(bestWeight, s.units)}")
                    Text(
                        "1RM estimado: ${
                            formatWeight(
                                s.estimated1RM.maxOrNull() ?: 0.0,
                                s.units
                            )
                        }"
                    )
                    Text(
                        "Volumen en una sesión: ${
                            formatWeight(
                                s.volume.maxOrNull() ?: 0.0,
                                s.units
                            )
                        }"
                    )
                }
            }
        }

        LineChart("1RM estimado (Epley)", s.estimated1RM.map { it * factor }, u)
        LineChart("Carga máxima por sesión", s.topWeight.map { it * factor }, u)
        LineChart("Volumen por sesión (peso × reps)", s.volume.map { it * factor }, u)
    }
}
