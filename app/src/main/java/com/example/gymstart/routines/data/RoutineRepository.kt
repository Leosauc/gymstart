package com.example.gymstart.routines.data

import com.example.gymstart.core.util.now
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.profile.domain.Profile
import com.example.gymstart.routines.domain.RoutineGenerator
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoutineRepository @Inject constructor(
    private val dao: RoutineDao,
    private val exerciseRepository: ExerciseRepository,
) {
    fun observeActive(ownerId: String): Flow<RoutineEntity?> = dao.observeActive(ownerId)
    fun observeItems(routineId: String): Flow<List<RoutineExerciseEntity>> = dao.observeItems(routineId)
    suspend fun getDayItems(routineId: String, dayIndex: Int) = dao.getDayItems(routineId, dayIndex)

    /** Genera una rutina nueva si no hay una activa o si cambió el cuestionario. */
    suspend fun ensureRoutine(profile: Profile) {
        val key = profileKey(profile)
        val active = dao.getActive(profile.uid)
        if (active != null && active.profileKey == key) return

        // Asegura que el catálogo esté al día antes de elegir ejercicios: si la app acaba de
        // actualizarse, la carga del catálogo nuevo puede no haber terminado todavía.
        exerciseRepository.seedIfNeeded()
        val generated = RoutineGenerator.generate(profile, exerciseRepository.getAll())
        val ts = now()
        val routineId = UUID.randomUUID().toString()
        val routine = RoutineEntity(
            id = routineId,
            ownerId = profile.uid,
            name = generated.split.label,
            split = generated.split.name,
            profileKey = key,
            active = true,
            createdAt = ts,
            updatedAt = ts,
            pendienteSync = true,
        )
        val items = generated.days.flatMapIndexed { dayIndex, day ->
            day.items.mapIndexed { pos, item ->
                RoutineExerciseEntity(
                    id = UUID.randomUUID().toString(),
                    routineId = routineId,
                    dayIndex = dayIndex,
                    dayName = day.name,
                    position = pos,
                    exerciseId = item.exerciseId,
                    sets = item.sets,
                    repMin = item.repMin,
                    repMax = item.repMax,
                    restSeconds = item.restSeconds,
                    updatedAt = ts,
                    pendienteSync = true,
                )
            }
        }
        dao.replaceActive(profile.uid, routine, items)
    }

    /** Cambia un ejercicio por otro equivalente manteniendo la prescripción. */
    suspend fun swapExercise(itemId: String, newExerciseId: String) {
        val item = dao.getItem(itemId) ?: return
        dao.upsertItems(listOf(item.copy(exerciseId = newExerciseId, updatedAt = now(), pendienteSync = true)))
    }

    /** Si cambia el cuestionario o las reglas del generador, la rutina se regenera. */
    private fun profileKey(p: Profile) = listOf(
        "v${RoutineGenerator.VERSION}", p.goal, p.level, p.daysPerWeek, p.sessionMinutes, p.equipment, p.injuries.sorted(),
    ).joinToString("|")
}
