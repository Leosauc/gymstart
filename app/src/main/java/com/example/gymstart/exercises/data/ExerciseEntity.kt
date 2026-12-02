package com.example.gymstart.exercises.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.MovementPattern
import com.example.gymstart.exercises.domain.Muscle
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level

/** Catálogo de solo lectura cargado desde assets/exercises.json. No se sincroniza. */
@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String,
    val difficulty: String,
    val pattern: String,
    val isCompound: Boolean,
    val steps: List<String>,
    val commonMistakes: List<String>,
    val contraindications: List<String>,
    val media: String,
)

fun ExerciseEntity.toDomain() = Exercise(
    id = id,
    name = name,
    primaryMuscles = primaryMuscles.map(Muscle::valueOf),
    secondaryMuscles = secondaryMuscles.map(Muscle::valueOf),
    equipment = Equipment.valueOf(equipment),
    difficulty = Level.valueOf(difficulty),
    pattern = MovementPattern.valueOf(pattern),
    isCompound = isCompound,
    steps = steps,
    commonMistakes = commonMistakes,
    contraindications = contraindications.map(Injury::valueOf),
    media = media,
)
