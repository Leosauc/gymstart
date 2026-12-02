package com.example.gymstart.workout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner


/**
 * Cuenta regresiva del descanso. El estado vive en el ViewModel ([endsAt]) para que
 * sobreviva a rotaciones; aquí solo se refresca la pantalla cada 250 ms.
 */
@Composable
fun RestTimer(
    endsAt: Long,
    totalSeconds: Int,
    onSkip: () -> Unit,
    onAdd: (Int) -> Unit,
    onFinished: () -> Unit,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(endsAt) {
        while (true) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= endsAt) {
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    // Si el usuario vuelve tarde, la notificación ya avisó: no repetimos el pitido.
                    if (nowMs - endsAt < 2_000) alertRestFinished(context)
                    onFinished()
                    break
                }
                // En segundo plano avisa la notificación; esperamos a que el usuario vuelva.
            }
            delay(250)
        }
    }
    val remaining = ((endsAt - nowMs) / 1000).coerceAtLeast(0)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Descanso  %d:%02d".format(remaining / 60, remaining % 60),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onAdd(15) }) { Text("+15 s") }
                TextButton(onClick = onSkip) { Text("Saltar") }
            }
            LinearProgressIndicator(
                progress = { if (totalSeconds > 0) remaining / totalSeconds.toFloat() else 0f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
