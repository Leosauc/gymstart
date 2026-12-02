package com.example.gymstart.posture.domain.rules

import com.example.gymstart.posture.domain.AngleUtils
import com.example.gymstart.posture.domain.Landmark
import com.example.gymstart.posture.domain.PoseFrame

/**
 * Reglas para la sentadilla vista de lado.
 *
 * - Profundidad: el ángulo de rodilla (cadera-rodilla-tobillo) en el punto más bajo
 *   debe ser ≤ [DEPTH_MAX_KNEE_ANGLE] (muslo ~paralelo al suelo).
 * - Torso: la inclinación del torso respecto a la vertical en el punto más bajo
 *   no debería superar [MAX_TORSO_LEAN].
 */
object SquatRules : ExerciseRules {

    override val exerciseIds = setOf("sentadilla_barra", "sentadilla_goblet", "sentadilla_peso_corporal")
    override val recordingHint =
        "Coloca el teléfono de lado, a la altura de la cadera, a 2–3 m. Que se vea todo tu cuerpo."

    private const val STANDING_ANGLE = 160.0
    private const val DESCENT_START_ANGLE = 140.0
    private const val DEPTH_MAX_KNEE_ANGLE = 100.0
    private const val MAX_TORSO_LEAN = 55.0
    private const val MIN_VISIBILITY = 0.5f

    private data class Side(val shoulder: Int, val hip: Int, val knee: Int, val ankle: Int)

    private val LEFT = Side(Landmark.LEFT_SHOULDER, Landmark.LEFT_HIP, Landmark.LEFT_KNEE, Landmark.LEFT_ANKLE)
    private val RIGHT = Side(Landmark.RIGHT_SHOULDER, Landmark.RIGHT_HIP, Landmark.RIGHT_KNEE, Landmark.RIGHT_ANKLE)

    override fun evaluate(exerciseId: String, frames: List<PoseFrame>): AnalysisReport {
        if (frames.isEmpty()) return noPose(exerciseId)

        // En vista lateral, un lado queda oculto: usamos el que la cámara ve mejor.
        val side = listOf(LEFT, RIGHT).maxBy { s ->
            frames.sumOf { f -> (f[s.hip].visibility + f[s.knee].visibility + f[s.ankle].visibility).toDouble() }
        }
        val usable = frames.filter { f ->
            listOf(side.shoulder, side.hip, side.knee, side.ankle).all { f[it].visibility >= MIN_VISIBILITY }
        }
        if (usable.size < 5) return noPose(exerciseId)

        val knee = AngleUtils.smooth(usable.map { AngleUtils.angle(it[side.hip], it[side.knee], it[side.ankle]) })
        val torso = AngleUtils.smooth(usable.map { AngleUtils.inclinationFromVertical(it[side.hip], it[side.shoulder]) })

        // Detección de repeticiones con una máquina de estados sobre el ángulo de rodilla.
        val findings = mutableListOf<Finding>()
        var rep = 0
        var inRep = false
        var bottomIdx = -1
        knee.forEachIndexed { i, angle ->
            if (!inRep && angle < DESCENT_START_ANGLE) {
                inRep = true
                bottomIdx = i
            }
            if (inRep) {
                if (angle < knee[bottomIdx]) bottomIdx = i
                if (angle > STANDING_ANGLE) {
                    rep++
                    findings += evaluateRep(rep, usable[bottomIdx].timestampMs, knee[bottomIdx], torso[bottomIdx])
                    inRep = false
                }
            }
        }

        if (rep == 0) {
            findings += Finding(
                usable.first().timestampMs, Severity.INFO,
                "No se detectaron repeticiones completas. Asegúrate de subir hasta quedar de pie.",
            )
        }

        val problems = findings.count { it.severity != Severity.INFO }
        val summary = when {
            rep == 0 -> "Sin repeticiones detectadas."
            problems == 0 -> "¡Buena técnica! $rep repeticiones sin observaciones."
            else -> "$rep repeticiones, $problems observaciones. Revisa los momentos marcados."
        }
        return AnalysisReport(exerciseId, rep, findings, summary)
    }

    private fun evaluateRep(rep: Int, t: Long, kneeAngle: Double, torsoLean: Double): List<Finding> {
        val out = mutableListOf<Finding>()
        if (kneeAngle > DEPTH_MAX_KNEE_ANGLE) {
            out += Finding(
                t, Severity.ADVERTENCIA,
                "Rep $rep: profundidad insuficiente (rodilla a %.0f°). Intenta bajar hasta que el muslo quede paralelo.".format(kneeAngle),
                rep,
            )
        }
        if (torsoLean > MAX_TORSO_LEAN) {
            out += Finding(
                t, Severity.ADVERTENCIA,
                "Rep $rep: torso muy inclinado (%.0f° respecto a la vertical). Mantén el pecho arriba.".format(torsoLean),
                rep,
            )
        }
        if (out.isEmpty()) {
            out += Finding(t, Severity.INFO, "Rep $rep: correcta (rodilla %.0f°, torso %.0f°).".format(kneeAngle, torsoLean), rep)
        }
        return out
    }

    private fun noPose(exerciseId: String) = AnalysisReport(
        exerciseId, 0,
        listOf(Finding(0, Severity.ERROR, "No se detectó bien el cuerpo. $recordingHint")),
        "No se pudo analizar el video.",
    )
}
