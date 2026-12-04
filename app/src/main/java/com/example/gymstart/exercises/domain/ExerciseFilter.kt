package com.example.gymstart.exercises.domain

import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Level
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
) {
    val isActive: Boolean
        get() = query.isNotBlank() || muscle != null || equipment != null || level != null

    /**
     * La búsqueda ignora tildes y mayúsculas, y busca en el nombre y en los músculos.
     * Con varias palabras, todas deben aparecer ("press mancuernas" → "Press de banca con mancuernas").
     */
    fun matches(e: Exercise): Boolean {
        val words = query.normalizedForSearch().split(' ').filter { it.isNotBlank() }
        val text = (listOf(e.name) + (e.primaryMuscles + e.secondaryMuscles).map { it.label })
            .joinToString(" ")
            .normalizedForSearch()
        return words.all { it in text } &&
            (muscle == null || muscle in e.primaryMuscles || muscle in e.secondaryMuscles) &&
            (equipment == null || e.equipment == equipment) &&
            (level == null || e.difficulty == level)
    }
}
