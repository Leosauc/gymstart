package com.example.gymstart.workout.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.core.util.now
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.profile.domain.Units
import com.example.gymstart.progress.domain.ProgressionEngine
import com.example.gymstart.progress.domain.Recommendation
import com.example.gymstart.progress.domain.SessionPerformance
import com.example.gymstart.progress.domain.SetPerformance
import com.example.gymstart.routines.data.RoutineExerciseEntity
import com.example.gymstart.routines.data.RoutineRepository
import com.example.gymstart.workout.data.SessionEntity
import com.example.gymstart.workout.data.SetEntity
import com.example.gymstart.workout.data.WorkoutDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import com.example.gymstart.workout.alarm.RestAlarmScheduler
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.gymstart.progress.domain.RecordType
import com.example.gymstart.workout.domain.SetType

data class WorkoutExerciseUi(
    val plan: RoutineExerciseEntity,
    val exercise: Exercise?,
    /** Series de la última vez que se hizo este ejercicio. */
    val lastTime: List<SetEntity>,
)
/** Resultado de un ejercicio al terminar la sesión. */
data class ExerciseSummary(
    val name: String,
    val recommendation: Recommendation,
    val records: List<RecordType>,
)

data class ActiveWorkoutState(
    val sessionId: String? = null,
    val dayName: String = "",
    val units: Units = Units.KG,
    val exercises: List<WorkoutExerciseUi> = emptyList(),
    /** Hora (epoch ms) en que termina el descanso actual; null si no hay descanso. */
    val restEndsAt: Long? = null,
    val restTotalSeconds: Int = 0,
    /** Recomendaciones al terminar, por nombre de ejercicio. */
    val summary: List<ExerciseSummary>? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ActiveWorkoutViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val routineRepository: RoutineRepository,
    private val exerciseRepository: ExerciseRepository,
    private val workoutDao: WorkoutDao,
    private val restAlarm: RestAlarmScheduler,
) : ViewModel() {

    private val routineId: String = checkNotNull(savedStateHandle["routineId"])
    private val dayIndex: Int = checkNotNull(savedStateHandle["dayIndex"])
    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID

    private val _state = MutableStateFlow(ActiveWorkoutState())
    val state: StateFlow<ActiveWorkoutState> = _state.asStateFlow()

    private val sessionIdFlow = MutableStateFlow<String?>(null)
    val loggedSets: StateFlow<List<SetEntity>> = sessionIdFlow
        .flatMapLatest { id -> if (id == null) emptyFlow() else workoutDao.observeSets(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { start() }
        //programa o cancela el aviso de descanso
        viewModelScope.launch{
            _state.map { it.restEndsAt }.distinctUntilChanged().collect{endsAt->val enabled = profileRepository.get(uid)?.notificationsEnabled?: true
            if (endsAt != null && enabled)restAlarm.schedule(endsAt) else restAlarm.cancel()
            }
        }
    }

    override fun onCleared() {
        restAlarm.cancel()
    }

    private suspend fun start() {
        val units = profileRepository.get(uid)?.units ?: Units.KG
        val items = routineRepository.getDayItems(routineId, dayIndex)
        val exercises = exerciseRepository.getByIds(items.map { it.exerciseId })
        val ts = now()
        val session = SessionEntity(
            id = UUID.randomUUID().toString(),
            ownerId = uid,
            routineId = routineId,
            dayIndex = dayIndex,
            dayName = items.firstOrNull()?.dayName.orEmpty(),
            startedAt = ts,
            finishedAt = null,
            updatedAt = ts,
            pendienteSync = true,
        )
        workoutDao.upsertSession(session)
        sessionIdFlow.value = session.id

        val ui = items.map { plan ->
            WorkoutExerciseUi(plan, exercises[plan.exerciseId], workoutDao.lastSetsFor(uid, plan.exerciseId, session.id))
        }
        _state.update { it.copy(sessionId = session.id, dayName = session.dayName, units = units, exercises = ui) }
    }

    /** @param weight en las unidades del usuario. */
    fun logSet(plan: RoutineExerciseEntity, weight: Double, reps: Int, rir: Int?, type: SetType = SetType.NORMAL) {
        val sessionId = _state.value.sessionId ?: return
        val weightKg = if (_state.value.units == Units.LB) weight / 2.20462 else weight
        val isWarmup = type == SetType.WARMUP
        viewModelScope.launch {
            // Los calentamientos se numeran aparte: "Calent. 1, 2…" y "Serie 1, 2…".
            val setNumber = loggedSets.value.count {
                it.exerciseId == plan.exerciseId && (it.type == SetType.WARMUP.name) == isWarmup
            } + 1
            val ts = now()
            workoutDao.upsertSet(
                SetEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    exerciseId = plan.exerciseId,
                    setNumber = setNumber,
                    weightKg = weightKg,
                    reps = reps,
                    // Al fallo = no quedaban repeticiones en reserva.
                    rir = if (type == SetType.FAILURE) 0 else rir,
                    targetRepMin = plan.repMin,
                    targetRepMax = plan.repMax,
                    completedAt = ts,
                    type = type.name,
                    updatedAt = ts,
                    pendienteSync = true,
                )
            )
            // Temporizador de descanso automático (más corto tras un calentamiento).
            val rest = if (isWarmup) WARMUP_REST_SECONDS else plan.restSeconds
            _state.update { it.copy(restEndsAt = now() + rest * 1000L, restTotalSeconds = rest) }
        }
    }

    fun deleteSet(id: String) = viewModelScope.launch { workoutDao.deleteSet(id, now()) }

    /** Corrige una serie ya registrada. @param weight en las unidades del usuario. */
    fun updateSet(set: SetEntity, weight: Double, reps: Int, rir: Int?) {
        val weightKg = if (_state.value.units == Units.LB) weight / 2.20462 else weight
        viewModelScope.launch {
            workoutDao.upsertSet(
                set.copy(weightKg = weightKg, reps = reps, rir = rir, updatedAt = now(), pendienteSync = true)
            )
        }
    }

    fun discard(onDone: () -> Unit){
        val sessionId = _state.value.sessionId ?:
        return onDone()
            viewModelScope.launch{
                workoutDao.deleteSession(sessionId)
                onDone()
            }
    }

    fun skipRest() = _state.update { it.copy(restEndsAt = null) }
    fun addRest(seconds: Int) = _state.update { s -> s.copy(restEndsAt = (s.restEndsAt ?: now()) + seconds * 1000L, restTotalSeconds = s.restTotalSeconds + seconds) }

    /** Termina la sesión y aplica el motor de progresión a cada ejercicio. */
    fun finish() {
        val sessionId = _state.value.sessionId ?: return
        viewModelScope.launch {
            val session = workoutDao.getSession(sessionId) ?: return@launch
            val ts = now()
            workoutDao.upsertSession(session.copy(finishedAt = ts, updatedAt = ts, pendienteSync = true))

            val summary = _state.value.exercises.mapNotNull { ex ->
                val history = workoutDao.history(uid, ex.plan.exerciseId)
                if (history.isEmpty()) return@mapNotNull null
                val bySession = history.groupBy { it.sessionId }
                val sessions = bySession.values.map { sets ->
                    SessionPerformance(sets.map { SetPerformance(it.weightKg, it.reps, it.rir) })
                }
                val rec = ProgressionEngine.recommend(
                    sessions, ex.plan.repMin, ex.plan.repMax,
                    plateStepKg = ProgressionEngine.plateStepKg(_state.value.units),
                )
                // Solo hay récord si el ejercicio se hizo HOY (la sesión más reciente es esta).
                val records = if (bySession.keys.first() == sessionId) ProgressionEngine.newRecords(sessions) else emptyList()
                ExerciseSummary(ex.exercise?.name ?: ex.plan.exerciseId, rec, records)
            }
            _state.update { it.copy(restEndsAt = null, summary = summary) }
        }
    }

    private companion object {
        const val WARMUP_REST_SECONDS = 60
    }
}
