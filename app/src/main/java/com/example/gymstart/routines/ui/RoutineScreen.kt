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
        items(state.days, key = { it.dayIndex }) { day ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(day.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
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
