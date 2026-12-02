package com.example.gymstart.posture

import com.example.gymstart.posture.PoseTestUtils.hingePose
import com.example.gymstart.posture.PoseTestUtils.pushUpPose
import com.example.gymstart.posture.PoseTestUtils.rep
import com.example.gymstart.posture.PoseTestUtils.squatPose
import com.example.gymstart.posture.PoseTestUtils.toFrames
import com.example.gymstart.posture.domain.rules.AnalysisReport
import com.example.gymstart.posture.domain.rules.HingeRules
import com.example.gymstart.posture.domain.rules.PushUpRules
import com.example.gymstart.posture.domain.rules.Severity
import com.example.gymstart.posture.domain.rules.SquatRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostureRulesTest {

    private fun AnalysisReport.warnings() = findings.filter { it.severity == Severity.ADVERTENCIA }

    private fun AnalysisReport.hasWarning(text: String) =
        warnings().any { it.message.contains(text, ignoreCase = true) }

    // ---------------- Sentadilla ----------------

    @Test
    fun `sentadilla profunda y erguida no tiene avisos`() {
        val frames = toFrames(rep(175.0, 80.0) + rep(175.0, 80.0) + rep(175.0, 80.0)) { squatPose(it) }
        val report = SquatRules.evaluate("sentadilla_barra", frames)
        assertEquals(3, report.repCount)
        assertTrue(report.warnings().isEmpty())
    }

    @Test
    fun `sentadilla corta avisa de profundidad`() {
        val frames = toFrames(rep(175.0, 120.0) + rep(175.0, 120.0)) { squatPose(it) }
        val report = SquatRules.evaluate("sentadilla_barra", frames)
        assertEquals(2, report.repCount)
        assertTrue(report.hasWarning("profundidad"))
    }

    @Test
    fun `sentadilla con torso muy inclinado avisa`() {
        val frames = toFrames(rep(175.0, 80.0)) { squatPose(it, torsoLean = 70.0) }
        val report = SquatRules.evaluate("sentadilla_barra", frames)
        assertEquals(1, report.repCount)
        assertTrue(report.hasWarning("torso"))
    }

    @Test
    fun `sin cuadros devuelve error`() {
        val report = SquatRules.evaluate("sentadilla_barra", emptyList())
        assertEquals(0, report.repCount)
        assertTrue(report.findings.any { it.severity == Severity.ERROR })
    }

    // ---------------- Flexiones ----------------

    @Test
    fun `flexion correcta no tiene avisos`() {
        val frames = toFrames(rep(170.0, 80.0) + rep(170.0, 80.0)) { pushUpPose(it) }
        val report = PushUpRules.evaluate("flexiones", frames)
        assertEquals(2, report.repCount)
        assertTrue(report.warnings().isEmpty())
    }

    @Test
    fun `flexion corta avisa que no bajas lo suficiente`() {
        val frames = toFrames(rep(170.0, 120.0)) { pushUpPose(it) }
        val report = PushUpRules.evaluate("flexiones", frames)
        assertEquals(1, report.repCount)
        assertTrue(report.hasWarning("no bajas"))
    }

    @Test
    fun `flexion con cadera caida lo detecta`() {
        val frames = toFrames(rep(170.0, 80.0)) { pushUpPose(it, hipOffset = 150.0) }
        val report = PushUpRules.evaluate("flexiones", frames)
        assertTrue(report.hasWarning("cadera caída"))
    }

    @Test
    fun `flexion en V detecta cadera muy alta`() {
        val frames = toFrames(rep(170.0, 80.0)) { pushUpPose(it, hipOffset = -150.0) }
        val report = PushUpRules.evaluate("flexiones", frames)
        assertTrue(report.hasWarning("cadera muy alta"))
    }

    // ---------------- Peso muerto rumano ----------------

    @Test
    fun `peso muerto rumano correcto no tiene avisos`() {
        val frames = toFrames(rep(175.0, 100.0) + rep(175.0, 100.0)) { hingePose(it) }
        val report = HingeRules.evaluate("peso_muerto_rumano_barra", frames)
        assertEquals(2, report.repCount)
        assertTrue(report.warnings().isEmpty())
        // Siempre recuerda que no puede ver la espalda
        assertTrue(report.findings.any { it.message.contains("espalda") })
    }

    @Test
    fun `rodillas muy dobladas parece sentadilla`() {
        val frames = toFrames(rep(175.0, 100.0)) { hingePose(it, kneeAngle = 110.0) }
        val report = HingeRules.evaluate("peso_muerto_rumano_barra", frames)
        assertTrue(report.hasWarning("rodillas"))
    }

    @Test
    fun `bisagra corta avisa`() {
        val frames = toFrames(rep(175.0, 140.0)) { hingePose(it) }
        val report = HingeRules.evaluate("peso_muerto_rumano_barra", frames)
        assertEquals(1, report.repCount)
        assertTrue(report.hasWarning("bisagra corta"))
    }

    @Test
    fun `pesas lejos del cuerpo avisa`() {
        val frames = toFrames(rep(175.0, 100.0)) { hingePose(it, drift = 0.6) }
        val report = HingeRules.evaluate("peso_muerto_rumano_barra", frames)
        assertTrue(report.hasWarning("se alejan"))
    }
}