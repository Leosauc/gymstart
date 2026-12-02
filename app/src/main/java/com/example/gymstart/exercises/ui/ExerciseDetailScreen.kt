package com.example.gymstart.exercises.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.posture.domain.rules.RulesRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: ExerciseRepository,
) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle["exerciseId"])
    private val _exercise = MutableStateFlow<Exercise?>(null)
    val exercise: StateFlow<Exercise?> = _exercise
    val supportsAnalysis = RulesRegistry.forExercise(id) != null

    init {
        viewModelScope.launch { _exercise.value = repository.get(id) }
    }
}

@Composable
fun ExerciseDetailScreen(
    onAnalyzeTechnique: (String) -> Unit,
    viewModel: ExerciseDetailViewModel = hiltViewModel(),
) {
    val e by viewModel.exercise.collectAsStateWithLifecycle()
    val exercise = e ?: return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(exercise.name, style = MaterialTheme.typography.headlineSmall)

        // TODO: mostrar la animación/imagen de exercise.media (p. ej. con Coil o un GIF en assets)
        Card(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Animación del ejercicio")
            }
        }

        Text("Músculos: ${exercise.primaryMuscles.joinToString { it.label }}")
        if (exercise.secondaryMuscles.isNotEmpty()) {
            Text("Secundarios: ${exercise.secondaryMuscles.joinToString { it.label }}")
        }
        Text("Equipo: ${exercise.equipment.label} · Dificultad: ${exercise.difficulty.label}")
        Text("Patrón: ${exercise.pattern.label}")

        Text("Ejecución", style = MaterialTheme.typography.titleMedium)
        exercise.steps.forEachIndexed { i, s -> Text("${i + 1}. $s") }

        Text("Errores comunes", style = MaterialTheme.typography.titleMedium)
        exercise.commonMistakes.forEach { Text("• $it") }

        if (viewModel.supportsAnalysis) {
            OutlinedButton(
                onClick = { onAnalyzeTechnique(exercise.id) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Analizar mi técnica con la cámara") }
        }
    }
}
