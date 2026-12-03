package com.example.gymstart.workout.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Upsert suspend fun upsertSession(s: SessionEntity)
    @Upsert suspend fun upsertSet(s: SetEntity)
    @Upsert suspend fun upsertSets(s: List<SetEntity>)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSession(id: String): SessionEntity?

    @Query("SELECT * FROM sets WHERE sessionId = :sessionId AND deleted = 0 ORDER BY completedAt")
    fun observeSets(sessionId: String): Flow<List<SetEntity>>

    @Query("UPDATE sets SET deleted = 1, updatedAt = :now, pendienteSync = 1 WHERE id = :id")
    suspend fun deleteSet(id: String, now: Long)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    /** Series de la última sesión terminada en la que se hizo el ejercicio (sin contar la actual). */
    @Query(
        """
        SELECT * FROM sets WHERE exerciseId = :exerciseId AND deleted = 0 AND type != 'WARMUP' AND sessionId = (
            SELECT s.id FROM sessions s JOIN sets st ON st.sessionId = s.id
            WHERE st.exerciseId = :exerciseId AND st.deleted = 0 AND st.type != 'WARMUP' AND s.ownerId = :ownerId
              AND s.finishedAt IS NOT NULL AND s.id != :excludeSessionId
            ORDER BY s.startedAt DESC LIMIT 1
        ) ORDER BY setNumber
        """
    )
    suspend fun lastSetsFor(ownerId: String, exerciseId: String, excludeSessionId: String): List<SetEntity>

    /** Todas las series de un ejercicio en sesiones terminadas, de la más reciente a la más antigua. */
    @Query(
        """
        SELECT st.* FROM sets st JOIN sessions s ON st.sessionId = s.id
        WHERE st.exerciseId = :exerciseId AND st.deleted = 0 AND st.type != 'WARMUP' AND s.ownerId = :ownerId AND s.finishedAt IS NOT NULL
        ORDER BY s.startedAt DESC, st.setNumber
        """
    )
    fun observeHistory(ownerId: String, exerciseId: String): Flow<List<SetEntity>>

    @Query(
        """
        SELECT st.* FROM sets st JOIN sessions s ON st.sessionId = s.id
        WHERE st.exerciseId = :exerciseId AND st.deleted = 0 AND st.type != 'WARMUP' AND s.ownerId = :ownerId AND s.finishedAt IS NOT NULL
        ORDER BY s.startedAt DESC, st.setNumber
        """
    )
    suspend fun history(ownerId: String, exerciseId: String): List<SetEntity>

    @Query(
        """
        SELECT DISTINCT st.exerciseId FROM sets st JOIN sessions s ON st.sessionId = s.id
        WHERE s.ownerId = :ownerId AND st.deleted = 0
        """
    )
    fun observeTrainedExerciseIds(ownerId: String): Flow<List<String>>

    // --- Sincronización ---

    @Query("SELECT * FROM sessions WHERE ownerId = :ownerId AND finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeFinishedSessions(ownerId: String): Flow<List<SessionEntity>>

    @Query( """
        SELECT st.* FROM sets st JOIN sessions s ON st.sessionId = s.id
        WHERE s.ownerId = :ownerId AND s.finishedAt IS NOT NULL AND st.deleted = 0
        ORDER BY st.completedAt
        """
    )
    fun observeFinishedSets(ownerId: String): Flow<List<SetEntity>>
    @Query("SELECT * FROM sessions WHERE pendienteSync = 1")
    suspend fun pendingSessions(): List<SessionEntity>

    @Query("SELECT * FROM sets WHERE pendienteSync = 1")
    suspend fun pendingSets(): List<SetEntity>

    @Query("SELECT * FROM sets WHERE id = :id")
    suspend fun getSet(id: String): SetEntity?

    @Query("UPDATE sessions SET pendienteSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSessionSynced(id: String, updatedAt: Long)

    @Query("UPDATE sets SET pendienteSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSetSynced(id: String, updatedAt: Long)
}
