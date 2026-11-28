package com.gymapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gymapp.data.AppLanguage
import com.gymapp.data.GoalTargetScope
import com.gymapp.data.GoalType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsAndNotesScreen(
    state: GymUiState,
    viewModel: GymViewModel
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    var showAddGoal by remember { mutableStateOf(false) }
    val selectedTags = remember { mutableStateListOf<String>() }
    var customNote by remember { mutableStateOf("") }
    val presetTags = if (isEs) {
        listOf("Dormí mal", "Pre-entreno", "Buena energía", "Estrés", "Dolor articular", "Ayuno")
    } else {
        listOf("Slept poorly", "Pre-workout", "High energy", "Stressed", "Joint pain", "Fasted")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Rich Session / Daily Notes
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEs) "Notas de hoy (${state.logicalToday})" else "Today's Notes (${state.logicalToday})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presetTags.forEach { tag ->
                            val selected = tag in selectedTags
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) selectedTags.remove(tag) else selectedTags.add(tag)
                                },
                                label = { Text(tag) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customNote,
                        onValueChange = { customNote = it },
                        label = { Text(if (isEs) "Nota libre (ej. me costó el último set)" else "Custom note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = selectedTags.isNotEmpty() || customNote.isNotBlank(),
                        onClick = {
                            viewModel.saveSessionNote(
                                workoutId = state.activeWorkout?.id,
                                logicalEpochDay = state.logicalToday.toEpochDay(),
                                tags = selectedTags.toList(),
                                customText = customNote
                            )
                            selectedTags.clear()
                            customNote = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isEs) "Guardar Nota" else "Save Note")
                    }
                }
            }
        }

        items(state.sessionNotes, key = { it.id }) { note ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (note.tagsCsv.isNotBlank()) {
                            Text(
                                text = note.tagsCsv.split(',').joinToString(" • "),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (note.customText.isNotBlank()) {
                            Text(text = note.customText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    IconButton(onClick = { viewModel.deleteSessionNote(note.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete note")
                    }
                }
            }
        }

        // Goals Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEs) "Objetivos (${state.goals.size})" else "Goals (${state.goals.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = { showAddGoal = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(if (isEs) "Nuevo" else "Add")
                }
            }
        }

        items(state.goals, key = { it.id }) { goal ->
            val progress = state.goalProgressMap[goal.id]
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goal.title, fontWeight = FontWeight.Bold)
                            val detail = if (goal.goalType == GoalType.RIR_BASED) {
                                "${goal.targetSets} series • RIR ≤ ${goal.targetRir ?: 2}"
                            } else {
                                "${goal.targetSets} series • ${goal.targetRepsMin}-${goal.targetRepsMax} reps"
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deleteGoal(goal.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete goal")
                        }
                    }
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress.progressFraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${progress.completedSets}/${progress.targetSets} " +
                                (if (progress.isAchieved) "✓" else ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (progress.isAchieved) GymColors.CompletedGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showAddGoal) {
        AddGoalDialog(
            state = state,
            onDismiss = { showAddGoal = false },
            onSave = { title, scope, exId, rId, type, sets, minReps, maxReps, rir ->
                viewModel.saveGoal(
                    title = title,
                    targetScope = scope,
                    exerciseId = exId,
                    routineId = rId,
                    goalType = type,
                    targetSets = sets,
                    targetRepsMin = minReps,
                    targetRepsMax = maxReps,
                    targetRir = rir,
                    targetWeightKg = null
                )
                showAddGoal = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddGoalDialog(
    state: GymUiState,
    onDismiss: () -> Unit,
    onSave: (String, GoalTargetScope, Long?, Long?, GoalType, Int, Int, Int, Int?) -> Unit
) {
    val isEs = state.language == AppLanguage.ES
    var title by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(GoalTargetScope.EXERCISE) }
    var goalType by remember { mutableStateOf(GoalType.REP_BASED) }
    var selectedExerciseId by remember { mutableStateOf(state.exercises.firstOrNull()?.id) }
    var selectedRoutineId by remember { mutableStateOf(state.routines.firstOrNull()?.routine?.id) }
    var setsText by remember { mutableStateOf("3") }
    var minRepsText by remember { mutableStateOf("8") }
    var maxRepsText by remember { mutableStateOf("12") }
    var rirText by remember { mutableStateOf("2") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEs) "Nuevo Objetivo" else "New Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isEs) "Título del objetivo" else "Goal title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scope == GoalTargetScope.EXERCISE,
                        onClick = { scope = GoalTargetScope.EXERCISE },
                        label = { Text(if (isEs) "Por ejercicio" else "Exercise") }
                    )
                    FilterChip(
                        selected = scope == GoalTargetScope.ROUTINE,
                        onClick = { scope = GoalTargetScope.ROUTINE },
                        label = { Text(if (isEs) "Por rutina" else "Routine") }
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = goalType == GoalType.REP_BASED,
                        onClick = { goalType = GoalType.REP_BASED },
                        label = { Text(if (isEs) "Por repeticiones" else "Rep-based") }
                    )
                    FilterChip(
                        selected = goalType == GoalType.RIR_BASED,
                        onClick = { goalType = GoalType.RIR_BASED },
                        label = { Text("RIR") }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (isEs) "Series" else "Sets") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    if (goalType == GoalType.RIR_BASED) {
                        OutlinedTextField(
                            value = rirText,
                            onValueChange = { rirText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("RIR máx") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        OutlinedTextField(
                            value = minRepsText,
                            onValueChange = { minRepsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Min") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxRepsText,
                            onValueChange = { maxRepsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Max") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        title,
                        scope,
                        selectedExerciseId,
                        selectedRoutineId,
                        goalType,
                        setsText.toIntOrNull() ?: 3,
                        minRepsText.toIntOrNull() ?: 8,
                        maxRepsText.toIntOrNull() ?: 12,
                        if (goalType == GoalType.RIR_BASED) (rirText.toIntOrNull() ?: 2) else null
                    )
                }
            ) {
                Text(if (isEs) "Guardar" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEs) "Cancelar" else "Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: GymUiState,
    viewModel: GymViewModel
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    val dayLabels = if (isEs) {
        listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Idioma" else "Language",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = lang == AppLanguage.ES,
                            onClick = { viewModel.setLanguage(AppLanguage.ES) },
                            label = { Text("Español") }
                        )
                        FilterChip(
                            selected = lang == AppLanguage.EN,
                            onClick = { viewModel.setLanguage(AppLanguage.EN) },
                            label = { Text("English") }
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isEs) "Entrenamiento" else "Training",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEs) "Completar serie y avanzar" else "Complete set and advance",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isEs) {
                                    "Al tocar OK la serie se completa y pasa a la siguiente."
                                } else {
                                    "Tapping OK completes the set and moves to the next one."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.autoAdvanceOnComplete,
                            onCheckedChange = { viewModel.setAutoAdvanceOnComplete(it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEs) "Recordar calentamientos" else "Remember warmups",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isEs) {
                                    "Repite las series de calentamiento del ejercicio en la próxima sesión. Apagado: solo se crean las series efectivas."
                                } else {
                                    "Repeats each exercise's warmup sets next session. Off: only the configured working sets."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.rememberWarmupSets,
                            onCheckedChange = { viewModel.setRememberWarmupSets(it) }
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Días que abre tu gimnasio" else "Gym open days",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..7).forEach { day ->
                            FilterChip(
                                selected = state.preferences.isGymOpenOn(day),
                                onClick = { viewModel.toggleOpenDay(day) },
                                label = { Text(dayLabels[day - 1]) }
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Debug: Simulador de días" else "Debug: Day Simulator",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEs) {
                            "Fecha simulada: ${state.logicalToday} (desfase: ${state.preferences.debugDayOffsetDays} días)"
                        } else {
                            "Simulated date: ${state.logicalToday} (offset: ${state.preferences.debugDayOffsetDays} days)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.shiftDebugDay(-1) }) { Text("-1 día") }
                        OutlinedButton(onClick = { viewModel.shiftDebugDay(1) }) { Text("+1 día") }
                        OutlinedButton(onClick = { viewModel.resetDebugDay() }) { Text("Reset") }
                    }
                }
            }
        }
    }
}
