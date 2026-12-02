package com.example.gymstart.posture.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PostureReportDao {
    @Upsert suspend fun upsert(r: PostureReportEntity)

    @Query("SELECT * FROM posture_reports WHERE id = :id")
    suspend fun get(id: String): PostureReportEntity?

    @Query("SELECT * FROM posture_reports WHERE ownerId = :ownerId AND exerciseId = :exerciseId ORDER BY createdAt DESC")
    fun observeFor(ownerId: String, exerciseId: String): Flow<List<PostureReportEntity>>

    @Query("SELECT * FROM posture_reports WHERE pendienteSync = 1")
    suspend fun pendingSync(): List<PostureReportEntity>

    @Query("UPDATE posture_reports SET pendienteSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: String, updatedAt: Long)
}
