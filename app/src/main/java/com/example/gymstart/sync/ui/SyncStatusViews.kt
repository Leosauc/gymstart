package com.example.gymstart.sync.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.gymstart.core.util.toDateString

/** Colores de estado: naranja = pendiente, verde = en la nube. */
val PendingColor = Color(0xFFE67E22)
val SyncedColor = Color(0xFF2E9E5B)

/**
 * Franja superior mientras no hay internet (p. ej. en Modo Avión).
 * Se llama solo cuando no hay red: si el topBar del Scaffold queda vacío, el contenido vuelve a
 * respetar la barra de estado.
 */
@Composable
fun OfflineBanner(isGuest: Boolean) {
    Text(
            if (isGuest) "Sin conexión · la app funciona igual"
            else "Sin conexión · tus datos se guardan en el teléfono y se subirán al volver la red",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.errorContainer)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }, // TalkBack lo anuncia al aparecer
        )
}

/** Tarjeta de Ajustes con el estado del respaldo en la nube. */
@Composable
fun SyncStatusCard(status: SyncStatus) {
    if (status.isGuest) return
    val (color, title) = when {
        status.running -> PendingColor to "Sincronizando…"
        status.pending > 0 && !status.online -> PendingColor to "${status.pending} cambios esperando conexión"
        status.pending > 0 -> PendingColor to "${status.pending} cambios por subir"
        else -> SyncedColor to "Todo respaldado en la nube"
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("● ", color = color)
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Text(
                status.lastSuccess?.let { "Último respaldo: ${it.toDateString("dd MMM yyyy, HH:mm")}" }
                    ?: "Aún no se ha respaldado",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Etiqueta pequeña para una sesión del historial. */
@Composable
fun SyncChip(pending: Boolean) {
    Text(
        if (pending) "● Pendiente" else "● En la nube",
        style = MaterialTheme.typography.labelSmall,
        color = if (pending) PendingColor else SyncedColor,
    )
}
