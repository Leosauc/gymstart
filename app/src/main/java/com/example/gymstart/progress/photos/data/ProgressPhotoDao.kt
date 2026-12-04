package com.example.gymstart.progress.photos.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressPhotoDao {
    @Upsert suspend fun upsert(photo: ProgressPhotoEntity)

    @Query("SELECT * FROM progress_photos WHERE id = :id")
    suspend fun get(id: String): ProgressPhotoEntity?

    @Query("SELECT * FROM progress_photos WHERE ownerId = :ownerId AND deleted = 0 ORDER BY takenAt DESC")
    fun observe(ownerId: String): Flow<List<ProgressPhotoEntity>>

    @Query("SELECT * FROM progress_photos WHERE pendienteSync = 1")
    suspend fun pendingSync(): List<ProgressPhotoEntity>

    @Query("UPDATE progress_photos SET pendienteSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: String, updatedAt: Long)
}
