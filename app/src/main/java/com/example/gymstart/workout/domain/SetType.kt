package com.example.gymstart.workout.domain

/** Tipo de serie. En Room se guarda como texto (su `name`). */
enum class SetType(val label: String, val short: String) {
    NORMAL("Normal", "N"),
    WARMUP("Calentamiento", "C"),
    FAILURE("Al fallo", "F");

    companion object {
        /** Lee el texto guardado; si no lo reconoce, devuelve NORMAL. */
        fun from(value: String?): SetType = entries.firstOrNull { it.name == value } ?: NORMAL
    }
}