package com.example.gymstart.sync

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncStatusDao {

    /** Cuántos registros del usuario faltan por subir a Firestore (pendienteSync = 1) en todas las tablas. */
    @Query(
        """
        SELECT
          (SELECT COUNT(*) FROM profiles WHERE uid = :uid AND pendienteSync = 1) +
          (SELECT COUNT(*) FROM routines WHERE ownerId = :uid AND pendienteSync = 1) +
          (SELECT COUNT(*) FROM routine_exercises i JOIN routines r ON i.routineId = r.id
             WHERE r.ownerId = :uid AND i.pendienteSync = 1) +
          (SELECT COUNT(*) FROM sessions WHERE ownerId = :uid AND pendienteSync = 1) +
          (SELECT COUNT(*) FROM sets st JOIN sessions s ON st.sessionId = s.id
             WHERE s.ownerId = :uid AND st.pendienteSync = 1) +
          (SELECT COUNT(*) FROM posture_reports WHERE ownerId = :uid AND pendienteSync = 1) +
          (SELECT COUNT(*) FROM progress_photos WHERE ownerId = :uid AND pendienteSync = 1)
        """
    )
    fun observePendingCount(uid: String): Flow<Int>
}
