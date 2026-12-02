package com.example.gymstart.workout.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions", indices = [Index("ownerId")])
data class SessionEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val routineId: String,
    val dayIndex: Int,
    val dayName: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val updatedAt: Long,
    val pendienteSync: Boolean,
)
