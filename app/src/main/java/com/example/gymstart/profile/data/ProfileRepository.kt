package com.example.gymstart.profile.data

import com.example.gymstart.core.util.now
import com.example.gymstart.profile.domain.Profile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository @Inject constructor(
    private val dao: ProfileDao,
) {
    fun observe(uid: String): Flow<Profile?> = dao.observe(uid).map { it?.toDomain() }

    suspend fun get(uid: String): Profile? = dao.get(uid)?.toDomain()

    /** Guarda localmente y marca el registro para que SyncWorker lo suba. */
    suspend fun save(profile: Profile) {
        dao.upsert(profile.toEntity(updatedAt = now(), pendienteSync = true))
    }
}
