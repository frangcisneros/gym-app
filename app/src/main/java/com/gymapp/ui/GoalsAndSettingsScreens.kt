package com.gymapp.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gymapp.data.AppLanguage
import com.gymapp.data.FeedbackSender
import com.gymapp.data.UsageLogger
import com.gymapp.data.GoalTargetScope
import com.gymapp.data.GoalType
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
                        Icon(Icons.Default.Delete, contentDescription = if (isEs) "Eliminar nota" else "Delete note")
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
                                "${goal.targetSets} ${if (isEs) "series" else "sets"} • RIR ≤ ${goal.targetRir ?: 2}"
                            } else {
                                "${goal.targetSets} ${if (isEs) "series" else "sets"} • ${goal.targetRepsMin}-${goal.targetRepsMax} reps"
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deleteGoal(goal.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = if (isEs) "Eliminar objetivo" else "Delete goal")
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
                            label = { Text(if (isEs) "RIR máx" else "Max RIR") },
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var showFeedback by remember { mutableStateOf(false) }
    var pendingFeedback by remember { mutableStateOf(FeedbackSender.pending(context)) }
    var feedbackStatus by remember { mutableStateOf<String?>(null) }
    var retryingFeedback by remember { mutableStateOf(false) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }
    var telemetryLevel by remember { mutableStateOf(UsageLogger.getLevel(context)) }
    // Android 12+ puede no dejar programar alarmas exactas: se re-consulta al volver del diálogo del sistema.
    var exactAlarmsGranted by remember { mutableStateOf(hasExactAlarms(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        exactAlarmsGranted = hasExactAlarms(context)
        pendingFeedback = FeedbackSender.pending(context)
    }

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
                                ?: error(if (isEs) "No se pudo abrir el archivo" else "Could not open file")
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
            SettingsSectionHeader(if (isEs) "General" else "General")
        }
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
            SettingsSectionHeader(if (isEs) "Entrenamiento" else "Training")
        }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isEs) "Asistencia en sesión" else "In-session assistance",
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
                        title = if (isEs) "Anotar calentamientos" else "Log warm-up sets",
                        subtitle = if (isEs) {
                            "Crea series de calentamiento y rampa automática al iniciar. Apagado: sólo series efectivas."
                        } else {
                            "Creates warm-up sets and the automatic ramp on start. Off: only working sets."
                        },
                        checked = state.preferences.logWarmupSets,
                        onCheckedChange = { viewModel.setLogWarmupSets(it) }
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
                    if (!exactAlarmsGranted) {
                        ExactAlarmPermissionRow(isEs = isEs, context = context)
                    }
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
                    val learnedFailureHabits = if (state.preferences.autoRirFailure) {
                        state.rirHabits.values.filter { it.enabled }
                    } else {
                        emptyList()
                    }
                    val learnedFailureSeries = learnedFailureHabits.sumOf { it.sampleSize }
                    SettingsSwitchRow(
                        title = if (isEs) "Detectar fallo automático (RIR 0)" else "Auto-detect failure (RIR 0)",
                        subtitle = if (isEs) {
                            "Si normalmente entrenás al fallo, precarga RIR 0 sin preguntar en cada serie."
                        } else {
                            "If you usually train to failure, pre-fills RIR 0 without asking on every set."
                        },
                        checked = state.preferences.autoRirFailure,
                        onCheckedChange = { viewModel.setAutoRirFailure(it) },
                        learnedSubtitle = if (learnedFailureHabits.isEmpty()) null else if (isEs) {
                            "Aprendido de tus últimas $learnedFailureSeries series"
                        } else {
                            "Learned from your last $learnedFailureSeries sets"
                        },
                        onForget = if (learnedFailureHabits.isEmpty()) null else {
                            { viewModel.setAutoRirFailure(false) }
                        },
                        forgetLabel = if (isEs) "Olvidar" else "Forget"
                    )
                    SettingsSwitchRow(
                        title = if (isEs) "Recomendar peso según RIR (al fallo)" else "Recommend weight by RIR (to failure)",
                        subtitle = if (isEs) {
                            "Analiza tu RIR para sugerir cuánto peso subir para acercarte al fallo."
                        } else {
                            "Analyzes your RIR to suggest weight increases toward failure."
                        },
                        checked = state.preferences.recommendRirToFailure,
                        onCheckedChange = { viewModel.setRecommendRirToFailure(it) }
                    )
                    SettingsSwitchRow(
                        title = if (isEs) "Bajar peso en bajas reps (músculos chicos)" else "Suggest lower weight on low reps (small muscles)",
                        subtitle = if (isEs) {
                            "En aislamiento de hombros/brazos/gemelos (<10 reps), sugiere bajar carga al rango 10–20."
                        } else {
                            "On small-muscle isolation (<10 reps), suggests lowering weight into 10–20 rep range."
                        },
                        checked = state.preferences.recommendSmallMuscleDropWeight,
                        onCheckedChange = { viewModel.setRecommendSmallMuscleDropWeight(it) }
                    )
                }
            }
        }

        item {
            SettingsSectionHeader(if (isEs) "Descanso" else "Rest")
        }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EquipmentStepper(
                        label = if (isEs) "Descanso por defecto (s)" else "Default rest (s)",
                        value = state.preferences.defaultRestSeconds.toDouble(),
                        step = 15.0,
                        min = 30.0,
                        max = 300.0,
                        onChange = { viewModel.setDefaultRestSeconds(it.toInt()) }
                    )
                    SettingsSwitchRow(
                        title = if (isEs) "Superseries: usar descanso predeterminado" else "Supersets: use default rest",
                        subtitle = if (isEs) {
                            "Al terminar una ronda de superserie, usa ${state.preferences.defaultRestSeconds} s."
                        } else {
                            "At the end of a superset round, uses ${state.preferences.defaultRestSeconds} s."
                        },
                        checked = state.preferences.supersetRestSeconds == null,
                        onCheckedChange = { useDefault ->
                            viewModel.setSupersetRestSeconds(
                                if (useDefault) null else state.preferences.defaultRestSeconds
                            )
                        }
                    )
                    if (state.preferences.supersetRestSeconds != null) {
                        EquipmentStepper(
                            label = if (isEs) "Descanso en superseries (s)" else "Superset rest (s)",
                            value = state.preferences.effectiveSupersetRestSeconds().toDouble(),
                            step = 15.0,
                            min = 30.0,
                            max = 300.0,
                            onChange = { viewModel.setSupersetRestSeconds(it.toInt()) }
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionHeader(if (isEs) "Equipamiento y cargas" else "Equipment & loads")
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
                    EquipmentStepper(
                        label = if (isEs) "Peso por plaquita (polea)" else "Cable plate weight",
                        value = state.preferences.defaultCablePlateKg,
                        step = 0.5,
                        min = 1.0,
                        max = 25.0,
                        onChange = { viewModel.setDefaultCablePlateKg(it) }
                    )
                }
            }
        }

        item {
            SettingsSectionHeader(if (isEs) "Datos y proyecto" else "Data & project")
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Datos de uso y diagnóstico" else "Usage & diagnostics data",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEs) {
                            "Elegí qué información se guarda localmente y se adjunta cuando mandás un bug o una idea."
                        } else {
                            "Choose what information is saved locally and attached when you send a bug or idea."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TelemetryLevelSelector(
                        selected = telemetryLevel,
                        isEs = isEs,
                        onSelect = { level ->
                            telemetryLevel = level
                            UsageLogger.setLevel(context, level)
                        }
                    )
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
                            "Contame un bug, una idea o lo que te falte. Crea un issue directo en GitHub; si estás sin conexión, se guarda localmente para reenviarlo después."
                        } else {
                            "Tell me about a bug, an idea or what is missing. Creates a GitHub issue directly; if you are offline, it is saved locally to retry later."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showFeedback = true }) {
                            Text(if (isEs) "Enviar feedback" else "Send feedback")
                        }
                        if (pendingFeedback.isNotEmpty()) {
                            OutlinedButton(
                                enabled = !retryingFeedback,
                                onClick = {
                                    retryingFeedback = true
                                    scope.launch {
                                        val summary = FeedbackSender.retryPending(context)
                                        pendingFeedback = FeedbackSender.pending(context)
                                        retryingFeedback = false
                                        feedbackStatus = when {
                                            summary.sentCount > 0 && summary.remainingCount == 0 -> {
                                                if (summary.sentCount == 1) {
                                                    val suffix = summary.lastIssueNumber?.let { " (#$it)" }.orEmpty()
                                                    if (isEs) "Feedback pendiente enviado$suffix" else "Pending feedback sent$suffix"
                                                } else {
                                                    if (isEs) {
                                                        "Se enviaron ${summary.sentCount} reportes pendientes"
                                                    } else {
                                                        "Sent ${summary.sentCount} pending reports"
                                                    }
                                                }
                                            }
                                            summary.sentCount > 0 -> if (isEs) {
                                                "Se enviaron ${summary.sentCount}; quedan ${summary.remainingCount} pendientes"
                                            } else {
                                                "Sent ${summary.sentCount}; ${summary.remainingCount} remaining"
                                            }
                                            summary.remainingCount > 0 -> if (isEs) {
                                                "No se pudo enviar (${summary.lastError ?: "sin conexión"})"
                                            } else {
                                                "Could not send (${summary.lastError ?: "offline"})"
                                            }
                                            else -> null
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    if (retryingFeedback) (if (isEs) "Reintentando…" else "Retrying…")
                                    else (if (isEs) "Reintentar envío" else "Retry sending")
                                )
                            }
                        }
                    }
                    feedbackStatus?.let { statusMsg ->
                        Text(
                            text = statusMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (pendingFeedback.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = if (isEs) {
                                "Pendientes de envío (${pendingFeedback.size})"
                            } else {
                                "Pending queue (${pendingFeedback.size})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        pendingFeedback.forEach { item ->
                            val preview = item.title.ifBlank { item.message }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = "[${item.kind.uppercase()}] $preview",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    item.lastError?.let { err ->
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    enabled = !retryingFeedback,
                                    onClick = {
                                        FeedbackSender.deletePending(context, item.id)
                                        pendingFeedback = FeedbackSender.pending(context)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = if (isEs) "Eliminar pendiente" else "Delete pending"
                                    )
                                }
                            }
                        }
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

    }

    if (showFeedback) {
        val usageStats = "workouts=${state.completedWorkouts.size},routines=${state.routines.size},goals=${state.goals.size},rest=${state.preferences.defaultRestSeconds}"
        FeedbackDialog(
            isEs = isEs,
            usageStats = usageStats,
            onResult = { msg ->
                feedbackStatus = msg
                pendingFeedback = FeedbackSender.pending(context)
            },
            onDismiss = {
                showFeedback = false
                pendingFeedback = FeedbackSender.pending(context)
            }
        )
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

/** True si la app puede programar alarmas exactas (siempre true por debajo de Android 12). */
private fun hasExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 31) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
    return manager.canScheduleExactAlarms()
}

@Composable
private fun ExactAlarmPermissionRow(isEs: Boolean, context: Context) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isEs) "Alarmas exactas" else "Exact alarms",
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isEs) {
                    "Para que el aviso de fin de descanso suene a horario, permití alarmas exactas."
                } else {
                    "Allow exact alarms so the rest-finished alert fires on time."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(onClick = { openExactAlarmSettings(context) }) {
            Text(if (isEs) "Permitir" else "Allow")
        }
    }
}

/** Abre la pantalla del sistema para conceder alarmas exactas; si el OEM no la soporta cae a detalles de la app. */
private fun openExactAlarmSettings(context: Context) {
    val packageUri = Uri.parse("package:" + context.packageName)
    val request = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(request) }.isSuccess
    if (!opened) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    learnedSubtitle: String? = null,
    onForget: (() -> Unit)? = null,
    forgetLabel: String = "Olvidar"
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // El switch queda a la altura del título (no centrado en título+subtítulo):
        // la fila se lee de un vistazo y el control acompaña a su etiqueta.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (learnedSubtitle != null) {
            Text(
                text = learnedSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (onForget != null) {
            TextButton(onClick = onForget) {
                Text(forgetLabel)
            }
        }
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
            modifier = Modifier.widthIn(min = 70.dp),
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
