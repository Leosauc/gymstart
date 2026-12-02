package com.example.gymstart.exercises.domain

import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level

enum class Muscle(val label: String) {
    PECHO("Pecho"),
    ESPALDA("Espalda"),
    HOMBROS("Hombros"),
    BICEPS("Bíceps"),
    TRICEPS("Tríceps"),
    CUADRICEPS("Cuádriceps"),
    ISQUIOS("Isquiotibiales"),
    GLUTEOS("Glúteos"),
    PANTORRILLAS("Pantorrillas"),
    CORE("Core"),
}

enum class MovementPattern(val label: String) {
    SENTADILLA("Sentadilla"),
    BISAGRA("Bisagra de cadera"),
    ZANCADA("Zancada / unilateral"),
    EMPUJE_HORIZONTAL("Empuje horizontal"),
    EMPUJE_VERTICAL("Empuje vertical"),
    JALON_HORIZONTAL("Jalón horizontal"),
    JALON_VERTICAL("Jalón vertical"),
    AISLAMIENTO_SUPERIOR("Aislamiento tren superior"),
    AISLAMIENTO_INFERIOR("Aislamiento tren inferior"),
    CORE("Core"),
}

data class Exercise(
    val id: String,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val secondaryMuscles: List<Muscle>,
    /** Equipo mínimo necesario. */
    val equipment: Equipment,
    val difficulty: Level,
    val pattern: MovementPattern,
    /** Multiarticular: se programa primero y con rangos de repeticiones más bajos. */
    val isCompound: Boolean,
    val steps: List<String>,
    val commonMistakes: List<String>,
    /** Zonas lesionadas para las que no se recomienda. */
    val contraindications: List<Injury>,
    /** Nombre de un recurso en assets/ o res/drawable (animación o imagen). Vacío si no hay. */
    val media: String,
)
