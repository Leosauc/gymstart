package com.example.gymstart.progress.domain

import com.example.gymstart.core.util.roundToPlate
import kotlin.math.max
import com.example.gymstart.core.util.KG_TO_LB
import com.example.gymstart.profile.domain.Units

/** Una serie, tal como la necesita el motor (independiente de Room). */
data class SetPerformance(val weightKg: Double, val reps: Int, val rir: Int?)

/** Todas las series de un ejercicio dentro de una sesión. */
data class SessionPerformance(val sets: List<SetPerformance>) {
    val topWeight: Double get() = sets.maxOfOrNull { it.weightKg } ?: 0.0
    val maxReps: Int get() = sets.maxOfOrNull{it.reps}?:0
}
enum class RecordType(val label: String){
    WEIGHT("peso máximo"),
    ESTIMATED_1RM("1RM estimado"),
    VOLUME("volumen"),
    REPS("repeticiones"),
}

sealed interface Recommendation {
    /** Texto para el usuario, con el peso en sus unidades (kg o lb). */
    fun message(units: Units): String

    data class IncreaseWeight(val fromKg: Double, val toKg: Double) : Recommendation {
        override fun message(units: Units) =
            "¡Completaste el rango! Sube a ${formatWeight(toKg, units)} la próxima vez."
    }

    data class KeepWeight(val weightKg: Double) : Recommendation {
        override fun message(units: Units) =
            "Mantén ${formatWeight(weightKg, units)} y busca hacer más repeticiones."
    }

    data class Deload(val fromKg: Double, val toKg: Double) : Recommendation {
        override fun message(units: Units) =
            "Llevas varias sesiones por debajo del rango. Baja a ${formatWeight(toKg, units)} o haz una semana de descarga."
    }

    /** Ejercicio con peso corporal en el tope del rango: no hay peso que subir. */
    data object HarderVariant : Recommendation {
        override fun message(units: Units) = "¡Dominas el rango! Añade lastre o pasa a una variante más difícil."
    }

    data object NoData : Recommendation {
        override fun message(units: Units) = "Registra series para recibir recomendaciones."
    }
}

/** Convierte un peso guardado en kg al texto en la unidad del usuario, p. ej. "62.5 kg" o "135 lb". */
fun formatWeight(kg: Double, units: Units): String = when (units) {
    Units.KG -> "%.1f kg".format(kg)
    Units.LB -> "%.0f lb".format(kg * KG_TO_LB)
}

/**
 * Reglas de sobrecarga progresiva (doble progresión).
 *
 * - Todas las series en el tope del rango con RIR ≥ 1 → subir 2.5–5 %.
 * - Dentro del rango → mantener el peso y buscar más repeticiones.
 * - Por debajo del rango en [SESSIONS_FOR_DELOAD] sesiones seguidas → bajar peso o descarga.
 */
object ProgressionEngine {

    const val SESSIONS_FOR_DELOAD = 2
    private const val MIN_INCREASE = 0.025
    private const val MAX_INCREASE = 0.05
    private const val DELOAD_FACTOR = 0.90

    private const val RECORD_EPSILON = 0.01

    fun plateStepKg(units: Units): Double = when (units){
        Units.KG -> 2.5
        Units.LB -> 5.0 / KG_TO_LB
    }

    /** 1RM estimado con la fórmula de Epley: peso × (1 + reps / 30). */
    fun epley1RM(weightKg: Double, reps: Int): Double =
        if (reps <= 0) 0.0 else if (reps == 1) weightKg else weightKg * (1 + reps / 30.0)

    fun bestEstimated1RM(session: SessionPerformance): Double =
        session.sets.maxOfOrNull { epley1RM(it.weightKg, it.reps) } ?: 0.0

    /** Volumen = Σ peso × repeticiones. */
    fun volume(session: SessionPerformance): Double = session.sets.sumOf { it.weightKg * it.reps }

    /**
     * @param history sesiones de este ejercicio, la más reciente primero.
     * @param plateStepKg incremento mínimo de disco disponible.
     */
    fun recommend(
        history: List<SessionPerformance>,
        repMin: Int,
        repMax: Int,
        plateStepKg: Double = 2.5,
    ): Recommendation {
        val last = history.firstOrNull()?.takeIf { it.sets.isNotEmpty() } ?: return Recommendation.NoData
        val weight = last.topWeight

        val allAtTop = last.sets.all { it.reps >= repMax && (it.rir ?: 0) >= 1 }
        if (allAtTop && weight <= 0.0) return Recommendation.HarderVariant
        if (allAtTop) {
            // Incremento proporcional: cargas ligeras suben ~5 %, pesadas ~2.5 %, mínimo un disco.
            val pct = if (weight < 40) MAX_INCREASE else MIN_INCREASE
            val target = max(weight + plateStepKg, (weight * (1 + pct)).roundToPlate(plateStepKg))
            return Recommendation.IncreaseWeight(weight, target)
        }

        val recent = history.take(SESSIONS_FOR_DELOAD)
        val belowRangeStreak = recent.size == SESSIONS_FOR_DELOAD &&
            recent.all { s -> s.sets.any { it.reps < repMin } }
        if (belowRangeStreak) {
            val target = (weight * DELOAD_FACTOR).roundToPlate(plateStepKg)
            return Recommendation.Deload(weight, target)
        }

        return Recommendation.KeepWeight(weight)
    }
    /**
     * Récords batidos en la sesión más reciente frente a todas las anteriores.
     * La primera vez que se hace un ejercicio no cuenta (no hay con qué comparar).
     * @param history sesiones de este ejercicio, la más reciente primero.
     */
    fun newRecords(history: List<SessionPerformance>): List<RecordType>
    {
        val current = history.firstOrNull()?.takeIf {
            it.sets.isNotEmpty()
        }?: return emptyList()
        val previous = history.drop(1).filter { it.sets.isNotEmpty() }
        if (previous.isEmpty()) return emptyList()

        fun beats(now: Double, best: Double) = now > best + RECORD_EPSILON
        return buildList {
            if (current.topWeight <= 0.0){
                if (current.maxReps > previous.maxOf { it.maxReps })
                    add(RecordType.REPS)
            } else {
                if (beats(current.topWeight, previous.maxOf {
                    it.topWeight })) add(RecordType.WEIGHT)
                if (beats(bestEstimated1RM(current), previous.maxOf {
                    bestEstimated1RM(it) })) add(RecordType.ESTIMATED_1RM)
                if (beats(volume(current), previous.maxOf {
                    volume(it) })) add(RecordType.VOLUME)
            }
        }
    }
}
