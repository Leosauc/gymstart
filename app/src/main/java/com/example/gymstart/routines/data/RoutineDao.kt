package com.example.gymstart.routines.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines WHERE ownerId = :ownerId AND active = 1 LIMIT 1")
    fun observeActive(ownerId: String): Flow<RoutineEntity?>

    @Query("SELECT * FROM routines WHERE ownerId = :ownerId AND active = 1 LIMIT 1")
    suspend fun getActive(ownerId: String): RoutineEntity?

    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY dayIndex, position")
    fun observeItems(routineId: String): Flow<List<RoutineExerciseEntity>>

    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId AND dayIndex = :dayIndex ORDER BY position")
    suspend fun getDayItems(routineId: String, dayIndex: Int): List<RoutineExerciseEntity>

    @Query("SELECT * FROM routine_exercises WHERE id = :id")
    suspend fun getItem(id: String): RoutineExerciseEntity?

    @Upsert suspend fun upsertRoutine(r: RoutineEntity)
    @Upsert suspend fun upsertItems(items: List<RoutineExerciseEntity>)

    @Query("UPDATE routines SET active = 0, updatedAt = :now, pendienteSync = 1 WHERE ownerId = :ownerId AND active = 1")
    suspend fun deactivateAll(ownerId: String, now: Long)

    @Transaction
    suspend fun replaceActive(ownerId: String, routine: RoutineEntity, items: List<RoutineExerciseEntity>) {
        deactivateAll(ownerId, routine.createdAt)
        upsertRoutine(routine)
        upsertItems(items)
    }

    // --- Sincronización ---
    @Query("SELECT * FROM routines WHERE pendienteSync = 1")
    suspend fun pendingRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routine_exercises WHERE pendienteSync = 1")
    suspend fun pendingItems(): List<RoutineExerciseEntity>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutine(id: String): RoutineEntity?

    @Query("UPDATE routines SET pendienteSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markRoutineSynced(id: String, updatedAt: Long)

    @Query("UPDATE routine_exercises SET pendienteSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markItemSynced(id: String, updatedAt: Long)
}
