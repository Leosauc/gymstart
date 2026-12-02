package com.example.gymstart.posture.camera

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.video.AudioConfig
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.gymstart.posture.data.PostureRepository
import com.example.gymstart.posture.domain.rules.RulesRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject

@HiltViewModel
class RecordViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val postureRepository: PostureRepository,
) : ViewModel() {
    val exerciseId: String = checkNotNull(savedStateHandle["exerciseId"])
    val hint: String = RulesRegistry.forExercise(exerciseId)?.recordingHint.orEmpty()
    fun newVideoFile(): File = postureRepository.newVideoFile()
}

/** Graba un video lateral con CameraX (sin audio) y lo guarda en la carpeta privada de la app. */
@Composable
fun RecordScreen(
    onRecorded: (exerciseId: String, videoFileName: String) -> Unit,
    viewModel: RecordViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }
    LaunchedEffect(Unit) { if (!hasPermission) launcher.launch(Manifest.permission.CAMERA) }

    if (!hasPermission) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Necesitamos la cámara para grabar tu técnica. El video no sale de tu teléfono.")
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("Dar permiso") }
            }
        }
        return
    }

    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.VIDEO_CAPTURE)
        }
    }
    LaunchedEffect(lifecycleOwner) { controller.bindToLifecycle(lifecycleOwner) }

    var recording by remember { mutableStateOf<Recording?>(null) }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx -> PreviewView(ctx).apply { this.controller = controller } },
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card { Text(viewModel.hint, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall) }
            val isRecording = recording != null
            Button(
                onClick = {
                    if (isRecording) {
                        recording?.stop()
                        recording = null
                    } else {
                        val file = viewModel.newVideoFile()
                        recording = controller.startRecording(
                            FileOutputOptions.Builder(file).build(),
                            AudioConfig.AUDIO_DISABLED,
                            ContextCompat.getMainExecutor(context),
                        ) { event ->
                            if (event is VideoRecordEvent.Finalize && !event.hasError()) {
                                onRecorded(viewModel.exerciseId, file.name)
                            }
                        }
                    }
                },
                colors = if (isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (isRecording) "Detener y analizar" else "Grabar") }
        }
    }
}
