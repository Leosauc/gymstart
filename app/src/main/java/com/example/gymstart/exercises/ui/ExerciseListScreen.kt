package com.example.gymstart.exercises.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.exercises.domain.ExerciseFilter
import com.example.gymstart.profile.data.ProfileRepository
import com.example.gymstart.profile.domain.Profile
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gymstart.exercises.data.ExerciseRepository
import com.example.gymstart.exercises.domain.Exercise
import com.example.gymstart.exercises.domain.Muscle
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Level
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class ExerciseListViewModel @Inject constructor(
    repository: ExerciseRepository,
    authRepository: AuthRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {
    val filter = MutableStateFlow(ExerciseFilter())

    private val uid = authRepository.currentUserNow()?.uid ?: AuthRepository.GUEST_UID

    /** Cuestionario del usuario: lo usa el filtro "Apto para mí". */
    val profile: StateFlow<Profile?> = profileRepository.observe(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val exercises: StateFlow<List<Exercise>> =
        combine(repository.observeAll(), filter, profile) { all, f, p -> all.filter { f.matches(it, p) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleSuitable() = filter.update { it.copy(onlySuitable = !it.onlySuitable) }
    fun setQuery(q: String) = filter.update { it.copy(query = q) }
    fun toggleMuscle(m: Muscle) = filter.update { it.copy(muscle = if (it.muscle == m) null else m) }
    fun toggleEquipment(e: Equipment) = filter.update { it.copy(equipment = if (it.equipment == e) null else e) }
    fun toggleLevel(l: Level) = filter.update { it.copy(level = if (it.level == l) null else l) }
    fun clearFilters() { filter.value = ExerciseFilter() }
}

@Composable
fun ExerciseListScreen(
    onExerciseClick: (String) -> Unit,
    viewModel: ExerciseListViewModel = hiltViewModel(),
) {
    val list by viewModel.exercises.collectAsStateWithLifecycle()
    val f by viewModel.filter.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = f.query, onValueChange = viewModel::setQuery,
                label = { Text("Buscar ejercicio") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(f.onlySuitable, viewModel::toggleSuitable, { Text("Apto para mí") })
                profile?.takeIf { f.onlySuitable }?.let { p ->
                    Text(
                        suitableSummary(p),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ChipRow(Muscle.entries, f.muscle, { it.label }, viewModel::toggleMuscle)
            ChipRow(Equipment.entries, f.equipment, { it.label }, viewModel::toggleEquipment)
            ChipRow(Level.entries, f.level, { it.label }, viewModel::toggleLevel)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (list.size == 1) "1 ejercicio" else "${list.size} ejercicios",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (f.isActive) {
                    TextButton(onClick = viewModel::clearFilters) { Text("Limpiar filtros") }
                }
            }
        }
        if (list.isEmpty() && f.isActive) {
            Text(
                "No hay ejercicios con estos filtros.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        LazyColumn {
            items(list, key = { it.id }) { e ->
                ListItem(
                    leadingContent = { ExerciseThumbnail(e.media, Modifier.size(width = 72.dp, height = 48.dp)) },
                    headlineContent = { Text(e.name) },
                    supportingContent = {
                        Text("${e.primaryMuscles.joinToString { it.label }} · ${e.equipment.label} · ${e.difficulty.label}")
                    },
                    modifier = Modifier.clickable { onExerciseClick(e.id) },
                )
                HorizontalDivider()
            }
        }
    }
}

/** "Mancuernas · Principiante · sin: Muñeca, Cadera" */
private fun suitableSummary(p: Profile): String =
    listOf(p.equipment.label, p.level.label).joinToString(" · ") +
        if (p.injuries.isEmpty()) "" else " · sin: " + p.injuries.sortedBy { it.ordinal }.joinToString { it.label }

@Composable
private fun <T> ChipRow(items: List<T>, selected: T?, label: (T) -> String, onClick: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { item ->
            FilterChip(selected == item, { onClick(item) }, { Text(label(item)) })
        }
    }
}
