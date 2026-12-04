package com.example.gymstart.exercises.domain

import com.example.gymstart.profile.domain.Profile

/**
 * Motivos por los que un ejercicio no encaja con el cuestionario del usuario.
 * Lista vacía = apto. Es el mismo criterio que usan el generador de rutinas y el filtro "Apto para mí".
 */
fun Exercise.unsuitableReasons(p: Profile): List<String> = buildList {
    val injuries = contraindications.filter { it in p.injuries }.sortedBy { it.ordinal }
    if (injuries.isNotEmpty()) {
        val names = injuries.map { it.label.lowercase() }
        val joined = if (names.size == 1) names[0] else names.dropLast(1).joinToString(", ") + " y " + names.last()
        add("Contraindicado por tu lesión de $joined.")
    }
    if (!p.equipment.allows(equipment)) {
        add("Necesita ${equipment.label.lowercase()} y tú indicaste ${p.equipment.label.lowercase()}.")
    }
    if (difficulty.ordinal > p.level.ordinal) {
        add("Es de nivel ${difficulty.label.lowercase()} y tu nivel es ${p.level.label.lowercase()}.")
    }
}

/** true si alguno de los motivos es una lesión (para recomendar consultar a un profesional). */
fun Exercise.isContraindicatedFor(p: Profile): Boolean = contraindications.any { it in p.injuries }
