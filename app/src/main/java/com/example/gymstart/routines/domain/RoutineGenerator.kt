package com.example.gymstart.routines.domain

import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.MovementPattern
import com.example.gymstart.exercises.domain.MovementPattern.AISLAMIENTO_INFERIOR
import com.example.gymstart.exercises.domain.MovementPattern.AISLAMIENTO_SUPERIOR
import com.example.gymstart.exercises.domain.MovementPattern.BISAGRA
import com.example.gymstart.exercises.domain.MovementPattern.CORE
import com.example.gymstart.exercises.domain.MovementPattern.EMPUJE_HORIZONTAL
import com.example.gymstart.exercises.domain.MovementPattern.EMPUJE_VERTICAL
import com.example.gymstart.exercises.domain.MovementPattern.JALON_HORIZONTAL
import com.example.gymstart.exercises.domain.MovementPattern.JALON_VERTICAL
import com.example.gymstart.exercises.domain.MovementPattern.SENTADILLA
import com.example.gymstart.exercises.domain.MovementPattern.ZANCADA
import com.example.gymstart.exercises.domain.Muscle
import com.example.gymstart.profile.domain.Goal
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile

enum class SplitType(val label: String) {
    CUERPO_COMPLETO("Cuerpo completo"),
    TORSO_PIERNA("Torso / Pierna"),
    EMPUJE_JALON_PIERNA("Empuje / Jalón / Pierna"),
}

/** Prescripción de un ejercicio dentro de un día. */
data class RoutineItem(
    val exerciseId: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val restSeconds: Int,
)

data class RoutineDay(val name: String, val items: List<RoutineItem>)

data class GeneratedRoutine(val split: SplitType, val days: List<RoutineDay>)

/**
 * Motor de recomendación basado en reglas (no IA).
 *
 * 1. Elige la división según los días disponibles.
 * 2. Cada día es una plantilla de "huecos" (patrón de movimiento + músculo opcional).
 * 3. Cada hueco se llena con un ejercicio de la biblioteca filtrado por equipo, nivel y lesiones.
 * 4. El objetivo define series, repeticiones y descanso.
 */
object RoutineGenerator {

    /** Un hueco de la plantilla. Si se indica [muscle], se prefiere un ejercicio que lo trabaje. */
    data class Slot(val pattern: MovementPattern, val muscle: Muscle? = null)

    private val FULL_BODY = listOf(
        Slot(SENTADILLA), Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL), Slot(BISAGRA),
        Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL), Slot(CORE),
    )
    private val UPPER = listOf(
        Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL), Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL),
        Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS), Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
    )
    private val LOWER = listOf(
        Slot(SENTADILLA), Slot(BISAGRA), Slot(ZANCADA),
        Slot(AISLAMIENTO_INFERIOR, Muscle.ISQUIOS), Slot(AISLAMIENTO_INFERIOR, Muscle.PANTORRILLAS), Slot(CORE),
    )
    private val PUSH = listOf(
        Slot(EMPUJE_HORIZONTAL), Slot(EMPUJE_VERTICAL), Slot(EMPUJE_HORIZONTAL, Muscle.HOMBROS),
        Slot(AISLAMIENTO_SUPERIOR, Muscle.HOMBROS), Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
    )
    private val PULL = listOf(
        Slot(JALON_VERTICAL), Slot(JALON_HORIZONTAL), Slot(JALON_HORIZONTAL),
        Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS), Slot(CORE),
    )
    private val LEGS = listOf(
        Slot(SENTADILLA), Slot(BISAGRA), Slot(ZANCADA),
        Slot(AISLAMIENTO_INFERIOR, Muscle.CUADRICEPS), Slot(AISLAMIENTO_INFERIOR, Muscle.PANTORRILLAS), Slot(CORE),
    )

    /** Minutos aproximados que ocupa un ejercicio (series + descansos + calentamiento). */
    private const val MINUTES_PER_EXERCISE = 9

    fun splitFor(days: Int): SplitType = when {
        days <= 3 -> SplitType.CUERPO_COMPLETO
        days == 4 -> SplitType.TORSO_PIERNA
        else -> SplitType.EMPUJE_JALON_PIERNA
    }

    fun generate(profile: Profile, library: List<Exercise>): GeneratedRoutine {
        val days = profile.daysPerWeek.coerceIn(2, 6)
        val split = splitFor(days)
        val available = library.filter { isSuitable(it, profile) }
        val maxExercises = (profile.sessionMinutes / MINUTES_PER_EXERCISE).coerceIn(3, 8)

        val templates: List<Pair<String, List<Slot>>> = when (split) {
            SplitType.CUERPO_COMPLETO -> List(days) { "Cuerpo completo ${'A' + it}" to FULL_BODY }
            SplitType.TORSO_PIERNA -> listOf(
                "Torso A" to UPPER, "Pierna A" to LOWER, "Torso B" to UPPER, "Pierna B" to LOWER,
            )
            SplitType.EMPUJE_JALON_PIERNA -> List(days) {
                when (it % 3) {
                    0 -> "Empuje ${it / 3 + 1}" to PUSH
                    1 -> "Jalón ${it / 3 + 1}" to PULL
                    else -> "Pierna ${it / 3 + 1}" to LEGS
                }
            }
        }

        val routineDays = templates.mapIndexed { dayIndex, (name, slots) ->
            val used = mutableSetOf<String>()
            val items = slots.take(maxExercises).mapNotNull { slot ->
                // Rota la elección por día para que los días repetidos (A/B) tengan variedad.
                pick(slot, available, used, rotation = dayIndex)?.let { ex ->
                    used += ex.id
                    prescribe(ex, profile)
                }
            }
            RoutineDay(name, items)
        }
        return GeneratedRoutine(split, routineDays)
    }

    /** Alternativas equivalentes: mismo patrón de movimiento y algún músculo principal en común. */
    fun alternatives(current: Exercise, library: List<Exercise>, profile: Profile): List<Exercise> =
        library.filter {
            it.id != current.id &&
                it.pattern == current.pattern &&
                it.primaryMuscles.any { m -> m in current.primaryMuscles } &&
                isSuitable(it, profile)
        }

    fun isSuitable(e: Exercise, p: Profile): Boolean =
        p.equipment.allows(e.equipment) &&
            e.difficulty.ordinal <= p.level.ordinal &&
            e.contraindications.none { it in p.injuries }

    private fun pick(slot: Slot, pool: List<Exercise>, used: Set<String>, rotation: Int): Exercise? {
        val byPattern = pool.filter { it.pattern == slot.pattern && it.id !in used }
        val isIsolation = slot.pattern == AISLAMIENTO_SUPERIOR || slot.pattern == AISLAMIENTO_INFERIOR
        val candidates = slot.muscle?.let { m ->
            val matching = byPattern.filter { m in it.primaryMuscles }
            // En aislamiento el músculo manda (no cambiar tríceps por bíceps); en compuestos se acepta otro.
            if (isIsolation) matching else matching.ifEmpty { byPattern }
        } ?: byPattern
        if (candidates.isEmpty()) return null
        // Prioriza el ejercicio más "pesado" (equipo de mayor nivel) y luego rota.
        val sorted = candidates.sortedWith(
            compareByDescending<Exercise> { it.equipment.ordinal }.thenBy { it.id }
        )
        return sorted[rotation % sorted.size]
    }

    fun prescribe(e: Exercise, p: Profile): RoutineItem {
        val compound = e.isCompound
        val (sets, repMin, repMax, rest) = when (p.goal) {
            Goal.FUERZA ->
                if (compound) Prescription(4, 3, 5, 180) else Prescription(3, 6, 8, 120)
            Goal.HIPERTROFIA ->
                if (compound) Prescription(3, 8, 12, 90) else Prescription(3, 10, 15, 60)
            Goal.RESISTENCIA -> Prescription(3, 15, 20, 45)
            Goal.SALUD_GENERAL ->
                if (compound) Prescription(3, 8, 12, 75) else Prescription(2, 12, 15, 60)
        }
        val adjustedSets = if (p.level == Level.PRINCIPIANTE) (sets - 1).coerceAtLeast(2) else sets
        return RoutineItem(e.id, adjustedSets, repMin, repMax, rest)
    }

    private data class Prescription(val sets: Int, val repMin: Int, val repMax: Int, val rest: Int)
}
