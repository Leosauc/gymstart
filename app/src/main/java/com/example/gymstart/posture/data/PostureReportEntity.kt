package com.example.gymstart.posture.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Reporte de análisis técnico. [videoFileName] es solo local (en filesDir/videos):
 * el SyncWorker sube el reporte pero NUNCA el video.
 */
@Entity(tableName = "posture_reports", indices = [Index("ownerId")])
data class PostureReportEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val exerciseId: String,
    val createdAt: Long,
    val repCount: Int,
    val summary: String,
    /** Lista de observaciones serializada como JSON. */
    val findingsJson: String,
    val videoFileName: String?,
    val updatedAt: Long,
    val pendienteSync: Boolean,
)
