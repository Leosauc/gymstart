package com.example.gymstart.routines.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Rutina generada. Los IDs son UUID para que no choquen entre dispositivos al sincronizar. */
@Entity(tableName = "routines", indices = [Index("ownerId")])
data class RoutineEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val name: String,
    val split: String,
    /** Huella del cuestionario con el que se generó; si cambia, se regenera la rutina. */
    val profileKey: String,
    val active: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val pendienteSync: Boolean,
)

@Entity(
    tableName = "routine_exercises",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routineId")],
)
data class RoutineExerciseEntity(
    @PrimaryKey val id: String,
    val routineId: String,
    val dayIndex: Int,
    val dayName: String,
    val position: Int,
    val exerciseId: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val restSeconds: Int,
    val updatedAt: Long,
    val pendienteSync: Boolean,
)
