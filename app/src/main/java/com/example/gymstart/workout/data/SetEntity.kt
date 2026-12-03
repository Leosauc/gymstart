package com.example.gymstart.workout.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

/** Una serie registrada. El peso se guarda siempre en kg; la UI convierte a lb si hace falta. */
@Entity(
    tableName = "sets",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SetEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    /** Repeticiones en reserva: cuántas más podía hacer el usuario. */
    val rir: Int?,
    /** Rango objetivo en el momento de registrar la serie (lo usa el motor de progresión). */
    val targetRepMin: Int,
    val targetRepMax: Int,
    val completedAt: Long,
    /** Borrado lógico: la serie se oculta pero se conserva para sincronizar el borrado. */
    @ColumnInfo(defaultValue = "NORMAL")
    val type: String = "NORMAL",
    @ColumnInfo(defaultValue = "0")
    val deleted: Boolean = false,
    val updatedAt: Long,
    val pendienteSync: Boolean,
)
