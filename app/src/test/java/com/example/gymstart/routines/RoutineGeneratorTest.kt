package com.example.gymstart.routines

import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.MovementPattern
import com.example.gymstart.exercises.domain.MovementPattern.AISLAMIENTO_INFERIOR
import com.example.gymstart.exercises.domain.MovementPattern.AISLAMIENTO_SUPERIOR
import com.example.gymstart.exercises.domain.MovementPattern.BISAGRA
import com.example.gymstart.exercises.domain.MovementPattern.CORE
import com.example.gymstart.exercises.domain.MovementPattern.EMPUJE_HORIZONTAL
import com.example.gymstart.exercises.domain.MovementPattern.EMPUJE_VERTICAL
import com.example.gymstart.exercises.domain.MovementPattern.JALON_HORIZONTAL
import com.example.gymstart.exercises.domain.MovementPattern.JALON_VERTICAL
import com.example.gymstart.exercises.domain.MovementPattern.SENTADILLA
import com.example.gymstart.exercises.domain.MovementPattern.ZANCADA
import com.example.gymstart.exercises.domain.Muscle
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Equipment.GIMNASIO_COMPLETO
import com.example.gymstart.profile.domain.Equipment.MANCUERNAS
import com.example.gymstart.profile.domain.Equipment.PESO_CORPORAL
import com.example.gymstart.profile.domain.Goal
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Level.INTERMEDIO
import com.example.gymstart.profile.domain.Level.PRINCIPIANTE
import com.example.gymstart.profile.domain.Profile
import com.example.gymstart.routines.domain.RoutineGenerator
import com.example.gymstart.routines.domain.SplitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineGeneratorTest {

    private fun ex(
        id: String,
        pattern: MovementPattern,
        equipment: Equipment,
        difficulty: Level,
        muscle: Muscle,
        compound: Boolean = true,
        contraindications: List<Injury> = emptyList(),
    ) = Exercise(
        id = id, name = id, primaryMuscles = listOf(muscle), secondaryMuscles = emptyList(),
        equipment = equipment, difficulty = difficulty, pattern = pattern, isCompound = compound,
        steps = emptyList(), commonMistakes = emptyList(), contraindications = contraindications, media = "",
    )

    /** Biblioteca pequeña con una opción "pesada" y una "ligera" para cada patrón. */
    private val library = listOf(
        ex("sentadilla_barra", SENTADILLA, GIMNASIO_COMPLETO, INTERMEDIO, Muscle.CUADRICEPS,
            contraindications = listOf(Injury.RODILLA, Injury.ESPALDA_BAJA)),
        ex("sentadilla_goblet", SENTADILLA, MANCUERNAS, PRINCIPIANTE, Muscle.CUADRICEPS,
            contraindications = listOf(Injury.RODILLA)),
        ex("peso_muerto", BISAGRA, GIMNASIO_COMPLETO, INTERMEDIO, Muscle.ISQUIOS),
        ex("rumano_mancuernas", BISAGRA, MANCUERNAS, PRINCIPIANTE, Muscle.ISQUIOS),
        ex("zancada", ZANCADA, MANCUERNAS, PRINCIPIANTE, Muscle.CUADRICEPS),
        ex("banca_barra", EMPUJE_HORIZONTAL, GIMNASIO_COMPLETO, INTERMEDIO, Muscle.PECHO),
        ex("flexiones", EMPUJE_HORIZONTAL, PESO_CORPORAL, PRINCIPIANTE, Muscle.PECHO),
        ex("militar_barra", EMPUJE_VERTICAL, GIMNASIO_COMPLETO, INTERMEDIO, Muscle.HOMBROS),
        ex("press_mancuernas", EMPUJE_VERTICAL, MANCUERNAS, PRINCIPIANTE, Muscle.HOMBROS),
        ex("remo_barra", JALON_HORIZONTAL, GIMNASIO_COMPLETO, INTERMEDIO, Muscle.ESPALDA),
        ex("remo_invertido", JALON_HORIZONTAL, PESO_CORPORAL, PRINCIPIANTE, Muscle.ESPALDA),
        ex("jalon", JALON_VERTICAL, GIMNASIO_COMPLETO, PRINCIPIANTE, Muscle.ESPALDA),
        ex("curl", AISLAMIENTO_SUPERIOR, MANCUERNAS, PRINCIPIANTE, Muscle.BICEPS, compound = false),
        ex("triceps_polea", AISLAMIENTO_SUPERIOR, GIMNASIO_COMPLETO, PRINCIPIANTE, Muscle.TRICEPS, compound = false),
        ex("laterales", AISLAMIENTO_SUPERIOR, MANCUERNAS, PRINCIPIANTE, Muscle.HOMBROS, compound = false),
        ex("ext_cuadriceps", AISLAMIENTO_INFERIOR, GIMNASIO_COMPLETO, PRINCIPIANTE, Muscle.CUADRICEPS, compound = false),
        ex("curl_femoral", AISLAMIENTO_INFERIOR, GIMNASIO_COMPLETO, PRINCIPIANTE, Muscle.ISQUIOS, compound = false),
        ex("talones", AISLAMIENTO_INFERIOR, PESO_CORPORAL, PRINCIPIANTE, Muscle.PANTORRILLAS, compound = false),
        ex("plancha", CORE, PESO_CORPORAL, PRINCIPIANTE, Muscle.CORE, compound = false),
    )

    private fun profile(goal: Goal, days: Int, level: Level = INTERMEDIO) = Profile(
        uid = "u", goal = goal, level = level, daysPerWeek = days,
        sessionMinutes = 90, equipment = GIMNASIO_COMPLETO,
    )

    private fun generate(goal: Goal, days: Int, level: Level = INTERMEDIO) =
        RoutineGenerator.generate(profile(goal, days, level), library)

    // ---------- Fuerza ----------

    @Test
    fun `fuerza empieza cada dia con un basico de barra y lo repite`() {
        val firsts = generate(Goal.FUERZA, 3).days.map { it.items.first().exerciseId }
        assertEquals(listOf("sentadilla_barra", "peso_muerto", "sentadilla_barra"), firsts)
    }

    @Test
    fun `fuerza trabaja pesado solo el basico principal`() {
        val day = generate(Goal.FUERZA, 3).days.first()
        val main = day.items[0]
        val accessory = day.items[1]
        assertEquals(5, main.sets)
        assertEquals(3, main.repMin)
        assertEquals(5, main.repMax)
        assertEquals(6, accessory.repMin)
    }

    @Test
    fun `fuerza casi no usa aislamiento`() {
        val ids = generate(Goal.FUERZA, 3).days.flatMap { d -> d.items.map { it.exerciseId } }
        assertTrue(ids.none { it in setOf("curl", "triceps_polea", "laterales", "ext_cuadriceps") })
    }

    // ---------- Hipertrofia ----------

    @Test
    fun `hipertrofia con 5 dias combina empuje jalon pierna y torso pierna`() {
        val routine = generate(Goal.HIPERTROFIA, 5)
        assertEquals(SplitType.EMPUJE_JALON_PIERNA_TORSO_PIERNA, routine.split)
        assertEquals(listOf("Empuje", "Jalón", "Pierna A", "Torso", "Pierna B"), routine.days.map { it.name })
    }

    @Test
    fun `fuerza con 5 dias tambien usa empuje jalon pierna y torso pierna`() {
        assertEquals(SplitType.EMPUJE_JALON_PIERNA_TORSO_PIERNA, generate(Goal.FUERZA, 5).split)
    }

    @Test
    fun `hipertrofia incluye aislamiento de brazos y hombro en torso`() {
        val torso = generate(Goal.HIPERTROFIA, 4).days.first { it.name.startsWith("Torso") }
        val ids = torso.items.map { it.exerciseId }
        assertTrue("curl" in ids)
        assertTrue("triceps_polea" in ids)
        assertTrue("laterales" in ids)
    }

    // ---------- Salud general ----------

    @Test
    fun `salud general nunca usa empuje jalon pierna`() {
        (2..6).forEach { days ->
            val split = generate(Goal.SALUD_GENERAL, days).split
            assertTrue("$days días → $split", split == SplitType.CUERPO_COMPLETO || split == SplitType.TORSO_PIERNA)
        }
    }

    @Test
    fun `salud general prefiere el ejercicio mas sencillo y seguro`() {
        val first = generate(Goal.SALUD_GENERAL, 3).days.first().items.first()
        assertEquals("sentadilla_goblet", first.exerciseId)
    }

    // ---------- Resistencia ----------

    @Test
    fun `resistencia siempre es circuito de cuerpo completo`() {
        (2..6).forEach { days ->
            assertEquals(SplitType.CIRCUITO, generate(Goal.RESISTENCIA, days).split)
        }
    }

    @Test
    fun `resistencia prefiere peso corporal y mancuernas`() {
        val ids = generate(Goal.RESISTENCIA, 3).days.first().items.map { it.exerciseId }
        assertEquals("sentadilla_goblet", ids[0])
        assertEquals("flexiones", ids[1])
        assertTrue("banca_barra" !in ids)
    }

    // ---------- General ----------

    @Test
    fun `un principiante no recibe ejercicios de nivel intermedio`() {
        Goal.entries.forEach { goal ->
            val ids = generate(goal, 4, PRINCIPIANTE).days.flatMap { d -> d.items.map { it.exerciseId } }
            val intermediate = library.filter { it.difficulty == INTERMEDIO }.map { it.id }
            assertTrue("$goal: $ids", ids.none { it in intermediate })
        }
    }
}
