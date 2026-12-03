package com.example.gymstart.routines.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import com.example.gymstart.routines.domain.WeekProgress

@Composable
fun RoutineScreen(
    onStartWorkout: (routineId: String, dayIndex: Int) -> Unit,
    onExerciseClick: (String) -> Unit,
    viewModel: RoutineViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternatives.collectAsStateWithLifecycle()
    val routine = state.routine

    if (routine == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Tu rutina: ${routine.name}", style = MaterialTheme.typography.headlineSmall) }
        state.week?.let { week -> item { WeekCard(week) } }
        items(state.days, key = { it.dayIndex }) { day ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(day.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (day.dayIndex in state.doneThisWeek){
                            Text(
                                "✓ Hecho",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                        Button(onClick = { onStartWorkout(routine.id, day.dayIndex) }) { Text("Empezar") }
                    }
                    day.items.forEach { (item, exercise) ->
                        ListItem(
                            headlineContent = { Text(exercise?.name ?: item.exerciseId) },
                            supportingContent = {
                                Text("${item.sets} × ${item.repMin}–${item.repMax} reps · descanso ${item.restSeconds}s")
                            },
                            trailingContent = {
                                TextButton(onClick = { viewModel.showAlternatives(item) }) { Text("Cambiar") }
                            },
                            modifier = Modifier.clickable { onExerciseClick(item.exerciseId) },
                        )
                    }
                }
            }
        }
    }

    alternatives?.let { (itemId, options) ->
        AlertDialog(
            onDismissRequest = viewModel::dismissAlternatives,
            title = { Text("Ejercicios equivalentes") },
            text = {
                if (options.isEmpty()) Text("No hay alternativas con tu equipo, nivel y limitaciones.")
                else Column {
                    options.forEach { ex ->
                        ListItem(
                            headlineContent = { Text(ex.name) },
                            supportingContent = { Text(ex.equipment.label) },
                            modifier = Modifier.clickable { viewModel.swap(itemId, ex.id) },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::dismissAlternatives) { Text("Cerrar") } },
        )
    }
}

@Composable
private fun WeekCard(week: WeekProgress) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Esta semana: ${week.done} de ${week.goal} entrenamientos",
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(
                progress = { (week.done.toFloat() / week.goal).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                when (week.streakWeeks) {
                    0 -> "Cumple tu objetivo semanal para empezar una racha."
                    1 -> "🔥 Racha: 1 semana. ¡Sigue así!"
                    else -> "🔥 Racha: ${week.streakWeeks} semanas seguidas"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
