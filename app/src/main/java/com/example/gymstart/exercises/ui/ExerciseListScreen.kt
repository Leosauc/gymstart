package com.example.gymstart.exercises.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

data class ExerciseFilter(
    val query: String = "",
    val muscle: Muscle? = null,
    val equipment: Equipment? = null,
    val level: Level? = null,
)

@HiltViewModel
class ExerciseListViewModel @Inject constructor(
    repository: ExerciseRepository,
) : ViewModel() {
    val filter = MutableStateFlow(ExerciseFilter())

    val exercises: StateFlow<List<Exercise>> =
        combine(repository.observeAll(), filter) { all, f ->
            all.filter { e ->
                (f.query.isBlank() || e.name.contains(f.query, ignoreCase = true)) &&
                    (f.muscle == null || f.muscle in e.primaryMuscles || f.muscle in e.secondaryMuscles) &&
                    (f.equipment == null || e.equipment == f.equipment) &&
                    (f.level == null || e.difficulty == f.level)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) = filter.update { it.copy(query = q) }
    fun toggleMuscle(m: Muscle) = filter.update { it.copy(muscle = if (it.muscle == m) null else m) }
    fun toggleEquipment(e: Equipment) = filter.update { it.copy(equipment = if (it.equipment == e) null else e) }
    fun toggleLevel(l: Level) = filter.update { it.copy(level = if (it.level == l) null else l) }
}

@Composable
fun ExerciseListScreen(
    onExerciseClick: (String) -> Unit,
    viewModel: ExerciseListViewModel = hiltViewModel(),
) {
    val list by viewModel.exercises.collectAsStateWithLifecycle()
    val f by viewModel.filter.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = f.query, onValueChange = viewModel::setQuery,
                label = { Text("Buscar ejercicio") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            ChipRow(Muscle.entries, f.muscle, { it.label }, viewModel::toggleMuscle)
            ChipRow(Equipment.entries, f.equipment, { it.label }, viewModel::toggleEquipment)
            ChipRow(Level.entries, f.level, { it.label }, viewModel::toggleLevel)
        }
        LazyColumn {
            items(list, key = { it.id }) { e ->
                ListItem(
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

@Composable
private fun <T> ChipRow(items: List<T>, selected: T?, label: (T) -> String, onClick: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { item ->
            FilterChip(selected == item, { onClick(item) }, { Text(label(item)) })
        }
    }
}
