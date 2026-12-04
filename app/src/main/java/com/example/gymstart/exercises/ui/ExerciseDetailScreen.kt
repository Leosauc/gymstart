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
import androidx.compose.material3.CardDefaults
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
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.isContraindicatedFor
import com.example.gymstart.exercises.domain.unsuitableReasons
import com.example.gymstart.posture.domain.rules.RulesRegistry
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.profile.domain.Profile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: ExerciseRepository,
    authRepository: AuthRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle["exerciseId"])
    private val _exercise = MutableStateFlow<Exercise?>(null)
    val exercise: StateFlow<Exercise?> = _exercise
    val supportsAnalysis = RulesRegistry.forExercise(id) != null

    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID

    /** Cuestionario del usuario, para avisar si el ejercicio no le conviene. */
    val profile: StateFlow<Profile?> = profileRepository.observe(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val exercise = e ?: return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(exercise.name, style = MaterialTheme.typography.headlineSmall)

        profile?.let { p ->
            val reasons = exercise.unsuitableReasons(p)
            if (reasons.isNotEmpty()) {
                NotRecommendedCard(reasons, askProfessional = exercise.isContraindicatedFor(p))
            }
        }

        ExerciseAnimation(
            media = exercise.media,
            contentDescription = exercise.name,
            modifier = Modifier.fillMaxWidth().aspectRatio(850f/567f),
        )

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

/** Aviso destacado cuando el ejercicio no encaja con el cuestionario. */
@Composable
private fun NotRecommendedCard(reasons: List<String>, askProfessional: Boolean) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("⚠️ No recomendado para ti", style = MaterialTheme.typography.titleMedium)
            reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            if (askProfessional) {
                Text(
                    "Si aun así quieres hacerlo, consúltalo antes con un profesional de la salud.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
