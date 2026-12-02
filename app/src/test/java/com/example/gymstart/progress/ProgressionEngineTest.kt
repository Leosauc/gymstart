package com.example.gymstart.progress

import com.example.gymstart.progress.domain.ProgressionEngine
import com.example.gymstart.progress.domain.Recommendation
import com.example.gymstart.progress.domain.SessionPerformance
import com.example.gymstart.progress.domain.SetPerformance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.gymstart.profile.domain.Units
import com.example.gymstart.progress.domain.RecordType

class ProgressionEngineTest {

    /** Atajo: una sesión con el mismo peso en todas las series. */
    private fun session(weight: Double, vararg reps: Int, rir: Int? = 1) =
        SessionPerformance(reps.map { SetPerformance(weight, it, rir) })

    @Test
    fun `epley calcula el 1RM estimado`() {
        assertEquals(133.33, ProgressionEngine.epley1RM(100.0, 10), 0.01)
        assertEquals(100.0, ProgressionEngine.epley1RM(100.0, 1), 0.0)
        assertEquals(0.0, ProgressionEngine.epley1RM(100.0, 0), 0.0)
    }

    @Test
    fun `volumen suma peso por repeticiones`() {
        assertEquals(2400.0, ProgressionEngine.volume(session(100.0, 8, 8, 8)), 0.0)
    }

    @Test
    fun `todas las series en el tope con RIR sube el peso`() {
        val rec = ProgressionEngine.recommend(listOf(session(60.0, 12, 12, 12)), repMin = 8, repMax = 12)
        assertTrue(rec is Recommendation.IncreaseWeight)
        rec as Recommendation.IncreaseWeight
        assertTrue("sube entre 2.5 y 5 kg", rec.toKg in 62.5..65.0)
    }

    @Test
    fun `en el tope pero sin RIR mantiene el peso`() {
        val rec = ProgressionEngine.recommend(listOf(session(60.0, 12, 12, 12, rir = 0)), 8, 12)
        assertTrue(rec is Recommendation.KeepWeight)
    }

    @Test
    fun `dentro del rango mantiene el peso`() {
        val rec = ProgressionEngine.recommend(listOf(session(60.0, 10, 9, 8)), 8, 12)
        assertTrue(rec is Recommendation.KeepWeight)
    }

    @Test
    fun `dos sesiones seguidas por debajo del rango sugiere descarga`() {
        val history = listOf(session(60.0, 7, 6, 6), session(60.0, 8, 7, 6))
        val rec = ProgressionEngine.recommend(history, 8, 12)
        assertTrue(rec is Recommendation.Deload)
        assertEquals(55.0, (rec as Recommendation.Deload).toKg, 0.0)
    }

    @Test
    fun `una sola sesion por debajo todavia no es descarga`() {
        val rec = ProgressionEngine.recommend(listOf(session(60.0, 7, 6, 6)), 8, 12)
        assertTrue(rec is Recommendation.KeepWeight)
    }

    @Test
    fun `peso corporal en el tope sugiere variante mas dificil`() {
        val rec = ProgressionEngine.recommend(listOf(session(0.0, 15, 15, 15)), 10, 15)
        assertTrue(rec is Recommendation.HarderVariant)
    }

    @Test
    fun `sin historial no hay datos`() {
        assertTrue(ProgressionEngine.recommend(emptyList(), 8, 12) is Recommendation.NoData)
    }

    @Test
    fun `en libras sube a un multiplo de 5 lb`() {
        val kg = 100 / 2.20462 // 100 lb guardadas en kg
        val rec = ProgressionEngine.recommend(
            listOf(session(kg, 12, 12, 12)), 8, 12,
            plateStepKg = ProgressionEngine.plateStepKg(Units.LB),
        )
        assertTrue(rec is Recommendation.IncreaseWeight)
        val lb = (rec as Recommendation.IncreaseWeight).toKg * 2.20462
        assertEquals(105.0, lb, 0.01)
        assertTrue(rec.message(Units.LB).contains("lb"))
    }

    @Test
    fun `mas peso que nunca es record de peso y de 1RM`() {
        val history = listOf(session(65.0, 8, 8), session(60.0, 8, 8), session(62.5, 6))
        val records = ProgressionEngine.newRecords(history)
        assertTrue(RecordType.WEIGHT in records)
        assertTrue(RecordType.ESTIMATED_1RM in records)
    }

    @Test
    fun `mas reps con el mismo peso es record de 1RM pero no de peso`() {
        val history = listOf(session(60.0, 12), session(60.0, 10))
        assertEquals(
            listOf(RecordType.ESTIMATED_1RM, RecordType.VOLUME),
            ProgressionEngine.newRecords(history),
        )
    }

    @Test
    fun `igualar el mejor no es record`() {
        val history = listOf(session(60.0, 10, 10), session(60.0, 10, 10))
        assertTrue(ProgressionEngine.newRecords(history).isEmpty())
    }

    @Test
    fun `la primera vez no cuenta como record`() {
        assertTrue(ProgressionEngine.newRecords(listOf(session(60.0, 10))).isEmpty())
    }

    @Test
    fun `en peso corporal mas repeticiones es record`() {
        val history = listOf(session(0.0, 16, 12), session(0.0, 15, 15))
        assertEquals(listOf(RecordType.REPS), ProgressionEngine.newRecords(history))
    }
}