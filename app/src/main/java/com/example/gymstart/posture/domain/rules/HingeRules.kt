package com.example.gymstart.posture.domain.rules

import com.example.gymstart.posture.domain.AngleUtils
import com.example.gymstart.posture.domain.Landmark
import com.example.gymstart.posture.domain.PoseFrame
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Reglas para el peso muerto rumano (bisagra de cadera) visto de lado.
 *
 * - Rodillas: en el punto más bajo el ángulo de rodilla debe ser ≥ [MIN_KNEE_ANGLE]
 *   (rodillas suaves, no sentadilla).
 * - Bisagra: el ángulo de cadera abajo debe ser ≤ [MAX_HIP_ANGLE_AT_BOTTOM].
 * - Trayectoria: la muñeca no debe alejarse del tobillo más de [MAX_BAR_DRIFT] × largo del muslo.
 *
 * La espalda redondeada NO se evalúa: con los puntos de MediaPipe no es confiable.
 */
object HingeRules : ExerciseRules {

    override val exerciseIds = setOf("peso_muerto_rumano_barra", "peso_muerto_rumano_mancuernas")
    override val recordingHint =
        "Coloca el teléfono de lado, a la altura de la cadera, a 2–3 m. Que se vea todo tu cuerpo y las pesas."

    private const val STANDING_ANGLE = 165.0
    private const val DESCENT_START_ANGLE = 150.0
    private const val MIN_KNEE_ANGLE = 140.0
    private const val MAX_HIP_ANGLE_AT_BOTTOM = 130.0
    private const val MAX_BAR_DRIFT = 0.30
    private const val MIN_VISIBILITY = 0.5f

    private data class Side(val shoulder: Int, val wrist: Int, val hip: Int, val knee: Int, val ankle: Int)

    private val LEFT = Side(Landmark.LEFT_SHOULDER, Landmark.LEFT_WRIST, Landmark.LEFT_HIP, Landmark.LEFT_KNEE, Landmark.LEFT_ANKLE)
    private val RIGHT = Side(Landmark.RIGHT_SHOULDER, Landmark.RIGHT_WRIST, Landmark.RIGHT_HIP, Landmark.RIGHT_KNEE, Landmark.RIGHT_ANKLE)

    override fun evaluate(exerciseId: String, frames: List<PoseFrame>): AnalysisReport {
        if (frames.isEmpty()) return noPose(exerciseId)

        val side = listOf(LEFT, RIGHT).maxBy { s ->
            frames.sumOf { f -> (f[s.hip].visibility + f[s.knee].visibility + f[s.ankle].visibility).toDouble() }
        }
        val usable = frames.filter { f ->
            listOf(side.shoulder, side.wrist, side.hip, side.knee, side.ankle).all { f[it].visibility >= MIN_VISIBILITY }
        }
        if (usable.size < 5) return noPose(exerciseId)

        val hip = AngleUtils.smooth(usable.map { AngleUtils.angle(it[side.shoulder], it[side.hip], it[side.knee]) })
        val knee = AngleUtils.smooth(usable.map { AngleUtils.angle(it[side.hip], it[side.knee], it[side.ankle]) })

        val findings = mutableListOf<Finding>()
        var rep = 0
        var inRep = false
        var bottomIdx = -1
        hip.forEachIndexed { i, angle ->
            if (!inRep && angle < DESCENT_START_ANGLE) {
                inRep = true
                bottomIdx = i
            }
            if (inRep) {
                if (angle < hip[bottomIdx]) bottomIdx = i
                if (angle > STANDING_ANGLE) {
                    rep++
                    val f = usable[bottomIdx]
                    // Distancia horizontal muñeca-tobillo, relativa al largo del muslo
                    // (así no depende de lo cerca o lejos que esté la cámara).
                    val thigh = hypot(f[side.hip].x - f[side.knee].x, f[side.hip].y - f[side.knee].y)
                    val drift = if (thigh > 0f) abs(f[side.wrist].x - f[side.ankle].x) / thigh else 0f
                    findings += evaluateRep(rep, f.timestampMs, hip[bottomIdx], knee[bottomIdx], drift.toDouble())
                    inRep = false
                }
            }
        }

        if (rep == 0) {
            findings += Finding(
                usable.first().timestampMs, Severity.INFO,
                "No se detectaron repeticiones completas. Asegúrate de terminar cada una de pie, con la cadera extendida.",
            )
        }
        findings += Finding(
            usable.last().timestampMs, Severity.INFO,
            "Recuerda: la app no puede ver si redondeas la espalda. Mantenla neutra en todo el movimiento.",
        )

        val problems = findings.count { it.severity != Severity.INFO }
        val summary = when {
            rep == 0 -> "Sin repeticiones detectadas."
            problems == 0 -> "¡Buena bisagra! $rep repeticiones sin observaciones."
            else -> "$rep repeticiones, $problems observaciones. Revisa los momentos marcados."
        }
        return AnalysisReport(exerciseId, rep, findings, summary)
    }

    private fun evaluateRep(rep: Int, t: Long, hipAngle: Double, kneeAngle: Double, drift: Double): List<Finding> {
        val out = mutableListOf<Finding>()
        if (kneeAngle < MIN_KNEE_ANGLE) {
            out += Finding(
                t, Severity.ADVERTENCIA,
                "Rep $rep: doblas mucho las rodillas (%.0f°); parece sentadilla. Mantenlas casi rectas y lleva la cadera atrás.".format(kneeAngle),
                rep,
            )
        }
        if (hipAngle > MAX_HIP_ANGLE_AT_BOTTOM) {
            out += Finding(
                t, Severity.ADVERTENCIA,
                "Rep $rep: bisagra corta (cadera a %.0f°). Empuja la cadera más hacia atrás hasta sentir los isquios.".format(hipAngle),
                rep,
            )
        }
        if (drift > MAX_BAR_DRIFT) {
            out += Finding(
                t, Severity.ADVERTENCIA,
                "Rep $rep: las pesas se alejan del cuerpo. Deslízalas pegadas a los muslos y espinillas.",
                rep,
            )
        }
        if (out.isEmpty()) {
            out += Finding(t, Severity.INFO, "Rep $rep: correcta (cadera %.0f°, rodilla %.0f°).".format(hipAngle, kneeAngle), rep)
        }
        return out
    }

    private fun noPose(exerciseId: String) = AnalysisReport(
        exerciseId, 0,
        listOf(Finding(0, Severity.ERROR, "No se detectó bien el cuerpo. $recordingHint")),
        "No se pudo analizar el video.",
    )
}