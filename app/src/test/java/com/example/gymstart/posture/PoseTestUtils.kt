package com.example.gymstart.posture

import com.example.gymstart.posture.domain.Landmark
import com.example.gymstart.posture.domain.PoseFrame
import com.example.gymstart.posture.domain.Point
import kotlin.math.cos
import kotlin.math.sin

/**
 * Genera "videos" simulados: listas de PoseFrame con ángulos conocidos.
 * Solo se rellena el lado izquierdo del cuerpo (visible); el resto queda invisible,
 * así las reglas eligen siempre el lado izquierdo.
 */
object PoseTestUtils {

    private fun rad(deg: Double) = Math.toRadians(deg)

    /** Un cuadro con los puntos dados (visibles) y los demás invisibles. */
    fun frame(t: Long, points: Map<Int, Point>): PoseFrame =
        PoseFrame(t, List(33) { i -> points[i] ?: Point(0f, 0f, visibility = 0f) })

    private fun p(x: Double, y: Double) = Point(x.toFloat(), y.toFloat())

    /** Recorrido de una repetición: de [top] a [bottom] y de vuelta, en pasos de [step] grados. */
    fun rep(top: Double, bottom: Double, step: Double = 10.0): List<Double> {
        val down = generateSequence(top) { it - step }.takeWhile { it > bottom }.toList() + bottom
        return listOf(top, top) + down + down.reversed().drop(1) + listOf(top, top)
    }

    /** Une varias secuencias de ángulos en cuadros cada 100 ms (10 fps). */
    fun <T> toFrames(values: List<T>, build: (T) -> Map<Int, Point>): List<PoseFrame> =
        values.mapIndexed { i, v -> frame(i * 100L, build(v)) }

    /**
     * Sentadilla de lado. [kneeAngle] = cadera-rodilla-tobillo; [torsoLean] = grados desde la vertical.
     * En la imagen la y crece hacia abajo.
     */
    fun squatPose(kneeAngle: Double, torsoLean: Double = 20.0): Map<Int, Point> {
        val ankle = p(0.0, 1000.0)
        val knee = p(0.0, 600.0) // espinilla vertical
        val k = rad(kneeAngle)
        val hip = p(knee.x - 400 * sin(k), knee.y + 400 * cos(k)) // muslo hacia atrás
        val l = rad(torsoLean)
        val shoulder = p(hip.x + 500 * sin(l), hip.y - 500 * cos(l)) // torso hacia adelante
        return mapOf(
            Landmark.LEFT_ANKLE to ankle, Landmark.LEFT_KNEE to knee,
            Landmark.LEFT_HIP to hip, Landmark.LEFT_SHOULDER to shoulder,
        )
    }

    /**
     * Flexión de lado, cuerpo horizontal. [elbowAngle] = hombro-codo-muñeca;
     * [hipOffset] > 0 baja la cadera (caída), < 0 la sube (en V).
     */
    fun pushUpPose(elbowAngle: Double, hipOffset: Double = 0.0): Map<Int, Point> {
        val shoulder = p(0.0, 500.0)
        val ankle = p(1000.0, 500.0)
        val hip = p(500.0, 500.0 + hipOffset)
        val elbow = p(0.0, 650.0)
        val e = rad(elbowAngle)
        val wrist = p(elbow.x + 150 * sin(e), elbow.y - 150 * cos(e))
        return mapOf(
            Landmark.LEFT_SHOULDER to shoulder, Landmark.LEFT_ELBOW to elbow, Landmark.LEFT_WRIST to wrist,
            Landmark.LEFT_HIP to hip, Landmark.LEFT_ANKLE to ankle,
        )
    }

    /**
     * Peso muerto rumano de lado. [hipAngle] = hombro-cadera-rodilla; [kneeAngle] = cadera-rodilla-tobillo;
     * [drift] = distancia horizontal muñeca-tobillo en "largos de muslo".
     */
    fun hingePose(hipAngle: Double, kneeAngle: Double = 165.0, drift: Double = 0.0): Map<Int, Point> {
        val ankle = p(0.0, 1000.0)
        val knee = p(0.0, 600.0)
        val k = rad(kneeAngle)
        val hip = p(knee.x - 400 * sin(k), knee.y + 400 * cos(k))
        // Dirección cadera→rodilla, girada [hipAngle] grados para colocar el hombro.
        val vx = (knee.x - hip.x).toDouble()
        val vy = (knee.y - hip.y).toDouble()
        val len = Math.hypot(vx, vy)
        val base = Math.atan2(vy, vx)
        val a = base - rad(hipAngle)
        val shoulder = p(hip.x + 500 * cos(a), hip.y + 500 * sin(a))
        val wrist = p(ankle.x + drift * len, 800.0)
        return mapOf(
            Landmark.LEFT_ANKLE to ankle, Landmark.LEFT_KNEE to knee, Landmark.LEFT_HIP to hip,
            Landmark.LEFT_SHOULDER to shoulder, Landmark.LEFT_WRIST to wrist,
        )
    }
}