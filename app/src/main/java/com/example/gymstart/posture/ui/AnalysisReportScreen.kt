package com.example.gymstart.posture.ui

import android.widget.VideoView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.posture.data.PostureRepository
import com.example.gymstart.posture.domain.PoseAnalyzer
import com.example.gymstart.posture.domain.rules.AnalysisReport
import com.example.gymstart.posture.domain.rules.Severity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class AnalysisUi(
    val progress: Float = 0f,
    val report: AnalysisReport? = null,
    val error: String? = null,
)

@HiltViewModel
class AnalysisViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    authRepository: AuthRepository,
    private val analyzer: PoseAnalyzer,
    private val repository: PostureRepository,
) : ViewModel() {
    private val exerciseId: String = checkNotNull(savedStateHandle["exerciseId"])
    private val videoName: String = checkNotNull(savedStateHandle["video"])
    val videoFile = File(repository.videosDir, videoName)
    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID

    private val _state = MutableStateFlow(AnalysisUi())
    val state: StateFlow<AnalysisUi> = _state

    init {
        viewModelScope.launch {
            try {
                val report = analyzer.analyze(exerciseId, videoFile) { p -> _state.update { it.copy(progress = p) } }
                repository.save(uid, report, videoName)
                _state.update { it.copy(report = report) }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Error al analizar el video") }
            }
        }
    }
}

@Composable
fun AnalysisReportScreen(viewModel: AnalysisViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val report = state.report

    when {
        state.error != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("No se pudo analizar: ${state.error}")
        }
        report == null -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
            Text("Analizando en tu teléfono… ${(state.progress * 100).toInt()} %")
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
        }
        else -> ReportContent(report, viewModel.videoFile)
    }
}

@Composable
private fun ReportContent(report: AnalysisReport, video: File) {
    // Guardamos la referencia al VideoView para poder saltar a los momentos marcados.
    val videoViewHolder = remember { arrayOfNulls<VideoView>(1) }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoPath(video.absolutePath)
                        setOnPreparedListener { it.isLooping = true; start() }
                        videoViewHolder[0] = this
                    }
                },
                modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f),
            )
        }
        item {
            Card(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Repeticiones: ${report.repCount}", style = MaterialTheme.typography.titleMedium)
                    Text(report.summary)
                    Text(
                        "Toca una observación para ver ese momento del video.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        items(report.findings) { f ->
            ListItem(
                headlineContent = { Text(f.message) },
                overlineContent = {
                    Text(
                        "%s · %.1f s".format(
                            when (f.severity) {
                                Severity.INFO -> "OK"
                                Severity.ADVERTENCIA -> "Atención"
                                Severity.ERROR -> "Error"
                            },
                            f.timestampMs / 1000f,
                        )
                    )
                },
                modifier = Modifier.clickable {
                    videoViewHolder[0]?.apply { seekTo(f.timestampMs.toInt()); pause() }
                },
            )
        }
    }
}
