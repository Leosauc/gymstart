package com.example.gymstart.progress.domain

import com.example.gymstart.core.util.roundToPlate
import kotlin.math.max

/** Una serie, tal como la necesita el motor (independiente de Room). */
data class SetPerformance(val weightKg: Double, val reps: Int, val rir: Int?)

/** Todas las series de un ejercicio dentro de una sesión. */
data class SessionPerformance(val sets: List<SetPerformance>) {
    val topWeight: Double get() = sets.maxOfOrNull { it.weightKg } ?: 0.0
}

sealed interface Recommendation {
    val message: String

    data class IncreaseWeight(val fromKg: Double, val toKg: Double) : Recommendation {
        override val message = "¡Completaste el rango! Sube a %.1f kg la próxima vez.".format(toKg)
    }

    data class KeepWeight(val weightKg: Double) : Recommendation {
        override val message = "Mantén %.1f kg y busca hacer más repeticiones.".format(weightKg)
    }

    data class Deload(val fromKg: Double, val toKg: Double) : Recommendation {
        override val message =
            "Llevas varias sesiones por debajo del rango. Baja a %.1f kg o haz una semana de descarga.".format(toKg)
    }

    /** Ejercicio con peso corporal en el tope del rango: no hay peso que subir. */
    data object HarderVariant : Recommendation {
        override val message = "¡Dominas el rango! Añade lastre o pasa a una variante más difícil."
    }

    data object NoData : Recommendation {
        override val message = "Registra series para recibir recomendaciones."
    }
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
}
