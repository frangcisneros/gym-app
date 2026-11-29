package com.gymapp.ui

import com.gymapp.BuildConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymapp.data.AppLanguage
import com.gymapp.data.GoalTargetScope
import com.gymapp.data.GoalType
import com.gymapp.data.OwnerMode
import com.gymapp.domain.WorkoutMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    viewModel: GymViewModel,
    onOpenFeatures: () -> Unit = {}
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    val dayLabels = if (isEs) {
        listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var showFeedback by remember { mutableStateOf(false) }
    var ownerToken by remember { mutableStateOf(OwnerMode.token(context)) }
    var ownerDraft by remember { mutableStateOf(ownerToken) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        viewModel.exportBackup { result ->
            result.onSuccess { json ->
                scope.launch {
                    val writeResult = runCatching {
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                                ?: error("No se pudo abrir el archivo")
                        }
                    }
                    backupStatus = if (writeResult.isSuccess) {
                        if (isEs) "Backup exportado." else "Backup exported."
                    } else {
                        (if (isEs) "Error al escribir: " else "Write error: ") + writeResult.exceptionOrNull()?.message
                    }
                }
            }.onFailure {
                backupStatus = (if (isEs) "Error al exportar: " else "Export error: ") + it.message
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
            }.getOrNull()
            if (json.isNullOrBlank()) {
                backupStatus = if (isEs) "No se pudo leer el archivo." else "Could not read the file."
            } else {
                pendingImportJson = json
            }
        }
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
                    SettingsSwitchRow(
                        title = if (isEs) "Completar serie y avanzar" else "Complete set and advance",
                        subtitle = if (isEs) {
                            "Al tocar OK la serie se completa y pasa a la siguiente."
                        } else {
                            "Tapping OK completes the set and moves to the next one."
                        },
                        checked = state.preferences.autoAdvanceOnComplete,
                        onCheckedChange = { viewModel.setAutoAdvanceOnComplete(it) }
                    )
                    SettingsSwitchRow(
                        title = if (isEs) "Recordar calentamientos" else "Remember warmups",
                        subtitle = if (isEs) {
                            "Replica los calentamientos del ejercicio en la próxima sesión. Apagado: solo series efectivas."
                        } else {
                            "Repeats each exercise's warmups next session. Off: only working sets."
                        },
                        checked = state.preferences.rememberWarmupSets,
                        onCheckedChange = { viewModel.setRememberWarmupSets(it) }
                    )
                    SettingsSwitchRow(
                        title = if (isEs) "Sugerencias de progresión" else "Progression suggestions",
                        subtitle = if (isEs) {
                            "Precarga el peso/reps de la próxima sesión y muestra la sugerencia (doble progresión)."
                        } else {
                            "Prefills next session's weight/reps and shows the suggestion (double progression)."
                        },
                        checked = state.preferences.progressionSuggestionsEnabled,
                        onCheckedChange = { viewModel.setProgressionSuggestionsEnabled(it) }
                    )
                    SettingsSwitchRow(
                        title = if (isEs) "Calentamiento automático por %" else "Automatic warmup by %",
                        subtitle = if (isEs) {
                            "Genera la rampa (45/70/85 %) cuando el ejercicio no tiene calentamientos guardados."
                        } else {
                            "Generates the ramp (45/70/85 %) when the exercise has no saved warmups."
                        },
                        checked = state.preferences.autoWarmupPercent,
                        onCheckedChange = { viewModel.setAutoWarmupPercent(it) }
                    )
                    SettingsSwitchRow(
                        title = if (isEs) "Festejos y animaciones" else "Celebrations and animations",
                        subtitle = if (isEs) {
                            "Muestra los récords con iconos y equivalencias divertidas."
                        } else {
                            "Shows PRs with icons and fun equivalences."
                        },
                        checked = state.preferences.celebrationsEnabled,
                        onCheckedChange = { viewModel.setCelebrationsEnabled(it) }
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Equipamiento" else "Equipment",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEs) {
                            "Peso de la barra y escalones que existen en tu gym; las sugerencias se redondean a estos valores."
                        } else {
                            "Bar weight and the steps available at your gym; suggestions are rounded to these values."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    EquipmentStepper(
                        label = if (isEs) "Barra (vacía)" else "Empty bar",
                        value = state.preferences.barWeightKg,
                        step = 0.5,
                        min = 0.0,
                        max = 50.0,
                        onChange = { viewModel.setBarWeightKg(it) }
                    )
                    EquipmentStepper(
                        label = if (isEs) "Escalón barra" else "Barbell step",
                        value = state.preferences.incrementBarKg,
                        step = 0.5,
                        min = 0.5,
                        max = 20.0,
                        onChange = { viewModel.setIncrementBarKg(it) }
                    )
                    EquipmentStepper(
                        label = if (isEs) "Escalón mancuernas" else "Dumbbell step",
                        value = state.preferences.incrementDumbbellKg,
                        step = 0.5,
                        min = 0.5,
                        max = 20.0,
                        onChange = { viewModel.setIncrementDumbbellKg(it) }
                    )
                    EquipmentStepper(
                        label = if (isEs) "Escalón máquina/polea" else "Machine/cable step",
                        value = state.preferences.incrementMachineKg,
                        step = 0.5,
                        min = 0.5,
                        max = 20.0,
                        onChange = { viewModel.setIncrementMachineKg(it) }
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Modo dueño" else "Owner mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEs) {
                            "Código secreto para el panel de features y el disparo instantáneo del agente. Vacío = app pública."
                        } else {
                            "Secret code for the features panel and the instant agent trigger. Empty = public app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ownerDraft,
                            onValueChange = { ownerDraft = it },
                            modifier = Modifier.weight(1f),
                            label = { Text(if (isEs) "Código" else "Code") }
                        )
                        OutlinedButton(onClick = {
                            OwnerMode.setToken(context, ownerDraft)
                            ownerToken = ownerDraft.trim()
                        }) {
                            Text(if (isEs) "Guardar" else "Save")
                        }
                    }
                }
            }
        }

        if (ownerToken.isNotBlank()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isEs) "Features pedidas" else "Requested features",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEs) {
                                "Cola de lo que pidió el resto: marcá y desarrollá, o descartá."
                            } else {
                                "Queue of what others asked for: tick and develop, or discard."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onOpenFeatures) {
                            Text(if (isEs) "Abrir cola" else "Open queue")
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Feedback" else "Feedback",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEs) {
                            "Contame un bug, una idea o lo que te falte. Llega directo al correo del proyecto y se revisa todos los días."
                        } else {
                            "Tell me about a bug, an idea or what is missing. It goes straight to the project inbox and is reviewed daily."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { showFeedback = true }) {
                        Text(if (isEs) "Enviar feedback" else "Send feedback")
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Backup" else "Backup",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEs) {
                            "Exportá un JSON con todas tus rutinas y sesiones. Importar reemplaza todo, sin vuelta atrás."
                        } else {
                            "Export a JSON with all your routines and sessions. Import replaces everything, no undo."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportLauncher.launch("gymapp-backup-" + state.logicalToday + ".json") }) {
                            Text(if (isEs) "Exportar" else "Export")
                        }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                            Text(if (isEs) "Importar" else "Import")
                        }
                    }
                    backupStatus?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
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

        if (BuildConfig.FLAVOR == "dev") {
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

        if (BuildConfig.FLAVOR == "dev") {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isEs) "Datos dummies (solo desarrollo)" else "Dummy data (dev only)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEs) {
                                "La app de desarrollo arranca limpia (sin rutinas ni historial). Cargar datos dummies siembra tus rutinas, los grupos y 6 semanas de historial falso. Dejar todo limpio borra historial, rutinas y grupos; queda sólo el catálogo."
                            } else {
                                "Dev starts clean (no routines or history). Load dummy data seeds your routines, groups and 6 weeks of fake history. Wipe all removes history, routines and groups; only the catalog stays."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.wipeAllDemoData() }) {
                                Text(if (isEs) "Dejar todo limpio" else "Wipe all")
                            }
                            Button(onClick = { viewModel.loadDummyData() }) {
                                Text(if (isEs) "Cargar datos dummies" else "Load dummy data")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFeedback) {
        FeedbackDialog(isEs = isEs, onDismiss = { showFeedback = false })
    }

    pendingImportJson?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            title = { Text(if (isEs) "Importar backup" else "Import backup") },
            text = {
                Text(
                    if (isEs) {
                        "Esto reemplaza TODOS los datos actuales (rutinas, sesiones, series y ajustes) y no se puede deshacer. ¿Continuar?"
                    } else {
                        "This replaces ALL current data (routines, sessions, sets and settings) and cannot be undone. Continue?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingImportJson = null
                    viewModel.importBackup(json) { result ->
                        backupStatus = result.fold(
                            onSuccess = { if (isEs) "Backup importado." else "Backup imported." },
                            onFailure = {
                                (if (isEs) "Error al importar: " else "Import error: ") + it.message
                            }
                        )
                    }
                }) { Text(if (isEs) "Reemplazar" else "Replace") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportJson = null }) {
                    Text(if (isEs) "Cancelar" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EquipmentStepper(
    label: String,
    value: Double,
    step: Double,
    min: Double,
    max: Double,
    onChange: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        StepBox("−", enabled = value > min) { onChange((value - step).coerceIn(min, max)) }
        Text(
            text = WorkoutMath.formatWeight(value) + " kg",
            modifier = Modifier.width(70.dp),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold
        )
        StepBox("+", enabled = value < max) { onChange((value + step).coerceIn(min, max)) }
    }
}

@Composable
private fun StepBox(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
