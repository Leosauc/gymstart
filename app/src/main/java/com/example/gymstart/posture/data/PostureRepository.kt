package com.example.gymstart.posture.data

import android.content.Context
import com.example.gymstart.core.util.now
import com.example.gymstart.posture.domain.rules.AnalysisReport
import com.example.gymstart.posture.domain.rules.Finding
import com.example.gymstart.posture.domain.rules.Severity
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PostureRepository @Inject constructor(
    private val dao: PostureReportDao,
    @ApplicationContext private val context: Context,
) {
    /** Carpeta privada de la app donde CameraX guarda los videos. */
    val videosDir: File get() = File(context.filesDir, "videos").apply { mkdirs() }

    fun newVideoFile(): File = File(videosDir, "analysis_${System.currentTimeMillis()}.mp4")

    suspend fun save(ownerId: String, report: AnalysisReport, videoFileName: String?): String {
        val ts = now()
        val id = UUID.randomUUID().toString()
        dao.upsert(
            PostureReportEntity(
                id = id,
                ownerId = ownerId,
                exerciseId = report.exerciseId,
                createdAt = ts,
                repCount = report.repCount,
                summary = report.summary,
                findingsJson = findingsToJson(report.findings),
                videoFileName = videoFileName,
                updatedAt = ts,
                pendienteSync = true,
            )
        )
        return id
    }

    companion object {
        fun findingsToJson(list: List<Finding>): String = JSONArray().apply {
            list.forEach { f ->
                put(
                    JSONObject()
                        .put("t", f.timestampMs)
                        .put("severity", f.severity.name)
                        .put("message", f.message)
                        .put("rep", f.rep ?: JSONObject.NULL)
                )
            }
        }.toString()

        fun findingsFromJson(json: String): List<Finding> {
            val arr = JSONArray(json)
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Finding(
                    timestampMs = o.getLong("t"),
                    severity = Severity.valueOf(o.getString("severity")),
                    message = o.getString("message"),
                    rep = if (o.isNull("rep")) null else o.getInt("rep"),
                )
            }
        }
    }
}
