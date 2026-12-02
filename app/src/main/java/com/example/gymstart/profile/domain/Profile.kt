package com.example.gymstart.profile.domain

enum class Goal(val label: String) {
    FUERZA("Fuerza"),
    HIPERTROFIA("Hipertrofia"),
    RESISTENCIA("Resistencia"),
    SALUD_GENERAL("Salud general"),
}

enum class Level(val label: String) {
    PRINCIPIANTE("Principiante"),
    INTERMEDIO("Intermedio"),
    AVANZADO("Avanzado"),
}

/**
 * Equipo disponible, ordenado de menos a más. Quien tiene gimnasio completo también
 * tiene mancuernas y su peso corporal; quien tiene mancuernas también tiene su peso corporal.
 */
enum class Equipment(val label: String) {
    PESO_CORPORAL("Peso corporal"),
    MANCUERNAS("Mancuernas"),
    GIMNASIO_COMPLETO("Gimnasio completo");

    /** ¿Con este equipo disponible se puede hacer un ejercicio que requiere [required]? */
    fun allows(required: Equipment): Boolean = required.ordinal <= ordinal
}

/** Zonas con lesión o limitación. Los ejercicios declaran cuáles les afectan. */
enum class Injury(val label: String) {
    HOMBRO("Hombro"),
    CODO("Codo"),
    MUNECA("Muñeca"),
    ESPALDA_BAJA("Espalda baja"),
    CADERA("Cadera"),
    RODILLA("Rodilla"),
}

enum class Units(val label: String) { KG("kg"), LB("lb") }

data class Profile(
    val uid: String,
    val name: String = "",
    val goal: Goal = Goal.SALUD_GENERAL,
    val level: Level = Level.PRINCIPIANTE,
    val daysPerWeek: Int = 3,
    val sessionMinutes: Int = 60,
    val equipment: Equipment = Equipment.GIMNASIO_COMPLETO,
    val injuries: Set<Injury> = emptySet(),
    val acceptedTerms: Boolean = false,
    val units: Units = Units.KG,
    val notificationsEnabled: Boolean = true,
)
