package com.example.gymstart.progress.photos.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import com.example.gymstart.core.util.now
import com.example.gymstart.progress.photos.domain.PhotoCompression
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressPhotoRepository @Inject constructor(
    private val dao: ProgressPhotoDao,
    @ApplicationContext private val context: Context,
) {
    private val dir: File get() = File(context.filesDir, "progress_photos").apply { mkdirs() }

    fun fileFor(photo: ProgressPhotoEntity) = File(dir, photo.fileName)

    fun observe(ownerId: String): Flow<List<ProgressPhotoEntity>> = dao.observe(ownerId)

    /** Endereza, reduce y comprime la foto de la cámara; la guarda local y la marca para subirla. */
    suspend fun save(ownerId: String, bitmap: Bitmap, rotationDegrees: Int) = withContext(Dispatchers.Default) {
        val bytes = compress(bitmap, rotationDegrees)
        val id = UUID.randomUUID().toString()
        val fileName = "$id.jpg"
        withContext(Dispatchers.IO) { File(dir, fileName).writeBytes(bytes) }
        val ts = now()
        dao.upsert(ProgressPhotoEntity(id, ownerId, takenAt = ts, fileName = fileName, updatedAt = ts, pendienteSync = true))
    }

    suspend fun delete(photo: ProgressPhotoEntity) {
        dao.upsert(photo.copy(deleted = true, updatedAt = now(), pendienteSync = true))
        withContext(Dispatchers.IO) { fileFor(photo).delete() }
    }

    // ---- Para el SyncWorker ----

    suspend fun readBytes(photo: ProgressPhotoEntity): ByteArray? = withContext(Dispatchers.IO) {
        fileFor(photo).takeIf { it.exists() }?.readBytes()
    }

    /** Guarda una foto bajada de la nube (o borra el archivo si allá se eliminó). */
    suspend fun saveFromCloud(photo: ProgressPhotoEntity, bytes: ByteArray?) {
        withContext(Dispatchers.IO) {
            if (photo.deleted) fileFor(photo).delete()
            else if (bytes != null) fileFor(photo).writeBytes(bytes)
        }
        dao.upsert(photo)
    }

    private fun compress(source: Bitmap, rotationDegrees: Int): ByteArray {
        val (w, h) = PhotoCompression.scaledSize(source.width, source.height)
        val matrix = Matrix().apply {
            postScale(w.toFloat() / source.width, h.toFloat() / source.height)
            postRotate(rotationDegrees.toFloat())
        }
        val ready = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        return PhotoCompression.compressToFit(
            encode = { q -> ByteArrayOutputStream().also { ready.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray() },
            sizeOf = { it.size },
        ).also { if (ready !== source) ready.recycle() }
    }
}
