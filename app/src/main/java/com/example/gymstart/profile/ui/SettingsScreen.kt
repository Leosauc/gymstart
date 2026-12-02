package com.example.gymstart.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gymstart.profile.domain.Units

@Composable
fun SettingsScreen(
    onEditProfile: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val p by viewModel.profile.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)

        Text("Unidades", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Units.entries.forEach { u ->
                FilterChip(p.units == u, { viewModel.setUnits(u) }, { Text(u.label) })
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Notificaciones", Modifier.weight(1f))
            Switch(p.notificationsEnabled, viewModel::setNotifications)
        }

        OutlinedButton(onClick = onEditProfile, modifier = Modifier.fillMaxWidth()) {
            Text("Editar cuestionario y regenerar rutina")
        }

        if (viewModel.isGuest) {
            Text(
                "Estás en modo invitado: tus datos solo se guardan en este teléfono. " +
                    "Crea una cuenta para respaldarlos.",
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            Button(onClick = viewModel::backupNow, modifier = Modifier.fillMaxWidth()) {
                Text("Respaldar ahora")
            }
        }

        OutlinedButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) {
            Text("Cerrar sesión")
        }
    }
}
