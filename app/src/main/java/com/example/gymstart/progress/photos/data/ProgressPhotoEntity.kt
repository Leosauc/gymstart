package com.example.gymstart.progress.photos.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Foto de progreso físico. El archivo JPG comprimido vive en filesDir/progress_photos/[fileName];
 * el SyncWorker sube sus bytes a Firestore para poder recuperarla en otro teléfono.
 */
@Entity(tableName = "progress_photos", indices = [Index("ownerId")])
data class ProgressPhotoEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val takenAt: Long,
    val fileName: String,
    val updatedAt: Long,
    val pendienteSync: Boolean,
    /** Borrado lógico: se conserva la fila para avisar a la nube que la foto se eliminó. */
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false,
)
