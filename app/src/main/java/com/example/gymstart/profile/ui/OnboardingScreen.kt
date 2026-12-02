package com.example.gymstart.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Goal
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val p by viewModel.profile.collectAsStateWithLifecycle()

    Scaffold(topBar = { TopAppBar(title = { Text("Cuéntanos de ti") }) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = p.name, onValueChange = viewModel::setName,
                label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )

            Section("Objetivo") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Goal.entries.forEach { g ->
                        FilterChip(p.goal == g, { viewModel.setGoal(g) }, { Text(g.label) })
                    }
                }
            }
            Section("Nivel") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Level.entries.forEach { l ->
                        FilterChip(p.level == l, { viewModel.setLevel(l) }, { Text(l.label) })
                    }
                }
            }
            Section("Días por semana: ${p.daysPerWeek}") {
                Slider(
                    value = p.daysPerWeek.toFloat(),
                    onValueChange = { viewModel.setDays(it.roundToInt()) },
                    valueRange = 2f..6f, steps = 3,
                )
            }
            Section("Duración por sesión: ${p.sessionMinutes} min") {
                Slider(
                    value = p.sessionMinutes.toFloat(),
                    onValueChange = { viewModel.setMinutes((it / 15).roundToInt() * 15) },
                    valueRange = 30f..120f, steps = 5,
                )
            }
            Section("Equipo disponible") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Equipment.entries.reversed().forEach { e ->
                        FilterChip(p.equipment == e, { viewModel.setEquipment(e) }, { Text(e.label) })
                    }
                }
            }
            Section("Lesiones o limitaciones") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Injury.entries.forEach { i ->
                        FilterChip(i in p.injuries, { viewModel.toggleInjury(i) }, { Text(i.label) })
                    }
                }
            }

            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("Aviso de salud", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "GymStart ofrece recomendaciones generales de entrenamiento y no sustituye " +
                            "la opinión de un médico o profesional del ejercicio. Consulta a un " +
                            "profesional antes de empezar, sobre todo si tienes lesiones o condiciones " +
                            "médicas. Detén el ejercicio si sientes dolor, mareo o falta de aire.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(p.acceptedTerms, viewModel::setAcceptedTerms)
                        Text("Leí el aviso y acepto los términos de uso")
                    }
                }
            }

            Button(
                onClick = { viewModel.save(onFinished) },
                enabled = p.acceptedTerms,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Generar mi rutina") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        content()
    }
}
