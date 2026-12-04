package com.example.gymstart.exercises

import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.ExerciseFilter
import com.example.gymstart.exercises.domain.MovementPattern
import com.example.gymstart.exercises.domain.Muscle
import com.example.gymstart.exercises.domain.normalizedForSearch
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseFilterTest {

    private fun ex(
        name: String,
        primary: List<Muscle>,
        secondary: List<Muscle> = emptyList(),
        equipment: Equipment = Equipment.MANCUERNAS,
        level: Level = Level.PRINCIPIANTE,
    ) = Exercise(
        id = name, name = name, primaryMuscles = primary, secondaryMuscles = secondary,
        equipment = equipment, difficulty = level, pattern = MovementPattern.AISLAMIENTO_SUPERIOR,
        isCompound = false, steps = emptyList(), commonMistakes = emptyList(), contraindications = emptyList(),
        media = "",
    )

    private val talones = ex("Elevación de talones sentado", listOf(Muscle.PANTORRILLAS), equipment = Equipment.GIMNASIO_COMPLETO)
    private val banca = ex("Press de banca con mancuernas", listOf(Muscle.PECHO), listOf(Muscle.TRICEPS, Muscle.HOMBROS))
    private val curl = ex("Curl de bíceps en polea", listOf(Muscle.BICEPS), equipment = Equipment.GIMNASIO_COMPLETO)

    @Test
    fun `quita tildes y mayusculas`() {
        assertEquals("elevacion cuadriceps munecas", "Elevación CUÁDRICEPS Muñecas".normalizedForSearch())
    }

    @Test
    fun `busca sin tildes`() {
        assertTrue(ExerciseFilter(query = "elevacion").matches(talones))
        assertTrue(ExerciseFilter(query = "BICEPS").matches(curl))
    }

    @Test
    fun `busca tambien por musculo`() {
        assertTrue("principal", ExerciseFilter(query = "pecho").matches(banca))
        assertTrue("secundario", ExerciseFilter(query = "triceps").matches(banca))
        assertFalse(ExerciseFilter(query = "pecho").matches(curl))
    }

    @Test
    fun `varias palabras deben aparecer todas`() {
        assertTrue(ExerciseFilter(query = "press mancuernas").matches(banca))
        assertFalse(ExerciseFilter(query = "press polea").matches(banca))
    }

    @Test
    fun `combina busqueda y filtros`() {
        val f = ExerciseFilter(query = "curl", equipment = Equipment.MANCUERNAS)
        assertFalse("el curl es en polea", f.matches(curl))
    }

    @Test
    fun `apto para mi respeta equipo, nivel y lesiones`() {
        val profile = Profile(
            uid = "u", level = Level.PRINCIPIANTE, equipment = Equipment.MANCUERNAS,
            injuries = setOf(Injury.MUNECA),
        )
        val f = ExerciseFilter(onlySuitable = true)
        val wrist = ex("Flexiones", listOf(Muscle.PECHO), equipment = Equipment.PESO_CORPORAL).copy(contraindications = listOf(Injury.MUNECA))
        val advanced = ex("Curl avanzado", listOf(Muscle.BICEPS), level = Level.AVANZADO)

        assertTrue("mancuernas y principiante", f.matches(banca, profile))
        assertFalse("necesita gimnasio", f.matches(curl, profile))
        assertFalse("lesión de muñeca", f.matches(wrist, profile))
        assertFalse("nivel demasiado alto", f.matches(advanced, profile))
        assertTrue("sin el filtro se ve todo", ExerciseFilter().matches(wrist, profile))
    }

    @Test
    fun `sin filtros no esta activo y muestra todo`() {
        val f = ExerciseFilter(query = "  ")
        assertFalse(f.isActive)
        assertTrue(listOf(talones, banca, curl).all(f::matches))
        assertTrue(ExerciseFilter(level = Level.AVANZADO).isActive)
    }
}
