package com.example.gymstart.posture.domain.rules

import com.example.gymstart.posture.domain.AngleUtils
import com.example.gymstart.posture.domain.Landmark
import com.example.gymstart.posture.domain.PoseFrame
import com.example.gymstart.posture.domain.Point

/**
 * Reglas para flexiones vistas de lado.
 *
 * - Profundidad: el ángulo de codo (hombro-codo-muñeca) en el punto más bajo
 *   debe ser ≤ [DEPTH_MAX_ELBOW_ANGLE].
 * - Línea del cuerpo: el ángulo hombro-cadera-tobillo debe ser ≥ [MIN_BODY_LINE]
 *   (cuerpo recto). Si no, se indica si la cadera está caída o demasiado alta.
 */
object PushUpRules : ExerciseRules {

    override val exerciseIds = setOf("flexiones", "flexiones_diamante")
    override val recordingHint =
        "Coloca el teléfono en el suelo, de lado, a unos 2 m. Que se vea todo tu cuerpo, de la cabeza a los pies."

    private const val TOP_ANGLE = 150.0
    private const val DESCENT_START_ANGLE = 130.0
    private const val DEPTH_MAX_ELBOW_ANGLE = 100.0
    private const val MIN_BODY_LINE = 160.0
    private const val MIN_VISIBILITY = 0.5f

    private data class Side(val shoulder: Int, val elbow: Int, val wrist: Int, val hip: Int, val ankle: Int)

    private val LEFT = Side(Landmark.LEFT_SHOULDER, Landmark.LEFT_ELBOW, Landmark.LEFT_WRIST, Landmark.LEFT_HIP, Landmark.LEFT_ANKLE)
    private val RIGHT = Side(Landmark.RIGHT_SHOULDER, Landmark.RIGHT_ELBOW, Landmark.RIGHT_WRIST, Landmark.RIGHT_HIP, Landmark.RIGHT_ANKLE)

    override fun evaluate(exerciseId: String, frames: List<PoseFrame>): AnalysisReport {
        if (frames.isEmpty()) return noPose(exerciseId)

        // Usamos el lado del cuerpo que la cámara ve mejor.
        val side = listOf(LEFT, RIGHT).maxBy { s ->
            frames.sumOf { f -> (f[s.shoulder].visibility + f[s.elbow].visibility + f[s.wrist].visibility).toDouble() }
        }
        val usable = frames.filter { f ->
            listOf(side.shoulder, side.elbow, side.wrist, side.hip, side.ankle).all { f[it].visibility >= MIN_VISIBILITY }
        }
        if (usable.size < 5) return noPose(exerciseId)

        val elbow = AngleUtils.smooth(usable.map { AngleUtils.angle(it[side.shoulder], it[side.elbow], it[side.wrist]) })
        val bodyLine = AngleUtils.smooth(usable.map { AngleUtils.angle(it[side.shoulder], it[side.hip], it[side.ankle]) })

        // Repeticiones: máquina de estados sobre el ángulo del codo.
        val findings = mutableListOf<Finding>()
        var rep = 0
        var inRep = false
        var bottomIdx = -1
        elbow.forEachIndexed { i, angle ->
            if (!inRep && angle < DESCENT_START_ANGLE) {
                inRep = true
                bottomIdx = i
            }
            if (inRep) {
                if (angle < elbow[bottomIdx]) bottomIdx = i
                if (angle > TOP_ANGLE) {
                    rep++
                    val f = usable[bottomIdx]
                    findings += evaluateRep(
                        rep = rep,
                        t = f.timestampMs,
                        elbowAngle = elbow[bottomIdx],
                        bodyLine = bodyLine[bottomIdx],
                        hipLow = isHipBelowLine(f[side.shoulder], f[side.hip], f[side.ankle]),
                    )
                    inRep = false
                }
            }
        }

        if (rep == 0) {
            findings += Finding(
                usable.first().timestampMs, Severity.INFO,
                "No se detectaron repeticiones completas. Asegúrate de extender los brazos arriba.",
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

    private fun evaluateRep(rep: Int, t: Long, elbowAngle: Double, bodyLine: Double, hipLow: Boolean): List<Finding> {
        val out = mutableListOf<Finding>()
        if (elbowAngle > DEPTH_MAX_ELBOW_ANGLE) {
            out += Finding(
                t, Severity.ADVERTENCIA,
                "Rep $rep: no bajas lo suficiente (codo a %.0f°). Acerca el pecho al suelo.".format(elbowAngle),
                rep,
            )
        }
        if (bodyLine < MIN_BODY_LINE) {
            val msg = if (hipLow) "cadera caída" else "cadera muy alta"
            out += Finding(
                t, Severity.ADVERTENCIA,
                "Rep $rep: $msg (línea del cuerpo a %.0f°). Aprieta glúteos y abdomen para mantenerte recto.".format(bodyLine),
                rep,
            )
        }
        if (out.isEmpty()) {
            out += Finding(t, Severity.INFO, "Rep $rep: correcta (codo %.0f°, cuerpo %.0f°).".format(elbowAngle, bodyLine), rep)
        }
        return out
    }

    /**
     * ¿La cadera está por debajo de la línea hombro-tobillo?
     * Calculamos dónde "debería" estar la cadera sobre esa línea y comparamos.
     * En la imagen la y crece hacia abajo, así que una y mayor = más cerca del suelo.
     */
    private fun isHipBelowLine(shoulder: Point, hip: Point, ankle: Point): Boolean {
        val dx = ankle.x - shoulder.x
        if (dx == 0f) return false
        val t = (hip.x - shoulder.x) / dx
        val expectedY = shoulder.y + t * (ankle.y - shoulder.y)
        return hip.y > expectedY
    }

    private fun noPose(exerciseId: String) = AnalysisReport(
        exerciseId, 0,
        listOf(Finding(0, Severity.ERROR, "No se detectó bien el cuerpo. $recordingHint")),
        "No se pudo analizar el video.",
    )
}