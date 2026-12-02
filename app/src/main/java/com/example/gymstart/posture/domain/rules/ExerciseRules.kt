package com.example.gymstart.posture.domain.rules

import com.example.gymstart.posture.domain.PoseFrame

enum class Severity { INFO, ADVERTENCIA, ERROR }

/** Una observación del análisis, ligada a un momento del video. */
data class Finding(
    val timestampMs: Long,
    val severity: Severity,
    val message: String,
    val rep: Int? = null,
)

data class AnalysisReport(
    val exerciseId: String,
    val repCount: Int,
    val findings: List<Finding>,
    val summary: String,
)

/** Reglas técnicas propias de un ejercicio. */
interface ExerciseRules {
    /** IDs del catálogo (exercises.json) a los que aplican estas reglas. */
    val exerciseIds: Set<String>
    val recordingHint: String
    fun evaluate(exerciseId: String, frames: List<PoseFrame>): AnalysisReport
}

/** Registro de reglas disponibles. Añade aquí nuevas reglas (p. ej. PushUpRules, HingeRules). */
object RulesRegistry {
    private val all: List<ExerciseRules> = listOf(SquatRules, PushUpRules, HingeRules)

    fun forExercise(exerciseId: String): ExerciseRules? = all.firstOrNull { exerciseId in it.exerciseIds }
}
