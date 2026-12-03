package com.example.gymstart.routines.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.routines.data.RoutineEntity
import com.example.gymstart.routines.data.RoutineExerciseEntity
import com.example.gymstart.routines.data.RoutineRepository
import com.example.gymstart.routines.domain.RoutineGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.gymstart.routines.domain.WeekProgress
import com.example.gymstart.routines.domain.WeeklyStreak
import com.example.gymstart.workout.data.WorkoutDao

data class RoutineDayUi(
    val dayIndex: Int,
    val name: String,
    val items: List<Pair<RoutineExerciseEntity, Exercise?>>,
)

data class RoutineUiState(
    val routine: RoutineEntity? = null,
    val days: List<RoutineDayUi> = emptyList(),
    val week: WeekProgress? = null,
    val doneThisWeek: Set<Int> = emptySet(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RoutineViewModel @Inject constructor(
    authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val routineRepository: RoutineRepository,
    private val exerciseRepository: ExerciseRepository,
    workoutDao: WorkoutDao,
) : ViewModel() {

    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID

    val state: StateFlow<RoutineUiState> =
        routineRepository.observeActive(uid).flatMapLatest { routine ->
            if (routine == null) flowOf(RoutineUiState())
            else combine(
                routineRepository.observeItems(routine.id),
                exerciseRepository.observeAll(),
                workoutDao.observeFinishedSessions(uid),
            ) { items, exercises, sessions ->
                val byId = exercises.associateBy { it.id }
                val days = items.groupBy { it.dayIndex }.map { (idx, list) ->
                    RoutineDayUi(idx, list.first().dayName, list.map { it to byId[it.exerciseId] })
                }
                val thisWeek = WeeklyStreak.weekStart(java.time.LocalDate.now())
                RoutineUiState(
                    routine = routine,
                    days = days,
                    week = if (days.isEmpty()) null
                            else WeeklyStreak.compute(sessions.map{it.startedAt},
                                goal = days.size),
                    doneThisWeek = sessions
                        .filter { it.routineId == routine.id && WeeklyStreak.weekOf(it.startedAt) == thisWeek}
                        .map { it.dayIndex }
                        .toSet(),
                )

            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutineUiState())

    /** Alternativas para el diálogo de "cambiar ejercicio". */
    private val _alternatives = MutableStateFlow<Pair<String, List<Exercise>>?>(null)
    val alternatives: StateFlow<Pair<String, List<Exercise>>?> = _alternatives

    init {
        // Regenera la rutina si el cuestionario cambió (o si aún no existe).
        viewModelScope.launch {
            profileRepository.observe(uid).filterNotNull().collect { routineRepository.ensureRoutine(it) }
        }
    }

    fun showAlternatives(item: RoutineExerciseEntity) {
        viewModelScope.launch {
            val profile = profileRepository.get(uid) ?: return@launch
            val library = exerciseRepository.getAll()
            val current = library.firstOrNull { it.id == item.exerciseId } ?: return@launch
            _alternatives.value = item.id to RoutineGenerator.alternatives(current, library, profile)
        }
    }

    fun dismissAlternatives() { _alternatives.value = null }

    fun swap(itemId: String, exerciseId: String) {
        viewModelScope.launch {
            routineRepository.swapExercise(itemId, exerciseId)
            _alternatives.value = null
        }
    }
}
