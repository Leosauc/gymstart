package com.example.gymstart.profile.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles WHERE uid = :uid")
    fun observe(uid: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE uid = :uid")
    suspend fun get(uid: String): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)

    @Query("SELECT * FROM profiles WHERE pendienteSync = 1")
    suspend fun pendingSync(): List<ProfileEntity>

    @Query("UPDATE profiles SET pendienteSync = 0 WHERE uid = :uid AND updatedAt = :updatedAt")
    suspend fun markSynced(uid: String, updatedAt: Long)
}
