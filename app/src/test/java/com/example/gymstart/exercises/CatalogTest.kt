package com.example.gymstart.exercises

import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.MovementPattern
import com.example.gymstart.exercises.domain.Muscle
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Goal
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile
import com.example.gymstart.routines.domain.RoutineGenerator
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Revisa los datos reales de assets/exercises.json, no una biblioteca inventada. */
class CatalogTest {

    private val assets = File("src/main/assets")

    private val catalog: List<Exercise> by lazy {
        val root = JSONObject(File(assets, "exercises.json").readText())
        val items = root.getJSONArray("exercises")
        (0 until items.length()).map { parse(items.getJSONObject(it)) }
    }

    private fun JSONArray.strings() = (0 until length()).map { getString(it) }

    private fun parse(o: JSONObject) = Exercise(
        id = o.getString("id"),
        name = o.getString("name"),
        primaryMuscles = o.getJSONArray("primaryMuscles").strings().map(Muscle::valueOf),
        secondaryMuscles = o.getJSONArray("secondaryMuscles").strings().map(Muscle::valueOf),
        equipment = Equipment.valueOf(o.getString("equipment")),
        difficulty = Level.valueOf(o.getString("difficulty")),
        pattern = MovementPattern.valueOf(o.getString("pattern")),
        isCompound = o.getBoolean("isCompound"),
        steps = o.getJSONArray("steps").strings(),
        commonMistakes = o.getJSONArray("commonMistakes").strings(),
        contraindications = o.getJSONArray("contraindications").strings().map(Injury::valueOf),
        media = o.getString("media"),
    )

    private fun profile(goal: Goal, injuries: Set<Injury> = emptySet()) = Profile(
        uid = "u", goal = goal, level = Level.AVANZADO, daysPerWeek = 4, sessionMinutes = 60,
        equipment = Equipment.GIMNASIO_COMPLETO, injuries = injuries,
    )

    @Test
    fun `cada lesion del cuestionario excluye varios ejercicios`() {
        Injury.entries.forEach { injury ->
            val excluded = catalog.count { injury in it.contraindications }
            assertTrue("${injury.label} solo excluye $excluded ejercicios", excluded >= 4)
        }
    }

    @Test
    fun `ninguna rutina incluye ejercicios contraindicados para la lesion`() {
        Goal.entries.forEach { goal ->
            Injury.entries.forEach { injury ->
                val injured = RoutineGenerator.generate(profile(goal, setOf(injury)), catalog)
                val ids = injured.days.flatMap { d -> d.items.map { it.exerciseId } }
                val unsafe = catalog.filter { it.id in ids && injury in it.contraindications }.map { it.id }
                assertTrue("$goal + ${injury.label} incluye $unsafe", unsafe.isEmpty())
            }
        }
    }

    @Test
    fun `con gimnasio completo la lesion de muneca cambia la rutina`() {
        // El caso reportado: antes la muñeca solo excluía flexiones, que con gimnasio nunca salían.
        listOf(Goal.FUERZA, Goal.HIPERTROFIA).forEach { goal ->
            val healthy = RoutineGenerator.generate(profile(goal), catalog)
            val injured = RoutineGenerator.generate(profile(goal, setOf(Injury.MUNECA)), catalog)
            assertNotEquals("$goal: la lesión de muñeca no cambió la rutina", healthy, injured)
        }
    }

    @Test
    fun `cada ejercicio con foto tiene sus dos imagenes`() {
        val missing = catalog.filter { it.media.isNotBlank() }
            .flatMap { e -> listOf("0.jpg", "1.jpg").map { File(assets, "${e.media}/$it") } }
            .filterNot { it.exists() }
        assertTrue("Faltan: $missing", missing.isEmpty())
    }

    @Test
    fun `los ids no se repiten`() {
        val repeated = catalog.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue("Repetidos: $repeated", repeated.isEmpty())
    }
}
