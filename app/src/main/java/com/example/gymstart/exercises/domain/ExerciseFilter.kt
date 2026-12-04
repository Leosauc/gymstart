package com.example.gymstart.exercises.domain

import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile
import com.example.gymstart.routines.domain.RoutineGenerator
import java.text.Normalizer

/** Texto en minúsculas y sin tildes: "Elevación" y "elevacion" se comparan igual. */
fun String.normalizedForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase().trim()

private val DIACRITICS = "\\p{Mn}+".toRegex()

/** Filtros de la biblioteca de ejercicios. `null` en un campo = sin filtrar por él. */
data class ExerciseFilter(
    val query: String = "",
    val muscle: Muscle? = null,
    val equipment: Equipment? = null,
    val level: Level? = null,
    /** Solo ejercicios que encajan con el cuestionario: equipo disponible, nivel y lesiones. */
    val onlySuitable: Boolean = false,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || muscle != null || equipment != null || level != null || onlySuitable

    /**
     * La búsqueda ignora tildes y mayúsculas, y busca en el nombre y en los músculos.
     * Con varias palabras, todas deben aparecer ("press mancuernas" → "Press de banca con mancuernas").
     * @param profile cuestionario del usuario; se usa con [onlySuitable].
     */
    fun matches(e: Exercise, profile: Profile? = null): Boolean {
        val words = query.normalizedForSearch().split(' ').filter { it.isNotBlank() }
        val text = (listOf(e.name) + (e.primaryMuscles + e.secondaryMuscles).map { it.label })
            .joinToString(" ")
            .normalizedForSearch()
        return words.all { it in text } &&
            (muscle == null || muscle in e.primaryMuscles || muscle in e.secondaryMuscles) &&
            (equipment == null || e.equipment == equipment) &&
            (level == null || e.difficulty == level) &&
            // Mismo criterio que usa el generador de rutinas.
            (!onlySuitable || profile == null || RoutineGenerator.isSuitable(e, profile))
    }
}
