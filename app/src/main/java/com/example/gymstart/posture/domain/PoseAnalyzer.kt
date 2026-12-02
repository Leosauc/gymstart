package com.example.gymstart.posture.domain

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import com.example.gymstart.posture.domain.rules.AnalysisReport
import com.example.gymstart.posture.domain.rules.RulesRegistry
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Procesa un video grabado, cuadro por cuadro, con MediaPipe Pose Landmarker en modo VIDEO.
 * Todo ocurre en el teléfono: el video nunca sale del dispositivo.
 */
@Singleton
class PoseAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun analyze(
        exerciseId: String,
        video: File,
        fps: Int = 10,
        onProgress: (Float) -> Unit = {},
    ): AnalysisReport = withContext(Dispatchers.Default) {
        val rules = requireNotNull(RulesRegistry.forExercise(exerciseId)) {
            "No hay reglas de análisis para $exerciseId"
        }
        val frames = extractPoses(video, fps, onProgress)
        rules.evaluate(exerciseId, frames)
    }

    private suspend fun extractPoses(video: File, fps: Int, onProgress: (Float) -> Unit): List<PoseFrame> {
        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET).build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumPoses(1)
            .setMinPoseDetectionConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()

        val retriever = MediaMetadataRetriever()
        val landmarker = PoseLandmarker.createFromOptions(context, options)
        try {
            retriever.setDataSource(video.absolutePath)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val stepMs = 1000L / fps
            val frames = mutableListOf<PoseFrame>()

            var t = 0L
            while (t <= durationMs) {
                coroutineContext.ensureActive()
                val raw = retriever.getFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                if (raw != null) {
                    val bmp = if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false)
                    val result = landmarker.detectForVideo(BitmapImageBuilder(bmp).build(), t)
                    result.landmarks().firstOrNull()?.let { pose ->
                        frames += PoseFrame(
                            timestampMs = t,
                            landmarks = pose.map { lm ->
                                // Desnormalizamos para que los ángulos respeten el aspecto del video.
                                Point(lm.x() * bmp.width, lm.y() * bmp.height, lm.visibility().orElse(0f))
                            },
                        )
                    }
                }
                onProgress(if (durationMs == 0L) 1f else t / durationMs.toFloat())
                t += stepMs
            }
            return frames
        } finally {
            landmarker.close()
            retriever.release()
        }
    }

    companion object {
        /** Descárgalo de MediaPipe y colócalo en app/src/main/assets/. */
        const val MODEL_ASSET = "pose_landmarker_lite.task"
    }
}
