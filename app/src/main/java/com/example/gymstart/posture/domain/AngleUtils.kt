package com.example.gymstart.posture.domain

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.sqrt

/** Punto 2D en píxeles (no normalizado, para que los ángulos respeten la proporción del video). */
data class Point(val x: Float, val y: Float, val visibility: Float = 1f)

/** Landmarks de MediaPipe Pose que usamos (índices del modelo de 33 puntos). */
object Landmark {
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
    const val LEFT_HEEL = 29
    const val RIGHT_HEEL = 30
    const val LEFT_FOOT = 31
    const val RIGHT_FOOT = 32
}

/** Un cuadro analizado: momento del video y los 33 landmarks. */
data class PoseFrame(val timestampMs: Long, val landmarks: List<Point>) {
    operator fun get(index: Int): Point = landmarks[index]
}

object AngleUtils {

    /** Ángulo en grados en el vértice [b] formado por a-b-c (0–180). */
    fun angle(a: Point, b: Point, c: Point): Double {
        val v1x = a.x - b.x; val v1y = a.y - b.y
        val v2x = c.x - b.x; val v2y = c.y - b.y
        val dot = v1x * v2x + v1y * v2y
        val mag = sqrt(v1x * v1x + v1y * v1y) * sqrt(v2x * v2x + v2y * v2y)
        if (mag == 0f) return 0.0
        return Math.toDegrees(acos((dot / mag).toDouble().coerceIn(-1.0, 1.0)))
    }

    /**
     * Inclinación del segmento [lower]→[upper] respecto a la vertical, en grados.
     * 0° = completamente vertical, 90° = horizontal. En imagen la y crece hacia abajo.
     */
    fun inclinationFromVertical(lower: Point, upper: Point): Double {
        val dx = (upper.x - lower.x).toDouble()
        val dy = (lower.y - upper.y).toDouble()
        return abs(Math.toDegrees(atan2(dx, dy)))
    }

    /** Media móvil simple para suavizar el ruido cuadro a cuadro. */
    fun smooth(values: List<Double>, window: Int = 3): List<Double> =
        values.indices.map { i ->
            val from = (i - window / 2).coerceAtLeast(0)
            val to = (i + window / 2).coerceAtMost(values.lastIndex)
            values.subList(from, to + 1).average()
        }
}
