package com.example.gymstart.workout.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gymstart.profile.domain.Units
import com.example.gymstart.workout.data.SetEntity
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import com.example.gymstart.workout.domain.SetType
import kotlin.reflect.typeOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    onClose: () -> Unit,
    viewModel: ActiveWorkoutViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sets by viewModel.loggedSets.collectAsStateWithLifecycle()
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = state.summary == null) {showExitDialog = true }
    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU){
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.dayName.ifBlank { "Entrenamiento" }) },
                actions = { TextButton(onClick = viewModel::finish) { Text("Terminar") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.restEndsAt?.let { endsAt ->
                Column(Modifier.padding(horizontal = 16.dp)) {
                    RestTimer(
                        endsAt = endsAt,
                        totalSeconds = state.restTotalSeconds,
                        onSkip = viewModel::skipRest,
                        onAdd = viewModel::addRest,
                        onFinished = viewModel::skipRest,
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.exercises, key = { it.plan.id }) { ex ->
                    ExerciseCard(
                        ex = ex,
                        units = state.units,
                        logged = sets.filter { it.exerciseId == ex.plan.exerciseId },
                        onLog = { w, r, rir, type -> viewModel.logSet(ex.plan, w, r, rir, type) },
                        onDelete = viewModel::deleteSet,
                        onEdit = viewModel::updateSet,
                    )
                }
            }
        }
    }
if (showExitDialog){
    AlertDialog(
        onDismissRequest = {showExitDialog = false},
        title = {Text("¿Salir del entrenamiento?")},
        text = {
            Text( if (sets.isEmpty())"Todavía no registraste ninguna serie."
            else "Llevas ${sets.size} series registradas."
            )
        },
        confirmButton = {
            Button(onClick = {
                showExitDialog = false
                viewModel.finish()
            }) {Text("Terminar y guardar")}
        },
        dismissButton = {
            Row {
                TextButton(onClick =  {
                    showExitDialog = false
                    viewModel.discard (onClose)
                }) {Text("Descartar")}
                TextButton(onClick =  {showExitDialog = false }) {Text("Seguir")}
            }
        },

    )
}
    state.summary?.let { summary ->
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("¡Sesión terminada!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (summary.isEmpty()) Text("No registraste series.")
                    summary.forEach { (name, rec, records) ->
                        Text(name, style = MaterialTheme.typography.titleSmall)
                        if (records.isNotEmpty()){
                            val labels = records.map { it.label }
                            val text = if (labels.size == 1) labels[0]
                            else labels.dropLast(1).joinToString(", ") +
                                    " y " + labels.last()
                            Text("\uD83C\uDFC6 ¡Nuevo récord de $text!",
                                    style= MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,)
                        }
                        Text(rec.message(state.units), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { Button(onClick = onClose) { Text("Listo") } },
        )
    }
}

@Composable
private fun ExerciseCard(
    ex: WorkoutExerciseUi,
    units: Units,
    logged: List<SetEntity>,
    onLog: (weight: Double, reps: Int, rir: Int?, type: SetType) -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (SetEntity, weight: Double, reps: Int, rir: Int?) -> Unit,
) {
    val factor = if (units == Units.LB) 2.20462 else 1.0
    // rememberSaveable: lo escrito sobrevive al girar la pantalla (la Activity se recrea).
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = logged.firstOrNull { it.id == editingId }
    val u = units.label
    val lastWeight = (logged.lastOrNull() ?: ex.lastTime.firstOrNull())?.weightKg?.times(factor)

    var weight by rememberSaveable(ex.plan.id) { mutableStateOf(lastWeight?.let { "%.1f".format(it) } ?: "") }
    var reps by rememberSaveable(ex.plan.id) { mutableStateOf("") }
    var rir by rememberSaveable(ex.plan.id) { mutableStateOf("") }
    var type by rememberSaveable(ex.plan.id) { mutableStateOf(SetType.NORMAL) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(ex.exercise?.name ?: ex.plan.exerciseId, style = MaterialTheme.typography.titleMedium)
            Text(
                "Objetivo: ${ex.plan.sets} × ${ex.plan.repMin}–${ex.plan.repMax} reps",
                style = MaterialTheme.typography.bodySmall,
            )
            if (ex.lastTime.isNotEmpty()) {
                Text(
                    "La última vez: " + ex.lastTime.joinToString { "%.1f%s×%d".format(it.weightKg * factor, u, it.reps) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            logged.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val label = when (SetType.from(s.type)) {
                        SetType.WARMUP -> "Calent. ${s.setNumber}"
                        SetType.FAILURE -> "Serie ${s.setNumber} (fallo)"
                        SetType.NORMAL -> "Serie ${s.setNumber}"
                    }
                    Text(
                        "$label: %.1f %s × %d".format(s.weightKg * factor, u, s.reps) +
                            (s.rir?.let { " · RIR $it" } ?: ""),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { editingId = s.id }) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar serie")
                    }
                    IconButton(onClick = { onDelete(s.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Borrar serie")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SetTypeSelector(type) { type = it }
                NumberField(weight, { weight = it }, "Peso ($u)", Modifier.weight(1.2f), decimal = true)
                NumberField(reps, { reps = it }, "Reps", Modifier.weight(1f))
                NumberField(rir, { rir = it }, "RIR", Modifier.weight(1f))
            }
            Button(
                onClick = {
                    val r = reps.toIntOrNull() ?: return@Button
                    onLog(weight.replace(',', '.').toDoubleOrNull() ?: 0.0, r, rir.toIntOrNull(), type)
                    reps = ""; rir = ""
                },
                enabled = reps.toIntOrNull() != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (type == SetType.WARMUP) "Registrar calentamiento"
                    else "Registrar serie ${logged.count { it.type != SetType.WARMUP.name } + 1}"
                )
            }
        }
    }

    editing?.let { s ->
        EditSetDialog(s, units, onDismiss = { editingId = null }) { w, r, rir ->
            onEdit(s, w, r, rir)
            editingId = null
        }
    }
}
/** Botón con la letra del tipo (N / C / F) que abre un menú para cambiarlo. */
@Composable
private fun SetTypeSelector(type: SetType, onChange: (SetType) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) { Text(type.short) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SetType.entries.forEach { t ->
                DropdownMenuItem(
                    text = { Text("${t.short} · ${t.label}") },
                    onClick = {
                        onChange(t)
                        open = false
                    },
                )
            }
        }
    }
}
@Composable
private fun EditSetDialog(
    set: SetEntity,
    units: Units,
    onDismiss: () -> Unit,
    onSave: (weight: Double, reps: Int, rir: Int?) -> Unit,
) {
    val factor = if (units == Units.LB) 2.20462 else 1.0
    var weight by rememberSaveable { mutableStateOf("%.1f".format(set.weightKg * factor)) }
    var reps by rememberSaveable { mutableStateOf(set.reps.toString()) }
    var rir by rememberSaveable { mutableStateOf(set.rir?.toString() ?: "") }
    val repsValue = reps.toIntOrNull()?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar serie ${set.setNumber}") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(weight, { weight = it }, "Peso (${units.label})", Modifier.weight(1.2f), decimal = true)
                NumberField(reps, { reps = it }, "Reps", Modifier.weight(1f))
                NumberField(rir, { rir = it }, "RIR", Modifier.weight(1f))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val r = repsValue ?: return@Button
                    onSave(weight.replace(',', '.').toDoubleOrNull() ?: 0.0, r, rir.toIntOrNull())
                },
                enabled = repsValue != null,
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier,
    decimal: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}
