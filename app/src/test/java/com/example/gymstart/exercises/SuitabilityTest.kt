package com.example.gymstart.exercises

import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.MovementPattern
import com.example.gymstart.exercises.domain.Muscle
import com.example.gymstart.exercises.domain.isContraindicatedFor
import com.example.gymstart.exercises.domain.unsuitableReasons
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuitabilityTest {

    private val bench = Exercise(
        id = "press_banca_barra", name = "Press de banca con barra",
        primaryMuscles = listOf(Muscle.PECHO), secondaryMuscles = emptyList(),
        equipment = Equipment.GIMNASIO_COMPLETO, difficulty = Level.INTERMEDIO,
        pattern = MovementPattern.EMPUJE_HORIZONTAL, isCompound = true,
        steps = emptyList(), commonMistakes = emptyList(),
        contraindications = listOf(Injury.HOMBRO, Injury.MUNECA), media = "",
    )

    private fun profile(
        equipment: Equipment = Equipment.GIMNASIO_COMPLETO,
        level: Level = Level.AVANZADO,
        injuries: Set<Injury> = emptySet(),
    ) = Profile(uid = "u", equipment = equipment, level = level, injuries = injuries)

    @Test
    fun `apto si no hay ningun motivo`() {
        assertTrue(bench.unsuitableReasons(profile()).isEmpty())
        assertFalse(bench.isContraindicatedFor(profile()))
    }

    @Test
    fun `explica la lesion en minusculas`() {
        val reasons = bench.unsuitableReasons(profile(injuries = setOf(Injury.MUNECA)))
        assertEquals(listOf("Contraindicado por tu lesión de muñeca."), reasons)
        assertTrue(bench.isContraindicatedFor(profile(injuries = setOf(Injury.MUNECA))))
    }

    @Test
    fun `junta varias lesiones con y`() {
        val reasons = bench.unsuitableReasons(profile(injuries = setOf(Injury.MUNECA, Injury.HOMBRO)))
        assertEquals(listOf("Contraindicado por tu lesión de hombro y muñeca."), reasons)
    }

    @Test
    fun `explica equipo y nivel`() {
        val reasons = bench.unsuitableReasons(profile(equipment = Equipment.MANCUERNAS, level = Level.PRINCIPIANTE))
        assertEquals(
            listOf(
                "Necesita gimnasio completo y tú indicaste mancuernas.",
                "Es de nivel intermedio y tu nivel es principiante.",
            ),
            reasons,
        )
        assertFalse("no es lesión: no hace falta consultar", bench.isContraindicatedFor(profile(level = Level.PRINCIPIANTE)))
    }

    @Test
    fun `una lesion que no le afecta no cuenta`() {
        assertTrue(bench.unsuitableReasons(profile(injuries = setOf(Injury.RODILLA))).isEmpty())
    }
}
