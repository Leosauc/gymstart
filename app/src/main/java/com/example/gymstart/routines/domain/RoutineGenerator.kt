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
import com.example.gymstart.exercises.domain.unsuitableReasons
import com.example.gymstart.profile.domain.Goal
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile

enum class SplitType(val label: String) {
    CUERPO_COMPLETO("Cuerpo completo"),
    TORSO_PIERNA("Torso / Pierna"),
    EMPUJE_JALON_PIERNA("Empuje / Jalón / Pierna"),
    EMPUJE_JALON_PIERNA_TORSO_PIERNA("Empuje / Jalón / Pierna + Torso / Pierna"),
    CIRCUITO("Circuito de cuerpo completo"),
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
 * El objetivo decide casi todo:
 * 1. La división de la semana (según objetivo y días disponibles).
 * 2. Las plantillas de cada día: qué patrones de movimiento y cuánto aislamiento.
 * 3. Qué ejercicio se prefiere para cada hueco (barra, mancuernas, el más seguro…).
 * 4. Si los días repetidos varían (A/B) o repiten los mismos ejercicios.
 * 5. Series, repeticiones y descanso.
 */
object RoutineGenerator {

    /**
     * Súbelo cuando cambien las reglas: las rutinas guardadas con otra versión se
     * regeneran al abrir la app (ver RoutineRepository.profileKey).
     */
    const val VERSION = 4

    /** Un hueco de la plantilla. Si se indica [muscle], se prefiere un ejercicio que lo trabaje. */
    data class Slot(val pattern: MovementPattern, val muscle: Muscle? = null)

    /** Plantillas de día de un objetivo. Las variantes B por defecto son iguales a las A. */
    private class Templates(
        val fullA: List<Slot>,
        val fullB: List<Slot> = fullA,
        val upperA: List<Slot>,
        val upperB: List<Slot> = upperA,
        val lowerA: List<Slot>,
        val lowerB: List<Slot> = lowerA,
        val push: List<Slot> = upperA,
        val pull: List<Slot> = upperB,
        val legs: List<Slot> = lowerA,
    )

    /** Cómo se elige el ejercicio de cada hueco. */
    private class Style(
        /** Orden de preferencia entre los candidatos (el primero gana). */
        val preference: Comparator<Exercise>,
        /** true: cada día rota de ejercicio (variedad). false: se repiten (especificidad). */
        val rotate: Boolean,
        /** Minutos aproximados por ejercicio (series + descansos). Define cuántos caben. */
        val minutesPerExercise: Int,
    )

    // ---------- Preferencias de ejercicio ----------

    /** Primero el equipo más "pesado" (barra > mancuernas > peso corporal). */
    private val HEAVIEST_FIRST =
        compareByDescending<Exercise> { it.equipment.ordinal }.thenBy { it.id }

    /** Primero peso corporal y mancuernas: fáciles de encadenar sin esperar máquinas. */
    private val LIGHTEST_FIRST =
        compareBy<Exercise> { it.equipment.ordinal }.thenBy { it.id }

    /** Primero lo más sencillo y con menos contraindicaciones. */
    private val SAFEST_FIRST =
        compareBy<Exercise> { it.difficulty.ordinal }
            .thenBy { it.contraindications.size }
            .thenByDescending { it.equipment.ordinal }
            .thenBy { it.id }

    // ---------- Plantillas por objetivo ----------

    /** Fuerza: pocos ejercicios, un básico de barra al inicio de cada día y poco aislamiento. */
    private val STRENGTH = Templates(
        fullA = listOf(Slot(SENTADILLA), Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL), Slot(CORE)),
        fullB = listOf(Slot(BISAGRA), Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL), Slot(CORE)),
        upperA = listOf(
            Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL), Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
        ),
        upperB = listOf(
            Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL), Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS),
        ),
        lowerA = listOf(Slot(SENTADILLA), Slot(BISAGRA), Slot(ZANCADA), Slot(CORE)),
        lowerB = listOf(Slot(BISAGRA), Slot(SENTADILLA), Slot(ZANCADA), Slot(CORE)),
        push = listOf(
            Slot(EMPUJE_HORIZONTAL), Slot(EMPUJE_VERTICAL), Slot(EMPUJE_HORIZONTAL),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
        ),
        pull = listOf(
            Slot(BISAGRA), Slot(JALON_HORIZONTAL), Slot(JALON_VERTICAL),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS),
        ),
        legs = listOf(Slot(SENTADILLA), Slot(ZANCADA), Slot(AISLAMIENTO_INFERIOR, Muscle.ISQUIOS), Slot(CORE)),
    )

    /** Hipertrofia: compuestos primero y bastante aislamiento para sumar volumen por músculo. */
    private val HYPERTROPHY = Templates(
        fullA = listOf(
            Slot(SENTADILLA), Slot(EMPUJE_HORIZONTAL), Slot(JALON_VERTICAL), Slot(BISAGRA),
            Slot(EMPUJE_VERTICAL), Slot(JALON_HORIZONTAL),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.HOMBROS), Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
        ),
        upperA = listOf(
            Slot(EMPUJE_HORIZONTAL), Slot(JALON_VERTICAL), Slot(EMPUJE_HORIZONTAL, Muscle.HOMBROS),
            Slot(JALON_HORIZONTAL), Slot(AISLAMIENTO_SUPERIOR, Muscle.HOMBROS),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS), Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
        ),
        upperB = listOf(
            Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL), Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.PECHO), Slot(AISLAMIENTO_SUPERIOR, Muscle.ESPALDA),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS), Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
        ),
        lowerA = listOf(
            Slot(SENTADILLA), Slot(BISAGRA), Slot(ZANCADA),
            Slot(AISLAMIENTO_INFERIOR, Muscle.CUADRICEPS), Slot(AISLAMIENTO_INFERIOR, Muscle.ISQUIOS),
            Slot(AISLAMIENTO_INFERIOR, Muscle.PANTORRILLAS),
        ),
        lowerB = listOf(
            Slot(BISAGRA), Slot(SENTADILLA), Slot(ZANCADA),
            Slot(AISLAMIENTO_INFERIOR, Muscle.ISQUIOS), Slot(AISLAMIENTO_INFERIOR, Muscle.CUADRICEPS),
            Slot(AISLAMIENTO_INFERIOR, Muscle.PANTORRILLAS),
        ),
        push = listOf(
            Slot(EMPUJE_HORIZONTAL), Slot(EMPUJE_VERTICAL), Slot(EMPUJE_HORIZONTAL, Muscle.HOMBROS),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.PECHO), Slot(AISLAMIENTO_SUPERIOR, Muscle.HOMBROS),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS), Slot(AISLAMIENTO_SUPERIOR, Muscle.TRICEPS),
        ),
        pull = listOf(
            Slot(JALON_VERTICAL), Slot(JALON_HORIZONTAL), Slot(JALON_HORIZONTAL),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.ESPALDA), Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS),
            Slot(AISLAMIENTO_SUPERIOR, Muscle.BICEPS), Slot(CORE),
        ),
        legs = listOf(
            Slot(SENTADILLA), Slot(BISAGRA), Slot(ZANCADA),
            Slot(AISLAMIENTO_INFERIOR, Muscle.CUADRICEPS), Slot(AISLAMIENTO_INFERIOR, Muscle.ISQUIOS),
            Slot(AISLAMIENTO_INFERIOR, Muscle.PANTORRILLAS), Slot(CORE),
        ),
    )

    /** Resistencia: circuito que alterna tren inferior y superior para no parar entre ejercicios. */
    private val CIRCUIT = listOf(
        Slot(SENTADILLA), Slot(EMPUJE_HORIZONTAL), Slot(ZANCADA), Slot(JALON_HORIZONTAL),
        Slot(BISAGRA), Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL), Slot(CORE),
    )
    private val ENDURANCE = Templates(fullA = CIRCUIT, upperA = CIRCUIT, lowerA = CIRCUIT)

    /** Salud general: un ejercicio por patrón básico y core, sin rebuscar. */
    private val HEALTH = Templates(
        fullA = listOf(
            Slot(SENTADILLA), Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL), Slot(BISAGRA),
            Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL), Slot(CORE),
        ),
        upperA = listOf(
            Slot(EMPUJE_HORIZONTAL), Slot(JALON_HORIZONTAL), Slot(EMPUJE_VERTICAL), Slot(JALON_VERTICAL), Slot(CORE),
        ),
        lowerA = listOf(
            Slot(SENTADILLA), Slot(BISAGRA), Slot(ZANCADA),
            Slot(AISLAMIENTO_INFERIOR, Muscle.PANTORRILLAS), Slot(CORE),
        ),
    )

    private fun templatesFor(goal: Goal) = when (goal) {
        Goal.FUERZA -> STRENGTH
        Goal.HIPERTROFIA -> HYPERTROPHY
        Goal.RESISTENCIA -> ENDURANCE
        Goal.SALUD_GENERAL -> HEALTH
    }

    private fun styleFor(goal: Goal) = when (goal) {
        // Para ganar fuerza hay que repetir los mismos básicos y progresar en ellos.
        Goal.FUERZA -> Style(HEAVIEST_FIRST, rotate = false, minutesPerExercise = 12)
        Goal.HIPERTROFIA -> Style(HEAVIEST_FIRST, rotate = true, minutesPerExercise = 8)
        Goal.RESISTENCIA -> Style(LIGHTEST_FIRST, rotate = true, minutesPerExercise = 6)
        // Una rutina estable es más fácil de aprender y hacer con buena técnica.
        Goal.SALUD_GENERAL -> Style(SAFEST_FIRST, rotate = false, minutesPerExercise = 8)
    }

    // ---------- División de la semana ----------

    fun splitFor(days: Int, goal: Goal): SplitType = when (goal) {
        Goal.RESISTENCIA -> SplitType.CIRCUITO
        Goal.SALUD_GENERAL -> if (days <= 3) SplitType.CUERPO_COMPLETO else SplitType.TORSO_PIERNA
        Goal.FUERZA -> when {
            days <= 3 -> SplitType.CUERPO_COMPLETO
            days == 5 -> SplitType.EMPUJE_JALON_PIERNA_TORSO_PIERNA
            else -> SplitType.TORSO_PIERNA
        }
        Goal.HIPERTROFIA -> when {
            days <= 3 -> SplitType.CUERPO_COMPLETO
            days == 4 -> SplitType.TORSO_PIERNA
            days == 5 -> SplitType.EMPUJE_JALON_PIERNA_TORSO_PIERNA
            else -> SplitType.EMPUJE_JALON_PIERNA
        }
    }

    private fun schedule(split: SplitType, days: Int, t: Templates): List<Pair<String, List<Slot>>> =
        when (split) {
            SplitType.CUERPO_COMPLETO -> List(days) {
                "Cuerpo completo ${'A' + it}" to (if (it % 2 == 0) t.fullA else t.fullB)
            }
            SplitType.CIRCUITO -> List(days) { "Circuito ${'A' + it}" to t.fullA }
            SplitType.TORSO_PIERNA -> List(days) {
                val round = it / 2 // 0 → variante A, 1 → B, 2 → A…
                val letter = 'A' + round
                if (it % 2 == 0) "Torso $letter" to (if (round % 2 == 0) t.upperA else t.upperB)
                else "Pierna $letter" to (if (round % 2 == 0) t.lowerA else t.lowerB)
            }
            SplitType.EMPUJE_JALON_PIERNA -> List(days) {
                when (it % 3) {
                    0 -> "Empuje ${it / 3 + 1}" to t.push
                    1 -> "Jalón ${it / 3 + 1}" to t.pull
                    else -> "Pierna ${it / 3 + 1}" to t.legs
                }
            }
            SplitType.EMPUJE_JALON_PIERNA_TORSO_PIERNA -> listOf(
                "Empuje" to t.push,
                "Jalón" to t.pull,
                "Pierna A" to t.legs,
                "Torso" to t.upperA,
                "Pierna B" to t.lowerB,
            )
        }

    // ---------- Generación ----------

    fun generate(profile: Profile, library: List<Exercise>): GeneratedRoutine {
        val days = profile.daysPerWeek.coerceIn(2, 6)
        val split = splitFor(days, profile.goal)
        val style = styleFor(profile.goal)
        val available = library.filter { isSuitable(it, profile) }
        val maxExercises = (profile.sessionMinutes / style.minutesPerExercise).coerceIn(3, 9)

        val routineDays = schedule(split, days, templatesFor(profile.goal)).mapIndexed { dayIndex, (name, slots) ->
            val used = mutableSetOf<String>()
            val rotation = if (style.rotate) dayIndex else 0
            val exercises = slots.take(maxExercises).mapNotNull { slot ->
                pick(slot, available, used, style.preference, rotation)?.also { used += it.id }
            }
            val items = exercises.mapIndexed { i, ex ->
                prescribe(ex, profile, isMainLift = i == 0 && ex.isCompound)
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

    /** Equipo disponible, nivel suficiente y sin lesiones que lo contraindiquen (ver unsuitableReasons). */
    fun isSuitable(e: Exercise, p: Profile): Boolean = e.unsuitableReasons(p).isEmpty()

    private fun pick(
        slot: Slot,
        pool: List<Exercise>,
        used: Set<String>,
        preference: Comparator<Exercise>,
        rotation: Int,
    ): Exercise? {
        val byPattern = pool.filter { it.pattern == slot.pattern && it.id !in used }
        val isIsolation = slot.pattern == AISLAMIENTO_SUPERIOR || slot.pattern == AISLAMIENTO_INFERIOR
        val candidates = slot.muscle?.let { m ->
            val matching = byPattern.filter { m in it.primaryMuscles }
            // En aislamiento el músculo manda (no cambiar tríceps por bíceps); en compuestos se acepta otro.
            if (isIsolation) matching else matching.ifEmpty { byPattern }
        } ?: byPattern
        if (candidates.isEmpty()) return null
        val sorted = candidates.sortedWith(preference)
        return sorted[rotation % sorted.size]
    }

    /**
     * Series, repeticiones y descanso según objetivo.
     * @param isMainLift primer ejercicio compuesto del día: en Fuerza es el básico que se trabaja pesado.
     */
    fun prescribe(e: Exercise, p: Profile, isMainLift: Boolean = false): RoutineItem {
        val compound = e.isCompound
        val (sets, repMin, repMax, rest) = when (p.goal) {
            Goal.FUERZA -> when {
                isMainLift -> Prescription(5, 3, 5, 180)
                compound -> Prescription(3, 6, 8, 120)
                else -> Prescription(3, 8, 12, 90)
            }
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
