package com.example.gymstart.progress.photos.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gymstart.core.util.toDateString
import com.example.gymstart.progress.photos.data.ProgressPhotoEntity
import com.example.gymstart.sync.ui.SyncChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProgressPhotosScreen(
    onTakePhoto: () -> Unit,
    viewModel: ProgressPhotosViewModel = hiltViewModel(),
) {
    val photos by viewModel.photos.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDeleteId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onTakePhoto,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Tomar foto") },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Fotos de progreso", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        if (viewModel.isGuest) "Modo invitado: las fotos solo se guardan en este teléfono."
                        else "Se respaldan en tu cuenta para no perderlas si cambias de teléfono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (photos.isEmpty()) {
                        Text(
                            "Aún no tienes fotos. Tómate una hoy y compárala dentro de unas semanas.",
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }
            }
            items(photos, key = { it.id }) { photo ->
                Column(
                    Modifier.clickable { openId = photo.id },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PhotoImage(
                        viewModel.fileFor(photo), sampleSize = 4,
                        contentDescription = "Foto del ${photo.takenAt.toDateString("dd MMM yyyy")}",
                        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f),
                    )
                    Text(photo.takenAt.toDateString("dd MMM yy"), style = MaterialTheme.typography.labelSmall)
                    if (!viewModel.isGuest) SyncChip(pending = photo.pendienteSync)
                }
            }
        }
    }

    photos.firstOrNull { it.id == openId }?.let { photo ->
        PhotoViewer(
            photo = photo,
            file = viewModel.fileFor(photo),
            onDismiss = { openId = null },
            onDelete = { confirmDeleteId = photo.id },
        )
    }

    photos.firstOrNull { it.id == confirmDeleteId }?.let { photo ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text("¿Eliminar foto?") },
            text = { Text("Se borrará de este teléfono y de tu respaldo en la nube.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(photo)
                    confirmDeleteId = null
                    openId = null
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteId = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PhotoViewer(photo: ProgressPhotoEntity, file: File, onDismiss: () -> Unit, onDelete: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhotoImage(
                file, sampleSize = 1,
                contentDescription = "Foto de progreso",
                modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f),
                contentScale = ContentScale.Fit,
            )
            Text(photo.takenAt.toDateString("dd MMM yyyy, HH:mm"), style = MaterialTheme.typography.titleSmall)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = onDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = onDismiss) { Text("Cerrar") }
                }
            }
        }
    }
}

/** Miniaturas ya decodificadas, para no releer el archivo al hacer scroll. */
private val photoCache = LruCache<String, ImageBitmap>(60)

@Composable
private fun PhotoImage(
    file: File,
    sampleSize: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val key = "${file.path}@$sampleSize"
    val bitmap by produceState(initialValue = photoCache.get(key), key) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                    ?.asImageBitmap()
            }.getOrNull()
        }?.also { photoCache.put(key, it) }
    }
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        bitmap?.let {
            Image(it, contentDescription, Modifier.fillMaxSize(), contentScale = contentScale)
        }
    }
}
