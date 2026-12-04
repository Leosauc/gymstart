package com.example.gymstart.exercises.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Muestra las fotos de un ejercicio (assets/<media>/0.jpg y 1.jpg) alternándolas
 * con un fundido, para que se vea el inicio y el final del movimiento.
 */
@Composable
fun ExerciseAnimation(
    media: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // Carga las fotos fuera del hilo principal para no trabar la pantalla.
    val frames by produceState<List<ImageBitmap>>(initialValue = emptyList(), media) {
        value = if (media.isBlank()) emptyList() else withContext(Dispatchers.IO) {
            listOf("0.jpg", "1.jpg").mapNotNull { name ->
                runCatching {
                    context.assets.open("$media/$name").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                }.getOrNull()
            }
        }
    }

    // Cambia de foto cada 1.2 segundos.
    var index by remember(media) { mutableIntStateOf(0) }
    LaunchedEffect(frames) {
        if (frames.size < 2) return@LaunchedEffect
        while (true) {
            delay(1200)
            index = (index + 1) % frames.size
        }
    }

    Card(modifier) {
        if (frames.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sin imagen", style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Crossfade(targetState = index, animationSpec = tween(400), label = "frame") { i ->
                Image(
                    bitmap = frames[i],
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** Miniaturas ya cargadas, para no volver a leerlas al hacer scroll arriba y abajo. */
private val thumbnailCache = LruCache<String, ImageBitmap>(80)

/** Primera foto del ejercicio en pequeño, para la lista de la biblioteca. */
@Composable
fun ExerciseThumbnail(media: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState(initialValue = thumbnailCache.get(media), media) {
        if (value != null || media.isBlank()) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("$media/0.jpg").use { stream ->
                    // inSampleSize = 4 → 1/4 del tamaño: suficiente para una miniatura y gasta mucha menos memoria.
                    val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                }
            }.getOrNull()
        }?.also { thumbnailCache.put(media, it) }
    }

    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null, // decorativa: el nombre ya está al lado
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}