package com.example.gymstart.progress.photos.ui

import android.Manifest
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gymstart.core.ui.PermissionGate
import android.widget.Toast

/** Toma una foto con CameraX; el ViewModel la comprime, la guarda y la deja lista para subir. */
@Composable
fun PhotoCaptureScreen(
    onSaved: () -> Unit,
    viewModel: ProgressPhotosViewModel = hiltViewModel(),
) {
    PermissionGate(
        permission = Manifest.permission.CAMERA,
        rationale = "Necesitamos la cámara para tomar tus fotos de progreso.",
    ) {
        Capture(viewModel, onSaved)
    }
}

@Composable
private fun Capture(viewModel: ProgressPhotosViewModel, onSaved: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    var front by rememberSaveable { mutableStateOf(false) }

    val controller = remember {
        LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE) }
    }
    LaunchedEffect(lifecycleOwner) { controller.bindToLifecycle(lifecycleOwner) }
    LaunchedEffect(front) {
        controller.cameraSelector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx -> PreviewView(ctx).apply { this.controller = controller } },
            modifier = Modifier.fillMaxSize(),
        )
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = { front = !front }, enabled = !saving) {
                Text(if (front) "Cámara trasera" else "Cámara frontal")
            }
            Button(
                enabled = !saving,
                modifier = Modifier.weight(1f),
                onClick = {
                    controller.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val bitmap = image.toBitmap()
                                val rotation = image.imageInfo.rotationDegrees
                                image.close()
                                viewModel.save(bitmap, rotation, onSaved)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                Toast.makeText(context, "No se pudo tomar la foto", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                },
            ) {
                if (saving) CircularProgressIndicator(Modifier.padding(2.dp)) else Text("Tomar foto")
            }
        }
    }
}
